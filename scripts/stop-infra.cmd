@echo off
chcp 65001 >nul 2>&1
echo.
echo === Docker Altyapi Durduruluyor ===
echo.

cd /d "%~dp0.."
docker compose down

echo.
echo Altyapi durduruldu.
pause
