# ApexCare Smoke Test Script
# Tests the containerized microservices platform end-to-end through the API Gateway

$GatewayUrl = "http://localhost:8080"
$EurekaUrl = "http://localhost:8761"
$ErrorActionPreference = "Stop"

function Log-Step($stepNum, $description, $status, $detail="") {
    if ($status -eq "PASS") {
        Write-Host "[$stepNum] PASS: $description $detail" -ForegroundColor Green
    } else {
        Write-Host "[$stepNum] FAIL: $description $detail" -ForegroundColor Red
        exit 1
    }
}

function Get-ErrorMessage($ex) {
    if ($ex -and $ex.Response) {
        try {
            $stream = $ex.Response.GetResponseStream()
            if ($stream) {
                $reader = New-Object System.IO.StreamReader($stream)
                $body = $reader.ReadToEnd()
                if ($body) { return "$($ex.Message) -> $body" }
            }
        } catch {}
    }
    if ($ex) { return $ex.Message }
    return "Unknown error"
}

Write-Host "====================================================" -ForegroundColor Cyan
Write-Host "  ApexCare Health Platform - Smoke Test Suite      " -ForegroundColor Cyan
Write-Host "====================================================" -ForegroundColor Cyan

# Step 1: Poll Gateway until responsive
Write-Host "Step 1: Polling API Gateway at $GatewayUrl..."
$gatewayReady = $false
$maxRetries = 30
$retryCount = 0

while (-not $gatewayReady -and $retryCount -lt $maxRetries) {
    try {
        $healthResponse = Invoke-WebRequest -Uri "$GatewayUrl/actuator/health" -Method Get -TimeoutSec 3 -UseBasicParsing -ErrorAction SilentlyContinue
        if ($healthResponse.StatusCode -eq 200) {
            $gatewayReady = $true
            break
        }
    } catch {
        # Gateway not ready yet
    }
    Start-Sleep -Seconds 2
    $retryCount++
}

if ($gatewayReady) {
    Log-Step 1 "API Gateway is UP and responsive" "PASS" "(attempt $retryCount)"
} else {
    Log-Step 1 "API Gateway is UP and responsive" "FAIL" "Timed out waiting for gateway"
}

# Step 2: Login as reception1, admin, and billing1
Write-Host "`nStep 2: Authenticating users..."
$receptionToken = $null
$adminToken = $null
$billingToken = $null

try {
    $recBody = @{ username = "reception1"; password = "rec123" } | ConvertTo-Json
    $recRes = Invoke-RestMethod -Uri "$GatewayUrl/auth/login" -Method Post -Body $recBody -ContentType "application/json" -UseBasicParsing
    $receptionToken = if ($recRes.token) { $recRes.token } else { $recRes.data.token }
    if ($receptionToken) {
        Write-Host "  - reception1 logged in successfully" -ForegroundColor Gray
    }

    $adminBody = @{ username = "admin"; password = "admin123" } | ConvertTo-Json
    $adminRes = Invoke-RestMethod -Uri "$GatewayUrl/auth/login" -Method Post -Body $adminBody -ContentType "application/json" -UseBasicParsing
    $adminToken = if ($adminRes.token) { $adminRes.token } else { $adminRes.data.token }
    if ($adminToken) {
        Write-Host "  - admin logged in successfully" -ForegroundColor Gray
    }

    $billBody = @{ username = "billing1"; password = "bill123" } | ConvertTo-Json
    $billRes = Invoke-RestMethod -Uri "$GatewayUrl/auth/login" -Method Post -Body $billBody -ContentType "application/json" -UseBasicParsing
    $billingToken = if ($billRes.token) { $billRes.token } else { $billRes.data.token }
    if ($billingToken) {
        Write-Host "  - billing1 logged in successfully" -ForegroundColor Gray
    }

    if ($receptionToken -and $adminToken -and $billingToken) {
        Log-Step 2 "User authentication for reception1, admin, and billing1" "PASS"
    } else {
        Log-Step 2 "User authentication" "FAIL" "Failed to retrieve all JWT tokens"
    }
} catch {
    Log-Step 2 "User authentication" "FAIL" $_.Exception.Message
}

# Step 3: Call protected endpoint without token (Expect 401)
Write-Host "`nStep 3: Verifying unauthenticated access is rejected..."
try {
    $noAuthRes = Invoke-WebRequest -Uri "$GatewayUrl/api/patients" -Method Get -UseBasicParsing -ErrorAction Stop
    Log-Step 3 "Unauthenticated request rejected with 401" "FAIL" "Expected 401 but got $($noAuthRes.StatusCode)"
} catch {
    if ($_.Exception.Response.StatusCode.value__ -eq 401 -or $_.Exception.Message -match "401") {
        Log-Step 3 "Unauthenticated request rejected with 401" "PASS"
    } else {
        Log-Step 3 "Unauthenticated request rejected with 401" "FAIL" "Unexpected error: $($_.Exception.Message)"
    }
}

# Generate randomized test data
$randomSuffix = Get-Random -Minimum 100000 -Maximum 999999
$randomPhone = "9" + (Get-Random -Minimum 100000000 -Maximum 999999999)
$randomEmail = "smoke$randomSuffix@apexcare.test"
$appointmentDate = (Get-Date).AddDays((Get-Random -Minimum 10 -Maximum 60)).ToString("yyyy-MM-dd")
$startHour = (Get-Random -Minimum 9 -Maximum 16).ToString("00")
$startTime = "${startHour}:00"
$endTime = "${startHour}:30"
$overlapStartTime = "${startHour}:15"
$overlapEndTime = "${startHour}:45"

# Step 4: Create a patient as reception1
Write-Host "`nStep 4: Creating new patient..."
$patientId = $null
$recHeaders = @{ "Authorization" = "Bearer $receptionToken" }

try {
    $patientPayload = @{
        firstName = "Smoke"
        lastName = "Test-$randomSuffix"
        dateOfBirth = "1992-05-15"
        gender = "MALE"
        phone = $randomPhone
        email = $randomEmail
        address = "123 Docker Lane"
        medicalHistory = "None"
    } | ConvertTo-Json

    $patientRes = Invoke-RestMethod -Uri "$GatewayUrl/api/patients" -Method Post -Body $patientPayload -Headers $recHeaders -ContentType "application/json" -UseBasicParsing
    $patientId = $patientRes.data.id

    if ($patientId) {
        Log-Step 4 "Created patient successfully" "PASS" "(ID: $patientId, Name: Smoke Test-$randomSuffix)"
    } else {
        Log-Step 4 "Created patient" "FAIL" "No patient ID returned"
    }
} catch {
    Log-Step 4 "Created patient" "FAIL" (Get-ErrorMessage $_.Exception)
}

# Step 5: Book an appointment
Write-Host "`nStep 5: Booking appointment..."
$appointmentId = $null
$doctorId = $null

try {
    # Fetch first active doctor
    $docsRes = Invoke-RestMethod -Uri "$GatewayUrl/api/doctors" -Method Get -Headers $recHeaders -UseBasicParsing
    if ($docsRes.data -and $docsRes.data.Count -gt 0) {
        $doctorId = $docsRes.data[0].id
        Write-Host "  - Found Doctor: $($docsRes.data[0].name) (ID: $doctorId)" -ForegroundColor Gray
    } else {
        $doctorId = 1
    }

    $bookPayload = @{
        patientId = $patientId
        doctorId = $doctorId
        appointmentDate = $appointmentDate
        startTime = $startTime
        endTime = $endTime
        reason = "Smoke test booking"
    } | ConvertTo-Json

    $bookRes = Invoke-RestMethod -Uri "$GatewayUrl/api/appointments" -Method Post -Body $bookPayload -Headers $recHeaders -ContentType "application/json" -UseBasicParsing
    $appointmentId = $bookRes.data.id

    if ($appointmentId) {
        Log-Step 5 "Booked appointment successfully" "PASS" "(ID: $appointmentId, Date: $appointmentDate $startTime-$endTime)"
    } else {
        Log-Step 5 "Booked appointment" "FAIL" "No appointment ID returned"
    }
} catch {
    Log-Step 5 "Booked appointment" "FAIL" (Get-ErrorMessage $_.Exception)
}

# Step 6: Book overlapping appointment (Expect 409 Conflict)
Write-Host "`nStep 6: Attempting to book overlapping appointment..."
try {
    $overlapPayload = @{
        patientId = $patientId
        doctorId = $doctorId
        appointmentDate = $appointmentDate
        startTime = $overlapStartTime
        endTime = $overlapEndTime
        reason = "Overlapping booking attempt"
    } | ConvertTo-Json

    $overlapRes = Invoke-WebRequest -Uri "$GatewayUrl/api/appointments" -Method Post -Body $overlapPayload -Headers $recHeaders -ContentType "application/json" -UseBasicParsing -ErrorAction Stop
    Log-Step 6 "Overlapping appointment rejected with 409 Conflict" "FAIL" "Expected 409 but got $($overlapRes.StatusCode)"
} catch {
    if ($_.Exception.Response.StatusCode.value__ -eq 409 -or $_.Exception.Message -match "409") {
        Log-Step 6 "Overlapping appointment rejected with 409 Conflict" "PASS"
    } else {
        Log-Step 6 "Overlapping appointment rejected with 409 Conflict" "FAIL" (Get-ErrorMessage $_.Exception)
    }
}

# Step 7: Complete appointment as admin (triggers bill generation)
Write-Host "`nStep 7: Completing appointment as admin..."
$adminHeaders = @{ "Authorization" = "Bearer $adminToken" }
try {
    $completePayload = @{
        notes = "Routine checkup completed"
    } | ConvertTo-Json

    $completeRes = Invoke-RestMethod -Uri "$GatewayUrl/api/appointments/$appointmentId/complete" -Method Put -Body $completePayload -Headers $adminHeaders -ContentType "application/json" -UseBasicParsing
    
    if ($completeRes.data.status -eq "COMPLETED") {
        Log-Step 7 "Completed appointment" "PASS" "(Status: $($completeRes.data.status))"
    } else {
        Log-Step 7 "Completed appointment" "FAIL" "Status is $($completeRes.data.status)"
    }
} catch {
    Log-Step 7 "Completed appointment" "FAIL" (Get-ErrorMessage $_.Exception)
}

# Step 8: Fetch bill and check patientName is filled
Write-Host "`nStep 8: Fetching generated bill..."
$billId = $null
$billTotal = $null

try {
    # Brief sleep to allow Feign async propagation if any
    Start-Sleep -Seconds 1
    $billRes = Invoke-RestMethod -Uri "$GatewayUrl/api/bills/appointment/$appointmentId" -Method Get -Headers $adminHeaders -UseBasicParsing
    $billData = $billRes.data
    $billId = $billData.id
    $billTotal = $billData.totalAmount
    $patientName = $billData.patientName

    if ($billId -and $patientName -and $patientName.Length -gt 0) {
        Log-Step 8 "Fetched generated bill with filled patientName" "PASS" "(Bill ID: $billId, PatientName: '$patientName', Total: `$$billTotal)"
    } else {
        Log-Step 8 "Fetched generated bill" "FAIL" "patientName was blank or bill not found"
    }
} catch {
    Log-Step 8 "Fetched generated bill" "FAIL" (Get-ErrorMessage $_.Exception)
}

# Step 9: Pay the bill as billing1
Write-Host "`nStep 9: Paying bill as billing1..."
$billHeaders = @{ "Authorization" = "Bearer $billingToken" }
try {
    $payPayload = @{
        amount = $billTotal
        paymentMode = "CASH"
        transactionRef = "CASH-TXN-$randomSuffix"
    } | ConvertTo-Json

    $payRes = Invoke-RestMethod -Uri "$GatewayUrl/api/bills/$billId/pay" -Method Post -Body $payPayload -Headers $billHeaders -ContentType "application/json" -UseBasicParsing

    if ($payRes.data.status -eq "PAID") {
        Log-Step 9 "Paid bill successfully" "PASS" "(Bill ID: $billId, Status: $($payRes.data.status))"
    } else {
        Log-Step 9 "Paid bill" "FAIL" "Bill status is $($payRes.data.status)"
    }
} catch {
    Log-Step 9 "Paid bill" "FAIL" (Get-ErrorMessage $_.Exception)
}

# Step 10: Call GET /api/patients/{id} 10 times and verify load-balancing across replicas
Write-Host "`nStep 10: Testing load balancing on GET /api/patients/$patientId (10 requests)..."
$servedByHosts = @()

for ($i = 1; $i -le 10; $i++) {
    try {
        $req = [System.Net.HttpWebRequest]::Create("$GatewayUrl/api/patients/$patientId")
        $req.Method = "GET"
        $req.Headers.Add("Authorization", "Bearer $receptionToken")
        $resp = $req.GetResponse()
        $servedBy = $resp.Headers.Get("X-Served-By")
        $resp.Close()

        $servedByHosts += $servedBy
        Write-Host "  Request #$i -> X-Served-By: $servedBy" -ForegroundColor Yellow
    } catch {
        Write-Host "  Request #$i -> Error: $($_.Exception.Message)" -ForegroundColor Red
    }
}

$uniqueHosts = $servedByHosts | Where-Object { $_ -ne $null } | Select-Object -Unique
Write-Host "`nUnique hostnames responding: $($uniqueHosts -join ', ')" -ForegroundColor Cyan

if ($uniqueHosts.Count -ge 2) {
    Log-Step 10 "Load-balancing across replicas verified" "PASS" "($($uniqueHosts.Count) distinct container hostnames: $($uniqueHosts -join ', '))"
} else {
    Log-Step 10 "Load-balancing across replicas" "FAIL" "Expected at least 2 distinct replicas, received: $($uniqueHosts -join ', ')"
}

Write-Host "`n====================================================" -ForegroundColor Green
Write-Host "  ALL SMOKE TESTS PASSED SUCCESSFULLY!             " -ForegroundColor Green
Write-Host "====================================================" -ForegroundColor Green
exit 0
