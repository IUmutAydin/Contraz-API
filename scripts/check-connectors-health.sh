#!/usr/bin/env bash
set -euo pipefail

KAFKA_CONNECT_URL="${KAFKA_CONNECT_URL:-http://kafka-connect:8083}"
CONNECTORS_DIR="${CONNECTORS_DIR:-/opt/cdc-bootstrap/connectors}"

shopt -s nullglob
connector_files=("$CONNECTORS_DIR"/register-*-outbox-connector.json)

if (( ${#connector_files[@]} == 0 )); then
    echo "No connector configuration files found in ${CONNECTORS_DIR}." >&2
    exit 1
fi

for connector_file in "${connector_files[@]}"; do
    connector_name="$(jq --exit-status --raw-output '.name' "$connector_file")"

    if ! status="$(curl \
        --fail \
        --silent \
        --show-error \
        --connect-timeout 3 \
        --max-time 5 \
        "${KAFKA_CONNECT_URL}/connectors/${connector_name}/status")"; then
        echo "Could not read ${connector_name} status from Kafka Connect." >&2
        exit 1
    fi

    if ! jq --exit-status \
        '(.connector.state == "RUNNING") and ((.tasks | length) > 0) and all(.tasks[]; .state == "RUNNING")' \
        <<< "$status" >/dev/null; then
        connector_state="$(jq --raw-output '.connector.state // "UNKNOWN"' <<< "$status" 2>/dev/null || printf 'UNKNOWN')"
        task_states="$(jq --raw-output '[.tasks[]?.state] | join(",")' <<< "$status" 2>/dev/null || printf 'UNKNOWN')"
        echo "${connector_name} is not healthy: connector=${connector_state}, tasks=${task_states}." >&2
        exit 1
    fi
done

echo "All configured Debezium connectors and tasks are RUNNING."
