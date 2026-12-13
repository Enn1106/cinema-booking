# Ci Gi Vi - Đặt vé xem phim (SOA, Spring Boot + React, SQL Server)

Hệ thống đặt vé xem phim theo kiến trúc hướng dịch vụ, xây theo khuôn của mẫu HomeFinder
(API Gateway + các dịch vụ REST độc lập + React), **cơ sở dữ liệu là Microsoft SQL Server**.

## 1. Kiến trúc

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

## 2. Nghiệp vụ chính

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

## 3. Tài khoản demo (mật khẩu chung `Demo@123`)

| Email | Vai trò |
|---|---|
| admin@demo.vn | ADMIN |
| user@demo.vn | USER |
| user2@demo.vn | USER (dùng để thử đặt trùng ghế) |

Dữ liệu mẫu do `DataSeeder` nạp khi dịch vụ chạy lần đầu (đặt `SEED=false` để tắt): 13 phim, **2 rạp (Ci Gi Vi Hà Đông và Ci Gi Vi Cầu Giấy)**
và suất chiếu của 5 ngày tới.

- **Phim:** danh sách lấy theo lịch chiếu của các cụm rạp CGV trên Moveek và báo chí (tình trạng ngày 12/12/2026): tên phim, thể loại, thời lượng, phân loại độ tuổi.
  Phần mô tả do nhóm tự viết ngắn gọn. Riêng thời lượng của *Trại Giam Hạnh Phúc* (120 phút) là số ước lượng vì nguồn không ghi.
  Chưa có phim "Sắp chiếu" nào vì nguồn không liệt kê, hãy thêm ở trang Quản trị.
- **Rạp:** địa chỉ mới ghi ở mức quận (Hà Đông, Cầu Giấy). Hãy cập nhật số nhà, tên đường ở Quản trị, tab Rạp chiếu.
- **Suất chiếu và giá vé:** là dữ liệu minh họa sinh tự động, không phải lịch chiếu hay giá vé thật của bất kỳ hệ thống rạp nào.
- Không có ảnh poster đi kèm; xem mục 3a để thêm poster. Dự án này là sản phẩm học tập, không liên kết với CGV.

### 3a. Nhập dữ liệu và poster cho cả nhóm

Dữ liệu phim và poster nằm trong thư mục `data/` của repo (xem `data/README.md`), nên cả nhóm dùng chung qua Git:

1. Đăng nhập `admin@demo.vn`, Quản trị, tab **Phim**, điền thông tin, bấm **Chọn ảnh từ máy** để tải poster (JPG, PNG, WEBP, tối đa 5 MB). Ảnh lưu vào `data/posters/`.
2. Bấm **Xuất movies.json**, lưu đè lên `data/movies.json`.
3. `git add data/`, commit, push.
4. Thành viên khác pull về và khởi động lại `movie-service`: phim mới và poster tự xuất hiện. Muốn cập nhật cả phim đã có sẵn: tab Phim, **Nhập movies.json**.

Có thể sửa tay `data/movies.json` (trường `poster` là tên tệp trong `data/posters/` hoặc link https). Khi khởi động, hệ thống chỉ thêm phim chưa có, không ghi đè phim đã có.
Dùng poster chính thức hoặc ảnh nhóm tự thiết kế; không công khai ảnh poster lên mạng khi chưa được phép.

### 3b. Đặt lại dữ liệu mẫu (khi đã chạy bản cũ)

Nếu database đã có dữ liệu của bản trước (3 rạp, phim giả lập), bộ nạp sẽ không ghi đè. Làm như sau:
tắt `movie-service`, `booking-service`, `notification-service`, mở `db/reset.sql` trong SSMS rồi Execute (xóa và tạo lại 3 database này, giữ nguyên tài khoản), sau đó bật lại các dịch vụ.

## 4. Cài SQL Server (một lần)

Cần SQL Server 2019 hoặc mới hơn (bản **Express** hoặc **Developer** miễn phí) và, nên có, **SSMS** để xem dữ liệu.

1. Bật xác thực hỗn hợp: SSMS, chuột phải server, Properties, Security, chọn **SQL Server and Windows Authentication mode**.
2. Bật TCP/IP cổng 1433: mở *SQL Server Configuration Manager*, SQL Server Network Configuration, Protocols, **TCP/IP = Enabled**
   (Properties, IP Addresses, mục IPAll: TCP Port = 1433). Với bản Express, đây thường là instance `SQLEXPRESS`: bật thêm dịch vụ *SQL Server Browser* hoặc đặt cổng cố định 1433 như trên.
3. Đặt mật khẩu cho `sa` trùng mật khẩu mặc định của project: mở `db/setup-sa.sql` trong SSMS (kết nối Windows Authentication), bấm Execute.
4. **Khởi động lại dịch vụ SQL Server** (Services, "SQL Server (...)", Restart).
5. Tạo 4 database: mở `db/init.sql` trong SSMS rồi Execute (hoặc `sqlcmd -S localhost -U sa -P Cinema@12345 -C -i db/init.sql`).

Bảng được Hibernate tạo tự động khi các dịch vụ khởi động lần đầu. Chuỗi tiếng Việt lưu bằng `NVARCHAR` (`hibernate.use_nationalized_character_data`).
Nếu dùng mật khẩu `sa` khác, đặt biến môi trường `DB_PASSWORD` (xem mục 5). Nếu SQL Server không ở `localhost:1433`, đặt `DB_HOST` và `DB_PORT`.

## 5. Chạy trong IntelliJ (không cần Docker)

Cần JDK 17 và Node.js 20 trở lên (cho giao diện).

1. IntelliJ: File, Open, chọn **`pom.xml` ở thư mục gốc** (Open as Project). Maven sẽ nạp cả 5 dịch vụ. Bật *Settings, Build, Compiler, Annotation Processors* nếu IDE yêu cầu.
2. Chạy lần lượt các class `main` (nút mũi tên xanh):
   `UserServiceApplication`, `NotificationServiceApplication`, `MovieServiceApplication`, `BookingServiceApplication`, rồi `GatewayApplication`.
   Mỗi dịch vụ in `Started ...Application` khi sẵn sàng. Nếu `sa` có mật khẩu khác: Run, Edit Configurations, từng dịch vụ, *Modify options*, *Environment variables*, thêm `DB_PASSWORD=<mật khẩu>`.
3. Giao diện web: mở terminal trong thư mục `frontend`:
   ```
   npm install
   npm run dev
   ```
   Mở http://localhost:3000 (Vite tự chuyển `/api` tới Gateway :8080).
4. Kiểm tra: http://localhost:8080/swagger.html (tài liệu API), hoặc mở `docs/api.http` trong IntelliJ rồi bấm chạy từng request.

Nếu máy có `mvn` và `sqlcmd`, bạn có thể chạy `start-all.bat` ở thư mục gốc để mở tất cả cùng lúc.

## 6. Chạy bằng Docker (khi máy đủ dung lượng)

```
copy .env.example .env
docker compose up --build
```
Mở http://localhost:3000. Docker Compose dựng SQL Server 2022, tự tạo database (`db-init`), build và chạy 5 dịch vụ + frontend.
Cổng 1433 mở ra máy chủ để bạn xem dữ liệu bằng SSMS (user `sa`, mật khẩu trong `.env`).

## 7. Kiểm thử

- `docs/api.http`: kịch bản thủ công trong IntelliJ (đăng nhập, đặt ghế, đặt trùng, thanh toán lỗi/thành công, hủy, thống kê).
- `scripts/smoke-test.sh`: 28 ca kiểm thử tự động qua Gateway (xác thực, phân quyền, đặt trùng ghế, thanh toán idempotent, soát vé, chặn `/internal`).
  Chạy bằng Git Bash: `bash scripts/smoke-test.sh`. Chạy lại nhiều lần có thể trùng ghế ngẫu nhiên, khi đó chạy lại hoặc khởi động lại Booking để nạp dữ liệu mới.
- Thử đặt trùng bằng giao diện: đăng nhập `user@demo.vn` ở một cửa sổ và `user2@demo.vn` ở cửa sổ ẩn danh, cùng chọn một ghế rồi bấm giữ ghế.

## 8. API chính (qua Gateway :8080)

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

## 9. Xử lý sự cố SQL Server

| Triệu chứng | Cách xử lý |
|---|---|
| `Login failed for user 'sa'` | Chưa bật Mixed Mode, chưa ENABLE login `sa`, hoặc sai mật khẩu (xem mục 4 bước 1, 3, 4) |
| `The TCP/IP connection to the host localhost, port 1433 has failed` | Bật TCP/IP và cổng 1433, khởi động lại dịch vụ SQL Server |
| `Cannot open database "movie_db"` | Chưa chạy `db/init.sql` |
| `PKIX path building failed` | URL đã có `trustServerCertificate=true`; nếu bạn đổi URL, giữ lại tham số này |
| Tiếng Việt thành `?` | Bảng cũ tạo trước khi bật NVARCHAR: xóa database đó rồi tạo lại bằng `db/init.sql` |

## 10. Giới hạn hiện tại

- Thanh toán là giả lập (không gọi cổng thật); mã QR trên vé chỉ mang tính minh họa.
- Hủy suất chiếu (ADMIN) chưa tự hủy và hoàn tiền các đơn đã đặt của suất đó.
- Các dịch vụ gọi nhau đồng bộ qua REST với địa chỉ cấu hình sẵn (không dùng Eureka hay message broker) để dễ chạy trên máy cá nhân.
- Chưa có kiểm thử tự động bằng JUnit; có `smoke-test.sh` thay thế.
- Bản này **chưa được biên dịch và chạy thử** trong môi trường tạo ra nó (không có Maven, Node và SQL Server). Nếu gặp lỗi khi build hoặc chạy, hãy dán nguyên văn thông báo lỗi để sửa.
