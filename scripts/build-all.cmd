@echo off
chcp 65001 >nul 2>&1
echo.
echo === Tum Servisler Build Ediliyor ===
echo.

cd /d "%~dp0.."

echo [1/5] config-server...
mvn -f config-server\pom.xml clean package -DskipTests -B
if %errorlevel% neq 0 (echo HATA: config-server build basarisiz & pause & exit /b 1)

echo.
echo [2/5] eureka-server...
mvn -f eureka-server\pom.xml clean package -DskipTests -B
if %errorlevel% neq 0 (echo HATA: eureka-server build basarisiz & pause & exit /b 1)

echo.
echo [3/5] api-gateway...
mvn -f api-gateway\pom.xml clean package -DskipTests -B
if %errorlevel% neq 0 (echo HATA: api-gateway build basarisiz & pause & exit /b 1)

echo.
echo [4/5] user-service...
.\user-service\mvnw.cmd -f user-service\pom.xml clean package -DskipTests -B
if %errorlevel% neq 0 (echo HATA: user-service build basarisiz & pause & exit /b 1)

echo.
echo [5/5] debate-service...
.\user-service\mvnw.cmd -f debate-service\pom.xml clean package -DskipTests -B
if %errorlevel% neq 0 (echo HATA: debate-service build basarisiz & pause & exit /b 1)

echo.
echo === Tum Buildler Basarili ===
pause
