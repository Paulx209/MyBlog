# Windows-only adapters. Do not log track metadata, visitor IDs or report headers.
function Get-TrackArtwork {
    param($Thumbnail)
    if ($null -eq $Thumbnail) { return }
    try {
        Add-Type -AssemblyName System.Drawing -ErrorAction Stop
        $streamType = [Windows.Storage.Streams.IRandomAccessStreamWithContentType, Windows.Storage.Streams, ContentType = WindowsRuntime]
        $random = Wait-WinRtOperation -Operation $Thumbnail.OpenReadAsync() -ResultType $streamType
        # PowerShell 5 exposes the inherited WinRT stream members through the interface.
        $stream = [Windows.Storage.Streams.IRandomAccessStream, Windows.Storage.Streams, ContentType = WindowsRuntime]
        if ($null -eq $random -or $stream.GetProperty('Size').GetValue($random, $null) -gt 8MB) { return }
        $reader = $stream.GetMethod('GetInputStreamAt').Invoke($random, @([uint64]0))
        $inputStream = [System.IO.WindowsRuntimeStreamExtensions]::AsStreamForRead($reader)
        $source = [System.Drawing.Image]::FromStream($inputStream)
        $bitmap = [System.Drawing.Bitmap]::new($source, 128, 128)
        $output = [IO.MemoryStream]::new()
        $bitmap.Save($output, [System.Drawing.Imaging.ImageFormat]::Jpeg)
        if ($output.Length -le 24576) { return [Convert]::ToBase64String($output.ToArray()) }
    } catch {
        return
    } finally {
        foreach ($resource in @($output, $bitmap, $source, $inputStream, $random)) {
            if ($null -ne $resource -and $resource -is [IDisposable]) { [void][IDisposable].GetMethod('Dispose').Invoke($resource, $null) }
        }
    }
}

function Show-BlogWave {
    param([int]$Count)
    $null = [Windows.UI.Notifications.ToastNotificationManager, Windows.UI.Notifications, ContentType = WindowsRuntime]
    $null = [Windows.UI.Notifications.ToastNotification, Windows.UI.Notifications, ContentType = WindowsRuntime]
    $null = [Windows.Data.Xml.Dom.XmlDocument, Windows.Data.Xml.Dom.XmlDocument, ContentType = WindowsRuntime]
    $xml = [Windows.Data.Xml.Dom.XmlDocument]::new()
    $xml.LoadXml('<toast><visual><binding template="ToastGeneric"><text>etge &#xB7; &#x535A;&#x5BA2;</text><text>&#x6536;&#x5230; ' +
        $Count + ' &#x6B21;&#x8BBF;&#x5BA2;&#x6325;&#x624B; &#x1F44B;</text></binding></visual></toast>')
    $toast = [Windows.UI.Notifications.ToastNotification]::new($xml)
    $toast.Tag = 'EtgeWave'
    $toast.Group = 'EtgeBlog'
    $notifier = [Windows.UI.Notifications.ToastNotificationManager]::CreateToastNotifier('Microsoft.Windows.PowerShell')
    $notifier.Show($toast)
}

function Receive-BlogWaves {
    param([string]$Endpoint, [hashtable]$Headers, [long]$Cursor)
    $ack = @{ cursor = $Cursor; count = 0 } | ConvertTo-Json -Compress
    $result = Invoke-RestMethod -Method Post -Uri ($Endpoint + '/waves') -Headers $Headers -ContentType 'application/json' -Body $ack -TimeoutSec 5
    if ($result.count -gt 0 -and $result.cursor -gt $Cursor) {
        Show-BlogWave -Count $result.count
        return [long]$result.cursor
    }
    return $Cursor
}
