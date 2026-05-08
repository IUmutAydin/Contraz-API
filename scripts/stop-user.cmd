@echo off
chcp 65001 >nul 2>&1
echo.
echo === User Service Durduruluyor ===
echo.

for /f "tokens=5" %%A in ('netstat -ano ^| findstr ":8081 " ^| findstr "LISTENING"') do (
    echo Port 8081 - PID: %%A sonlandiriliyor...
    taskkill /PID %%A /F >nul 2>&1
)
echo Tamam.
