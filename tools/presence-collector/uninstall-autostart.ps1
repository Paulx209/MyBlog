param(
    [switch]$KeepToken
)

$runKey = "HKCU:\Software\Microsoft\Windows\CurrentVersion\Run"
$runValueName = "SonicgeBlogPresenceCollector"

Remove-ItemProperty -Path $runKey -Name $runValueName -ErrorAction SilentlyContinue

$stateDirectory = Join-Path $env:LOCALAPPDATA "SonicgeBlog"
$stopFile = Join-Path $stateDirectory "presence-collector.stop"
New-Item -ItemType Directory -Path $stateDirectory -Force | Out-Null
Set-Content -LiteralPath $stopFile -Value "stop" -Encoding ASCII

if (-not $KeepToken) {
    [Environment]::SetEnvironmentVariable("BLOG_PRESENCE_REPORT_TOKEN", $null, "User")
}

Write-Host "Presence collector autostart removed for the current Windows user."
Write-Host "A running collector will stop within one reporting interval."
