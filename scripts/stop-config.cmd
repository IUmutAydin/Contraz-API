@echo off
chcp 65001 >nul 2>&1
echo.
echo === Config Server Durduruluyor ===
echo.

for /f "tokens=5" %%A in ('netstat -ano ^| findstr ":8888 " ^| findstr "LISTENING"') do (
    echo Port 8888 - PID: %%A sonlandiriliyor...
    taskkill /PID %%A /F >nul 2>&1
)
echo Tamam.
