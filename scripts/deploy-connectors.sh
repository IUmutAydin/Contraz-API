#!/usr/bin/env bash
set -euo pipefail

KAFKA_CONNECT_URL="${KAFKA_CONNECT_URL:-http://kafka-connect:8083}"
CONNECTORS_DIR="${CONNECTORS_DIR:-/opt/cdc-bootstrap/connectors}"
CONNECT_WAIT_ATTEMPTS="${CONNECT_WAIT_ATTEMPTS:-60}"
CONNECT_WAIT_INTERVAL_SECONDS="${CONNECT_WAIT_INTERVAL_SECONDS:-5}"
STATUS_WAIT_ATTEMPTS="${STATUS_WAIT_ATTEMPTS:-120}"
STATUS_WAIT_INTERVAL_SECONDS="${STATUS_WAIT_INTERVAL_SECONDS:-5}"
CDC_BOOTSTRAP_STATE_DIR="${CDC_BOOTSTRAP_STATE_DIR:-/run/cdc-bootstrap}"
CDC_BOOTSTRAP_SUCCESS_FILE="${CDC_BOOTSTRAP_STATE_DIR}/succeeded"
KAFKA_CONNECT_HOST="${KAFKA_CONNECT_URL#*://}"
KAFKA_CONNECT_HOST="${KAFKA_CONNECT_HOST%%:*}"

mkdir -p "$CDC_BOOTSTRAP_STATE_DIR"
rm -f "$CDC_BOOTSTRAP_SUCCESS_FILE"

if ! nslookup "$KAFKA_CONNECT_HOST" >/dev/null 2>&1; then
    echo "Could not resolve Kafka Connect host ${KAFKA_CONNECT_HOST}. Connect both Coolify Compose resources to the same predefined network and verify the service alias." >&2
    exit 1
fi

shopt -s nullglob
connector_files=("$CONNECTORS_DIR"/register-*-outbox-connector.json)

if (( ${#connector_files[@]} == 0 )); then
    echo "No connector configuration files found in ${CONNECTORS_DIR}." >&2
    exit 1
fi

wait_for_connect() {
    local attempt

    for (( attempt = 1; attempt <= CONNECT_WAIT_ATTEMPTS; attempt++ )); do
        if curl --fail --silent --show-error "$KAFKA_CONNECT_URL/" >/dev/null 2>&1; then
            echo "Kafka Connect is ready."
            return 0
        fi

        echo "Waiting for Kafka Connect (${attempt}/${CONNECT_WAIT_ATTEMPTS})."
        sleep "$CONNECT_WAIT_INTERVAL_SECONDS"
    done

    echo "Kafka Connect did not become ready at ${KAFKA_CONNECT_URL}." >&2
    return 1
}

request_status() {
    local method="$1"
    local url="$2"
    local request_body="${3:-}"
    local response_file="$4"
    local status_code
    local curl_args=(--silent --show-error --output "$response_file" --write-out "%{http_code}" -X "$method" "$url")

    if [[ -n "$request_body" ]]; then
        curl_args+=(--header "Content-Type: application/json" --data-binary "$request_body")
    fi

    status_code="$(curl "${curl_args[@]}")"
    printf '%s' "$status_code"
}

reconcile_connector() {
    local connector_file="$1"
    local connector_name
    local desired_config
    local current_config
    local status_code
    local config_file
    local response_file

    connector_name="$(jq --exit-status --raw-output '.name' "$connector_file")"
    desired_config="$(jq --sort-keys --compact-output '.config' "$connector_file")"
    config_file="$(mktemp)"
    response_file="$(mktemp)"

    echo "Reconciling connector ${connector_name}."
    status_code="$(request_status GET "$KAFKA_CONNECT_URL/connectors/${connector_name}/config" "" "$config_file")"

    if [[ "$status_code" == "404" ]]; then
        status_code="$(request_status POST "$KAFKA_CONNECT_URL/connectors" "$(jq --compact-output . "$connector_file")" "$response_file")"
        if [[ "$status_code" != "200" && "$status_code" != "201" && "$status_code" != "409" ]]; then
            echo "Could not register ${connector_name} (HTTP ${status_code})." >&2
            rm -f "$config_file" "$response_file"
            return 1
        fi
        echo "Registered ${connector_name}."
    elif [[ "$status_code" == "200" ]]; then
        current_config="$(jq --sort-keys --compact-output . "$config_file")"
        if [[ "$current_config" != "$desired_config" ]]; then
            status_code="$(request_status PUT "$KAFKA_CONNECT_URL/connectors/${connector_name}/config" "$desired_config" "$response_file")"
            if [[ "$status_code" != "200" ]]; then
                echo "Could not update ${connector_name} (HTTP ${status_code})." >&2
                rm -f "$config_file" "$response_file"
                return 1
            fi
            echo "Updated ${connector_name} configuration."
        else
            echo "${connector_name} configuration is current."
        fi
    else
        echo "Could not read ${connector_name} configuration (HTTP ${status_code})." >&2
        rm -f "$config_file" "$response_file"
        return 1
    fi

    rm -f "$config_file" "$response_file"
    wait_for_connector "$connector_name"
}

wait_for_connector() {
    local connector_name="$1"
    local attempt
    local status_file
    local status_code
    local connector_state
    local all_tasks_running
    local restart_requested=false
    local restart_code

    status_file="$(mktemp)"

    for (( attempt = 1; attempt <= STATUS_WAIT_ATTEMPTS; attempt++ )); do
        status_code="$(request_status GET "$KAFKA_CONNECT_URL/connectors/${connector_name}/status" "" "$status_file")" || {
            rm -f "$status_file"
            return 1
        }

        if [[ "$status_code" == "200" ]]; then
            connector_state="$(jq --raw-output '.connector.state // "UNKNOWN"' "$status_file")"
            all_tasks_running="$(jq --raw-output '(.tasks | length) > 0 and all(.tasks[]; .state == "RUNNING")' "$status_file")"

            if [[ "$connector_state" == "RUNNING" && "$all_tasks_running" == "true" ]]; then
                echo "${connector_name}: connector and all tasks are RUNNING."
                rm -f "$status_file"
                return 0
            fi

            if [[ ( "$connector_state" == "FAILED" || "$(jq --raw-output 'any(.tasks[]?; .state == "FAILED")' "$status_file")" == "true" ) && "$restart_requested" == "false" ]]; then
                restart_code="$(request_status POST "$KAFKA_CONNECT_URL/connectors/${connector_name}/restart?includeTasks=true&onlyFailed=true" "" "$status_file")"
                if [[ "$restart_code" != "200" && "$restart_code" != "202" && "$restart_code" != "204" ]]; then
                    echo "Could not restart failed ${connector_name} instances (HTTP ${restart_code})." >&2
                    rm -f "$status_file"
                    return 1
                fi
                restart_requested=true
                echo "Restarted failed ${connector_name} instances."
            fi
        elif [[ "$status_code" != "404" ]]; then
            echo "Could not read ${connector_name} status (HTTP ${status_code})." >&2
            rm -f "$status_file"
            return 1
        fi

        sleep "$STATUS_WAIT_INTERVAL_SECONDS"
    done

    connector_state="$(jq --raw-output '.connector.state // "UNKNOWN"' "$status_file" 2>/dev/null || printf 'UNKNOWN')"
    echo "${connector_name} did not reach RUNNING with all tasks RUNNING; connector state is ${connector_state}." >&2
    rm -f "$status_file"
    return 1
}

wait_for_connect

for connector_file in "${connector_files[@]}"; do
    reconcile_connector "$connector_file"
done

touch "$CDC_BOOTSTRAP_SUCCESS_FILE"
