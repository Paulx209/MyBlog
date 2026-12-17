param(
    [string]$ConfigPath = (Join-Path $env:LOCALAPPDATA "EtgeBlog\Presence\cloud.json"),
    [ValidatePattern('^[a-zA-Z0-9_-]+$')]
    [string]$Instance = "SonicgeBlog",
    [switch]$Worker
)

$ErrorActionPreference = "Stop"
# Also supervise sessions launched by the original Windows login shortcut.
if (-not $Worker) {
    & (Join-Path $PSScriptRoot 'watch-cloud-presence.ps1') -ConfigPath $ConfigPath -Instance $Instance
    return
}
$config = Get-Content -LiteralPath $ConfigPath -Raw -Encoding UTF8 | ConvertFrom-Json
$stateDirectory = Join-Path $env:LOCALAPPDATA $Instance
$stopFile = Join-Path $stateDirectory "presence-collector.stop"
$collectorPath = Join-Path $PSScriptRoot "presence-collector.ps1"
$powershellPath = Join-Path $env:SystemRoot "System32\WindowsPowerShell\v1.0\powershell.exe"
$sshPath = (Get-Command ssh.exe -ErrorAction Stop).Source
$port = [int]$config.localPort
if ($port -lt 1024 -or $port -gt 65535 -or $config.host -notmatch '^[a-zA-Z0-9.-]+$' -or
    $config.user -notmatch '^[a-zA-Z0-9_-]+$') {
    throw "Invalid cloud presence configuration"
}
foreach ($path in @($config.privateKeyPath, $config.tokenPath, $config.knownHostsPath, $collectorPath)) {
    if (-not (Test-Path -LiteralPath $path -PathType Leaf)) { throw "Missing presence configuration file" }
    if ($path -match '["\r\n]') { throw "Invalid configuration path" }
}
New-Item -ItemType Directory -Path $stateDirectory -Force | Out-Null
$createdNew = $false
$mutex = [System.Threading.Mutex]::new($true, "Local\$($Instance)CloudRunner", [ref]$createdNew)
if (-not $createdNew) { $mutex.Dispose(); return }
$tunnel = $null
$collector = $null
. (Join-Path $PSScriptRoot 'presence-log.ps1')
$lastTick = Get-Date
$nextProbe = $lastTick
$failures = 0
Write-PresenceLog "runner started pid=$PID"
try {
    $secureToken = (Get-Content -LiteralPath $config.tokenPath -Raw).Trim() | ConvertTo-SecureString
    $credential = [System.Management.Automation.PSCredential]::new("presence", $secureToken)
    $env:BLOG_PRESENCE_REPORT_TOKEN = $credential.GetNetworkCredential().Password
    if ([string]::IsNullOrWhiteSpace($env:BLOG_PRESENCE_REPORT_TOKEN)) { throw "Missing report token" }
    while (-not (Test-Path -LiteralPath $stopFile)) {
        try {
            $now = Get-Date
            $resumed = ($now - $lastTick).TotalSeconds -gt 20
            $lastTick = $now
            if ($tunnel -and -not $tunnel.HasExited -and ($resumed -or $now -ge $nextProbe)) {
                $nextProbe = $now.AddSeconds(25)
                try {
                    $probe = Invoke-RestMethod -Method Get -Uri "http://127.0.0.1:$port/api/presence" -TimeoutSec 5
                    if ($null -eq $probe.online) { throw 'Malformed presence response' }
                    $failures = 0
                } catch {
                    $failures++
                    $nextProbe = $now.AddSeconds(5)
                    Write-PresenceLog "tunnel probe failed count=$failures wake=$resumed"
                    if ($resumed -or $failures -ge 2) {
                        if (-not $tunnel.HasExited) { $tunnel.Kill(); $null = $tunnel.WaitForExit(2000) }
                    }
                }
            }
            if ($null -eq $tunnel -or $tunnel.HasExited) {
                $sshArguments = '-F none -N -T -o BatchMode=yes -o StrictHostKeyChecking=yes ' +
                    '-o ExitOnForwardFailure=yes -o ConnectTimeout=10 -o ServerAliveInterval=15 ' +
                    '-o ServerAliveCountMax=3 -o IdentitiesOnly=yes -o "UserKnownHostsFile=' +
                    $config.knownHostsPath + '" -i "' + $config.privateKeyPath + '" -L ' +
                    "127.0.0.1:${port}:127.0.0.1:8080 " + $config.user + '@' + $config.host
                $tunnel = Start-Process -FilePath $sshPath -ArgumentList $sshArguments -WindowStyle Hidden -PassThru `
                    -RedirectStandardError (Join-Path $stateDirectory "cloud-tunnel.stderr.log")
                $failures = 0
                $nextProbe = (Get-Date).AddSeconds(15)
                Write-PresenceLog "tunnel started pid=$($tunnel.Id)"
            }
            if ($null -eq $collector -or $collector.HasExited) {
                $collectorArguments = '-NoProfile -ExecutionPolicy Bypass -File "' + $collectorPath +
                    '" -Endpoint "http://127.0.0.1:' + $port + '/api/presence"'
                $collectorArguments += " -SupervisorId $PID -Instance $Instance"
                $collector = Start-Process -FilePath $powershellPath -ArgumentList $collectorArguments `
                    -WindowStyle Hidden -PassThru `
                    -RedirectStandardOutput (Join-Path $stateDirectory "cloud-collector.stdout.log") `
                    -RedirectStandardError (Join-Path $stateDirectory "cloud-collector.stderr.log")
                Write-PresenceLog "collector started pid=$($collector.Id)"
            }
        } catch {
            Write-PresenceLog "runner retry ($($_.Exception.GetType().Name))"
        }
        Start-Sleep -Seconds 5
    }
} finally {
    foreach ($child in @($collector, $tunnel)) {
        if ($null -ne $child -and -not $child.HasExited) { Stop-Process -Id $child.Id -ErrorAction SilentlyContinue }
    }
    Remove-Item Env:BLOG_PRESENCE_REPORT_TOKEN -ErrorAction SilentlyContinue
    Write-PresenceLog "runner stopped pid=$PID"
    $mutex.ReleaseMutex()
    $mutex.Dispose()
}
