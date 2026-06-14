#!/bin/bash
set -euo pipefail

GREEN='\033[0;32m'
RED='\033[0;31m'
NC='\033[0m'

log() { echo -e "${GREEN}[INFO]${NC} $*"; }
err() { echo -e "${RED}[ERROR]${NC} $*" >&2; }

CONNECT_URL="http://localhost:8083"
SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
DEBEZIUM_DIR="$(dirname "$SCRIPT_DIR")/debezium"

deploy_connector() {
    local name=$1
    local file="$DEBEZIUM_DIR/$2"

    if curl -sf --max-time 5 "$CONNECT_URL/connectors/$name" > /dev/null 2>&1; then
        local state=$(curl -sf --max-time 5 "$CONNECT_URL/connectors/$name/status" 2>/dev/null | grep -o '"state":"[^"]*"' | head -1 | cut -d'"' -f4)
        if [ "$state" = "RUNNING" ]; then
            log "Connector '$name' already RUNNING — skipping"
            return 0
        fi
        log "Connector '$name' exists ($state) — recreating..."
        curl -s --max-time 10 -X DELETE "$CONNECT_URL/connectors/$name" > /dev/null 2>&1
        sleep 2
    fi

    log "Creating connector '$name'..."
    envsubst < "$file" | curl -s --max-time 15 -X POST "$CONNECT_URL/connectors" \
        -H "Content-Type: application/json" -d @- 2>/dev/null && echo "" || { err "Failed to create '$name'"; return 1; }
}

log "Waiting for Kafka Connect..."
i=0
while ! curl -sf "$CONNECT_URL/" > /dev/null 2>&1; do
    i=$((i + 1)); [ $i -ge 60 ] && { err "Kafka Connect timeout"; exit 1; }; sleep 2
done
log "Kafka Connect ready"

export DB_USER=${DEBEZIUM_DB_USER:-admin}
export DB_PASSWORD=${DEBEZIUM_DB_PASSWORD:-1234}

deploy_connector "user-outbox-connector"   "register-user-outbox-connector.json"
deploy_connector "debate-outbox-connector" "register-debate-outbox-connector.json"
deploy_connector "file-outbox-connector"   "register-file-outbox-connector.json"

log "Connector statuses:"
for conn in user-outbox-connector debate-outbox-connector file-outbox-connector; do
    state=$(curl -sf "$CONNECT_URL/connectors/$conn/status" 2>/dev/null | grep -o '"state":"[^"]*"' | head -1 | cut -d'"' -f4)
    log "  $conn: ${state:-UNKNOWN}"
done
