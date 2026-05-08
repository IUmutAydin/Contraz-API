@echo off
chcp 65001 >nul 2>&1
echo.
echo === User Service Baslatiliyor (Port 8081) ===
echo.

cd /d "%~dp0..\user-service"
.\mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=dev
