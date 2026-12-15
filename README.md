# Ci Gi Vi - Đặt vé xem phim

Web đặt vé xem phim theo kiến trúc hướng dịch vụ (SOA): Spring Boot, React, SQL Server. Đồ án học tập, phi thương mại.

## 1. Chạy nhanh bằng Docker (khuyên dùng)

Chỉ cần [Docker Desktop](https://www.docker.com/products/docker-desktop/), chạy giống nhau trên Windows và macOS. Không cần cài Java, Maven, Node hay SQL Server.

```
copy .env.example .env
docker compose up --build -d
```

Trên macOS/Linux, thay `copy` bằng `cp`. Lần đầu cần mạng và mất một lúc để tải thư viện.

| Địa chỉ | Nội dung |
|---|---|
| http://localhost:3000 | Trang web |
| http://localhost:8080/swagger.html | Tài liệu API |
| `localhost,14333` | SQL Server, mở bằng SSMS (user `sa`, mật khẩu là `DB_PASSWORD` trong `.env`) |

**Tài khoản demo** (mật khẩu chung `Demo@123`):

| Email | Vai trò |
|---|---|
| admin@demo.vn | ADMIN |
| user@demo.vn | USER |
| user2@demo.vn | USER (để thử đặt trùng ghế) |

**Lệnh thường dùng:**

| Việc | Lệnh |
|---|---|
| Mở / tắt, giữ dữ liệu | `docker compose up -d` / `docker compose down` |
| Chạy lại sau khi pull hoặc sửa code | `docker compose up --build -d` |
| Xem thông báo cập nhật phim | `docker compose logs -f movie-service` |
| Xóa toàn bộ dữ liệu, làm lại từ đầu | `docker compose down -v` rồi `docker compose up -d` |

**Biến trong `.env`** (không commit file này):

| Biến | Ý nghĩa | Mặc định |
|---|---|---|
| `DB_PASSWORD` | Mật khẩu `sa`. Đổi sau khi đã tạo DB thì phải xóa dữ liệu làm lại | `Cinema@12345` |
| `TMDB_TOKEN` | Token để tự cập nhật phim (mục 2) | trống |
| `MOVIE_SYNC` | `false` để tắt tự cập nhật phim | `true` |
| `MSSQL_PORT` | Cổng SQL Server trên máy bạn | `14333` |
| `HOLD_MINUTES` | Số phút giữ ghế chờ thanh toán | `10` |
| `JWT_SECRET`, `INTERNAL_TOKEN` | Khóa bảo mật, phải đổi nếu đưa lên mạng | giá trị demo |

## 2. Dữ liệu phim

```
Mở movie-service
  1. Nạp data/movies.json vào DB       -> có phim ngay, không cần mạng
  2. Chạy ngầm, cập nhật từ TMDB       -> cần mạng và TMDB_TOKEN
```

Clone về là có sẵn phim và poster. Không có token thì web vẫn chạy bình thường, chỉ không tự cập nhật phim.

**Bật tự cập nhật:** lấy **API Read Access Token** tại https://www.themoviedb.org/settings/api, điền vào `TMDB_TOKEN` trong `.env`, rồi chạy `docker compose up -d`. Theo dõi ở log của `movie-service` (in không dấu để không lỗi chữ trên Windows):

| Thông báo | Ý nghĩa |
|---|---|
| `CAN BAT MANG` | Đang cập nhật, giữ mạng và đừng tắt service |
| `MAT MANG` | Chưa xong, tự thử lại mỗi 30 giây |
| `HOAN TAT` | Đã xong, có thể tắt mạng |
| `CHUA CO TMDB_TOKEN` | Không cập nhật, dùng phim có sẵn |
| `DONG BO PHIM DUNG` | Lỗi cần xử lý, lý do ghi ngay bên dưới (thường là sai token) |

**Quy tắc:**
- Phim vừa cập nhật trong 24 giờ được bỏ qua. Phim rời danh sách TMDB chuyển sang `ENDED`, không bị xóa.
- Phim thêm tay không bị ghi đè. Phim từ TMDB mà sửa tay thì **bị ghi đè** ở lần cập nhật sau.
- TMDB không có đủ mọi phim đang chiếu, chưa có phân loại độ tuổi ở Việt Nam, và thiếu thời lượng của một số phim. Bổ sung ở trang Quản trị khi cần.
- Rạp, suất chiếu và giá vé là dữ liệu minh họa, không phải lịch thật. Suất chiếu cho 5 ngày tới được sinh khi khởi động, nếu không còn suất nào sắp tới.

**Chia sẻ danh sách phim mới cho nhóm:**
1. Đăng nhập admin, vào Quản trị, tab **Phim**, bấm **Xuất movies.json**.
2. Chép đè lên `data/movies.json`, rồi commit cả thư mục `data/`.
3. Bạn khác pull về và khởi động lại: phim mới được thêm vào. Muốn cập nhật cả phim đã có thì dùng **Nhập movies.json**.

Thiết kế và kết quả kiểm thử: xem [báo cáo pipeline](docs/bao-cao-pipeline-phim.md).

**Bản quyền:** điều khoản TMDB không cho lưu dữ liệu quá 6 tháng, và bắt buộc giữ logo cùng câu ghi nguồn ở cuối trang web. Poster thuộc nhà phát hành, không dùng cho mục đích thương mại.

## 3. Chạy không dùng Docker (để lập trình)

Cần JDK 17 trở lên, Node.js 20 trở lên và SQL Server.

**Bước 1. Chuẩn bị SQL Server**, chọn một trong hai cách:

- **Dùng SQL Server trong Docker:** chạy `docker compose up -d mssql db-init`, rồi đặt biến môi trường `DB_PORT=14333` cho 4 dịch vụ user, movie, booking, notification.
- **Dùng SQL Server cài trên máy** (2019 trở lên, bản Express hoặc Developer):
  1. SSMS, chuột phải server, Properties, Security, chọn **SQL Server and Windows Authentication mode**.
  2. *SQL Server Configuration Manager*, Protocols, bật **TCP/IP**. Trong IP Addresses, mục IPAll, đặt TCP Port = 1433.
  3. Chạy `db/setup-sa.sql` trong SSMS để đặt mật khẩu `sa`, rồi khởi động lại dịch vụ SQL Server.
  4. Chạy `db/init.sql` để tạo 4 database. Bảng do Hibernate tự tạo.

Nếu mật khẩu `sa` khác mặc định, đặt biến môi trường `DB_PASSWORD` cho từng dịch vụ. Khi chạy ngoài Docker, từ file `.env` chỉ có `TMDB_TOKEN` được tự đọc.

**Bước 2. Chạy backend:** mở `pom.xml` ở thư mục gốc bằng IntelliJ, rồi chạy lần lượt `UserServiceApplication`, `NotificationServiceApplication`, `MovieServiceApplication`, `BookingServiceApplication`, `GatewayApplication`.
Trên Windows có sẵn `mvn`, có thể chạy `start-all.bat` để mở tất cả cùng lúc.

**Bước 3. Chạy giao diện:**
```
cd frontend
npm install
npm run dev
```
Mở http://localhost:3000.

**Làm lại dữ liệu:** tắt movie, booking, notification, chạy `db/reset.sql` trong SSMS rồi bật lại. Lệnh này **xóa phim, rạp, suất chiếu, đơn vé và thông báo**, giữ lại tài khoản.

## 4. Kiến trúc

```
Trình duyệt (React :3000)
        |  /api/...
        v
 API Gateway :8080  -- kiểm tra JWT một lần, gắn header X-User-*, chặn /internal/**, gom Swagger
   |        |            |               |
   v        v            v               v
 User     Movie        Booking       Notification
 :8081    :8082        :8083         :8084
   |        |            |  \_ gọi nội bộ Movie (giá, sơ đồ ghế) và Notification (thông báo)
 user_db  movie_db     booking_db      notify_db      (mỗi dịch vụ một database SQL Server)
```

| Dịch vụ | Cổng | Trách nhiệm | Database |
|---|---|---|---|
| api-gateway | 8080 | Điểm vào duy nhất, JWT, CORS, Swagger tổng hợp tại `/swagger.html` | - |
| user-service | 8081 | Đăng ký, đăng nhập (BCrypt + JWT), hồ sơ, phân quyền USER/ADMIN | user_db |
| movie-service | 8082 | Phim, rạp, suất chiếu (giá, sơ đồ ghế); API nội bộ cho Booking | movie_db |
| booking-service | 8083 | Giữ ghế, đặt vé, thanh toán giả lập, hủy, hết hạn, soát vé, thống kê | booking_db |
| notification-service | 8084 | Thông báo trong ứng dụng, email giả lập | notify_db |
| frontend | 3000 | Giao diện React (Vite) | - |

Nguyên tắc SOA áp dụng: database riêng cho từng dịch vụ (không truy cập chéo), dịch vụ chỉ gọi nhau qua API
(Booking gọi `/internal/showtimes/{id}` của Movie kèm `X-Internal-Token`, Gateway không bao giờ định tuyến `/internal/**` ra ngoài),
hợp đồng OpenAPI của mỗi dịch vụ gom ở `/swagger.html`, thông báo lỗi chung `{status, code, message}`,
và kết nối lỏng: Notification lỗi thì đơn vẫn được tạo, Movie lỗi thì Booking trả 503 rõ ràng.

## 5. Nghiệp vụ chính

**Đặt vé:** chọn phim, chọn suất, chọn ghế (tối đa 8), giữ ghế 10 phút (`HOLD_MINUTES`), thanh toán giả lập, nhận mã vé.

Trạng thái đơn (máy trạng thái duy nhất, chuyển sai trả `409 INVALID_STATE`):

```
PENDING_PAYMENT --pay--> PAID --soát vé--> USED
      |  \                 |
      |   \--hết hạn-->EXPIRED
      \--hủy--> CANCELLED <--hủy (trước giờ chiếu >= 2 giờ, hoàn tiền giả lập)--+
```

**Chống đặt trùng ghế:** bảng `booked_seats` có ràng buộc `UNIQUE (showtime_id, seat_code)` do SQL Server bảo đảm.
Hai người cùng bấm đặt một ghế thì chỉ một người thành công, người còn lại nhận `409 SEAT_TAKEN`
(đúng cả khi chạy nhiều bản Booking song song, vì chốt chặn nằm ở database).

**Hết hạn giữ ghế:** một job chạy mỗi 30 giây chuyển đơn quá hạn sang `EXPIRED`, xóa ghế khỏi `booked_seats` và gửi thông báo.

**Thanh toán giả lập:** `POST /api/bookings/{id}/pay` (`{"method":"MOMO"}`; `{"success":false}` mô phỏng thất bại, trả 402 và đơn vẫn giữ ghế).
Gọi lại khi đơn đã thanh toán trả về đơn cũ, không tạo giao dịch trùng (idempotent).

**Phân quyền:** khách xem phim và sơ đồ ghế không cần đăng nhập; đặt vé cần đăng nhập; chỉ ADMIN được quản lý phim, rạp, suất chiếu, xem thống kê và soát vé.

## 6. API chính (qua Gateway :8080)

| Method | Đường dẫn | Quyền |
|---|---|---|
| POST | `/api/auth/register`, `/api/auth/login` | Công khai |
| GET | `/api/users/me` | Đăng nhập |
| GET | `/api/movies?status=&q=&genre=`, `/api/movies/{id}` | Công khai |
| POST/PUT/DELETE | `/api/movies` | ADMIN |
| GET | `/api/cinemas` | Công khai |
| POST, PUT `/{id}`, DELETE `/{id}` | `/api/cinemas` | ADMIN |
| POST | `/api/movies/poster` (tải poster, multipart) | ADMIN |
| GET, POST | `/api/movies/export`, `/api/movies/import` | ADMIN |
| GET | `/api/posters/<tên tệp>` (ảnh poster) | Công khai |
| GET | `/api/showtimes?movieId=&cinemaId=&date=`, `/api/showtimes/{id}` | Công khai |
| POST, PATCH `/{id}/cancel`, GET `/all` | `/api/showtimes` | ADMIN |
| GET | `/api/bookings/showtimes/{id}/seats` | Công khai |
| POST | `/api/bookings` | Đăng nhập |
| GET | `/api/bookings/mine`, `/api/bookings/{id}`, `/api/bookings/{id}/history` | Chủ đơn hoặc ADMIN |
| POST | `/api/bookings/{id}/pay` | Chủ đơn |
| PATCH | `/api/bookings/{id}/cancel` | Chủ đơn hoặc ADMIN |
| GET | `/api/bookings/admin/all`, `/api/bookings/admin/stats` | ADMIN |
| PATCH | `/api/bookings/checkin/{ticketCode}` | ADMIN |
| GET/PATCH | `/api/notifications`, `/unread-count`, `/read-all`, `/{id}/read` | Đăng nhập |

## 7. Kiểm thử

- `bash scripts/smoke-test.sh`: 28 ca kiểm thử qua Gateway khi hệ thống đang chạy (trên Windows dùng Git Bash). Bài này tạo đơn vé thật trong các tài khoản demo.
- `mvn test` trong `movie-service`: kiểm thử phần đọc dữ liệu TMDB.
- `docs/api.http`: gọi thử từng API trong IntelliJ.
- Thử đặt trùng ghế: đăng nhập `user@demo.vn` và `user2@demo.vn` ở hai cửa sổ (một cửa sổ ẩn danh), cùng chọn một ghế rồi bấm giữ ghế.

## 8. Xử lý sự cố

| Triệu chứng | Cách xử lý |
|---|---|
| Build lỗi `Premature end of Content-Length` hoặc `Could not transfer artifact` | Mạng bị đứt, chạy lại `docker compose up --build -d`. Phần đã tải được giữ lại |
| `port is already allocated` | Cổng 3000, 8080 hoặc 14333 đang bị chiếm. Tắt chương trình đó; riêng SQL Server có thể đổi `MSSQL_PORT` |
| Web vẫn hiện phim cũ | Dữ liệu từ bản trước: `docker compose down -v` rồi `docker compose up -d` (xóa toàn bộ DB) |
| `mssql` không lên trên Mac chip Apple | Docker Desktop, Settings, General, bật **Use Rosetta** |
| `Login failed for user 'sa'` | Sai `DB_PASSWORD`, hoặc chưa bật Mixed Mode khi dùng SQL Server cài trên máy |
| `The TCP/IP connection to the host localhost, port 1433 has failed` | SQL Server chưa chạy hoặc chưa bật TCP/IP (mục 3). Nếu dùng SQL Server trong Docker, đặt `DB_PORT=14333` |
| `Cannot open database "movie_db"` | Chưa chạy `db/init.sql` |

## 9. Giới hạn hiện tại

- Thanh toán và email là giả lập; mã QR trên vé chỉ để minh họa.
- Hủy suất chiếu chưa tự hủy và hoàn tiền các đơn đã đặt của suất đó.
- Các dịch vụ gọi nhau đồng bộ qua REST với địa chỉ cấu hình sẵn, không dùng Eureka hay message broker.
- Kiểm thử đơn vị mới có ở phần cập nhật phim.
