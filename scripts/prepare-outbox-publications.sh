#!/usr/bin/env bash
set -euo pipefail

: "${POSTGRES_USER:?POSTGRES_USER is required}"
: "${POSTGRES_PASSWORD:?POSTGRES_PASSWORD is required}"

MAX_WAIT_SECONDS="${OUTBOX_TABLE_WAIT_SECONDS:-900}"
POLL_INTERVAL_SECONDS="${OUTBOX_TABLE_POLL_INTERVAL_SECONDS:-5}"
CDC_BOOTSTRAP_STATE_DIR="${CDC_BOOTSTRAP_STATE_DIR:-/run/cdc-bootstrap}"
CDC_BOOTSTRAP_SUCCESS_FILE="${CDC_BOOTSTRAP_STATE_DIR}/succeeded"

mkdir -p "$CDC_BOOTSTRAP_STATE_DIR"
rm -f "$CDC_BOOTSTRAP_SUCCESS_FILE"

check_postgres_dns_aliases() {
    local host

    for host in \
        "${POSTGRES_USER_HOST:-postgres-user}" \
        "${POSTGRES_DEBATE_HOST:-postgres-debate}" \
        "${POSTGRES_SHARED_HOST:-postgres-shared}"; do
        if ! nslookup "$host" >/dev/null 2>&1; then
            echo "Could not resolve PostgreSQL host ${host}. Connect both Coolify Compose resources to the same predefined network and verify the service alias." >&2
            return 1
        fi
    done
}

outbox_table_exists() {
    local host="$1"
    local database="$2"
    local result

    result="$(PGPASSWORD="$POSTGRES_PASSWORD" psql \
        --host "$host" \
        --port 5432 \
        --username "$POSTGRES_USER" \
        --dbname "$database" \
        --no-psqlrc \
        --tuples-only \
        --no-align \
        --command "SELECT to_regclass('public.outbox_events') IS NOT NULL" 2>/dev/null)" || return 1
    [[ "$result" == "t" ]]
}

wait_for_outbox_tables() {
    local elapsed=0
    local ready

    while (( elapsed < MAX_WAIT_SECONDS )); do
        ready=true
        outbox_table_exists "${POSTGRES_USER_HOST:-postgres-user}" "${POSTGRES_USER_DB:-user_db}" || ready=false
        outbox_table_exists "${POSTGRES_DEBATE_HOST:-postgres-debate}" "${POSTGRES_DEBATE_DB:-debate_db}" || ready=false
        outbox_table_exists "${POSTGRES_SHARED_HOST:-postgres-shared}" "${POSTGRES_FILE_DB:-file_db}" || ready=false
        outbox_table_exists "${POSTGRES_SHARED_HOST:-postgres-shared}" "${POSTGRES_NOTIFICATION_DB:-notification_db}" || ready=false

        if [[ "$ready" == "true" ]]; then
            echo "All outbox tables are present."
            return 0
        fi

        if (( elapsed % 30 == 0 )); then
            echo "Waiting for all public.outbox_events tables; elapsed ${elapsed}s."
        fi
        sleep "$POLL_INTERVAL_SECONDS"
        elapsed=$((elapsed + POLL_INTERVAL_SECONDS))
    done

    echo "Timed out waiting for all public.outbox_events tables after ${MAX_WAIT_SECONDS}s." >&2
    return 1
}

prepare_publication() {
    local host="$1"
    local database="$2"
    local publication="$3"
    local owner="$4"

    PGPASSWORD="$POSTGRES_PASSWORD" psql \
        --host "$host" \
        --port 5432 \
        --username "$POSTGRES_USER" \
        --dbname "$database" \
        --no-psqlrc \
        --set ON_ERROR_STOP=1 \
        --set database="$database" \
        --set publication="$publication" \
        --set owner="$owner" <<'SQL'
GRANT CONNECT ON DATABASE :"database" TO debezium;
GRANT USAGE ON SCHEMA public TO debezium;
GRANT SELECT ON TABLE public.outbox_events TO debezium;
ALTER DEFAULT PRIVILEGES FOR ROLE :"owner" IN SCHEMA public GRANT SELECT ON TABLES TO debezium;
SELECT CASE
    WHEN EXISTS (
        SELECT 1
        FROM pg_publication
        WHERE pubname = :'publication'
          AND puballtables
    ) THEN NULL
    WHEN EXISTS (
        SELECT 1
        FROM pg_publication_tables
        WHERE pubname = :'publication'
          AND schemaname = 'public'
          AND tablename = 'outbox_events'
    ) THEN NULL
    WHEN EXISTS (
        SELECT 1
        FROM pg_publication
        WHERE pubname = :'publication'
    ) THEN format('ALTER PUBLICATION %I ADD TABLE public.outbox_events', :'publication')
    ELSE format('CREATE PUBLICATION %I FOR TABLE public.outbox_events', :'publication')
END
\gexec
SQL

    echo "Prepared publication ${publication} for ${database} on ${host}."
}

check_postgres_dns_aliases
wait_for_outbox_tables

prepare_publication \
    "${POSTGRES_USER_HOST:-postgres-user}" \
    "${POSTGRES_USER_DB:-user_db}" \
    dbz_user_outbox_pub \
    "${POSTGRES_USER_DB_USER:-user_svc}"

prepare_publication \
    "${POSTGRES_DEBATE_HOST:-postgres-debate}" \
    "${POSTGRES_DEBATE_DB:-debate_db}" \
    dbz_debate_outbox_pub \
    "${POSTGRES_DEBATE_DB_USER:-debate_svc}"

prepare_publication \
    "${POSTGRES_SHARED_HOST:-postgres-shared}" \
    "${POSTGRES_FILE_DB:-file_db}" \
    dbz_file_outbox_pub \
    "${POSTGRES_FILE_DB_USER:-file_svc}"

prepare_publication \
    "${POSTGRES_SHARED_HOST:-postgres-shared}" \
    "${POSTGRES_NOTIFICATION_DB:-notification_db}" \
    dbz_notification_outbox_pub \
    "${POSTGRES_NOTIFICATION_DB_USER:-notification_svc}"
