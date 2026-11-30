param([switch]$SetupOnly)
$ErrorActionPreference = 'Stop'
Push-Location (Split-Path $PSScriptRoot -Parent)
try {
    if (-not (Test-Path -LiteralPath '.env')) {
        $dbBytes = [System.Security.Cryptography.RandomNumberGenerator]::GetBytes(24)
        $jwtBytes = [System.Security.Cryptography.RandomNumberGenerator]::GetBytes(48)
        $localPassword = [Convert]::ToHexString($dbBytes)
        $localSecret = [Convert]::ToBase64String($jwtBytes)
        @("DB_NAME=expenseflow", "DB_USERNAME=expenseflow", "DB_PASSWORD=$localPassword",
          "DB_PORT=5432", "DB_URL=jdbc:postgresql://localhost:5432/expenseflow",
          "JWT_SECRET=$localSecret", "JWT_TTL_SECONDS=900", "SWAGGER_ENABLED=true") |
            Set-Content -LiteralPath '.env' -Encoding utf8
        Write-Host 'Created local .env with random credentials. Keep it private.'
    }
    $allowed = @('DB_NAME','DB_USERNAME','DB_PASSWORD','DB_PORT','DB_URL','JWT_SECRET','JWT_TTL_SECONDS','SWAGGER_ENABLED')
    foreach ($line in Get-Content -LiteralPath '.env') {
        if ($line -match '^([A-Z_]+)=(.*)$' -and $allowed -contains $Matches[1]) {
            [Environment]::SetEnvironmentVariable($Matches[1], $Matches[2], 'Process')
        }
    }
    if ($SetupOnly) { return }
    & docker compose up -d --wait
    if ($LASTEXITCODE -ne 0) { throw 'PostgreSQL did not become healthy.' }
    & .\mvnw.cmd spring-boot:run
    if ($LASTEXITCODE -ne 0) { throw 'Application exited unsuccessfully.' }
} finally { Pop-Location }
