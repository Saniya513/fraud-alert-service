#!/usr/bin/env bash
# Sends a few made-up transfers straight to the Fraud Alert Service and prints each verdict.
# Usage:  FRAUD_API_KEY=... ./scripts/demo.sh   (service running on http://localhost:8081)
set -euo pipefail

URL="${FRAUD_URL:-http://localhost:8081}"
KEY="${FRAUD_API_KEY:?Set FRAUD_API_KEY to the same value the service uses}"

uuid() { cat /proc/sys/kernel/random/uuid 2>/dev/null || uuidgen; }
iso() { date -u -d "$1" +%Y-%m-%dT%H:%M:%SZ 2>/dev/null || date -u -v"$2" +%Y-%m-%dT%H:%M:%SZ; }

NOW=$(date -u +%Y-%m-%dT%H:%M:%SZ)
OLD=$(iso "400 days ago" "-400d")
NEW=$(iso "3 days ago" "-3d")
FROM="demo-$(uuid | cut -c1-8)"

check() { # label amount receiver opened_at
  local body
  body=$(printf '{"transferId":"%s","fromAccountId":"%s","toAccountId":"%s","senderUserId":"demo-user","amount":%s,"currency":"CAD","requestedAt":"%s","fromAccountOpenedAt":"%s"}' \
    "$(uuid)" "$FROM" "$3" "$2" "$NOW" "$4")
  printf '\n%s\n  ' "$1"
  curl -s -X POST "$URL/api/v1/fraud-checks" \
    -H "Content-Type: application/json" -H "X-Api-Key: $KEY" -d "$body"
  echo
}

check "1. Everyday payment, \$42.50"              42.50    friend-1 "$OLD"
check "2. Large amount, \$12,000"                 12000.00 friend-1 "$OLD"
check "3. \$4,000 to someone never paid before"   4000.00  stranger "$OLD"
check "4. Over the \$25,000 daily limit"          9000.00  friend-1 "$OLD"
FROM="demo-$(uuid | cut -c1-8)"
check "5. \$2,500 from a 3-day-old account"       2500.00  friend-2 "$NEW"

printf '\nOpen alerts, riskiest first:\n  '
curl -s "$URL/api/v1/alerts?status=Open&size=5" -H "X-Api-Key: $KEY"
echo
