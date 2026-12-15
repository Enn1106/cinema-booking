# Báo cáo: Pipeline tự động cập nhật dữ liệu phim

Dự án: Ci Gi Vi - Đặt vé xem phim. Ngày: 15/12/2026.

## 1. Tổng quan

Mỗi khi `movie-service` khởi động, pipeline tự lấy phim đang và sắp chiếu ở Việt Nam từ TMDB (The Movie Database), lưu vào SQL Server và tải poster về máy. Khi không có mạng, web vẫn chạy với dữ liệu có sẵn trong repo.

| Hạng mục | Kết quả |
|---|---|
| Số phim | 83 (47 đang chiếu, 36 sắp chiếu) |
| Phim có poster | 80 |
| Cập nhật | Tự động khi mở service |
| Chạy không có mạng | Có, sau khi đã build lần đầu |
| Kiểm thử hệ thống | 28/28 ca đạt |

## 2. Cách chạy

Chỉ cần cài [Docker Desktop](https://www.docker.com/products/docker-desktop/), dùng được trên Windows và macOS. Lần chạy đầu tiên cần có mạng.

**Bước 1. Tạo file `.env`** ở thư mục gốc của dự án, chép nguyên nội dung sau:

```
# Sao chép thành .env rồi chỉnh nếu cần. Không commit file .env lên GitHub.
# Mật khẩu tài khoản sa của SQL Server (phải đủ mạnh: chữ hoa, chữ thường, số, ký tự đặc biệt, từ 8 ký tự).
DB_PASSWORD=Cinema@12345
INTERNAL_TOKEN=cinema-internal
JWT_SECRET=cinema-demo-secret-key-change-me-0123456789
# Thời gian giữ ghế chờ thanh toán (phút)
HOLD_MINUTES=10
TMDB_TOKEN=eyJhbGciOiJIUzI1NiJ9.eyJhdWQiOiIzM2Q1ZTIyNDQzZjNhMTFmYTcyZWNhZjM3Njg2Yjk5MCIsIm5iZiI6MTc5NzM0MDU0Mi41NTcsInN1YiI6IjZiMjEzZDdlYTE4Y2QzYjU4YzM4MGE2MyIsInNjb3BlcyI6WyJhcGlfcmVhZCJdLCJ2ZXJzaW9uIjoxfQ.79SVDNyBKGG5Ek4T2j1hRvjehP3lB9TgZ2CQrI73DFc
```

File này đã có sẵn token TMDB nên phim tự cập nhật, không cần đăng ký thêm.

**Bước 2. Chạy dự án:**

```
docker compose up --build -d
```

**Bước 3. Theo dõi pipeline:**

```
docker compose logs -f movie-service
```

| Thông báo | Ý nghĩa |
|---|---|
| `CAN BAT MANG` | Đang cập nhật, giữ mạng và đừng tắt service |
| `MAT MANG` | Chưa xong, tự thử lại sau 30 giây |
| `HOAN TAT` | Đã xong, có thể tắt mạng |
| `CHUA CO TMDB_TOKEN` | Không cập nhật, dùng phim có sẵn |
| `DONG BO PHIM DUNG` | Gặp lỗi, lý do ghi ngay bên dưới |

**Bước 4. Mở web:** http://localhost:3000. Tài khoản quản trị: `admin@demo.vn`, khách: `user@demo.vn`, mật khẩu chung `Demo@123`.

**Lệnh thường dùng:**

| Việc | Lệnh |
|---|---|
| Mở lại | `docker compose up -d` |
| Tắt, giữ dữ liệu | `docker compose down` |
| Chạy lại sau khi pull code | `docker compose up --build -d` |
| Xóa toàn bộ dữ liệu, làm lại từ đầu | `docker compose down -v` rồi `docker compose up -d` |

## 3. Thiết kế

```
movie-service khởi động
   |
   |-- 1. DataSeeder: nạp data/movies.json vào DB (chỉ thêm phim chưa có)
   |      -> web có phim ngay, không cần mạng
   |
   `-- 2. MovieSync (chạy ngầm, không làm chậm web)
          |-- Không có TMDB_TOKEN -> báo và bỏ qua
          |-- Lấy danh sách phim đang chiếu, sắp chiếu
          |-- Mỗi phim: lấy chi tiết, tải poster, lưu DB
          |-- Mất mạng -> cảnh báo, thử lại sau 30 giây, làm tiếp phần còn dở
          `-- Xong -> báo HOAN TAT
```

**Phạm vi lấy phim:** phim chiếu rạp ở Việt Nam trong 60 ngày qua và 365 ngày tới, cộng thêm phim tiếng Việt vì TMDB đôi khi thiếu ngày chiếu của chúng.

**Quy tắc dữ liệu:**

| Trường hợp | Cách xử lý | Lý do |
|---|---|---|
| Phim đã cập nhật trong 24 giờ | Bỏ qua | Đỡ tải lại, và tiếp tục được khi bị ngắt giữa chừng |
| Phim dưới 60 phút | Không lấy | Loại phim ngắn không chiếu rạp |
| Hai mục trùng tên | Giữ một, ưu tiên bản đang chiếu | Tránh hiện phim hai lần |
| Phim rời danh sách | Chuyển sang `ENDED`, không xóa | Giữ suất chiếu và vé cũ |
| Phim nhập tay | Không đụng tới | Không làm mất công nhập của nhóm |
| TMDB trả về danh sách rỗng | Dừng, giữ dữ liệu cũ | Tránh chuyển nhầm mọi phim sang `ENDED` |
| Thông tin TMDB không có | Để trống | Không điền số liệu giả |

**File chính:**

| File | Vai trò |
|---|---|
| `movie-service/src/main/java/com/cinema/movie/data/MovieSync.java` | Pipeline |
| `movie-service/src/main/java/com/cinema/movie/data/MovieImporter.java` | Ghi phim vào DB, nhập và xuất JSON |
| `movie-service/src/main/java/com/cinema/movie/DataSeeder.java` | Nạp dữ liệu có sẵn, sinh suất chiếu mẫu |
| `data/movies.json`, `data/posters/` | Dữ liệu dùng chung qua Git |

**Bảo mật:** token chỉ được gửi tới API của TMDB và không xuất hiện trong log. Token trong báo cáo này chỉ dùng cho đồ án, sẽ thu hồi khi dự án kết thúc.

## 4. Tương thích Windows và macOS

- Mọi thành phần chạy trong Docker, nên các máy dùng cùng phiên bản Java, Node và SQL Server.
- SQL Server mở ở cổng 14333, không đụng SQL Server cài sẵn trên máy.
- Các service Java chạy theo giờ Việt Nam.
- Cảnh báo in không dấu để hiện đúng ở cửa sổ lệnh Windows.
- `.gitattributes` cố định kiểu xuống dòng giữa các hệ điều hành.
- Nếu đứt mạng khi build, chạy lại lệnh build. Thư viện Maven đã tải được giữ lại.

## 5. Kết quả kiểm thử

Chạy bằng Docker với SQL Server 2022, trên một bản clone mới dùng thiết lập xuống dòng của Windows:

| Tình huống | Kết quả |
|---|---|
| Clone mới, không có token | Đủ 83 phim; 28/28 ca kiểm thử đạt |
| Mở khi không kết nối được TMDB | Có cảnh báo, web vẫn đủ 83 phim |
| Có mạng lại, rồi service bị tắt đột ngột | Mở lại thì làm tiếp 61 phim còn dở, không trùng |
| Khởi động lại sau khi đã xong | Không cập nhật lại phim nào |
| Token sai | Báo rõ lý do, web vẫn chạy |

Phần đọc dữ liệu TMDB có thêm 4 ca kiểm thử đơn vị, đều đạt.

## 6. Hạn chế

- TMDB chưa có đủ mọi phim đang chiếu ở Việt Nam. Phim thiếu được thêm ở trang Quản trị.
- Cả 83 phim chưa có phân loại độ tuổi, một số phim chưa có thời lượng.
- Phim từ TMDB mà sửa tay sẽ bị ghi đè ở lần cập nhật sau.
- Rạp, suất chiếu và giá vé là dữ liệu mẫu, không phải lịch thật.
- Thiết lập Windows mới được mô phỏng trên macOS, chưa chạy trên máy Windows thật.

## 7. Nguồn dữ liệu và bản quyền

Dữ liệu và poster lấy từ [TMDB](https://www.themoviedb.org) theo [điều khoản API](https://www.themoviedb.org/api-terms-of-use): chỉ dùng phi thương mại, ghi nguồn trên web, và không lưu dữ liệu quá 6 tháng. Dữ liệu trong repo lấy ngày 15/12/2026, cần làm mới trước ngày 15/6/2027.
