#!/usr/bin/env bash
# infra/local/scenario.sh와 같은 일을 문 하나(8080)로 한다.
set -euo pipefail
API=localhost:8080/api/v1
post() { curl -s -X POST "$API/$1" -H 'Content-Type: application/json' ${TOKEN:+-H "Authorization: Bearer $TOKEN"} -H "Idempotency-Key: $(uuidgen)" -d "$2"; }
get() { curl -s "$API/$1" -H "Authorization: Bearer $TOKEN"; }
mysql() { kubectl exec mysql-0 -- sh -c 'mysql -uroot -p$MYSQL_ROOT_PASSWORD -N -e "$0"' "$1" 2>/dev/null; }

EMAIL="kim-$(uuidgen)@book.com"
MEMBER=$(post members "{\"email\": \"$EMAIL\", \"password\": \"password1!\", \"name\": \"김책\", \"readingLevel\": 2}" | jq .id)
mysql "UPDATE member_db.member SET role = 'ADMIN' WHERE id = $MEMBER"
TOKEN=$(post auth/login "{\"email\": \"$EMAIL\", \"password\": \"password1!\"}" | jq -r .accessToken)
BOOK=$(post admin/products '{"isbn": "'$(date +%s)'", "title": "Frog and Toad", "author": "Arnold Lobel", "level": 2, "rentalFee": 2000, "deposit": 10000}' | jq .id)
post "admin/products/$BOOK/stock-in" '{"count": 3}' > /dev/null
post wallets/me/charges '{"amount": 30000}' > /dev/null
ORDER=$(post orders "{\"productIds\": [$BOOK]}" | jq -r .orderNo)
echo "결제: $(post payments/confirm "{\"paymentKey\": \"pk-$ORDER\", \"orderNo\": \"$ORDER\", \"amount\": 1500, \"walletAmount\": 500}" | jq -r .status)"
sleep 5
echo "신청: $(get "orders/$ORDER" | jq -r .status)"
echo "매출: $(mysql "SELECT CONCAT(type, ' ', amount) FROM settlement_db.revenue_transaction WHERE source_tx_id = '$ORDER'")"
echo "내부 주소: $(curl -s -o /dev/null -w '%{http_code}' localhost:8080/internal/wallets/1/balance)"
