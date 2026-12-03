param(
    [switch]$Remove
)

$ErrorActionPreference = "Stop"

$root = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
$path = Join-Path ([Environment]::GetFolderPath("Desktop")) "Arbora Serveur.lnk"

if ($Remove) {
    if (Test-Path $path) { Remove-Item $path -Force }
    return
}

$shell = New-Object -ComObject WScript.Shell
$link = $shell.CreateShortcut($path)
$link.TargetPath = "powershell.exe"
$link.Arguments = "-NoProfile -WindowStyle Hidden -ExecutionPolicy Bypass -File `"$(Join-Path $PSScriptRoot 'launch.ps1')`""
$link.WorkingDirectory = $root
$link.IconLocation = Join-Path $PSScriptRoot "arbora.ico"
$link.Description = "Arbora Serveur"
$link.Save()
