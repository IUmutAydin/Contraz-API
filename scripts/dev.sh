#!/bin/bash
set -e

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SERVICES=(debate-service user-service file-service notification-service api-gateway)

if [[ -z "${JAVA_HOME:-}" && -d "/c/Program Files/Java/jdk-21" ]]; then
    export JAVA_HOME="/c/Program Files/Java/jdk-21"
fi

usage() {
    cat <<EOF
Usage: scripts/dev.sh <command> [service] [options]

Commands:
  compile [service]        Clean compile (skip tests). All services if no service given.
  test [service]           Run all tests. All services if no service given.
  test-unit [service]      Run only unit tests (*Test.java).
  test-it [service]        Run only integration tests (*IT.java).
  test-pattern <pattern>   Run tests matching pattern (e.g. "*Voice*").
                           Requires --service flag.
  test-compile [service]   Compile test sources without running tests.
  package [service]        Clean package (skip tests).

Services:
  debate-service | user-service | file-service | notification-service | api-gateway | all (default: all)

Options:
  --service <name>         Specify single service (alternative to positional arg).
  -q                       Quiet mode (adds -q to maven).

Examples:
  scripts/dev.sh compile debate-service
  scripts/dev.sh test debate-service
  scripts/dev.sh test-unit debate-service
  scripts/dev.sh test-pattern "*Voice*" --service debate-service
  scripts/dev.sh test-compile all
EOF
}

CMD=""
SERVICE=""
PATTERN=""
QUIET=""

while [[ $# -gt 0 ]]; do
    case "$1" in
        compile|test|test-unit|test-it|test-pattern|test-compile|package)
            CMD="$1"
            shift
            ;;
        --service)
            SERVICE="$2"
            shift 2
            ;;
        -q)
            QUIET="-q"
            shift
            ;;
        -h|--help|help)
            usage
            exit 0
            ;;
        *)
            if [[ -z "$SERVICE" && -z "$PATTERN" ]]; then
                if [[ "$CMD" == "test-pattern" ]]; then
                    PATTERN="$1"
                elif [[ " ${SERVICES[*]} all " =~ " $1 " ]]; then
                    SERVICE="$1"
                else
                    echo "Error: Unknown argument '$1'"
                    usage
                    exit 1
                fi
            else
                echo "Error: Unexpected argument '$1'"
                usage
                exit 1
            fi
            shift
            ;;
    esac
done

if [[ -z "$CMD" ]]; then
    usage
    exit 1
fi

if [[ -z "$SERVICE" ]]; then
    SERVICE="all"
fi

if [[ "$SERVICE" == "all" ]]; then
    TARGET_SERVICES=("${SERVICES[@]}")
else
    TARGET_SERVICES=("$SERVICE")
fi

if [[ "$CMD" == "test-pattern" ]]; then
    if [[ -z "$PATTERN" ]]; then
        echo "Error: test-pattern requires a pattern argument"
        usage
        exit 1
    fi
    if [[ "$SERVICE" == "all" ]]; then
        echo "Error: test-pattern requires --service flag (cannot run across all services)"
        exit 1
    fi
fi

run_maven() {
    local service="$1"
    shift
    local dir="$REPO_ROOT/$service"
    if [[ ! -f "$dir/mvnw.cmd" && ! -f "$dir/mvnw" ]]; then
        echo "Error: $service/mvnw not found"
        exit 1
    fi
    echo "=== [$service] mvn $* ==="
    cd "$dir"
    if [[ -f "./mvnw.cmd" ]]; then
        ./mvnw.cmd "$@" $QUIET
    else
        ./mvnw "$@" $QUIET
    fi
    cd "$REPO_ROOT"
}

for svc in "${TARGET_SERVICES[@]}"; do
    case "$CMD" in
        compile)
            run_maven "$svc" clean compile -B
            ;;
        package)
            run_maven "$svc" clean package -B -DskipTests
            ;;
        test-compile)
            run_maven "$svc" clean test-compile -B
            ;;
        test)
            run_maven "$svc" clean test -B
            ;;
        test-unit)
            run_maven "$svc" clean test -B -Dtest="*Test" -DfailIfNoTests=false
            ;;
        test-it)
            run_maven "$svc" clean test -B -Dtest="*IT" -DfailIfNoTests=false
            ;;
        test-pattern)
            run_maven "$svc" clean test -B -Dtest="$PATTERN" -DfailIfNoTests=false
            ;;
    esac
done

echo "=== Done ==="
