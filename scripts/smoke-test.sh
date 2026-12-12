#!/usr/bin/env bash
# Kiểm thử nhanh các API chính qua API Gateway. Chạy sau khi hệ thống đã chạy.
#   bash scripts/smoke-test.sh                 (mặc định http://localhost:8080)
#   bash scripts/smoke-test.sh http://host:8080
# Cần: bash, curl. Dùng được trên Git Bash (Windows), macOS, Linux.

BASE=${1:-http://localhost:8080}
pass=0
fail=0

check() { # tên, mong đợi, thực tế
  if [ "$2" = "$3" ]; then echo "PASS  $1"; pass=$((pass + 1)); else echo "FAIL  $1  (mong đợi $2, nhận $3)"; fail=$((fail + 1)); fi
}

req() { # method path token [body]  ->  đặt CODE và BODY
  local m=$1 p=$2 t=$3 b=$4
  local args=(-s -w '\n%{http_code}' -X "$m" "$BASE$p" -H 'Content-Type: application/json')
  [ -n "$t" ] && args+=(-H "Authorization: Bearer $t")
  [ -n "$b" ] && args+=(-d "$b")
  local out
  out=$(curl "${args[@]}")
  CODE=${out##*$'\n'}
  BODY=${out%$'\n'*}
}

jget() { # chuỗi_json khóa  ->  giá trị đầu tiên của khóa (đủ dùng cho JSON phẳng)
  echo "$1" | sed -n "s/.*\"$2\":\"\{0,1\}\([^\",}]*\).*/\1/p" | head -1
}

echo "== Kiểm thử CinemaGo tại $BASE =="

# --- Xác thực ---
req POST /api/auth/login "" '{"email":"user@demo.vn","password":"Demo@123"}'
check "TC01 đăng nhập user" 200 "$CODE"; USER=$(jget "$BODY" token)
req POST /api/auth/login "" '{"email":"user2@demo.vn","password":"Demo@123"}'
check "TC02 đăng nhập user2" 200 "$CODE"; USER2=$(jget "$BODY" token)
req POST /api/auth/login "" '{"email":"admin@demo.vn","password":"Demo@123"}'
check "TC03 đăng nhập admin" 200 "$CODE"; ADMIN=$(jget "$BODY" token)
req POST /api/auth/login "" '{"email":"user@demo.vn","password":"sai-mat-khau"}'
check "TC04 sai mật khẩu bị từ chối" 401 "$CODE"

# --- Phim và suất chiếu (công khai) ---
req GET "/api/movies?status=NOW_SHOWING" ""
check "TC05 xem phim không cần đăng nhập" 200 "$CODE"
req GET "/api/showtimes?movieId=1" ""
check "TC06 xem suất chiếu" 200 "$CODE"; SHOW=$(jget "$BODY" id)
req POST /api/movies "$USER" '{"title":"Phim thử","durationMinutes":90}'
check "TC07 user thường không được thêm phim" 403 "$CODE"
req POST /api/movies "" '{"title":"Phim thử","durationMinutes":90}'
check "TC08 chưa đăng nhập không được thêm phim" 401 "$CODE"

# --- Đặt vé ---
req POST /api/bookings "" "{\"showtimeId\":$SHOW,\"seats\":[\"A1\"]}"
check "TC09 chưa đăng nhập không đặt được vé" 401 "$CODE"
SEAT="B$((RANDOM % 8 + 1))"
req POST /api/bookings "$USER" "{\"showtimeId\":$SHOW,\"seats\":[\"$SEAT\"]}"
check "TC10 đặt ghế $SEAT" 201 "$CODE"; BID=$(jget "$BODY" id)
req POST /api/bookings "$USER2" "{\"showtimeId\":$SHOW,\"seats\":[\"$SEAT\"]}"
check "TC11 đặt trùng ghế bị từ chối" 409 "$CODE"
req POST /api/bookings "$USER" "{\"showtimeId\":$SHOW,\"seats\":[\"Z99\"]}"
check "TC12 ghế không tồn tại" 400 "$CODE"
req GET "/api/bookings/showtimes/$SHOW/seats" ""
check "TC13 sơ đồ ghế công khai" 200 "$CODE"

# --- Thanh toán, hủy ---
req POST "/api/bookings/$BID/pay" "$USER2" '{"method":"MOMO"}'
check "TC14 người khác không thanh toán đơn của mình" 403 "$CODE"
req POST "/api/bookings/$BID/pay" "$USER" '{"method":"MOMO","success":false}'
check "TC15 thanh toán thất bại" 402 "$CODE"
req POST "/api/bookings/$BID/pay" "$USER" '{"method":"MOMO"}'
check "TC16 thanh toán thành công" 200 "$CODE"
TICKET=$(jget "$BODY" ticketCode)
req POST "/api/bookings/$BID/pay" "$USER" '{"method":"MOMO"}'
check "TC17 thanh toán lặp vẫn 200 (idempotent)" 200 "$CODE"
req GET "/api/bookings/$BID/history" "$USER"
check "TC18 lịch sử trạng thái" 200 "$CODE"
req GET /api/notifications "$USER"
check "TC19 có thông báo" 200 "$CODE"

# --- Quản trị ---
req GET /api/bookings/admin/stats "$USER"
check "TC20 user thường không xem thống kê" 403 "$CODE"
req GET /api/bookings/admin/stats "$ADMIN"
check "TC21 admin xem thống kê" 200 "$CODE"
req PATCH "/api/bookings/checkin/$TICKET" "$ADMIN"
check "TC22 soát vé lần đầu" 200 "$CODE"
req PATCH "/api/bookings/checkin/$TICKET" "$ADMIN"
check "TC23 soát vé lần hai bị từ chối" 409 "$CODE"

# --- Hủy đơn chờ thanh toán ---
SEAT2="C$((RANDOM % 8 + 1))"
req POST /api/bookings "$USER" "{\"showtimeId\":$SHOW,\"seats\":[\"$SEAT2\"]}"
BID2=$(jget "$BODY" id)
req PATCH "/api/bookings/$BID2/cancel" "$USER" '{"reason":"kiểm thử"}'
check "TC24 hủy đơn chờ thanh toán" 200 "$CODE"
req PATCH "/api/bookings/$BID2/cancel" "$USER" '{}'
check "TC25 hủy lần hai bị từ chối" 409 "$CODE"
req POST /api/bookings "$USER2" "{\"showtimeId\":$SHOW,\"seats\":[\"$SEAT2\"]}"
check "TC26 ghế đã hủy được đặt lại" 201 "$CODE"

# --- Bảo mật ---
req GET /internal/showtimes/1 ""
check "TC27 /internal không ra ngoài Gateway" 404 "$CODE"
req GET /api/bookings/mine "badtoken"
check "TC28 token sai bị từ chối" 401 "$CODE"

echo
echo "Kết quả: $pass PASS, $fail FAIL"
[ "$fail" -eq 0 ]
