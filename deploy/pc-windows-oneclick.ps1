<#
.SYNOPSIS
    星弦 (XingXian) — Windows 音乐电脑一键部署脚本 (Navidrome + frpc)
.DESCRIPTION
    在存有本地音乐文件夹的 Windows 电脑上，一键下载配置 Navidrome 音乐服务器与 frpc 加密转发客户端，
    以无 BOM UTF-8 写入 TOML 配置，原生后台静默启动并可选注册开机自启，自动验证端口健康并打印排障日志。
#>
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
    Write-Host "  星弦 Windows 音乐电脑一键部署 (Navidrome + FRP)" -ForegroundColor Cyan
    Write-Host "============================================================" -ForegroundColor Cyan

    if (-not $InstallDir) {
        $InstallDir = if (Test-Path "D:\") { "D:\XingXian-Server" } else { Join-Path $env:LOCALAPPDATA "XingXian-Server" }
    }

    if (-not $MusicFolder) {
        $MusicFolder = Read-Host "请输入本地音乐文件夹路径 (例如 D:\Music)"
    }
    $MusicFolder = $MusicFolder.Trim().Trim('"')
    if (-not (Test-Path $MusicFolder)) {
        throw "找不到音乐目录: $MusicFolder，请确认路径存在后重试。"
    }

    if (-not $VpsHost) {
        $VpsHost = (Read-Host "请输入云服务器公网 IP 或域名").Trim()
    }
    if (-not $Token) {
        $Token = (Read-Host "请输入云服务器部署脚本输出的通信 Token").Trim()
    }
    if (-not $VpsHost -or -not $Token) {
        throw "云服务器地址 (VpsHost) 与通信密钥 (Token) 不能为空。"
    }

    if ($MirrorPrefix -and -not $MirrorPrefix.EndsWith("/")) {
        $MirrorPrefix = "$MirrorPrefix/"
    }

    $dataDir = Join-Path $InstallDir "data"
    $logDir  = Join-Path $InstallDir "logs"
    $tmpDir  = Join-Path $InstallDir "tmp"
    New-Item -ItemType Directory -Force -Path $InstallDir, $dataDir, $logDir, $tmpDir | Out-Null

    # 停止旧进程以便覆盖更新
    Get-Process -Name "navidrome", "frpc" -ErrorAction SilentlyContinue | Stop-Process -Force -ErrorAction SilentlyContinue
    Start-Sleep -Milliseconds 500

    $ndZip = Join-Path $tmpDir "navidrome_${NavidromeVersion}_windows_amd64.zip"
    $ndUrl = "${MirrorPrefix}https://github.com/navidrome/navidrome/releases/download/v${NavidromeVersion}/navidrome_${NavidromeVersion}_windows_amd64.zip"

    $frpZip = Join-Path $tmpDir "frp_${FrpVersion}_windows_amd64.zip"
    $frpUrl = "${MirrorPrefix}https://github.com/fatedier/frp/releases/download/v${FrpVersion}/frp_${FrpVersion}_windows_amd64.zip"

    [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12

    Write-Host "[1/5] 下载 Navidrome v${NavidromeVersion}..." -ForegroundColor Yellow
    if (-not (Test-Path (Join-Path $InstallDir "navidrome.exe"))) {
        Invoke-WebRequest -Uri $ndUrl -OutFile $ndZip -UseBasicParsing
        Expand-Archive -Path $ndZip -DestinationPath (Join-Path $tmpDir "nd") -Force
        $ndExe = Get-ChildItem -Path (Join-Path $tmpDir "nd") -Recurse -Filter "navidrome.exe" | Select-Object -First 1
        Copy-Item $ndExe.FullName (Join-Path $InstallDir "navidrome.exe") -Force
    }

    Write-Host "[2/5] 下载 frpc v${FrpVersion}..." -ForegroundColor Yellow
    if (-not (Test-Path (Join-Path $InstallDir "frpc.exe"))) {
        Invoke-WebRequest -Uri $frpUrl -OutFile $frpZip -UseBasicParsing
        Expand-Archive -Path $frpZip -DestinationPath (Join-Path $tmpDir "frp") -Force
        $frpExe = Get-ChildItem -Path (Join-Path $tmpDir "frp") -Recurse -Filter "frpc.exe" | Select-Object -First 1
        Copy-Item $frpExe.FullName (Join-Path $InstallDir "frpc.exe") -Force
    }

    Write-Host "[3/5] 生成无 BOM 配置文件 (navidrome.toml & frpc.toml)..." -ForegroundColor Yellow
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

    # 原生 PowerShell 后台静默启动器（不依赖可能被 Win11 禁用的 VBScript）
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

    Write-Host "[4/5] 启动 Navidrome 与 frpc 后台服务..." -ForegroundColor Yellow
    & powershell.exe -NoProfile -ExecutionPolicy Bypass -File (Join-Path $InstallDir "start-hidden.ps1")

    if (-not $SkipAutoStart) {
        Write-Host "[5/5] 注册登录自启任务 (XingXianMusicServer)..." -ForegroundColor Yellow
        try {
            $action = New-ScheduledTaskAction -Execute "powershell.exe" -Argument "-NoProfile -WindowStyle Hidden -ExecutionPolicy Bypass -File `"$(Join-Path $InstallDir 'start-hidden.ps1')`""
            $trigger = New-ScheduledTaskTrigger -AtLogOn
            $settings = New-ScheduledTaskSettingsSet -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries -StartWhenAvailable
            Register-ScheduledTask -TaskName "XingXianMusicServer" -Action $action -Trigger $trigger -Settings $settings -Force | Out-Null
            Write-Host "  已开启登录自启。" -ForegroundColor Green
        } catch {
            Write-Host "  自动注册计划任务受限（可手动开机运行 start-hidden.ps1）。" -ForegroundColor DarkYellow
        }
    }

    Remove-Item -Recurse -Force $tmpDir -ErrorAction SilentlyContinue

    # 轮询健康检查最多 8 秒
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
        Write-Host "  部署成功！Navidrome 已监听 http://127.0.0.1:${LocalNavidromePort}" -ForegroundColor Green
        Write-Host "  frpc 进程状态: $(if ($frpProc) { '运行中' } else { '未运行，请查看 logs\frpc.log' })" -ForegroundColor Green
        Write-Host "============================================================" -ForegroundColor Green
        Write-Host "安装目录      : $InstallDir"
        Write-Host "停止服务      : 双击 $(Join-Path $InstallDir 'stop.bat')"
        Write-Host ""
        Write-Host "最后两步即可手机外网听歌：" -ForegroundColor Cyan
        Write-Host "  1. 在本机浏览器打开 http://127.0.0.1:${LocalNavidromePort} 创建你的管理员账号和密码；"
        Write-Host "  2. 手机打开「星弦 → 我的 → 设置 → 远程曲库 → 添加服务器」："
        Write-Host "     - 类型选择：Navidrome"
        Write-Host "     - 服务器地址：http://${VpsHost}:${RemoteMusicPort}（如有域名 HTTPS 填 https://你的域名）"
        Write-Host "     - 账号密码填第 1 步创建的即可！"
        Write-Host "============================================================" -ForegroundColor Green
    } else {
        Write-Host "============================================================" -ForegroundColor Red
        Write-Host "  警告：Navidrome 未能在 127.0.0.1:${LocalNavidromePort} 启动！" -ForegroundColor Red
        Write-Host "  Navidrome 进程: $(if ($ndProc) { '存在' } else { '已退出' }) | frpc 进程: $(if ($frpProc) { '运行中' } else { '已退出' })" -ForegroundColor Red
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

if ($MyInvocation.InvocationName -ne '.') {
    if ($VpsHost -or $MusicFolder -or $PSCommandPath) {
        Install-XingXianPC -MusicFolder $MusicFolder -VpsHost $VpsHost -Token $Token -VpsPort $VpsPort -RemoteMusicPort $RemoteMusicPort -LocalNavidromePort $LocalNavidromePort -InstallDir $InstallDir -MirrorPrefix $MirrorPrefix -SkipAutoStart:$SkipAutoStart
    }
}
