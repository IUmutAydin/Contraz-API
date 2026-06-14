#!/bin/bash
set -e

KAFKA_CONNECT="${KAFKA_CONNECT_URL:-http://localhost:8083}"
MAX_RETRIES=30
RETRY_INTERVAL=3

echo "Waiting for Kafka Connect to be ready..."
for i in $(seq 1 $MAX_RETRIES); do
  if curl -sf "$KAFKA_CONNECT/" > /dev/null 2>&1; then
    echo "Kafka Connect is ready."
    break
  fi
  echo "Attempt $i/$MAX_RETRIES: Kafka Connect not ready, waiting ${RETRY_INTERVAL}s..."
  sleep $RETRY_INTERVAL
done

if ! curl -sf "$KAFKA_CONNECT/" > /dev/null 2>&1; then
  echo "ERROR: Kafka Connect did not become ready after $MAX_RETRIES attempts."
  exit 1
fi

CONNECTORS_DIR="${CONNECTORS_DIR:-/connectors}"

for connector_file in "$CONNECTORS_DIR"/register-*-outbox-connector.json; do
  if [ ! -f "$connector_file" ]; then
    echo "WARNING: No connector files found in $CONNECTORS_DIR"
    break
  fi

  connector_name=$(basename "$connector_file" .json | sed 's/^register-//')

  echo "Deploying connector: $connector_name"
  HTTP_CODE=$(curl -s -o /tmp/connector_response.txt -w "%{http_code}" \
    -X PUT "$KAFKA_CONNECT/connectors/$connector_name/config" \
    -H "Content-Type: application/json" \
    -d "@$connector_file")

  if [ "$HTTP_CODE" = "200" ] || [ "$HTTP_CODE" = "201" ]; then
    echo "  ✓ $connector_name deployed successfully (HTTP $HTTP_CODE)"
  else
    echo "  ✗ $connector_name deployment failed (HTTP $HTTP_CODE)"
    cat /tmp/connector_response.txt
    exit 1
  fi
done

echo ""
echo "Connector status:"
for connector_name in user-outbox debate-outbox file-outbox; do
  STATE=$(curl -sf "$KAFKA_CONNECT/connectors/$connector_name/status" | grep -o '"state":"[^"]*"' | head -1 | cut -d'"' -f4)
  echo "  $connector_name: ${STATE:-UNKNOWN}"
done
