# PC Remote - Agente para Windows
# Escucha en la red local y ejecuta: ping, sleep, shutdown, restart, lock
param([int]$Port = 8765)

$ErrorActionPreference = 'Continue'
$dir = Split-Path -Parent $MyInvocation.MyCommand.Path
$tokenFile = Join-Path $dir 'token.txt'
if (-not (Test-Path $tokenFile)) {
    $chars = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789'.ToCharArray()
    -join (1..8 | ForEach-Object { $chars | Get-Random }) | Set-Content $tokenFile -NoNewline
}
$token = (Get-Content $tokenFile -Raw).Trim()

Add-Type -AssemblyName System.Windows.Forms

function Invoke-Action($a) {
    switch ($a) {
        'sleep'    { Start-Job { Start-Sleep 1; Add-Type -AssemblyName System.Windows.Forms; [System.Windows.Forms.Application]::SetSuspendState('Suspend', $false, $false) } | Out-Null }
        'shutdown' { Start-Process shutdown.exe -ArgumentList '/s /f /t 1' -WindowStyle Hidden }
        'restart'  { Start-Process shutdown.exe -ArgumentList '/r /f /t 1' -WindowStyle Hidden }
        'lock'     { Start-Process rundll32.exe -ArgumentList 'user32.dll,LockWorkStation' }
    }
}

$listener = [System.Net.Sockets.TcpListener]::new([System.Net.IPAddress]::Any, $Port)
$listener.Start()
Write-Host "PC Remote escuchando en puerto $Port  |  Clave: $token"

while ($true) {
    $client = $listener.AcceptTcpClient()
    try {
        $client.ReceiveTimeout = 3000
        $stream = $client.GetStream()
        $reader = [System.IO.StreamReader]::new($stream)
        $first = $reader.ReadLine()
        $hdrToken = ''
        while ($true) {
            $line = $reader.ReadLine()
            if ([string]::IsNullOrEmpty($line)) { break }
            if ($line -match '^X-Token:\s*(.+)$') { $hdrToken = $Matches[1].Trim() }
        }
        $parts = "$first".Split(' ')
        $path = if ($parts.Length -ge 2) { $parts[1].Trim('/').ToLower() } else { '' }

        if ($hdrToken -ne $token) { $code = '401 Unauthorized'; $body = 'bad token' }
        elseif ($path -eq 'ping') { $code = '200 OK'; $body = $env:COMPUTERNAME }
        elseif ($path -in 'sleep','shutdown','restart','lock') { $code = '200 OK'; $body = "ok $path" }
        else { $code = '404 Not Found'; $body = 'unknown' }

        $resp = "HTTP/1.1 $code`r`nContent-Type: text/plain`r`nContent-Length: $($body.Length)`r`nConnection: close`r`n`r`n$body"
        $bytes = [System.Text.Encoding]::ASCII.GetBytes($resp)
        $stream.Write($bytes, 0, $bytes.Length)
        $stream.Flush()
        $client.Close()

        if ($code -like '200*' -and $path -ne 'ping') { Invoke-Action $path }
    } catch { try { $client.Close() } catch {} }
}
