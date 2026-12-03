$ErrorActionPreference = "Stop"

$root = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
$profile = Join-Path $env:LOCALAPPDATA "Arbora Serveur\profile"

function Show-Error($message) {
    Add-Type -AssemblyName System.Windows.Forms
    [void][System.Windows.Forms.MessageBox]::Show($message, "Arbora Serveur")
    exit 1
}

$port = "3200"
$envFile = Join-Path $root ".env"
if (Test-Path $envFile) {
    $line = Get-Content $envFile | Where-Object { $_ -match '^PORT=(\d+)$' } | Select-Object -First 1
    if ($line) { $port = $Matches[1] }
}
$url = "http://127.0.0.1:$port/"

$candidates = @(
    (Join-Path $env:ProgramFiles "Google\Chrome\Application\chrome.exe"),
    (Join-Path ${env:ProgramFiles(x86)} "Google\Chrome\Application\chrome.exe"),
    (Join-Path $env:LOCALAPPDATA "Google\Chrome\Application\chrome.exe")
)
$chrome = $candidates | Where-Object { Test-Path $_ } | Select-Object -First 1
if (-not $chrome) { Show-Error "Google Chrome est introuvable." }

function Test-Ready {
    try {
        $response = Invoke-WebRequest -Uri "${url}api/trees" -UseBasicParsing -TimeoutSec 3 -ErrorAction Stop
        return $response.StatusCode -lt 500
    } catch {
        if ($_.Exception.Response) { return [int]$_.Exception.Response.StatusCode -lt 500 }
        return $false
    }
}

function Test-Docker {
    cmd /c "docker info >nul 2>&1"
    return $LASTEXITCODE -eq 0
}

if (-not (Test-Ready)) {
    if (-not (Test-Docker)) {
        $desktop = Join-Path $env:ProgramFiles "Docker\Docker\Docker Desktop.exe"
        if (-not (Test-Path $desktop)) { $desktop = Join-Path $env:LOCALAPPDATA "Programs\DockerDesktop\Docker Desktop.exe" }
        if (-not (Test-Path $desktop)) { Show-Error "Docker Desktop est introuvable." }
        Start-Process $desktop
        $deadline = (Get-Date).AddSeconds(180)
        while (-not (Test-Docker)) {
            if ((Get-Date) -gt $deadline) { Show-Error "Docker n'a pas démarré à temps." }
            Start-Sleep -Seconds 3
        }
    }
    Push-Location $root
    try { cmd /c "docker compose up -d >nul 2>&1" } finally { Pop-Location }
    $deadline = (Get-Date).AddSeconds(180)
    while (-not (Test-Ready)) {
        if ((Get-Date) -gt $deadline) { Show-Error "Arbora ne répond pas. Consultez les journaux avec : npm run logs" }
        Start-Sleep -Seconds 3
    }
}

Start-Process $chrome -ArgumentList "--user-data-dir=`"$profile`"", "--app=$url", "--no-first-run", "--no-default-browser-check"
