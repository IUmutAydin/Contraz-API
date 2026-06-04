#!/bin/bash
set -euo pipefail

GREEN='\033[0;32m' RED='\033[0;31m' YELLOW='\033[1;33m' NC='\033[0m'
log()  { echo -e "${GREEN}[INFO]${NC} $*"; }
warn() { echo -e "${YELLOW}[WARN]${NC} $*"; }
err()  { echo -e "${RED}[ERROR]${NC} $*" >&2; }

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
PROJECT_DIR="$(dirname "$SCRIPT_DIR")"
cd "$PROJECT_DIR"

ALL_SERVICES="config-server eureka-server api-gateway user-service debate-service file-service"

wait_for() {
    local name=$1 url=$2 max=${3:-30}
    local i=0
    while ! curl -sf "$url" > /dev/null 2>&1; do
        i=$((i + 1))
        [ $i -ge $max ] && { err "$name not ready after ${max}s"; return 1; }
        sleep 1
    done
    log "$name ready"
}

# ──────────────────── Infrastructure ────────────────────

infra_up() {
    log "Starting infrastructure..."
    docker compose up -d \
        postgres-user postgres-debate postgres-file mongodb redis \
        kafka kafka-connect kafka-ui mail-dev minio

    log "Waiting for PostgreSQL..."
    local i=0
    while ! docker exec debate-app-postgres-user pg_isready -U admin > /dev/null 2>&1; do
        i=$((i + 1)); [ $i -ge 20 ] && { err "PostgreSQL timeout"; exit 1; }; sleep 1
    done
    log "PostgreSQL ready"

    log "Waiting for Kafka..."
    i=0
    while ! docker exec debate-app-kafka kafka-topics --bootstrap-server localhost:9092 --list > /dev/null 2>&1; do
        i=$((i + 1)); [ $i -ge 60 ] && { err "Kafka timeout"; exit 1; }; sleep 2
    done
    log "Kafka ready"

    wait_for "Kafka-Connect" "http://localhost:8083" 60

    log "Deploying Debezium connectors..."
    bash "$SCRIPT_DIR/deploy-connectors.sh"

    log "Infrastructure is up"
    echo ""
    echo "  PostgreSQL (user):    localhost:5432"
    echo "  PostgreSQL (debate):  localhost:5433"
    echo "  PostgreSQL (file):    localhost:5434"
    echo "  MongoDB:              localhost:27017"
    echo "  Redis:                localhost:6379"
    echo "  Kafka:                localhost:29092"
    echo "  Kafka Connect:        localhost:8083"
    echo "  AKHQ:                 http://localhost:8084"
    echo "  MailDev:              http://localhost:1080"
    echo "  MinIO Console:        http://localhost:9001"
}

infra_down() {
    log "Stopping all containers..."
    docker compose down
    log "Stopped"
}

infra_status() {
    docker compose ps --format "table {{.Name}}\t{{.Status}}\t{{.Ports}}" 2>/dev/null
    echo ""
    if curl -sf http://localhost:8083/ > /dev/null 2>&1; then
        echo "Kafka Connect connectors:"
        curl -sf http://localhost:8083/connectors 2>/dev/null | tr ',' '\n' | tr -d '[]"' | while read conn; do
            [ -z "$conn" ] && continue
            local state=$(curl -sf "http://localhost:8083/connectors/$conn/status" 2>/dev/null | grep -o '"state":"[^"]*"' | head -1 | cut -d'"' -f4)
            echo "  $conn: $state"
        done
    else
        echo "Kafka Connect: not running"
    fi
}

infra_reset() {
    warn "This will delete all data volumes (postgres, mongo, redis)"
    read -p "Continue? [y/N] " confirm
    [ "$confirm" = "y" ] || { log "Cancelled"; exit 0; }
    docker compose down -v
    log "Volumes deleted"
    infra_up
}

# ──────────────────── Services ────────────────────

svc_up() {
    log "Starting config-server..."
    docker compose up -d config-server

    local i=0
    while [ $i -lt 60 ]; do
        local state=$(docker inspect debate-app-config-server --format "{{.State.Health.Status}}" 2>/dev/null || echo "missing")
        [ "$state" = "healthy" ] && { log "config-server ready"; break; }
        i=$((i + 1))
        [ $i -ge 60 ] && { err "config-server not healthy after 60s (state: $state)"; exit 1; }
        sleep 1
    done

    log "Starting remaining services..."
    docker compose up -d eureka-server api-gateway user-service debate-service file-service

    echo ""
    log "All services starting. Use 'logs' to watch."
    echo ""
    echo "  API Gateway:    http://localhost:8080"
    echo "  Eureka:         http://localhost:8761"
    echo "  AKHQ:           http://localhost:8084"
    echo "  MailDev:        http://localhost:1080"
    echo "  MinIO Console:  http://localhost:9001"
    echo "  File Service:   internal (port 8082)"
}

svc_restart() {
    local target="${2:-all}"
    if [ "$target" = "all" ]; then
        log "Restarting all services..."
        docker compose restart $ALL_SERVICES
    else
        log "Restarting $target..."
        docker compose restart "$target"
    fi
    log "Done."
}

svc_reset() {
    local target="${2:-all}"
    warn "This will rebuild and recreate the container (code changes applied)"
    if [ "$target" = "all" ]; then
        log "Rebuilding all services..."
        for svc in $ALL_SERVICES; do
            docker compose build --no-cache $svc
        done
        docker compose up -d $ALL_SERVICES
    else
        log "Rebuilding $target..."
        docker compose build --no-cache "$target"
        docker compose up -d "$target"
    fi
    log "Done."
}

# ──────────────────── Full Stack ────────────────────

up() {
    infra_up
    svc_up
}

down() {
    infra_down
}

# ──────────────────── Logs ────────────────────

logs() {
    local target="${2:-}"
    if [ -n "$target" ]; then
        docker compose logs -f "$target"
    else
        docker compose logs -f $ALL_SERVICES
    fi
}

# ──────────────────── Debezium Test ────────────────────

test_debezium() {
    echo ""
    log "=== Debezium CDC E2E Test ==="
    echo ""

    if ! curl -sf http://localhost:8083/ > /dev/null 2>&1; then
        err "Kafka Connect not running. Run: $0 infra-up"
        exit 1
    fi

    local connectors=$(curl -sf http://localhost:8083/connectors 2>/dev/null)
    if [ "$connectors" = "[]" ]; then
        err "No connectors deployed. Run: $0 infra-up"
        exit 1
    fi

    log "1. Connector status:"
    for conn in user-outbox-connector debate-outbox-connector file-outbox-connector; do
        local state=$(curl -sf "http://localhost:8083/connectors/$conn/status" 2>/dev/null | grep -o '"state":"[^"]*"' | head -1 | cut -d'"' -f4)
        if [ "$state" = "RUNNING" ]; then
            log "  $conn: RUNNING"
        else
            err "  $conn: $state (expected RUNNING)"
            exit 1
        fi
    done

    log "2. Checking outbox_events tables..."
    local user_count=$(docker exec debate-app-postgres-user psql -U admin -d user_db -t -c "SELECT COUNT(*) FROM outbox_events" 2>/dev/null | xargs)
    local debate_count=$(docker exec debate-app-postgres-debate psql -U admin -d debate_db -t -c "SELECT COUNT(*) FROM outbox_events" 2>/dev/null | xargs)
    local file_count=$(docker exec debate-app-postgres-file psql -U admin -d file_db -t -c "SELECT COUNT(*) FROM outbox_events" 2>/dev/null | xargs)
    log "  user_db.outbox_events: $user_count rows"
    log "  debate_db.outbox_events: $debate_count rows"
    log "  file_db.outbox_events: $file_count rows"

    echo ""
    log "3. Manual verification steps:"
    echo ""
    echo "  a) Open AKHQ: http://localhost:8084"
    echo "     -> Go to Topics -> user.events / debate.events"
    echo "     -> Watch for new messages in real-time"
    echo ""
    echo "  b) Register a user via API Gateway:"
    echo "     curl -X POST http://localhost:8080/api/v1/auth/register \\"
    echo "       -H 'Content-Type: application/json' \\"
    echo "       -d '{\"firstName\":\"Test\",\"lastName\":\"User\",\"email\":\"test@test.com\",\"userName\":\"testuser\",\"password\":\"Test1234!\"}'"
    echo ""
    echo "     -> Check AKHQ: user.events topic should have a UserCreatedEvent"
    echo "     -> Check PG:   user_db.outbox_events should have 1 row"
    echo ""
    log "=== Test complete ==="
}

# ──────────────────── Main ────────────────────

usage() {
    echo "Usage: $0 <command> [target]"
    echo ""
    echo "Full Stack:"
    echo "  up                 Start everything (infra + services)"
    echo "  down               Stop everything"
    echo ""
    echo "Infrastructure:"
    echo "  infra-up           Start infra (DB, Kafka, Redis, Debezium)"
    echo "  infra-down         Stop infra"
    echo "  infra-status       Show status"
    echo "  infra-reset        Delete volumes + restart infra"
    echo ""
    echo "Services (need infra running):"
    echo "  svc-up             Start all services"
    echo "  svc-restart [svc]  Restart service(s) (no rebuild)"
    echo "  svc-reset [svc]    Rebuild + restart service(s) (code changes)"
    echo ""
    echo "Logs:"
    echo "  logs [svc]         Tail logs (default: all services)"
    echo ""
    echo "Debezium:"
    echo "  test-debezium      E2E Debezium CDC test"
}

case "${1:-}" in
    up)             up ;;
    down)           down ;;
    infra-up)       infra_up ;;
    infra-down)     infra_down ;;
    infra-status)   infra_status ;;
    infra-reset)    infra_reset ;;
    svc-up)         svc_up ;;
    svc-restart)    svc_restart "$@" ;;
    svc-reset)      svc_reset "$@" ;;
    rebuild)        svc_reset "$@" ;;
    logs)           logs "$@" ;;
    test-debezium)  test_debezium ;;
    *)              usage ;;
esac
