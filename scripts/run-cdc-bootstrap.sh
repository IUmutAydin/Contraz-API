#!/usr/bin/env bash
set -euo pipefail

SUCCESS_FILE="${CDC_BOOTSTRAP_SUCCESS_FILE:-/run/cdc-bootstrap/succeeded}"

mkdir -p "$(dirname "$SUCCESS_FILE")"
rm -f "$SUCCESS_FILE"

/opt/cdc-bootstrap/prepare-outbox-publications.sh
/opt/cdc-bootstrap/deploy-connectors.sh

touch "$SUCCESS_FILE"
echo "CDC bootstrap completed successfully."

exec tail -f /dev/null
