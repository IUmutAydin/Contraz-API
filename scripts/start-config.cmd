@echo off
chcp 65001 >nul 2>&1
echo.
echo === Config Server Baslatiliyor (Port 8888) ===
echo.

cd /d "%~dp0..\config-server"
mvn spring-boot:run
