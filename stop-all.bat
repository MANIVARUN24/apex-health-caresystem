@echo off
setlocal

echo [INFO] Stopping all ApexCare Microservice instances...

for %%P in (8761 8080 8081 8082 8092 8083 8084 8094) do (
    for /f "tokens=5" %%a in ('netstat -ano ^| findstr /R /C:":%%P .*LISTENING"') do (
        echo Killing process on port %%P (PID: %%a)
        taskkill /F /PID %%a >nul 2>&1
    )
)

echo [INFO] Cleanup complete. All ApexCare microservices stopped.
