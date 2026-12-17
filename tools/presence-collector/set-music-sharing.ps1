param(
    [Parameter(Mandatory = $true)]
    [ValidateSet('On', 'Off')]
    [string]$Mode,
    [ValidatePattern('^[a-zA-Z0-9_-]+$')]
    [string]$Instance = 'SonicgeBlog'
)
$ErrorActionPreference = 'Stop'
$stateDirectory = Join-Path $env:LOCALAPPDATA $Instance
$flag = Join-Path $stateDirectory 'share-music.enabled'
if ($Mode -eq 'On') {
    New-Item -ItemType Directory -Path $stateDirectory -Force | Out-Null
    New-Item -ItemType File -Path $flag -Force | Out-Null
} elseif (Test-Path -LiteralPath $flag) {
    Remove-Item -LiteralPath $flag
}
Write-Host "Music sharing: $Mode. Applies on the next active report."
