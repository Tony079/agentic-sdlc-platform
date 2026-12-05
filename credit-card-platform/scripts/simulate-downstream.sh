#!/usr/bin/env bash
# Simulates the Credit Rating Service and the Card Service (not implemented in this repo) by
# publishing their events to Kafka, so the full customer-service flow can be demonstrated.
#
# Usage: ./scripts/simulate-downstream.sh <applicationId> <customerId> [creditScore]
#   creditScore 500 -> PLATINUM / 40000, 300 -> GOLD / 20000, 150 -> VISA / 10000, 50 -> additional documents
set -euo pipefail

APP_ID=${1:?applicationId required}
CUSTOMER_ID=${2:?customerId required}
SCORE=${3:-500}
NOW=$(date -u +%Y-%m-%dT%H:%M:%SZ)

produce() {
  local topic=$1 payload=$2
  echo "$APP_ID|$payload" | docker exec -i zbank-kafka /opt/kafka/bin/kafka-console-producer.sh \
    --bootstrap-server localhost:9092 --topic "$topic" \
    --property parse.key=true --property key.separator='|'
  echo "-> $topic: $payload"
}

uuid() { cat /proc/sys/kernel/random/uuid 2>/dev/null || uuidgen; }

# 1. Credit Rating Service: credit score calculated
produce zbank.credit.score-updated \
  "{\"eventId\":\"$(uuid)\",\"applicationId\":\"$APP_ID\",\"customerId\":\"$CUSTOMER_ID\",\"creditScore\":$SCORE,\"source\":\"CALCULATED\",\"occurredAt\":\"$NOW\"}"

sleep 2

# 2. Card Service: allocation rules
case "$SCORE" in
  500) DECISION=APPROVED; CARD='"PLATINUM"'; LIMIT=40000 ;;
  300) DECISION=APPROVED; CARD='"GOLD"';     LIMIT=20000 ;;
  150) DECISION=APPROVED; CARD='"VISA"';     LIMIT=10000 ;;
  *)   DECISION=ADDITIONAL_DOCUMENTS_REQUIRED; CARD=null; LIMIT=null ;;
esac
MASKED=$([ "$DECISION" = APPROVED ] && echo '"**** **** **** 4321"' || echo null)

produce zbank.card.application-decision \
  "{\"eventId\":\"$(uuid)\",\"applicationId\":\"$APP_ID\",\"customerId\":\"$CUSTOMER_ID\",\"decision\":\"$DECISION\",\"cardType\":$CARD,\"creditLimit\":$LIMIT,\"maskedCardNumber\":$MASKED,\"reason\":\"Credit score $SCORE\",\"occurredAt\":\"$NOW\"}"

echo "Done. Check: curl http://localhost:8081/api/v1/applications/$APP_ID"
