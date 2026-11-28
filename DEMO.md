# ApexCare Health Platform: 5-Minute Live Demonstration Script

This document provides a step-by-step 5-minute live demonstration script with exact commands (PowerShell / curl) and expected outputs.

---

## Prerequisites
Ensure the system is up and running via Docker Compose:
```powershell
docker compose up --build -d
```
Verify all 9 containers are Healthy:
```powershell
docker compose ps
```

---

## Minute 1: Eureka Service Discovery & Topology

### Command
Query the Eureka Service Discovery registry:
```powershell
$resp = Invoke-RestMethod -Uri "http://localhost:8761/eureka/apps" -Headers @{ "Accept" = "application/json" }
$resp.applications.application | Select-Object name, @{Name="Instances"; Expression={$_.instance.Count}} | Format-Table -AutoSize
$resp.applications.application.instance | Select-Object app, instanceId, status, ipAddr, @{Name="Port"; Expression={$_.port.'$'}} | Format-Table -AutoSize
```

### Expected Output
```
name                Instances
----                ---------
API-GATEWAY                 1
AUTH-SERVICE                1
APPOINTMENT-SERVICE         1
PATIENT-SERVICE             2
BILLING-SERVICE             2

app                 instanceId                                           status ipAddr      Port
---                 ----------                                           ------ ------      ----
API-GATEWAY         api-gateway:2c42acef619150b4ed9a2597bb5e143e         UP     172.18.0.10 8080
AUTH-SERVICE        auth-service:58a6bc861f293d1d3f86fb4a1358bdac        UP     172.18.0.5  8081
APPOINTMENT-SERVICE appointment-service:90c776ccf9a037215d12b69fea31d099 UP     172.18.0.4  8083
PATIENT-SERVICE     patient-service:a4d2db200000a18c1a3fdf6851365f45     UP     172.18.0.6  8082
PATIENT-SERVICE     patient-service:1b89a1446a31a18794a02f895e783f8e     UP     172.18.0.9  8082
BILLING-SERVICE     billing-service:9baed387b6f23f9731e7f5d182263295     UP     172.18.0.8  8084
BILLING-SERVICE     billing-service:c258ec397eb9e1312dee3e1fe674d9e0     UP     172.18.0.7  8084
```

---

## Minute 2: Authentication & Gateway Security Filter

### 1. Authenticate & Obtain JWT Tokens
```powershell
$recRes = Invoke-RestMethod -Uri "http://localhost:8080/auth/login" -Method Post -Body '{"username":"reception1","password":"rec123"}' -ContentType "application/json"
$recToken = $recRes.token

$adminRes = Invoke-RestMethod -Uri "http://localhost:8080/auth/login" -Method Post -Body '{"username":"admin","password":"admin123"}' -ContentType "application/json"
$adminToken = $adminRes.token

$billRes = Invoke-RestMethod -Uri "http://localhost:8080/auth/login" -Method Post -Body '{"username":"billing1","password":"bill123"}' -ContentType "application/json"
$billToken = $billRes.token

Write-Host "Receptionist Token obtained: $($recToken.Substring(0, 30))..."
```

### Expected Output
```
Receptionist Token obtained: eyJhbGciOiJIUzI1NiJ9.eyJzdW...
```

### 2. Verify 401 Unauthorized Without Token
```powershell
try {
    Invoke-RestMethod -Uri "http://localhost:8080/api/patients" -Method Get
} catch {
    Write-Host "Status Code:" $_.Exception.Response.StatusCode.value__
    $stream = $_.Exception.Response.GetResponseStream()
    $reader = New-Object System.IO.StreamReader($stream)
    Write-Host "Error Body:" $reader.ReadToEnd()
}
```

### Expected Output
```
Status Code: 401
Error Body: {"timestamp":"2026-09-21T11:00:00.000","status":401,"error":"Unauthorized","message":"Missing or invalid Authorization header","path":"/api/patients"}
```

---

## Minute 3: Patient Creation & Appointment Booking

### 1. Create Patient (as Receptionist)
```powershell
$pBody = @{
    firstName = "Demo"
    lastName = "Patient"
    dateOfBirth = "1994-06-20"
    gender = "MALE"
    phone = "9876543210"
    email = "demo.patient@apexcare.test"
    address = "456 Demo Avenue"
    medicalHistory = "None"
} | ConvertTo-Json

$pRes = Invoke-RestMethod -Uri "http://localhost:8080/api/patients" -Method Post -Body $pBody -Headers @{ Authorization = "Bearer $recToken" } -ContentType "application/json"
$patientId = $pRes.data.id
Write-Host "Created Patient ID: $patientId ($($pRes.data.firstName) $($pRes.data.lastName))"
```

### Expected Output
```
Created Patient ID: 1 (Demo Patient)
```

### 2. Book Appointment Slot (Doctor ID 1, 10:00 - 10:30)
```powershell
$bBody = @{
    patientId = $patientId
    doctorId = 1
    appointmentDate = "2026-11-15"
    startTime = "10:00"
    endTime = "10:30"
    reason = "Annual Checkup"
} | ConvertTo-Json

$bRes = Invoke-RestMethod -Uri "http://localhost:8080/api/appointments" -Method Post -Body $bBody -Headers @{ Authorization = "Bearer $recToken" } -ContentType "application/json"
$appointmentId = $bRes.data.id
Write-Host "Booked Appointment ID: $appointmentId (Status: $($bRes.data.status))"
```

### Expected Output
```
Booked Appointment ID: 1 (Status: SCHEDULED)
```

### 3. Verify Overlap Conflict Prevention (409 Conflict)
Attempt to book overlapping slot (10:15 - 10:45) for Doctor 1:
```powershell
$overlapBody = @{
    patientId = $patientId
    doctorId = 1
    appointmentDate = "2026-11-15"
    startTime = "10:15"
    endTime = "10:45"
    reason = "Double booking test"
} | ConvertTo-Json

try {
    Invoke-RestMethod -Uri "http://localhost:8080/api/appointments" -Method Post -Body $overlapBody -Headers @{ Authorization = "Bearer $recToken" } -ContentType "application/json"
} catch {
    Write-Host "Status Code:" $_.Exception.Response.StatusCode.value__
    $stream = $_.Exception.Response.GetResponseStream()
    $reader = New-Object System.IO.StreamReader($stream)
    Write-Host "Conflict Body:" $reader.ReadToEnd()
}
```

### Expected Output
```
Status Code: 409
Conflict Body: {"success":false,"status":409,"error":"Conflict","message":"Doctor is not available at the requested time slot","path":"/api/appointments"}
```

---

## Minute 4: Workflow Completion, Auto-Billing & Payment

### 1. Complete Appointment (triggers Feign to Billing Service)
```powershell
$compBody = @{ notes = "Consultation concluded. Prescribed vitamins." } | ConvertTo-Json
$compRes = Invoke-RestMethod -Uri "http://localhost:8080/api/appointments/$appointmentId/complete" -Method Put -Body $compBody -Headers @{ Authorization = "Bearer $adminToken" } -ContentType "application/json"
Write-Host "Appointment Status: $($compRes.data.status)"
```

### Expected Output
```
Appointment Status: COMPLETED
```

### 2. Retrieve Generated Bill & Verify `patientName`
```powershell
$billRes = Invoke-RestMethod -Uri "http://localhost:8080/api/bills/appointment/$appointmentId" -Method Get -Headers @{ Authorization = "Bearer $adminToken" }
$billId = $billRes.data.id
$billTotal = $billRes.data.totalAmount
Write-Host "Bill ID: $billId"
Write-Host "Patient Name (via Feign): $($billRes.data.patientName)"
Write-Host "Consultation Fee: `$$($billRes.data.consultationFee)"
Write-Host "Tax (5%): `$$($billRes.data.taxAmount)"
Write-Host "Total Amount: `$$billTotal"
Write-Host "Bill Status: $($billRes.data.status)"
```

### Expected Output
```
Bill ID: 1
Patient Name (via Feign): Demo Patient
Consultation Fee: $600.00
Tax (5%): $30.00
Total Amount: $630.00
Bill Status: PENDING
```

### 3. Pay Bill (as Billing Staff)
```powershell
$payBody = @{
    amount = $billTotal
    paymentMode = "CASH"
    transactionRef = "CASH-DEMO-001"
} | ConvertTo-Json

$payRes = Invoke-RestMethod -Uri "http://localhost:8080/api/bills/$billId/pay" -Method Post -Body $payBody -Headers @{ Authorization = "Bearer $billToken" } -ContentType "application/json"
Write-Host "Payment Status: $($payRes.data.status)"
```

### Expected Output
```
Payment Status: PAID
```

---

## Minute 5: Load Balancing Verification & Automated Smoke Test

### 1. Load Balancing Across Replicas (`X-Served-By`)
Send 10 sequential GET requests to verify client-side load balancing:
```powershell
for ($i = 1; $i -le 10; $i++) {
    $req = [System.Net.HttpWebRequest]::Create("http://localhost:8080/api/patients/$patientId")
    $req.Method = "GET"
    $req.Headers.Add("Authorization", "Bearer $recToken")
    $resp = $req.GetResponse()
    $servedBy = $resp.Headers.Get("X-Served-By")
    $resp.Close()
    Write-Host "Request #$i -> X-Served-By: $servedBy"
}
```

### Expected Output
```
Request #1 -> X-Served-By: 6d9b47439d01
Request #2 -> X-Served-By: 7c47803d9030
Request #3 -> X-Served-By: 6d9b47439d01
Request #4 -> X-Served-By: 7c47803d9030
Request #5 -> X-Served-By: 6d9b47439d01
Request #6 -> X-Served-By: 7c47803d9030
Request #7 -> X-Served-By: 6d9b47439d01
Request #8 -> X-Served-By: 7c47803d9030
Request #9 -> X-Served-By: 6d9b47439d01
Request #10 -> X-Served-By: 7c47803d9030
```

### 2. Execute Complete Smoke Test Suite
```powershell
powershell -ExecutionPolicy Bypass -File .\smoke-test.ps1
```

### Expected Output
```
====================================================
  ApexCare Health Platform - Smoke Test Suite      
====================================================
[1] PASS: API Gateway is UP and responsive
[2] PASS: User authentication for reception1, admin, and billing1
[3] PASS: Unauthenticated request rejected with 401
[4] PASS: Created patient successfully
[5] PASS: Booked appointment successfully
[6] PASS: Overlapping appointment rejected with 409 Conflict
[7] PASS: Completed appointment (Status: COMPLETED)
[8] PASS: Fetched generated bill with filled patientName
[9] PASS: Paid bill successfully (Status: PAID)
[10] PASS: Load-balancing across replicas verified (2 distinct container hostnames)
====================================================
  ALL SMOKE TESTS PASSED SUCCESSFULLY!
====================================================
```
