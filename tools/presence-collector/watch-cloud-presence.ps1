param(
    [string]$ConfigPath = (Join-Path $env:LOCALAPPDATA "EtgeBlog\Presence\cloud.json"),
    [ValidatePattern('^[a-zA-Z0-9_-]+$')]
    [string]$Instance = "SonicgeBlog"
)

$ErrorActionPreference = 'Stop'
$stateDirectory = Join-Path $env:LOCALAPPDATA $Instance
New-Item -ItemType Directory -Path $stateDirectory -Force | Out-Null
$stopFile = Join-Path $stateDirectory 'presence-collector.stop'
$runner = Join-Path $PSScriptRoot 'run-cloud-presence.ps1'
$engine = Join-Path $env:SystemRoot 'System32\WindowsPowerShell\v1.0\powershell.exe'
. (Join-Path $PSScriptRoot 'presence-log.ps1')
$created = $false
$mutex = [Threading.Mutex]::new($true, "Local\$($Instance)CloudWatch", [ref]$created)
if (-not $created) { $mutex.Dispose(); return }

try {
    $delay = 3
    while (-not (Test-Path -LiteralPath $stopFile)) {
        try {
            $started = Get-Date
            $argsForRunner = '-NoProfile -WindowStyle Hidden -ExecutionPolicy Bypass -File "' + $runner +
                '" -ConfigPath "' + $ConfigPath + '" -Instance ' + $Instance + ' -Worker'
            $child = Start-Process -FilePath $engine -ArgumentList $argsForRunner -WindowStyle Hidden -PassThru
            Write-PresenceLog "watch pid=$PID supervising pid=$($child.Id)"
            $child.WaitForExit()
            # A forced termination bypasses finally. Only reap this runner's dedicated SSH child.
            $port = [int](Get-Content -LiteralPath $ConfigPath -Raw -Encoding UTF8 | ConvertFrom-Json).localPort
            $forward = "127.0.0.1:" + $port + ":127.0.0.1:8080"
            Get-CimInstance Win32_Process -Filter "ParentProcessId=$($child.Id) AND Name='ssh.exe'" |
                Where-Object { $_.CommandLine -and $_.CommandLine.Contains($forward) -and $_.CreationDate -ge $started } |
                ForEach-Object { Stop-Process -Id $_.ProcessId -ErrorAction SilentlyContinue }
            if ((Test-Path -LiteralPath $stopFile)) { break }
            if (((Get-Date) - $started).TotalMinutes -ge 1) { $delay = 3 }
            Write-PresenceLog "runner exited code=$($child.ExitCode); restart in $delay seconds"
            $child.Dispose()
        } catch {
            Write-PresenceLog "watch retry ($($_.Exception.GetType().Name))"
        }
        for ($i = 0; $i -lt $delay -and -not (Test-Path -LiteralPath $stopFile); $i++) {
            Start-Sleep -Seconds 1
        }
        $delay = [Math]::Min(30, 2 * $delay)
    }
} finally {
    $mutex.ReleaseMutex()
    $mutex.Dispose()
}
