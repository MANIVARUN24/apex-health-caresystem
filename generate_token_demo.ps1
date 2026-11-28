$timestamp = [DateTimeOffset]::UtcNow.ToUnixTimeSeconds()
$username = "reviewUser_$timestamp"
$email = "review_$timestamp@apexcare.com"
$password = "Review@1234"
$role = "USER"

Write-Host "Registering new user: $username ($role)..."

# 1. Register User
$regBody = @{
    username = $username
    email = $email
    password = $password
    role = $role
} | ConvertTo-Json

$regResp = Invoke-RestMethod -Uri "http://localhost:8080/auth/register" -Method Post -Body $regBody -ContentType "application/json"
Write-Host "Registration Response: " ($regResp | ConvertTo-Json -Compress)

# 2. Login as the newly created user to issue fresh JWT token
$loginBody = @{
    username = $username
    password = $password
} | ConvertTo-Json

$loginResp = Invoke-RestMethod -Uri "http://localhost:8080/auth/login" -Method Post -Body $loginBody -ContentType "application/json"

Write-Host "`n=================== NEW JWT TOKEN ==================="
Write-Host $loginResp.token
Write-Host "=====================================================`n"

Write-Host "Username: " $loginResp.username
Write-Host "Role: " $loginResp.role
Write-Host "Expires In: " $loginResp.expiresIn "seconds"

# 3. Validate Token
$headers = @{ "Authorization" = "Bearer " + $loginResp.token }
$valResp = Invoke-RestMethod -Uri "http://localhost:8080/auth/validate" -Headers $headers
Write-Host "`nValidation Check:" ($valResp | ConvertTo-Json -Compress)
