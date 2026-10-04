#!/usr/bin/env bash
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
CONNECT_CONTAINER="${KAFKA_CONNECT_CONTAINER:-kafka-connect}"
KAFKA_CONNECT="${KAFKA_CONNECT_URL:-http://localhost:8083}"
CONNECTORS_DIR="${CONNECTORS_DIR:-$REPO_ROOT/debezium}"
MAX_RETRIES="${MAX_RETRIES:-30}"
RETRY_INTERVAL="${RETRY_INTERVAL:-3}"

if [[ -z "${DEBEZIUM_DB_PASSWORD:-}" ]]; then
    echo "DEBEZIUM_DB_PASSWORD must be provided through the host environment" >&2
    exit 1
fi

for command in docker python3; do
    if ! command -v "$command" >/dev/null 2>&1; then
        echo "Required command not found: $command" >&2
        exit 1
    fi
done

echo "Waiting for Kafka Connect at $KAFKA_CONNECT"
for attempt in $(seq 1 "$MAX_RETRIES"); do
    if docker exec "$CONNECT_CONTAINER" curl --fail --silent "$KAFKA_CONNECT/" >/dev/null; then
        break
    fi
    if [[ "$attempt" == "$MAX_RETRIES" ]]; then
        echo "Kafka Connect did not become ready after $MAX_RETRIES attempts" >&2
        exit 1
    fi
    sleep "$RETRY_INTERVAL"
done

shopt -s nullglob
connector_files=("$CONNECTORS_DIR"/register-*-outbox-connector*.json)
if [[ ${#connector_files[@]} -eq 0 ]]; then
    echo "No connector definitions found in $CONNECTORS_DIR" >&2
    exit 1
fi

for connector_file in "${connector_files[@]}"; do
    connector_name="$(python3 -c 'import json,sys; print(json.load(open(sys.argv[1], encoding="utf-8"))["name"])' "$connector_file")"
    echo "Registering $connector_name"
    if ! DEBEZIUM_DB_PASSWORD="$DEBEZIUM_DB_PASSWORD" python3 - "$connector_file" <<'PY' | \
        docker exec -i "$CONNECT_CONTAINER" curl --fail-with-body --silent --show-error \
            --request PUT "$KAFKA_CONNECT/connectors/$connector_name/config" \
            --header "Content-Type: application/json" \
            --data-binary @- >/dev/null
import json
import os
import sys

with open(sys.argv[1], encoding="utf-8") as source:
    connector = json.load(source)
connector["config"]["database.password"] = os.environ["DEBEZIUM_DB_PASSWORD"]
print(json.dumps(connector["config"]))
PY
    then
        echo "Failed to register $connector_name" >&2
        exit 1
    fi
done

expected_connectors=(
    user-outbox-connector
    debate-outbox-connector
    file-outbox-connector
    notification-outbox-connector
)
for connector_name in "${expected_connectors[@]}"; do
    status="$(docker exec "$CONNECT_CONTAINER" curl --fail-with-body --silent --show-error "$KAFKA_CONNECT/connectors/$connector_name/status")"
    python3 -c '
import json,sys
status=json.loads(sys.stdin.read())
tasks=status.get("tasks", [])
if status.get("connector", {}).get("state") != "RUNNING" or not tasks or any(task.get("state") != "RUNNING" for task in tasks):
    raise SystemExit(1)
' <<<"$status" || {
        echo "Connector $connector_name or one of its tasks is not RUNNING" >&2
        exit 1
    }
    echo "$connector_name: RUNNING"
done
