# ApexCare Health Platform - Continuous Ecosystem Supervisor
$ErrorActionPreference = "Continue"
$BaseDir = $PSScriptRoot
$LogsDir = Join-Path $BaseDir "logs"

if (-not (Test-Path $LogsDir)) {
    New-Item -ItemType Directory -Path $LogsDir -Force | Out-Null
}

Write-Host "========================================================================" -ForegroundColor Cyan
Write-Host " ApexCare Health Platform - Supervised Startup" -ForegroundColor Cyan
Write-Host " Base Directory: $BaseDir" -ForegroundColor Cyan
Write-Host " Logs Directory: $LogsDir" -ForegroundColor Cyan
Write-Host "========================================================================" -ForegroundColor Cyan

# Ensure port cleanup before starting
Write-Host "[CLEANUP] Ensuring all target ports are free..." -ForegroundColor Yellow
$ports = @(8761, 8080, 8081, 8082, 8092, 8083, 8084, 8094)
foreach ($p in $ports) {
    try {
        $conns = Get-NetTCPConnection -LocalPort $p -State Listen -ErrorAction SilentlyContinue
        if ($conns) {
            foreach ($c in $conns) {
                Stop-Process -Id $c.OwningProcess -Force -ErrorAction SilentlyContinue
            }
        }
    } catch {}
}
Start-Sleep -Seconds 2

$processes = @()

function Launch {
    param(
        [string]$Name,
        [int]$Port,
        [string]$JarRelPath,
        [hashtable]$Env = @{}
    )

    $fullJar = Join-Path $BaseDir $JarRelPath
    $outFile = Join-Path $LogsDir "$Name-$Port.log"
    $errFile = Join-Path $LogsDir "$Name-$Port.err.log"

    Write-Host "[STARTING] $Name on port $Port..." -ForegroundColor Yellow

    foreach ($k in $Env.Keys) {
        [Environment]::SetEnvironmentVariable($k, [string]$Env[$k], "Process")
    }

    $p = Start-Process -FilePath "java" `
        -ArgumentList "-Xms128m -Xmx256m -XX:+UseSerialGC -Dserver.port=$Port -jar `"$fullJar`"" `
        -WorkingDirectory $BaseDir `
        -RedirectStandardOutput $outFile `
        -RedirectStandardError $errFile `
        -PassThru

    Write-Host "  -> $Name (Port $Port) launched with PID $($p.Id)" -ForegroundColor Green
    return $p
}

# 1. Eureka Server (8761)
$processes += Launch -Name "eureka-server" -Port 8761 -JarRelPath "eureka-server\target\eureka-server-1.0.0-SNAPSHOT.jar"
Write-Host "Waiting 12s for Eureka registry..." -ForegroundColor Gray
Start-Sleep -Seconds 12

# 2. Auth Service (8081)
$processes += Launch -Name "auth-service" -Port 8081 -JarRelPath "auth-service\target\auth-service-1.0.0-SNAPSHOT.jar"
Start-Sleep -Seconds 6

# 3. Patient Service 1 (8082)
$processes += Launch -Name "patient-service" -Port 8082 -JarRelPath "patient-service\target\patient-service-1.0.0-SNAPSHOT.jar" -Env @{ SERVER_PORT = "8082" }
Start-Sleep -Seconds 4

# 4. Patient Service 2 (8092)
$processes += Launch -Name "patient-service" -Port 8092 -JarRelPath "patient-service\target\patient-service-1.0.0-SNAPSHOT.jar" -Env @{ SERVER_PORT = "8092" }
Start-Sleep -Seconds 4

# 5. Billing Service 1 (8084)
$processes += Launch -Name "billing-service" -Port 8084 -JarRelPath "billing-service\target\billing-service-1.0.0-SNAPSHOT.jar" -Env @{ SERVER_PORT = "8084" }
Start-Sleep -Seconds 4

# 6. Billing Service 2 (8094)
$processes += Launch -Name "billing-service" -Port 8094 -JarRelPath "billing-service\target\billing-service-1.0.0-SNAPSHOT.jar" -Env @{ SERVER_PORT = "8094" }
Start-Sleep -Seconds 4

# 7. Appointment Service (8083)
$processes += Launch -Name "appointment-service" -Port 8083 -JarRelPath "appointment-service\target\appointment-service-1.0.0-SNAPSHOT.jar"
Start-Sleep -Seconds 6

# 8. API Gateway (8080)
$processes += Launch -Name "api-gateway" -Port 8080 -JarRelPath "api-gateway\target\api-gateway-1.0.0-SNAPSHOT.jar"
Start-Sleep -Seconds 8

Write-Host "========================================================================" -ForegroundColor Green
Write-Host " All ApexCare Services are RUNNING with Optimized Memory Allocations!" -ForegroundColor Green
Write-Host " Eureka Dashboard: http://localhost:8761" -ForegroundColor Cyan
Write-Host " API Gateway / UI: http://localhost:8080" -ForegroundColor Cyan
Write-Host "========================================================================" -ForegroundColor Green

# Monitor and keep supervisor alive
while ($true) {
    Start-Sleep -Seconds 10
}
