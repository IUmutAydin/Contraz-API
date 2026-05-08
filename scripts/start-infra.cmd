@echo off
chcp 65001 >nul 2>&1
echo.
echo === Docker Altyapi Baslatiliyor ===
echo.

cd /d "%~dp0.."
docker compose up -d postgres-user postgres-debate mongodb redis zookeeper kafka kafka-init mail-dev

echo.
echo === Kontroller ===
timeout /t 5 /nobreak >nul
docker compose ps

echo.
echo === Altyapi Hazir ===
echo PostgreSQL (user):    localhost:5432
echo PostgreSQL (debate):   localhost:5433
echo MongoDB:               localhost:27017
echo Redis:                 localhost:6379
echo Kafka:                 localhost:29092
echo MailDev Web:           http://localhost:1080
echo Kafka UI:              http://localhost:8084
pause
