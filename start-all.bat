@echo off
chcp 65001 >nul
setlocal
cd /d "%~dp0"

echo ==============================================
echo   CinemaGo - khoi dong tat ca dich vu
echo ==============================================
echo Can: JDK 17+, Maven (lenh mvn), Node 20+, va SQL Server dang chay o localhost:1433.
echo Neu may chua co mvn, hay chay tung service trong IntelliJ (xem README muc 5).
echo.
set /p DB_PASSWORD=Nhap mat khau tai khoan sa cua SQL Server (Enter = Cinema@12345):
if "%DB_PASSWORD%"=="" set DB_PASSWORD=Cinema@12345

where sqlcmd >nul 2>nul
if %errorlevel%==0 (
  echo Dang tao cac database bang sqlcmd...
  sqlcmd -S localhost -U sa -P "%DB_PASSWORD%" -C -i db\init.sql
) else (
  echo [!] Khong thay sqlcmd. Hay mo db\init.sql trong SSMS va bam Execute truoc, roi nhan phim bat ky de tiep tuc.
  pause
)

where mvn >nul 2>nul
if not %errorlevel%==0 (
  echo [!] Khong tim thay mvn. Hay chay cac service bang IntelliJ. Thoat.
  pause
  exit /b 1
)

echo.
echo Dang mo cac dich vu Java (moi dich vu 1 cua so)...
start "user-service 8081"         cmd /k "cd /d %~dp0user-service && mvn spring-boot:run"
start "notification-service 8084" cmd /k "cd /d %~dp0notification-service && mvn spring-boot:run"
start "movie-service 8082"        cmd /k "cd /d %~dp0movie-service && mvn spring-boot:run"
start "booking-service 8083"      cmd /k "cd /d %~dp0booking-service && mvn spring-boot:run"
start "api-gateway 8080"          cmd /k "cd /d %~dp0api-gateway && mvn spring-boot:run"

echo Dang mo giao dien web (lan dau se cai thu vien, hoi lau)...
start "frontend 3000" cmd /k "cd /d %~dp0frontend && npm install && npm run dev"

echo.
echo Doi khoang 1-2 phut cho cac cua so hien "Started ...Application",
echo sau do mo http://localhost:3000
echo Muon tat: dong tung cua so (hoac Ctrl+C trong cua so do).
pause
