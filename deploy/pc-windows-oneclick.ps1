# XingXian Windows Music Server One-Click Installer (Navidrome + frpc)
# Usage 1 (remote): irm 'https://.../pc-windows-oneclick.ps1' | iex; Install-XingXianPC -VpsHost 'IP' -Token 'TOKEN'
# Usage 2 (local) : powershell -ExecutionPolicy Bypass -File .\pc-windows-oneclick.ps1

function Write-Utf8NoBom {
    param([string]$Path, [string]$Content)
    $utf8NoBom = New-Object System.Text.UTF8Encoding($false)
    [System.IO.File]::WriteAllText($Path, $Content, $utf8NoBom)
}

function Install-XingXianPC {
    param(
        [string]$MusicFolder = "",
        [string]$VpsHost = "",
        [string]$Token = "",
        [int]$VpsPort = 7000,
        [int]$RemoteMusicPort = 4533,
        [int]$LocalNavidromePort = 4533,
        [string]$InstallDir = "",
        [string]$MirrorPrefix = "",
        [switch]$SkipAutoStart
    )

    $ErrorActionPreference = "Stop"
    $NavidromeVersion = "0.66.0"
    $FrpVersion = "0.72.1"

    Write-Host "============================================================" -ForegroundColor Cyan
    Write-Host "  XingXian Windows Music Server Installer (Navidrome + FRP)" -ForegroundColor Cyan
    Write-Host "============================================================" -ForegroundColor Cyan

    if (-not $InstallDir) {
        $InstallDir = if (Test-Path "D:\") { "D:\XingXian-Server" } else { Join-Path $env:LOCALAPPDATA "XingXian-Server" }
    }

    if (-not $MusicFolder) {
        $MusicFolder = Read-Host "Enter your local music folder path (e.g. D:\Music)"
    }
    $MusicFolder = $MusicFolder.Trim().Trim('"')
    if (-not (Test-Path $MusicFolder)) {
        throw "Music folder not found: $MusicFolder. Please check the path and retry."
    }

    if (-not $VpsHost) {
        $VpsHost = (Read-Host "Enter VPS public IP or domain").Trim()
    }
    if (-not $Token) {
        $Token = (Read-Host "Enter FRP communication Token from VPS script").Trim()
    }
    if (-not $VpsHost -or -not $Token) {
        throw "VpsHost and Token must not be empty."
    }

    if ($MirrorPrefix -and -not $MirrorPrefix.EndsWith("/")) {
        $MirrorPrefix = "$MirrorPrefix/"
    }

    $dataDir = Join-Path $InstallDir "data"
    $logDir  = Join-Path $InstallDir "logs"
    $tmpDir  = Join-Path $InstallDir "tmp"
    New-Item -ItemType Directory -Force -Path $InstallDir, $dataDir, $logDir, $tmpDir | Out-Null

    Get-Process -Name "navidrome", "frpc" -ErrorAction SilentlyContinue | Stop-Process -Force -ErrorAction SilentlyContinue
    Start-Sleep -Milliseconds 500

    $ndZip = Join-Path $tmpDir "navidrome_${NavidromeVersion}_windows_amd64.zip"
    $ndUrl = "${MirrorPrefix}https://github.com/navidrome/navidrome/releases/download/v${NavidromeVersion}/navidrome_${NavidromeVersion}_windows_amd64.zip"

    $frpZip = Join-Path $tmpDir "frp_${FrpVersion}_windows_amd64.zip"
    $frpUrl = "${MirrorPrefix}https://github.com/fatedier/frp/releases/download/v${FrpVersion}/frp_${FrpVersion}_windows_amd64.zip"

    [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12

    Write-Host "[1/5] Downloading Navidrome v${NavidromeVersion}..." -ForegroundColor Yellow
    if (-not (Test-Path (Join-Path $InstallDir "navidrome.exe"))) {
        Invoke-WebRequest -Uri $ndUrl -OutFile $ndZip -UseBasicParsing
        Expand-Archive -Path $ndZip -DestinationPath (Join-Path $tmpDir "nd") -Force
        $ndExe = Get-ChildItem -Path (Join-Path $tmpDir "nd") -Recurse -Filter "navidrome.exe" | Select-Object -First 1
        Copy-Item $ndExe.FullName (Join-Path $InstallDir "navidrome.exe") -Force
    }

    Write-Host "[2/5] Downloading frpc v${FrpVersion}..." -ForegroundColor Yellow
    if (-not (Test-Path (Join-Path $InstallDir "frpc.exe"))) {
        Invoke-WebRequest -Uri $frpUrl -OutFile $frpZip -UseBasicParsing
        Expand-Archive -Path $frpZip -DestinationPath (Join-Path $tmpDir "frp") -Force
        $frpExe = Get-ChildItem -Path (Join-Path $tmpDir "frp") -Recurse -Filter "frpc.exe" | Select-Object -First 1
        Copy-Item $frpExe.FullName (Join-Path $InstallDir "frpc.exe") -Force
    }

    Write-Host "[3/5] Writing UTF-8 (no BOM) navidrome.toml & frpc.toml..." -ForegroundColor Yellow
    $musicTomlPath = $MusicFolder -replace '\\', '/'
    $dataTomlPath  = $dataDir -replace '\\', '/'

    $ndConfig = @"
MusicFolder = "$musicTomlPath"
DataFolder = "$dataTomlPath"
Address = "127.0.0.1"
Port = $LocalNavidromePort
ScanSchedule = "@every 10m"
LogLevel = "info"
EnableSharing = false
EnableTranscodingConfig = true
"@
    Write-Utf8NoBom -Path (Join-Path $InstallDir "navidrome.toml") -Content $ndConfig

    $frpcConfig = @"
serverAddr = "$VpsHost"
serverPort = $VpsPort

[auth]
method = "token"
token = "$Token"

[transport]
tls.enable = true
heartbeatInterval = 30
heartbeatTimeout = 90

[[proxies]]
name = "xingxian-navidrome"
type = "tcp"
localIP = "127.0.0.1"
localPort = $LocalNavidromePort
remotePort = $RemoteMusicPort
"@
    Write-Utf8NoBom -Path (Join-Path $InstallDir "frpc.toml") -Content $frpcConfig

    $startPs1 = @"
`$ErrorActionPreference = 'SilentlyContinue'
`$dir = '$InstallDir'
`$ndLog = Join-Path `$dir 'logs\navidrome.log'
`$ndErr = Join-Path `$dir 'logs\navidrome.err.log'
`$frpLog = Join-Path `$dir 'logs\frpc.log'
`$frpErr = Join-Path `$dir 'logs\frpc.err.log'

if (-not (Get-Process -Name 'navidrome' -ErrorAction SilentlyContinue)) {
    Start-Process -FilePath (Join-Path `$dir 'navidrome.exe') ``
        -ArgumentList '--configfile', 'navidrome.toml' ``
        -WorkingDirectory `$dir ``
        -WindowStyle Hidden ``
        -RedirectStandardOutput `$ndLog ``
        -RedirectStandardError `$ndErr
}
if (-not (Get-Process -Name 'frpc' -ErrorAction SilentlyContinue)) {
    Start-Process -FilePath (Join-Path `$dir 'frpc.exe') ``
        -ArgumentList '-c', 'frpc.toml' ``
        -WorkingDirectory `$dir ``
        -WindowStyle Hidden ``
        -RedirectStandardOutput `$frpLog ``
        -RedirectStandardError `$frpErr
}
"@
    Write-Utf8NoBom -Path (Join-Path $InstallDir "start-hidden.ps1") -Content $startPs1

    $stopBat = @"
@echo off
taskkill /F /IM navidrome.exe >nul 2>&1
taskkill /F /IM frpc.exe >nul 2>&1
echo Stopped XingXian Music Server.
"@
    Write-Utf8NoBom -Path (Join-Path $InstallDir "stop.bat") -Content $stopBat

    Write-Host "[4/5] Starting Navidrome & frpc in background..." -ForegroundColor Yellow
    & powershell.exe -NoProfile -ExecutionPolicy Bypass -File (Join-Path $InstallDir "start-hidden.ps1")

    if (-not $SkipAutoStart) {
        Write-Host "[5/5] Registering logon auto-start task (XingXianMusicServer)..." -ForegroundColor Yellow
        try {
            $action = New-ScheduledTaskAction -Execute "powershell.exe" -Argument "-NoProfile -WindowStyle Hidden -ExecutionPolicy Bypass -File `"$(Join-Path $InstallDir 'start-hidden.ps1')`""
            $trigger = New-ScheduledTaskTrigger -AtLogOn
            $settings = New-ScheduledTaskSettingsSet -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries -StartWhenAvailable
            Register-ScheduledTask -TaskName "XingXianMusicServer" -Action $action -Trigger $trigger -Settings $settings -Force | Out-Null
            Write-Host "  Auto-start registered." -ForegroundColor Green
        } catch {
            Write-Host "  Skipped Task Scheduler (run start-hidden.ps1 manually if needed)." -ForegroundColor DarkYellow
        }
    }

    Remove-Item -Recurse -Force $tmpDir -ErrorAction SilentlyContinue

    $ok = $false
    for ($i = 0; $i -lt 8; $i++) {
        Start-Sleep -Seconds 1
        try {
            $resp = Invoke-WebRequest -Uri "http://127.0.0.1:${LocalNavidromePort}/ping" -UseBasicParsing -TimeoutSec 2
            if ($resp.StatusCode -eq 200) { $ok = $true; break }
        } catch {}
    }

    $ndProc = Get-Process -Name "navidrome" -ErrorAction SilentlyContinue
    $frpProc = Get-Process -Name "frpc" -ErrorAction SilentlyContinue

    Write-Host ""
    if ($ok) {
        Write-Host "============================================================" -ForegroundColor Green
        Write-Host "  SUCCESS! Navidrome is running at http://127.0.0.1:${LocalNavidromePort}" -ForegroundColor Green
        Write-Host "  frpc process: $(if ($frpProc) { 'Running' } else { 'Stopped (check logs\frpc.log)' })" -ForegroundColor Green
        Write-Host "============================================================" -ForegroundColor Green
        Write-Host "Install Dir : $InstallDir"
        Write-Host "Stop Script : $(Join-Path $InstallDir 'stop.bat')"
        Write-Host ""
        Write-Host "Next Steps:" -ForegroundColor Cyan
        Write-Host "  1. Open http://127.0.0.1:${LocalNavidromePort} in browser to create your admin username & password."
        Write-Host "  2. In XingXian App -> Settings -> Remote Library -> Add Navidrome:"
        Write-Host "     URL: http://${VpsHost}:${RemoteMusicPort}"
        Write-Host "     Username & Password: the account created in step 1."
        Write-Host "============================================================" -ForegroundColor Green
    } else {
        Write-Host "============================================================" -ForegroundColor Red
        Write-Host "  WARNING: Navidrome did not respond on http://127.0.0.1:${LocalNavidromePort}" -ForegroundColor Red
        Write-Host "  Navidrome: $(if ($ndProc) { 'Running' } else { 'Exited' }) | frpc: $(if ($frpProc) { 'Running' } else { 'Exited' })" -ForegroundColor Red
        Write-Host "============================================================" -ForegroundColor Red
        foreach ($lf in @("logs\navidrome.log", "logs\navidrome.err.log", "logs\frpc.log", "logs\frpc.err.log")) {
            $full = Join-Path $InstallDir $lf
            if ((Test-Path $full) -and ((Get-Item $full).Length -gt 0)) {
                Write-Host "--- $lf ---" -ForegroundColor Yellow
                Get-Content $full -Tail 20
            }
        }
    }
}

# Only auto-invoke interactively if executed directly as a local .ps1 script file (not via irm | iex)
if ($PSCommandPath -and $MyInvocation.InvocationName -ne '.') {
    Install-XingXianPC
}
