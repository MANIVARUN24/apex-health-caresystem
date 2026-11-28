$services = @('api-gateway', 'auth-service', 'patient-service', 'appointment-service', 'billing-service')
$results = @()

foreach ($s in $services) {
    $surefireDir = "$s\target\surefire-reports"
    $txtFiles = Get-ChildItem -Path $surefireDir -Filter "*.txt" -ErrorAction SilentlyContinue
    $tests = 0; $failures = 0; $errors = 0; $skipped = 0
    foreach ($f in $txtFiles) {
        $lines = Get-Content $f.FullName
        foreach ($line in $lines) {
            if ($line -match '^Tests run: (\d+), Failures: (\d+), Errors: (\d+), Skipped: (\d+)') {
                $tests += [int]$matches[1]
                $failures += [int]$matches[2]
                $errors += [int]$matches[3]
                $skipped += [int]$matches[4]
                break
            }
        }
    }
    
    $jacocoCsv = "$s\target\site\jacoco\jacoco.csv"
    $lineMissed = 0; $lineCovered = 0
    if (Test-Path $jacocoCsv) {
        $csv = Import-Csv $jacocoCsv
        foreach ($row in $csv) {
            $lineMissed += [int]$row.LINE_MISSED
            $lineCovered += [int]$row.LINE_COVERED
        }
    }
    $lineTotal = $lineMissed + $lineCovered
    $lineCov = if ($lineTotal -gt 0) { [math]::Round(($lineCovered / $lineTotal) * 100, 2).ToString() + "%" } else { "0%" }
    
    $results += [PSCustomObject]@{
        Service = $s
        TestsRun = $tests
        Failures = $failures
        Errors = $errors
        Skipped = $skipped
        LineCoverage = $lineCov
    }
}

$results | Format-Table -AutoSize
