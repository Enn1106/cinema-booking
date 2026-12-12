-- Mỗi dịch vụ một database riêng (database-per-service) trên SQL Server.
-- Bảng do Hibernate tự tạo khi dịch vụ khởi động lần đầu (ddl-auto: update); dữ liệu mẫu do DataSeeder (Java) nạp.
-- Chạy: mở file này trong SQL Server Management Studio (SSMS) rồi bấm Execute,
--   hoặc: sqlcmd -S localhost -U sa -P <mật_khẩu_sa> -C -i db/init.sql
-- Collation Vietnamese_100_CI_AS: so sánh/sắp xếp tiếng Việt, không phân biệt hoa thường.
IF DB_ID(N'user_db')    IS NULL CREATE DATABASE user_db    COLLATE Vietnamese_100_CI_AS;
IF DB_ID(N'movie_db')   IS NULL CREATE DATABASE movie_db   COLLATE Vietnamese_100_CI_AS;
IF DB_ID(N'booking_db') IS NULL CREATE DATABASE booking_db COLLATE Vietnamese_100_CI_AS;
IF DB_ID(N'notify_db')  IS NULL CREATE DATABASE notify_db  COLLATE Vietnamese_100_CI_AS;
GO
