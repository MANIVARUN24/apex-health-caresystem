# ApexCare Health Platform - PowerShell Orchestrated Startup Script
$ErrorActionPreference = "Stop"
$BaseDir = $PSScriptRoot
$LogsDir = Join-Path $BaseDir "logs"

if (-not (Test-Path $LogsDir)) {
    New-Item -ItemType Directory -Path $LogsDir -Force | Out-Null
}

Write-Host "========================================================================" -ForegroundColor Cyan
Write-Host " Starting ApexCare Health Platform Microservices Ecosystem" -ForegroundColor Cyan
Write-Host " Base Directory: $BaseDir" -ForegroundColor Cyan
Write-Host " Logs Directory: $LogsDir" -ForegroundColor Cyan
# Load .env into process environment
$envFile = Join-Path $BaseDir ".env"
if (Test-Path $envFile) {
    Get-Content $envFile | Where-Object { $_ -match '^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*)\s*$' } | ForEach-Object {
        $name = $matches[1]
        $val = $matches[2].Trim()
        [Environment]::SetEnvironmentVariable($name, $val, "Process")
    }
}

function Launch-Service {
    param(
        [string]$Name,
        [int]$Port,
        [string]$JarRelPath,
        [hashtable]$EnvVars = @{}
    )

    $fullJar = Join-Path $BaseDir $JarRelPath
    $outFile = Join-Path $LogsDir "$Name-$Port.log"
    $errFile = Join-Path $LogsDir "$Name-$Port.err.log"

    Write-Host "[LAUNCHING] $Name on port $Port..." -ForegroundColor Yellow

    # Set environment variables for this process if any
    foreach ($k in $EnvVars.Keys) {
        [Environment]::SetEnvironmentVariable($k, [string]$EnvVars[$k], "Process")
    }

    $p = Start-Process -FilePath "java" `
        -ArgumentList "-Dserver.port=$Port -jar `"$fullJar`"" `
        -WorkingDirectory $BaseDir `
        -RedirectStandardOutput $outFile `
        -RedirectStandardError $errFile `
        -PassThru

    Write-Host "  -> Started PID: $($p.Id)" -ForegroundColor Green
    return $p
}

# 1. Eureka Server (8761)
Launch-Service -Name "eureka-server" -Port 8761 -JarRelPath "eureka-server\target\eureka-server-1.0.0-SNAPSHOT.jar"
Write-Host "Waiting 12 seconds for Eureka registry initialization..." -ForegroundColor Gray
Start-Sleep -Seconds 12

# 2. Auth Service (8081)
Launch-Service -Name "auth-service" -Port 8081 -JarRelPath "auth-service\target\auth-service-1.0.0-SNAPSHOT.jar"
Start-Sleep -Seconds 6

# 3. Patient Service (Instance 1: 8082)
Launch-Service -Name "patient-service" -Port 8082 -JarRelPath "patient-service\target\patient-service-1.0.0-SNAPSHOT.jar" -EnvVars @{ SERVER_PORT = "8082" }
Start-Sleep -Seconds 4

# 4. Patient Service (Instance 2: 8092)
Launch-Service -Name "patient-service" -Port 8092 -JarRelPath "patient-service\target\patient-service-1.0.0-SNAPSHOT.jar" -EnvVars @{ SERVER_PORT = "8092" }
Start-Sleep -Seconds 4

# 5. Billing Service (Instance 1: 8084)
Launch-Service -Name "billing-service" -Port 8084 -JarRelPath "billing-service\target\billing-service-1.0.0-SNAPSHOT.jar" -EnvVars @{ SERVER_PORT = "8084" }
Start-Sleep -Seconds 4

# 6. Billing Service (Instance 2: 8094)
Launch-Service -Name "billing-service" -Port 8094 -JarRelPath "billing-service\target\billing-service-1.0.0-SNAPSHOT.jar" -EnvVars @{ SERVER_PORT = "8094" }
Start-Sleep -Seconds 4

# 7. Appointment Service (8083)
Launch-Service -Name "appointment-service" -Port 8083 -JarRelPath "appointment-service\target\appointment-service-1.0.0-SNAPSHOT.jar"
Start-Sleep -Seconds 6

# 8. API Gateway (8080)
Launch-Service -Name "api-gateway" -Port 8080 -JarRelPath "api-gateway\target\api-gateway-1.0.0-SNAPSHOT.jar"
Start-Sleep -Seconds 8

Write-Host ""
Write-Host "========================================================================" -ForegroundColor Cyan
Write-Host " All ApexCare Microservices launched successfully!" -ForegroundColor Green
Write-Host " Eureka Dashboard: http://localhost:8761" -ForegroundColor Cyan
Write-Host " API Gateway:      http://localhost:8080" -ForegroundColor Cyan
Write-Host "========================================================================" -ForegroundColor Cyan
