@echo off
chcp 65001 >nul 2>&1
echo.
echo === Docker Altyapi Sifirlaniyor (veriler silinecek) ===
echo.

cd /d "%~dp0.."
docker compose down -v

echo.
echo Altyapi sifirlandi.
pause
