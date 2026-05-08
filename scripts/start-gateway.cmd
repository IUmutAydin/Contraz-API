@echo off
chcp 65001 >nul 2>&1
echo.
echo === API Gateway Baslatiliyor (Port 8080) ===
echo.

cd /d "%~dp0..\api-gateway"
mvn spring-boot:run -Dspring-boot.run.profiles=dev
