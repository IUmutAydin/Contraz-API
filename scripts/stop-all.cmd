@echo off
chcp 65001 >nul 2>&1
echo.
echo === Tum Servisler Durduruluyor ===
echo.

for %%P in (8888 8761 8080 8081 8088) do (
    for /f "tokens=5" %%A in ('netstat -ano ^| findstr ":%%P " ^| findstr "LISTENING" 2^>nul') do (
        echo Port %%P - PID: %%A sonlandiriliyor...
        taskkill /PID %%A /F >nul 2>&1
    )
)

echo.
echo === Tum servisler durduruldu ===
pause
