param(
    [string]$Endpoint = "http://localhost:8080/api/presence",
    [string]$Token = $env:BLOG_PRESENCE_REPORT_TOKEN,
    [switch]$NoStart
)

$collectorPath = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot "presence-collector.ps1")).Path
$powershellPath = Join-Path $PSHOME "powershell.exe"
if (-not (Test-Path -LiteralPath $powershellPath)) {
    $powershellPath = Join-Path $env:SystemRoot "System32\WindowsPowerShell\v1.0\powershell.exe"
}

$quote = [char]34
$collectorArguments = "-NoProfile -WindowStyle Hidden -ExecutionPolicy Bypass -File $quote$collectorPath$quote -Endpoint $quote$Endpoint$quote"
$startupCommand = "$quote$powershellPath$quote $collectorArguments"
$runKey = "HKCU:\Software\Microsoft\Windows\CurrentVersion\Run"
$runValueName = "SonicgeBlogPresenceCollector"

New-Item -Path $runKey -Force | Out-Null
New-ItemProperty -Path $runKey -Name $runValueName -PropertyType String -Value $startupCommand -Force | Out-Null

if (-not [string]::IsNullOrWhiteSpace($Token)) {
    [Environment]::SetEnvironmentVariable("BLOG_PRESENCE_REPORT_TOKEN", $Token, "User")
    $env:BLOG_PRESENCE_REPORT_TOKEN = $Token
}

$stateDirectory = Join-Path $env:LOCALAPPDATA "SonicgeBlog"
$stopFile = Join-Path $stateDirectory "presence-collector.stop"
New-Item -ItemType Directory -Path $stateDirectory -Force | Out-Null
if (Test-Path -LiteralPath $stopFile) {
    Remove-Item -LiteralPath $stopFile -Force
}

if (-not $NoStart) {
    Start-Process -FilePath $powershellPath -ArgumentList $collectorArguments -WindowStyle Hidden
}

Write-Host "Presence collector autostart installed for the current Windows user."
Write-Host "Endpoint: $Endpoint"
