<#
.SYNOPSIS
    星弦 (XingXian) — Windows 音乐电脑一键部署脚本 (Navidrome + frpc)
.DESCRIPTION
    在存有本地音乐文件夹的 Windows 电脑上，一键下载配置 Navidrome 音乐服务器与 frpc 加密转发客户端，
    自动启动后台运行，并可选注册开机自启任务，部署完成后直接在手机「星弦 → 我的 → 设置 → 远程曲库」连接。
.EXAMPLE
    # 直接本地运行交互式引导：
    .\pc-windows-oneclick.ps1

    # 或传入云服务器参数一步到位：
    .\pc-windows-oneclick.ps1 -MusicFolder "D:\Music" -VpsHost "1.2.3.4" -Token "你的Token"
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

    Write-Host "[3/5] 生成配置文件 (navidrome.toml & frpc.toml)..." -ForegroundColor Yellow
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
    Set-Content -Path (Join-Path $InstallDir "navidrome.toml") -Value $ndConfig -Encoding UTF8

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
    Set-Content -Path (Join-Path $InstallDir "frpc.toml") -Value $frpcConfig -Encoding UTF8

    # 静默后台启动与停止脚本
    $startVbs = @"
Set WshShell = CreateObject("WScript.Shell")
WshShell.CurrentDirectory = "$InstallDir"
WshShell.Run "cmd /c navidrome.exe --configfile navidrome.toml >> logs\navidrome.log 2>&1", 0, False
WshShell.Run "cmd /c frpc.exe -c frpc.toml >> logs\frpc.log 2>&1", 0, False
"@
    Set-Content -Path (Join-Path $InstallDir "start-silent.vbs") -Value $startVbs -Encoding ASCII

    $stopBat = @"
@echo off
taskkill /F /IM navidrome.exe >nul 2>&1
taskkill /F /IM frpc.exe >nul 2>&1
echo 已停止星弦远程音乐服务。
"@
    Set-Content -Path (Join-Path $InstallDir "stop.bat") -Value $stopBat -Encoding ASCII

    Write-Host "[4/5] 启动后台服务..." -ForegroundColor Yellow
    Start-Process -FilePath "wscript.exe" -ArgumentList "`"$(Join-Path $InstallDir 'start-silent.vbs')`""

    if (-not $SkipAutoStart) {
        Write-Host "[5/5] 注册开机登录自动启动 (计划任务 XingXianMusicServer)..." -ForegroundColor Yellow
        try {
            $action = New-ScheduledTaskAction -Execute "wscript.exe" -Argument "`"$(Join-Path $InstallDir 'start-silent.vbs')`""
            $trigger = New-ScheduledTaskTrigger -AtLogOn
            $settings = New-ScheduledTaskSettingsSet -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries -StartWhenAvailable
            Register-ScheduledTask -TaskName "XingXianMusicServer" -Action $action -Trigger $trigger -Settings $settings -Force | Out-Null
            Write-Host "  已开启登录自启（如需取消可在任务计划程序中删除 XingXianMusicServer）。" -ForegroundColor Green
        } catch {
            Write-Host "  自动注册开机启动未成功（可手动把 start-silent.vbs 放入启动文件夹 shell:startup）。" -ForegroundColor DarkYellow
        }
    }

    Remove-Item -Recurse -Force $tmpDir -ErrorAction SilentlyContinue

    Start-Sleep -Seconds 2
    $ok = $false
    try {
        $resp = Invoke-WebRequest -Uri "http://127.0.0.1:${LocalNavidromePort}/ping" -UseBasicParsing -TimeoutSec 5
        if ($resp.StatusCode -eq 200) { $ok = $true }
    } catch {}

    Write-Host ""
    Write-Host "============================================================" -ForegroundColor Green
    Write-Host "  部署完成！本地 Navidrome 状态: $(if ($ok) { '运行正常' } else { '启动中，请稍候 5 秒' })" -ForegroundColor Green
    Write-Host "============================================================" -ForegroundColor Green
    Write-Host "安装目录      : $InstallDir"
    Write-Host "停止服务      : 双击 $(Join-Path $InstallDir 'stop.bat')"
    Write-Host "日志目录      : $logDir"
    Write-Host ""
    Write-Host "最后两步即可手机外网听歌：" -ForegroundColor Cyan
    Write-Host "  1. 在本机浏览器打开 http://127.0.0.1:${LocalNavidromePort} 创建你的管理员账号和密码（Navidrome 会自动扫描 $MusicFolder）；"
    Write-Host "  2. 手机打开「星弦 → 我的 → 设置 → 远程曲库 → 添加服务器」："
    Write-Host "     - 类型选择：Navidrome"
    Write-Host "     - 服务器地址：http://${VpsHost}:${RemoteMusicPort}（若云服务器已配域名 HTTPS 则填 https://你的域名）"
    Write-Host "     - 填写第 1 步创建的账号与密码 -> 保存即可！"
    Write-Host "============================================================" -ForegroundColor Green
}

# 直接执行脚本文件时自动运行；被 irm | iex 导入时等待显式调用 Install-XingXianPC
if ($MyInvocation.InvocationName -ne '.') {
    if ($VpsHost -or $MusicFolder -or $PSCommandPath) {
        Install-XingXianPC -MusicFolder $MusicFolder -VpsHost $VpsHost -Token $Token -VpsPort $VpsPort -RemoteMusicPort $RemoteMusicPort -LocalNavidromePort $LocalNavidromePort -InstallDir $InstallDir -MirrorPrefix $MirrorPrefix -SkipAutoStart:$SkipAutoStart
    }
}
