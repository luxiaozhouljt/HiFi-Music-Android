# StarChord Windows Music Server One-Click Installer (Navidrome + FFmpeg + frpc)
# Usage 1 (remote): irm 'https://.../pc-windows-oneclick.ps1' | iex; Install-StarChordPC -VpsHost 'IP' -Token 'TOKEN'
# Usage 2 (local) : powershell -ExecutionPolicy Bypass -File .\pc-windows-oneclick.ps1

function Write-Utf8NoBom {
    param([string]$Path, [string]$Content)
    $utf8NoBom = New-Object System.Text.UTF8Encoding($false)
    [System.IO.File]::WriteAllText($Path, $Content, $utf8NoBom)
}

function Resolve-LocalFfmpegBin {
    param([string]$ExplicitDir = "")

    if ($ExplicitDir) {
        $trimmed = $ExplicitDir.Trim().Trim('"')
        $candidates = @($trimmed, (Join-Path $trimmed "bin"))
        foreach ($dir in $candidates) {
            if (Test-Path (Join-Path $dir "ffmpeg.exe")) {
                return $dir
            }
        }
        throw "ffmpeg.exe not found in -FfmpegDir: $ExplicitDir"
    }

    $cmd = Get-Command "ffmpeg.exe" -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($cmd -and $cmd.Source -and (Test-Path $cmd.Source)) {
        return (Split-Path -Parent $cmd.Source)
    }

    $fallbackDirs = @(
        "D:\Music\tools\ffmpeg\bin",
        "D:\tools\ffmpeg\bin",
        "C:\ffmpeg\bin"
    )
    foreach ($dir in $fallbackDirs) {
        if (Test-Path (Join-Path $dir "ffmpeg.exe")) {
            return $dir
        }
    }
    return $null
}

function Install-StarChordPC {
    param(
        [string]$MusicFolder = "",
        [string]$VpsHost = "",
        [string]$Token = "",
        [int]$VpsPort = 7000,
        [int]$RemoteMusicPort = 4533,
        [int]$LocalNavidromePort = 4533,
        [string]$InstallDir = "",
        [string]$FfmpegDir = "",
        [string]$MirrorPrefix = "",
        [switch]$SkipAutoStart
    )

    $ErrorActionPreference = "Stop"
    $NavidromeVersion = "0.66.0"
    $FrpVersion = "0.72.1"
    $FfmpegVersion = "9.1"

    Write-Host "============================================================" -ForegroundColor Cyan
    Write-Host "  StarChord Windows Music Server Installer (Navidrome+FFmpeg)" -ForegroundColor Cyan
    Write-Host "============================================================" -ForegroundColor Cyan

    if (-not $InstallDir) {
        $InstallDir = if (Test-Path "D:\") { "D:\StarChord-Server" } else { Join-Path $env:LOCALAPPDATA "StarChord-Server" }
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

    $dataDir      = Join-Path $InstallDir "data"
    $logDir       = Join-Path $InstallDir "logs"
    $tmpDir       = Join-Path $InstallDir "tmp"
    $ffmpegBinDir = Join-Path $InstallDir "ffmpeg\bin"
    New-Item -ItemType Directory -Force -Path $InstallDir, $dataDir, $logDir, $tmpDir, $ffmpegBinDir | Out-Null

    Get-Process -Name "navidrome", "frpc" -ErrorAction SilentlyContinue | Stop-Process -Force -ErrorAction SilentlyContinue
    Start-Sleep -Milliseconds 500

    $ndZip  = Join-Path $tmpDir "navidrome_${NavidromeVersion}_windows_amd64.zip"
    $ndUrl  = "${MirrorPrefix}https://github.com/navidrome/navidrome/releases/download/v${NavidromeVersion}/navidrome_${NavidromeVersion}_windows_amd64.zip"

    $frpZip = Join-Path $tmpDir "frp_${FrpVersion}_windows_amd64.zip"
    $frpUrl = "${MirrorPrefix}https://github.com/fatedier/frp/releases/download/v${FrpVersion}/frp_${FrpVersion}_windows_amd64.zip"

    $ffZip  = Join-Path $tmpDir "ffmpeg-${FfmpegVersion}-essentials_build.zip"
    $ffUrl  = "${MirrorPrefix}https://github.com/GyanD/codexffmpeg/releases/download/${FfmpegVersion}/ffmpeg-${FfmpegVersion}-essentials_build.zip"

    [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12

    Write-Host "[1/6] Preparing Navidrome v${NavidromeVersion}..." -ForegroundColor Yellow
    if (-not (Test-Path (Join-Path $InstallDir "navidrome.exe"))) {
        Invoke-WebRequest -Uri $ndUrl -OutFile $ndZip -UseBasicParsing
        Expand-Archive -Path $ndZip -DestinationPath (Join-Path $tmpDir "nd") -Force
        $ndExe = Get-ChildItem -Path (Join-Path $tmpDir "nd") -Recurse -Filter "navidrome.exe" | Select-Object -First 1
        Copy-Item $ndExe.FullName (Join-Path $InstallDir "navidrome.exe") -Force
    }

    Write-Host "[2/6] Preparing frpc v${FrpVersion}..." -ForegroundColor Yellow
    if (-not (Test-Path (Join-Path $InstallDir "frpc.exe"))) {
        Invoke-WebRequest -Uri $frpUrl -OutFile $frpZip -UseBasicParsing
        Expand-Archive -Path $frpZip -DestinationPath (Join-Path $tmpDir "frp") -Force
        $frpExe = Get-ChildItem -Path (Join-Path $tmpDir "frp") -Recurse -Filter "frpc.exe" | Select-Object -First 1
        Copy-Item $frpExe.FullName (Join-Path $InstallDir "frpc.exe") -Force
    }

    Write-Host "[3/6] Preparing FFmpeg (on-demand transcoding for 320/192/128 kbps)..." -ForegroundColor Yellow
    $installedFfmpegExe  = Join-Path $ffmpegBinDir "ffmpeg.exe"
    $installedFfprobeExe = Join-Path $ffmpegBinDir "ffprobe.exe"
    if ($FfmpegDir -or -not (Test-Path $installedFfmpegExe)) {
        $localFfmpegBin = Resolve-LocalFfmpegBin -ExplicitDir $FfmpegDir
        if ($localFfmpegBin) {
            Write-Host "  Copying local FFmpeg from $localFfmpegBin ..." -ForegroundColor Gray
            Copy-Item (Join-Path $localFfmpegBin "ffmpeg.exe") $installedFfmpegExe -Force
            $srcProbe = Join-Path $localFfmpegBin "ffprobe.exe"
            if (Test-Path $srcProbe) {
                Copy-Item $srcProbe $installedFfprobeExe -Force
            }
        } else {
            Write-Host "  Local FFmpeg not found; downloading static FFmpeg v${FfmpegVersion} essentials..." -ForegroundColor Gray
            Invoke-WebRequest -Uri $ffUrl -OutFile $ffZip -UseBasicParsing
            $ffExtractDir = Join-Path $tmpDir "ffmpeg"
            Expand-Archive -Path $ffZip -DestinationPath $ffExtractDir -Force
            $ffExe = Get-ChildItem -Path $ffExtractDir -Recurse -Filter "ffmpeg.exe" | Select-Object -First 1
            if (-not $ffExe) {
                throw "Downloaded FFmpeg archive did not contain ffmpeg.exe."
            }
            Copy-Item $ffExe.FullName $installedFfmpegExe -Force
            $fpExe = Get-ChildItem -Path $ffExtractDir -Recurse -Filter "ffprobe.exe" | Select-Object -First 1
            if ($fpExe) {
                Copy-Item $fpExe.FullName $installedFfprobeExe -Force
            }
        }
    } else {
        Write-Host "  Reusing existing FFmpeg at $installedFfmpegExe" -ForegroundColor Gray
    }

    Write-Host "[4/6] Writing UTF-8 (no BOM) navidrome.toml & frpc.toml..." -ForegroundColor Yellow
    $musicTomlPath  = $MusicFolder -replace '\\', '/'
    $dataTomlPath   = $dataDir -replace '\\', '/'
    $ffmpegTomlPath = $installedFfmpegExe -replace '\\', '/'

    $ndConfig = @"
MusicFolder = "$musicTomlPath"
DataFolder = "$dataTomlPath"
Address = "127.0.0.1"
Port = $LocalNavidromePort
ScanSchedule = "@every 10m"
LogLevel = "info"
EnableSharing = false
EnableTranscodingConfig = true
FFmpegPath = "$ffmpegTomlPath"
TranscodingCacheSize = "100MB"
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
name = "starchord-navidrome"
type = "tcp"
localIP = "127.0.0.1"
localPort = $LocalNavidromePort
remotePort = $RemoteMusicPort
"@
    Write-Utf8NoBom -Path (Join-Path $InstallDir "frpc.toml") -Content $frpcConfig

    $startPs1 = @"
`$ErrorActionPreference = 'SilentlyContinue'
`$dir = '$InstallDir'
`$ffmpegBin = Join-Path `$dir 'ffmpeg\bin'
if (Test-Path `$ffmpegBin) {
    `$env:PATH = "`$ffmpegBin;`$env:PATH"
}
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
echo Stopped StarChord Music Server.
"@
    Write-Utf8NoBom -Path (Join-Path $InstallDir "stop.bat") -Content $stopBat

    Write-Host "[5/6] Starting Navidrome & frpc in background..." -ForegroundColor Yellow
    & powershell.exe -NoProfile -ExecutionPolicy Bypass -File (Join-Path $InstallDir "start-hidden.ps1")

    if (-not $SkipAutoStart) {
        Write-Host "[6/6] Registering logon auto-start task (StarChordMusicServer)..." -ForegroundColor Yellow
        try {
            $action = New-ScheduledTaskAction -Execute "powershell.exe" -Argument "-NoProfile -WindowStyle Hidden -ExecutionPolicy Bypass -File `"$(Join-Path $InstallDir 'start-hidden.ps1')`""
            $trigger = New-ScheduledTaskTrigger -AtLogOn
            $settings = New-ScheduledTaskSettingsSet -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries -StartWhenAvailable
            Register-ScheduledTask -TaskName "StarChordMusicServer" -Action $action -Trigger $trigger -Settings $settings -Force | Out-Null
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
        Write-Host "  FFmpeg : Ready ($installedFfmpegExe)" -ForegroundColor Green
        Write-Host "  frpc   : $(if ($frpProc) { 'Running' } else { 'Stopped (check logs\frpc.log)' })" -ForegroundColor Green
        Write-Host "============================================================" -ForegroundColor Green
        Write-Host "Install Dir : $InstallDir"
        Write-Host "Stop Script : $(Join-Path $InstallDir 'stop.bat')"
        Write-Host ""
        Write-Host "Next Steps:" -ForegroundColor Cyan
        Write-Host "  1. Open http://127.0.0.1:${LocalNavidromePort} in browser to create your admin username & password."
        Write-Host "  2. In StarChord App -> Settings -> Remote Library -> Add Navidrome:"
        Write-Host "     URL: http://${VpsHost}:${RemoteMusicPort}"
        Write-Host "     Username & Password: the account created in step 1."
        Write-Host "  3. Raw quality streams original files directly; 320/192/128 kbps transcode on demand via FFmpeg (cache capped at 100MB)."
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

Set-Alias -Name Install-XingXianPC -Value Install-StarChordPC -Scope Global -ErrorAction SilentlyContinue

# Only auto-invoke interactively if executed directly as a local .ps1 script file (not via irm | iex)
if ($PSCommandPath -and $MyInvocation.InvocationName -ne '.') {
    Install-StarChordPC
}
