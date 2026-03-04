#!/bin/bash
# ─────────────────────────────────────────────────────────────────────────────
# Forex Aggregator API — end-to-end test script
# Mirrors the forex-aggregator.postman_collection.json
# Usage: ./test-api.sh [base_url]   (default: http://localhost:8080)
# ─────────────────────────────────────────────────────────────────────────────

BASE_URL="${1:-http://localhost:8080}"
API="${BASE_URL}/api"
PASS=0
FAIL=0

# ── helpers ──────────────────────────────────────────────────────────────────

green() { echo -e "\033[32m$*\033[0m"; }
red()   { echo -e "\033[31m$*\033[0m"; }
bold()  { echo -e "\033[1m$*\033[0m"; }

extract() {
  # extract a JSON string field from a response
  echo "$1" | grep -o "\"$2\":\"[^\"]*" | head -1 | cut -d'"' -f4
}

assert_status() {
  local label="$1" expected="$2" actual="$3"
  if [ "$actual" = "$expected" ]; then
    green "  PASS  $label (HTTP $actual)"
    PASS=$((PASS + 1))
  else
    red "  FAIL  $label — expected HTTP $expected, got HTTP $actual"
    FAIL=$((FAIL + 1))
  fi
}

post() {
  curl -s -o /tmp/fx_body -w "%{http_code}" -X POST "$1" \
    -H "Content-Type: application/json" \
    "${@:2}"
}

get() {
  curl -s -o /tmp/fx_body -w "%{http_code}" -X GET "$1" "${@:2}"
}

body() { cat /tmp/fx_body; }

# ── Auth ─────────────────────────────────────────────────────────────────────

bold "\n── Auth ─────────────────────────────────────────────────────────────────"

# Sign up — regular user
bold "\nSign Up (alice)"
STATUS=$(post "${API}/auth/signup" -d '{"username":"alice","email":"alice@example.com","password":"password123"}')
echo "  $(body)"
assert_status "POST /api/auth/signup" "200" "$STATUS"

# Sign up — admin user
bold "\nSign Up (admin)"
STATUS=$(post "${API}/auth/signup" -d '{"username":"admin","email":"admin@example.com","password":"admin123","role":["admin"]}')
echo "  $(body)"
# 200 on first run, 400 if already exists — both acceptable
if [ "$STATUS" = "200" ] || [ "$STATUS" = "400" ]; then
  green "  PASS  POST /api/auth/signup (admin) (HTTP $STATUS)"
  PASS=$((PASS + 1))
else
  red "  FAIL  POST /api/auth/signup (admin) — unexpected HTTP $STATUS"
  FAIL=$((FAIL + 1))
fi

# Login — regular user → save token
bold "\nLogin (alice)"
STATUS=$(post "${API}/auth/login" -d '{"username":"alice","password":"password123"}')
echo "  $(body)"
assert_status "POST /api/auth/login" "200" "$STATUS"
USER_TOKEN=$(extract "$(body)" "token")

# Login — admin → save admin token
bold "\nLogin (admin)"
STATUS=$(post "${API}/auth/login" -d '{"username":"admin","password":"admin123"}')
echo "  $(body)"
assert_status "POST /api/auth/login (admin)" "200" "$STATUS"
ADMIN_TOKEN=$(extract "$(body)" "token")

if [ -z "$USER_TOKEN" ]; then
  red "\nNo user token obtained — skipping protected endpoint tests"
  exit 1
fi

# ── Rates ────────────────────────────────────────────────────────────────────

bold "\n── Rates ────────────────────────────────────────────────────────────────"

bold "\nGet All Current Rates"
STATUS=$(get "${API}/rates" -H "Authorization: Bearer $USER_TOKEN")
echo "  $(body)"
assert_status "GET /api/rates" "200" "$STATUS"

bold "\nGet Rate — USD-GBP"
STATUS=$(get "${API}/rates/USD-GBP" -H "Authorization: Bearer $USER_TOKEN")
echo "  $(body)"
if [ "$STATUS" = "200" ] || [ "$STATUS" = "404" ]; then
  green "  PASS  GET /api/rates/USD-GBP (HTTP $STATUS)"
  PASS=$((PASS + 1))
else
  red "  FAIL  GET /api/rates/USD-GBP — unexpected HTTP $STATUS"
  FAIL=$((FAIL + 1))
fi

bold "\nGet Rate — USD-ZAR"
STATUS=$(get "${API}/rates/USD-ZAR" -H "Authorization: Bearer $USER_TOKEN")
echo "  $(body)"
if [ "$STATUS" = "200" ] || [ "$STATUS" = "404" ]; then
  green "  PASS  GET /api/rates/USD-ZAR (HTTP $STATUS)"
  PASS=$((PASS + 1))
else
  red "  FAIL  GET /api/rates/USD-ZAR — unexpected HTTP $STATUS"
  FAIL=$((FAIL + 1))
fi

bold "\nGet Rate — ZAR-GBP"
STATUS=$(get "${API}/rates/ZAR-GBP" -H "Authorization: Bearer $USER_TOKEN")
echo "  $(body)"
if [ "$STATUS" = "200" ] || [ "$STATUS" = "404" ]; then
  green "  PASS  GET /api/rates/ZAR-GBP (HTTP $STATUS)"
  PASS=$((PASS + 1))
else
  red "  FAIL  GET /api/rates/ZAR-GBP — unexpected HTTP $STATUS"
  FAIL=$((FAIL + 1))
fi

bold "\nGet Rate — EUR-JPY (unsupported, expect 404)"
STATUS=$(get "${API}/rates/EUR-JPY" -H "Authorization: Bearer $USER_TOKEN")
echo "  $(body)"
assert_status "GET /api/rates/EUR-JPY" "404" "$STATUS"

bold "\nGet Supported Pairs"
STATUS=$(get "${API}/supported-pairs" -H "Authorization: Bearer $USER_TOKEN")
echo "  $(body)"
assert_status "GET /api/supported-pairs" "200" "$STATUS"

# ── Admin — Refresh Rates ────────────────────────────────────────────────────

bold "\n── Admin ────────────────────────────────────────────────────────────────"

bold "\nRefresh Rates as USER (expect 403)"
STATUS=$(post "${API}/rates/refresh" -H "Authorization: Bearer $USER_TOKEN")
echo "  $(body)"
assert_status "POST /api/rates/refresh (user)" "403" "$STATUS"

bold "\nRefresh Rates as ADMIN (expect 200)"
STATUS=$(post "${API}/rates/refresh" -H "Authorization: Bearer $ADMIN_TOKEN")
echo "  $(body)"
assert_status "POST /api/rates/refresh (admin)" "200" "$STATUS"

# ── Historical Rates ─────────────────────────────────────────────────────────

bold "\n── Historical Rates ─────────────────────────────────────────────────────"

bold "\nGet All Historical Rates (last 30 days)"
STATUS=$(get "${API}/historical/rates" -H "Authorization: Bearer $USER_TOKEN")
echo "  $(body)"
assert_status "GET /api/historical/rates" "200" "$STATUS"

bold "\nGet Historical Rates — USD-GBP filter"
STATUS=$(get "${API}/historical/rates?currencyPair=USD-GBP" -H "Authorization: Bearer $USER_TOKEN")
echo "  $(body)"
assert_status "GET /api/historical/rates?currencyPair=USD-GBP" "200" "$STATUS"

bold "\nGet Historical Rates — custom date range"
STATUS=$(get "${API}/historical/rates?currencyPair=USD-GBP&startDate=2026-01-01T00:00:00&endDate=2026-12-31T23:59:59" \
  -H "Authorization: Bearer $USER_TOKEN")
echo "  $(body)"
assert_status "GET /api/historical/rates (date range)" "200" "$STATUS"

# ── Security ─────────────────────────────────────────────────────────────────

bold "\n── Security ─────────────────────────────────────────────────────────────"

bold "\nAccess Rates Without Token (expect 401)"
STATUS=$(get "${API}/rates")
echo "  $(body)"
assert_status "GET /api/rates (no token)" "401" "$STATUS"

bold "\nAccess Rates With Invalid Token (expect 401)"
STATUS=$(get "${API}/rates" -H "Authorization: Bearer invalid.token.here")
echo "  $(body)"
assert_status "GET /api/rates (invalid token)" "401" "$STATUS"

# ── Summary ──────────────────────────────────────────────────────────────────

bold "\n─────────────────────────────────────────────────────────────────────────"
echo "  Total: $((PASS + FAIL))   Passed: $PASS   Failed: $FAIL"
if [ "$FAIL" -eq 0 ]; then
  green "  All tests passed."
else
  red "  $FAIL test(s) failed."
  exit 1
fi
