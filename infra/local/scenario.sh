#!/usr/bin/env bash
# 가입부터 결제까지 진짜 서비스로 돌려 본다.
set -euo pipefail
post() { curl -s -X POST "localhost:$1" -H 'Content-Type: application/json' ${TOKEN:+-H "Authorization: Bearer $TOKEN"} -H "Idempotency-Key: $(uuidgen)" -d "$2"; }
get() { curl -s "localhost:$1" -H "Authorization: Bearer $TOKEN"; }
mysql() { docker exec "$(docker ps -qf ancestor=mysql:8.4 | head -1)" mysql -uroot -proot -N -e "$1" 2>/dev/null; }

EMAIL="kim-$(uuidgen)@book.com"
MEMBER=$(post 8081/api/v1/members "{\"email\": \"$EMAIL\", \"password\": \"password1!\", \"name\": \"김책\", \"readingLevel\": 2}" | jq .id)
login() { TOKEN=$(post 8081/api/v1/auth/login "{\"email\": \"$EMAIL\", \"password\": \"password1!\"}" | jq -r .accessToken); }

mysql "UPDATE member_db.member SET role = 'ADMIN' WHERE id = $MEMBER"
login
BOOK=$(post 8082/api/v1/admin/products '{"isbn": "'$(date +%s)'", "title": "Frog and Toad", "author": "Arnold Lobel", "level": 2, "rentalFee": 2000, "deposit": 10000}' | jq .id)
post "8082/api/v1/admin/products/$BOOK/stock-in" '{"count": 3}' > /dev/null
post 8085/api/v1/wallets/me/charges '{"amount": 30000}' > /dev/null

ORDER=$(post 8083/api/v1/orders "{\"productIds\": [$BOOK]}" | jq -r .orderNo)
echo "신청: $(get "8083/api/v1/orders/$ORDER" | jq -r .status)"
echo "결제: $(post 8084/api/v1/payments/confirm "{\"paymentKey\": \"pk-$ORDER\", \"orderNo\": \"$ORDER\", \"amount\": 1500, \"walletAmount\": 500}" | jq -r .status)"
echo "바로 본 신청: $(get "8083/api/v1/orders/$ORDER" | jq -r .status)"
sleep 3
echo "3초 뒤 신청: $(get "8083/api/v1/orders/$ORDER" | jq -r .status)"
echo "핏머니: $(get 8085/api/v1/wallets/me | jq -c .)"
sleep 2
echo "매출: $(mysql "SELECT CONCAT(type, ' ', amount) FROM settlement_db.revenue_transaction WHERE source_tx_id = '$ORDER'")"
