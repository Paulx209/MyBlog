param(
    [string]$Endpoint = "http://localhost:8080/api/presence",
    [string]$Token = $env:BLOG_PRESENCE_REPORT_TOKEN,
    [ValidateRange(10, 3600)]
    [int]$IntervalSeconds = 60,
    [ValidateRange(60, 86400)]
    [int]$IdleThresholdSeconds = 300,
    [switch]$Once,
    [switch]$DryRun,
    [switch]$IgnoreActivityState,
    [switch]$ShareMusic,
    [int]$SupervisorId,
    [ValidatePattern('^[a-zA-Z0-9_-]+$')]
    [string]$Instance = "SonicgeBlog",
    [string]$RulesPath = (Join-Path $PSScriptRoot "presence-rules.json")
)

. (Join-Path $PSScriptRoot 'desktop.ps1')

Add-Type @"
using System;
using System.Runtime.InteropServices;

public static class DesktopPresence {
    private const uint DESKTOP_SWITCHDESKTOP = 0x0100;

    [StructLayout(LayoutKind.Sequential)]
    private struct LASTINPUTINFO {
        public uint cbSize;
        public uint dwTime;
    }

    [DllImport("user32.dll")]
    public static extern IntPtr GetForegroundWindow();

    [DllImport("user32.dll")]
    public static extern uint GetWindowThreadProcessId(IntPtr hWnd, out uint processId);

    [DllImport("user32.dll", CharSet = CharSet.Unicode)]
    private static extern int GetWindowText(IntPtr hWnd, System.Text.StringBuilder text, int maxLength);

    public static string GetWindowTitle(IntPtr hWnd) {
        var builder = new System.Text.StringBuilder(512);
        return GetWindowText(hWnd, builder, builder.Capacity) > 0 ? builder.ToString() : string.Empty;
    }

    [DllImport("user32.dll")]
    private static extern bool GetLastInputInfo(ref LASTINPUTINFO lastInputInfo);

    [DllImport("user32.dll", SetLastError = true)]
    private static extern IntPtr OpenInputDesktop(uint flags, bool inherit, uint desiredAccess);

    [DllImport("user32.dll")]
    private static extern bool SwitchDesktop(IntPtr desktop);

    [DllImport("user32.dll")]
    private static extern bool CloseDesktop(IntPtr desktop);

    public static uint GetIdleSeconds() {
        LASTINPUTINFO info = new LASTINPUTINFO();
        info.cbSize = (uint)Marshal.SizeOf(info);
        if (!GetLastInputInfo(ref info)) {
            return UInt32.MaxValue;
        }

        uint elapsedMilliseconds = unchecked((uint)Environment.TickCount - info.dwTime);
        return elapsedMilliseconds / 1000;
    }

    public static bool IsWorkstationLocked() {
        IntPtr desktop = OpenInputDesktop(0, false, DESKTOP_SWITCHDESKTOP);
        if (desktop == IntPtr.Zero) {
            return true;
        }

        try {
            return !SwitchDesktop(desktop);
        } finally {
            CloseDesktop(desktop);
        }
    }
}
"@

function Import-PresenceRules {
    param([string]$Path)

    if (Test-Path -LiteralPath $Path) {
        try {
            return Get-Content -LiteralPath $Path -Raw -Encoding UTF8 | ConvertFrom-Json
        } catch {
            Write-Warning "invalid rules file '$Path': $($_.Exception.Message)"
        }
    } else {
        Write-Warning "rules file not found: $Path"
    }
    return [pscustomobject]@{
        rules = @()
        fallback = [pscustomobject]@{ type = "GENERIC"; source = "fileDescription" }
        music = [pscustomobject]@{ type = "MUSIC" }
    }
}

function Get-ForegroundActivity {
    $handle = [DesktopPresence]::GetForegroundWindow()
    if ($handle -eq [IntPtr]::Zero) {
        return $null
    }

    $processId = 0
    [void][DesktopPresence]::GetWindowThreadProcessId($handle, [ref]$processId)
    if ($processId -le 0) {
        return $null
    }

    $process = Get-Process -Id $processId -ErrorAction SilentlyContinue
    if ($null -eq $process) {
        return $null
    }

    $processPath = try { $process.Path } catch { $null }
    $candidates = @{
        processName = $process.ProcessName
        windowTitle = [DesktopPresence]::GetWindowTitle($handle)
        processPath = $processPath
    }

    foreach ($rule in @($script:PresenceRules.rules)) {
        $value = $candidates[[string]$rule.by]
        if ($value -and $value -match [string]$rule.match) {
            return @{ type = [string]$rule.type }
        }
    }

    $fallback = $script:PresenceRules.fallback
    if ($fallback -and [string]$fallback.source -eq "fileDescription") {
        $description = try { ([string]$process.MainModule.FileVersionInfo.FileDescription).Trim() } catch { $null }
        if ($description) {
            return @{ type = [string]$fallback.type; detail = $description }
        }
    }
    return $null
}

function Get-AuthorActivityState {
    $foregroundId = 0
    [void][DesktopPresence]::GetWindowThreadProcessId([DesktopPresence]::GetForegroundWindow(), [ref]$foregroundId)
    $foreground = Get-Process -Id $foregroundId -ErrorAction SilentlyContinue
    if ($foreground.ProcessName -in @("LockApp", "LogonUI") -or [DesktopPresence]::IsWorkstationLocked()) {
        return "locked"
    }

    $idleSeconds = [DesktopPresence]::GetIdleSeconds()
    if ($idleSeconds -ge $IdleThresholdSeconds) {
        return "idle"
    }

    return "active"
}

function Wait-WinRtOperation {
    param(
        [Parameter(Mandatory = $true)]
        $Operation,
        [Parameter(Mandatory = $true)]
        [Type]$ResultType,
        [int]$TimeoutMilliseconds = 3000
    )

    $method = [System.WindowsRuntimeSystemExtensions].GetMethods() |
        Where-Object {
            $_.Name -eq "AsTask" -and
            $_.GetParameters().Count -eq 1 -and
            $_.GetParameters()[0].ParameterType.Name -like "IAsyncOperation*"
        } |
        Select-Object -First 1

    if ($null -eq $method) {
        return $null
    }

    $task = $method.MakeGenericMethod($ResultType).Invoke($null, @($Operation))
    if (-not $task.Wait($TimeoutMilliseconds)) {
        return $null
    }
    return $task.Result
}

function Get-MusicActivity {
    try {
        Add-Type -AssemblyName System.Runtime.WindowsRuntime -ErrorAction Stop
        $managerType = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager, Windows.Media.Control, ContentType = WindowsRuntime]
        $manager = Wait-WinRtOperation -Operation $managerType::RequestAsync() -ResultType $managerType
        if ($null -eq $manager) {
            return $null
        }

        $session = $manager.GetCurrentSession()
        if ($null -eq $session) {
            return $null
        }

        $playback = $session.GetPlaybackInfo()
        if ($playback.PlaybackStatus.ToString() -ne "Playing") {
            return $null
        }

        $musicConfig = $script:PresenceRules.music
        $musicType = "MUSIC"
        if ($musicConfig -and $musicConfig.type) {
            $musicType = [string]$musicConfig.type
        }
        $source = [string]$session.SourceAppUserModelId
        if ($musicConfig -and $musicConfig.sourceMatch -and $source -notmatch [string]$musicConfig.sourceMatch) {
            return $null
        }
        if ($musicConfig -and $musicConfig.sourceExclude -and $source -match [string]$musicConfig.sourceExclude) {
            return $null
        }

        $propertiesType = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties, Windows.Media.Control, ContentType = WindowsRuntime]
        $properties = Wait-WinRtOperation -Operation $session.TryGetMediaPropertiesAsync() -ResultType $propertiesType
        if ($null -eq $properties) {
            return @{ type = $musicType }
        }

        $title = ([string]$properties.Title).Trim()
        $artist = ([string]$properties.Artist).Trim()
        $track = @{ type = $musicType }
        if ($title) {
            $detail = if ($artist) { "$title - $artist" } else { $title }
            $track.detail = $detail.Substring(0, [Math]::Min($detail.Length, 160))
            $art = Get-TrackArtwork -Thumbnail $properties.Thumbnail
            if ($art) { $track.artwork = $art }
        }
        return $track
    } catch {
        return $null
    }
}

function Get-PresenceActivities {
    $activities = @()
    $foreground = Get-ForegroundActivity
    if ($null -ne $foreground) {
        $activities += $foreground
    }

    if ($publishMusic) {
        $music = Get-MusicActivity
        if ($null -ne $music) { $activities += $music }
    }

    return $activities
}

if ([string]::IsNullOrWhiteSpace($Token)) {
    $Token = "local-presence-token"
}

$script:PresenceRules = Import-PresenceRules -Path $RulesPath

$stateDirectory = Join-Path $env:LOCALAPPDATA $Instance
$stopFile = Join-Path $stateDirectory "presence-collector.stop"
New-Item -ItemType Directory -Path $stateDirectory -Force | Out-Null

$createdNew = $false
$mutex = [System.Threading.Mutex]::new($true, "Local\$($Instance)PresenceCollector", [ref]$createdNew)
if (-not $createdNew) {
    $mutex.Dispose()
    Write-Host "presence collector is already running"
    return
}

if (-not $SupervisorId -and (Test-Path -LiteralPath $stopFile)) {
    Remove-Item -LiteralPath $stopFile -Force
}

$musicFile = Join-Path $stateDirectory 'share-music.enabled'
$headers = @{ 'X-Presence-Token' = $Token }
$nextSample = [datetime]::MinValue
$nextPoll = [datetime]::MinValue
$cursor = 0L
$retry = 5
try {
    do {
        if ((Test-Path -LiteralPath $stopFile) -or
            ($SupervisorId -and -not (Get-Process -Id $SupervisorId -ErrorAction SilentlyContinue))) { break }
        $now = Get-Date
        $publishMusic = $ShareMusic.IsPresent -or (Test-Path -LiteralPath $musicFile)
        if ($now -ge $nextSample -or $lastSetting -ne $publishMusic) {
            $lastSetting = $publishMusic
            $nextSample = $now.AddSeconds($IntervalSeconds)
            $activityState = Get-AuthorActivityState
            $shouldReport = $IgnoreActivityState -or $activityState -eq "active"
            if ($DryRun -or $shouldReport) {
                $payload = @{ activities = @(Get-PresenceActivities); shareMusic = $publishMusic }
                if ($DryRun) {
                    @{ activityState = $activityState; wouldReport = $shouldReport; payload = $payload } | ConvertTo-Json -Depth 5
                } else {
                    try {
                        $body = [Text.Encoding]::UTF8.GetBytes(($payload | ConvertTo-Json -Depth 4 -Compress))
                        Invoke-RestMethod -Method Post -Uri $Endpoint -Headers $headers -ContentType "application/json; charset=utf-8" -Body $body -TimeoutSec 8 -ErrorAction Stop | Out-Null
                        Write-Host "$(Get-Date -Format s) presence reported"
                        $retry = 5
                    } catch {
                        Write-Warning "$(Get-Date -Format s) report failed; retry in $retry seconds ($($_.Exception.GetType().Name))"
                        $nextSample = (Get-Date).AddSeconds($retry)
                        $retry = [Math]::Min(30, $retry * 2)
                    }
                }
            } else {
                Write-Host "$(Get-Date -Format s) presence paused ($activityState)"
            }
        }
        if (-not $DryRun -and -not $Once -and $now -ge $nextPoll) {
            try {
                $cursor = Receive-BlogWaves -Endpoint $Endpoint -Headers $headers -Cursor $cursor
                $nextPoll = (Get-Date).AddSeconds(15)
            } catch {
                # A server still running the previous card has no waves endpoint.
                if ($_.Exception.Response -and [int]$_.Exception.Response.StatusCode -eq 404) {
                    $nextPoll = (Get-Date).AddHours(1)
                } else {
                    Write-Warning "$(Get-Date -Format s) wave poll failed ($($_.Exception.GetType().Name))"
                    $nextPoll = (Get-Date).AddSeconds(60)
                }
            }
        }
        if ($Once) { break }
        Start-Sleep -Seconds 2
    } while ($true)
} finally {
    $mutex.ReleaseMutex()
    $mutex.Dispose()
}
