-- Chỉ cần nếu bạn chưa có mật khẩu sa. Chạy bằng tài khoản Windows quản trị trong SSMS (kết nối Windows Authentication).
-- Đặt mật khẩu sa trùng mật khẩu mặc định của project (Cinema@12345) để không phải cấu hình thêm.
ALTER LOGIN sa ENABLE;
ALTER LOGIN sa WITH PASSWORD = N'Cinema@12345', CHECK_POLICY = OFF;
-- Sau đó: bật Mixed Mode (SQL Server and Windows Authentication) ở Server Properties > Security, rồi khởi động lại dịch vụ SQL Server.
-- Và bật TCP/IP cổng 1433 trong "SQL Server Configuration Manager" > SQL Server Network Configuration > Protocols.
