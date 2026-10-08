#!/usr/bin/env bash
set -euo pipefail

DB_ADMIN_USER="${POSTGRES_USER:-}"

resolve_container() {
    local primary="$1"
    local fallback="$2"

    if docker inspect "$primary" >/dev/null 2>&1; then
        printf '%s' "$primary"
    elif docker inspect "$fallback" >/dev/null 2>&1; then
        printf '%s' "$fallback"
    else
        printf '%s' "$primary"
    fi
}

USER_CONTAINER="${POSTGRES_USER_CONTAINER:-$(resolve_container contraz-user-pg user-pg)}"
DEBATE_CONTAINER="${POSTGRES_DEBATE_CONTAINER:-$(resolve_container contraz-debate-pg debate-pg)}"
SHARED_CONTAINER="${POSTGRES_SHARED_CONTAINER:-${POSTGRES_FILE_CONTAINER:-$(resolve_container contraz-postgres-shared postgres-shared)}}"

prepare_publication() {
    local container="$1"
    local database="$2"
    local publication="$3"
    local owner="$4"
    local db_admin_user="$DB_ADMIN_USER"

    if [[ -z "$db_admin_user" ]]; then
        db_admin_user="$(docker exec "$container" printenv POSTGRES_USER)"
    fi

    docker exec -i "$container" psql \
        --username "$db_admin_user" \
        --dbname "$database" \
        -v ON_ERROR_STOP=1 \
        -v database="$database" \
        -v publication="$publication" \
        -v owner="$owner" <<'SQL'
GRANT CONNECT ON DATABASE :"database" TO debezium;
GRANT USAGE ON SCHEMA public TO debezium;
GRANT SELECT ON TABLE public.outbox_events TO debezium;
ALTER DEFAULT PRIVILEGES FOR ROLE :"owner" IN SCHEMA public GRANT SELECT ON TABLES TO debezium;
SELECT format('CREATE PUBLICATION %I FOR TABLE public.outbox_events', :'publication')
WHERE NOT EXISTS (SELECT FROM pg_publication WHERE pubname = :'publication')
\gexec
SQL
}

prepare_publication "$USER_CONTAINER" "${POSTGRES_USER_DB:-user_db}" dbz_user_outbox_pub "${POSTGRES_USER_DB_USER:-user_svc}"
prepare_publication "$DEBATE_CONTAINER" "${POSTGRES_DEBATE_DB:-debate_db}" dbz_debate_outbox_pub "${POSTGRES_DEBATE_DB_USER:-debate_svc}"
prepare_publication "$SHARED_CONTAINER" "${POSTGRES_FILE_DB:-file_db}" dbz_file_outbox_pub "${POSTGRES_FILE_DB_USER:-file_svc}"
prepare_publication "$SHARED_CONTAINER" "${POSTGRES_NOTIFICATION_DB:-notification_db}" dbz_notification_outbox_pub "${POSTGRES_NOTIFICATION_DB_USER:-notification_svc}"
