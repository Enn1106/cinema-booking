-- ĐẶT LẠI dữ liệu phim, rạp, suất chiếu, đơn đặt vé và thông báo (giữ nguyên tài khoản trong user_db).
-- Dùng khi đổi bộ dữ liệu mẫu (ví dụ chuyển sang 2 rạp Hà Đông và Cầu Giấy).
-- BƯỚC 1: tắt các dịch vụ Java (movie, booking, notification). BƯỚC 2: chạy file này trong SSMS. BƯỚC 3: bật lại các dịch vụ.
USE master;
GO
IF DB_ID(N'movie_db') IS NOT NULL BEGIN ALTER DATABASE movie_db SET SINGLE_USER WITH ROLLBACK IMMEDIATE; DROP DATABASE movie_db; END
IF DB_ID(N'booking_db') IS NOT NULL BEGIN ALTER DATABASE booking_db SET SINGLE_USER WITH ROLLBACK IMMEDIATE; DROP DATABASE booking_db; END
IF DB_ID(N'notify_db') IS NOT NULL BEGIN ALTER DATABASE notify_db SET SINGLE_USER WITH ROLLBACK IMMEDIATE; DROP DATABASE notify_db; END
GO
CREATE DATABASE movie_db   COLLATE Vietnamese_100_CI_AS;
CREATE DATABASE booking_db COLLATE Vietnamese_100_CI_AS;
CREATE DATABASE notify_db  COLLATE Vietnamese_100_CI_AS;
GO
