@echo off
chcp 65001 >nul 2>&1
echo.
echo === Portlar Kontrol Ediliyor ===
echo.

for %%P in (8888 8761 8080 8081 8088 5432 5433 27017 6379 9092 1025 1080) do (
    netstat -ano | findstr ":%%P " | findstr "LISTENING" >nul 2>&1
    if !errorlevel! equ 0 (
        for /f "tokens=5" %%A in ('netstat -ano ^| findstr ":%%P " ^| findstr "LISTENING"') do (
            echo [MESGUL] Port %%P  -  PID: %%A
        )
    ) else (
        echo [BOS]   Port %%P
    )
)

echo.
echo Port serbest birakmak icin: taskkill /PID ^<PID^> /F
pause
