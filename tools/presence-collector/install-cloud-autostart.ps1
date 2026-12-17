param(
    [string]$ConfigPath = (Join-Path $env:LOCALAPPDATA "EtgeBlog\Presence\cloud.json"),
    [switch]$NoStart
)

$ErrorActionPreference = "Stop"
$config = Get-Content -LiteralPath $ConfigPath -Raw -Encoding UTF8 | ConvertFrom-Json
foreach ($path in @($config.privateKeyPath, $config.tokenPath, $config.knownHostsPath)) {
    if (-not (Test-Path -LiteralPath $path -PathType Leaf)) { throw "Cloud presence has not been provisioned" }
}
$watcher = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot "watch-cloud-presence.ps1")).Path
$runner = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot "run-cloud-presence.ps1")).Path
$collectorPath = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot "presence-collector.ps1")).Path
$powershellPath = Join-Path $env:SystemRoot "System32\WindowsPowerShell\v1.0\powershell.exe"
$stateDirectory = Join-Path $env:LOCALAPPDATA "SonicgeBlog"
$stopFile = Join-Path $stateDirectory "presence-collector.stop"
New-Item -ItemType Directory -Path $stateDirectory -Force | Out-Null
Set-Content -LiteralPath $stopFile -Value "stop" -Encoding ASCII
$deadline = (Get-Date).AddSeconds(75)
do {
    $running = @(Get-CimInstance Win32_Process -Filter "Name = 'powershell.exe'" | Where-Object {
        $_.ProcessId -ne $PID -and $_.CommandLine -and
        $_.CommandLine -notmatch '(?i)\s-Instance\s+"?(?!SonicgeBlog"?(?:\s|$))[a-z0-9_-]+' -and
        ($_.CommandLine.Contains('-File "' + $collectorPath + '"') -or
            $_.CommandLine.Contains('-File "' + $watcher + '"') -or $_.CommandLine.Contains('-File "' + $runner + '"'))
    })
    if ($running.Count -eq 0) { break }
    if ((Get-Date) -gt $deadline) { throw "Existing presence collector has not stopped; retry installation" }
    Start-Sleep -Seconds 2
} while ($true)
Remove-Item -LiteralPath $stopFile -Force
$arguments = '-NoProfile -WindowStyle Hidden -ExecutionPolicy Bypass -File "' + $watcher + '" -ConfigPath "' +
    (Resolve-Path -LiteralPath $ConfigPath).Path + '"'
$runKey = "HKCU:\Software\Microsoft\Windows\CurrentVersion\Run"
New-Item -Path $runKey -Force | Out-Null
New-ItemProperty -Path $runKey -Name "SonicgeBlogPresenceCollector" -PropertyType String `
    -Value ('"' + $powershellPath + '" ' + $arguments) -Force | Out-Null
if (-not $NoStart) {
    Start-Process -FilePath $powershellPath -ArgumentList $arguments -WindowStyle Hidden
}
Write-Host "Cloud presence autostart installed. Reports use a loopback SSH tunnel."
