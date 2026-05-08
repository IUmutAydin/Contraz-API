@echo off
chcp 65001 >nul 2>&1
echo.
echo === Debate Service Baslatiliyor (Port 8088) ===
echo.

cd /d "%~dp0..\debate-service"
.\mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=dev
