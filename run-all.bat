@echo off
setlocal

REM ========================================================================
REM  ApexCare Health Platform - Orchestrated Start-All Script (Windows)
REM ========================================================================

set "BASE_DIR=%~dp0"
if "%BASE_DIR:~-1%"=="\" set "BASE_DIR=%BASE_DIR:~0,-1%"

echo [INFO] Starting ApexCare Health Platform Microservices Ecosystem...
echo [INFO] Working Directory: "%BASE_DIR%"

REM 1. Start Eureka Server (Port 8761)
echo [1/8] Launching eureka-server on port 8761...
start "ApexCare - Eureka Server [8761]" cmd /k "cd /d "%BASE_DIR%" && java -jar "%BASE_DIR%\eureka-server\target\eureka-server-1.0.0-SNAPSHOT.jar""
powershell -Command "Start-Sleep -Seconds 15"

REM 2. Start Auth Service (Port 8081)
echo [2/8] Launching auth-service on port 8081...
start "ApexCare - Auth Service [8081]" cmd /k "cd /d "%BASE_DIR%" && java -jar "%BASE_DIR%\auth-service\target\auth-service-1.0.0-SNAPSHOT.jar""
powershell -Command "Start-Sleep -Seconds 8"

REM 3. Start Patient Service - Primary Instance (Port 8082)
echo [3/8] Launching patient-service (Instance 1) on port 8082...
start "ApexCare - Patient Service [8082]" cmd /k "cd /d "%BASE_DIR%" && set SERVER_PORT=8082&& java -Dserver.port=8082 -jar "%BASE_DIR%\patient-service\target\patient-service-1.0.0-SNAPSHOT.jar""
powershell -Command "Start-Sleep -Seconds 5"

REM 4. Start Patient Service - Load Balanced Instance (Port 8092)
echo [4/8] Launching patient-service (Instance 2) on port 8092...
start "ApexCare - Patient Service [8092]" cmd /k "cd /d "%BASE_DIR%" && set SERVER_PORT=8092&& java -Dserver.port=8092 -jar "%BASE_DIR%\patient-service\target\patient-service-1.0.0-SNAPSHOT.jar""
powershell -Command "Start-Sleep -Seconds 5"

REM 5. Start Billing Service - Primary Instance (Port 8084)
echo [5/8] Launching billing-service (Instance 1) on port 8084...
start "ApexCare - Billing Service [8084]" cmd /k "cd /d "%BASE_DIR%" && set SERVER_PORT=8084&& java -Dserver.port=8084 -jar "%BASE_DIR%\billing-service\target\billing-service-1.0.0-SNAPSHOT.jar""
powershell -Command "Start-Sleep -Seconds 5"

REM 6. Start Billing Service - Load Balanced Instance (Port 8094)
echo [6/8] Launching billing-service (Instance 2) on port 8094...
start "ApexCare - Billing Service [8094]" cmd /k "cd /d "%BASE_DIR%" && set SERVER_PORT=8094&& java -Dserver.port=8094 -jar "%BASE_DIR%\billing-service\target\billing-service-1.0.0-SNAPSHOT.jar""
powershell -Command "Start-Sleep -Seconds 5"

REM 7. Start Appointment Service (Port 8083)
echo [7/8] Launching appointment-service on port 8083...
start "ApexCare - Appointment Service [8083]" cmd /k "cd /d "%BASE_DIR%" && java -jar "%BASE_DIR%\appointment-service\target\appointment-service-1.0.0-SNAPSHOT.jar""
powershell -Command "Start-Sleep -Seconds 8"

REM 8. Start API Gateway (Port 8080)
echo [8/8] Launching api-gateway on port 8080...
start "ApexCare - API Gateway [8080]" cmd /k "cd /d "%BASE_DIR%" && java -jar "%BASE_DIR%\api-gateway\target\api-gateway-1.0.0-SNAPSHOT.jar""
powershell -Command "Start-Sleep -Seconds 10"

echo.
echo ========================================================================
echo  All ApexCare microservices launched in order!
echo  Eureka Dashboard: http://localhost:8761
echo  API Gateway:      http://localhost:8080
echo ========================================================================
