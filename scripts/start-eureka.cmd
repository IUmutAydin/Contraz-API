@echo off
chcp 65001 >nul 2>&1
echo.
echo === Eureka Server Baslatiliyor (Port 8761) ===
echo.

cd /d "%~dp0..\eureka-server"
mvn spring-boot:run -Dspring-boot.run.profiles=dev
