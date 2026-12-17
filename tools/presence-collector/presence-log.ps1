function Write-PresenceLog {
    param([string]$Message)
    try {
        $file = Join-Path $stateDirectory 'cloud-runner.log'
        if ((Get-Item -LiteralPath $file -ErrorAction SilentlyContinue).Length -gt 1MB) {
            Move-Item -LiteralPath $file -Destination ($file + '.previous') -Force -ErrorAction Stop
        }
        Add-Content -LiteralPath $file -Encoding UTF8 -Value "$(Get-Date -Format s) $Message" -ErrorAction Stop
    } catch {
        # A transient log lock must not terminate either process.
    }
}
