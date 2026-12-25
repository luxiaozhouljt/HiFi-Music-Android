<div align="center">

<img src="docs/starchord-icon.svg" width="96" height="96" alt="StarChord · 星弦" />

# StarChord · 星弦

**免费、无广告、暗黑黑胶沉浸风的 Android 原生音乐播放器**

播放本机无损曲库 · 直连 Navidrome / OpenSubsonic / WebDAV · 独立音质离线缓存

[![Build & Release](https://github.com/luxiaozhouljt/StarChord/actions/workflows/build-android.yml/badge.svg)](https://github.com/luxiaozhouljt/StarChord/actions/workflows/build-android.yml)
[![Release](https://img.shields.io/github/v/release/luxiaozhouljt/StarChord?color=9747D5&label=Release)](https://github.com/luxiaozhouljt/StarChord/releases/latest)
[![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-77E5B5)](https://github.com/luxiaozhouljt/StarChord/releases/latest)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.5%20%C2%B7%20Compose%20%C2%B7%20Media3-DFB5FF)](#工程架构与技术栈)
[![License](https://img.shields.io/github/license/luxiaozhouljt/StarChord?color=FE98D7)](LICENSE)

[下载最新 APK](https://github.com/luxiaozhouljt/StarChord/releases/latest) · [远程曲库一键部署](deploy/README.md) · [工程架构](#工程架构与技术栈) · [开源许可](LICENSE)

</div>

---

## 核心特性

### 沉浸界面与交互
- **统一暗黑黑胶视觉**：暖炭黑基底 (`#202022`) + 薰衣草紫/玫瑰粉/暖橙点缀 + 奶白圆角曲目卡片 (`#FEFDFF`) 与衬线标题，冷启动无白屏闪烁，零广告、零弹窗、零强制登录。
- **紧凑高密度发现页**：顶部快捷搜索（支持歌名/歌手/专辑/音质格式/目录多词检索）、「随心听」智能避重漫游、「精选专辑」翻页卡片、横滑「常听歌手」圆头像与一屏完整呈现的「今日推荐」（每日按不同歌手挑 3 首近期未播好歌，支持「换一批」）。
- **播放页**：大尺寸旋转黑胶唱片（**点击封面**或**左滑**切换歌词页，**唱片区下拉**收起播放器）；顶栏音质胶囊一键查看真实解码参数与切音质；歌名左对齐配「我喜欢」与「加入歌单」；底部轻盈 4 工具（均衡器 / 倍速 / 定时 / 离线缓存）。
- **单行胶囊三键迷你播控条 + 经典通栏底栏**：柔和胶囊收纳「上一首 / 播放暂停 / 下一首」，长歌名不拥挤，下方搭配极简暗色通栏导航（发现 / 我的），主次分明。
- **我的页与曲库**：「全部曲库」内置「歌曲 / 专辑 / 歌手 / 目录」4 枚直达胶囊，右上角醒目「同步」按钮一键刷新本机与远程曲库；「我喜欢」「离线存储」「最近播放」与自建/导入（M3U / M3U8 / JSON）歌单统一体验。

### 播放引擎、声学工具与歌词
- **AndroidX Media3 真后台播放**：`MediaSessionService` + `ExoPlayer`，完整支持锁屏/通知栏媒体卡片、来电与导航音频焦点、耳机/蓝牙断开自动暂停、线控切歌、无缝切歌与断点状态持久化。
- **实时生效声学工具**：硬件 `AudioFX` 多频段均衡器与预设、硬件低音增强、PCM 零权限左右声道平衡、0.5×–2.0× 倍速播放、倒计时/播完本首停止睡眠定时。
- **双语 LRC 歌词同步**：兼容 UTF-8 BOM / GBK、单行多时间戳、同时间戳双语翻译合并；支持内嵌/同目录 `.lrc`、OpenSubsonic 同步歌词与手动导入，滑动预览定位并点击跳转。

### 远程曲库与可控离线缓存
- **多协议曲库**：原生适配 **Navidrome / OpenSubsonic**（分页全量同步、收藏双向同步、在线同步歌词）与 **WebDAV**（`PROPFIND` 递归扫描、封面与同名 `.lrc` 匹配），支持本机 `MediaStore` 扫库与短音频/目录过滤。
- **独立网络与转码音质**：各远程服务器独立保存 Wi-Fi / 移动网络音质偏好（`原始音质 / 320k / 192k / 128k`）；服务端未启用转码时可一键单首试播或记住始终用原始音质。
- **可控离线缓存**：日常在线听歌**绝不静默偷跑缓存**；主动点击单曲或整张专辑缓存时，通知栏与「离线与存储」实时展示下载进度；支持**独立设置离线缓存音质（原始音质 / 320k / 192k / 128k）**，重缓存时自动清理旧码率副本，并可单独清理封面缓存。

---

## 手机外网连接家里电脑曲库（一键部署）

仓库内置 **轻量云服务器 (`frps`) + Windows 电脑 (`Navidrome + FFmpeg + frpc`)** 一键脚本，手机在外面无需开 VPN 即可直连电脑曲库：选择「原始音质」直出原档，选择 `320 / 192 / 128 kbps` 时由 Navidrome 调用内置 FFmpeg 按需实时转码（缓存上限 100 MB，不额外占用整库空间）。

完整说明与端口配置请查阅 **[deploy/README.md](deploy/README.md)**。

```bash
# 1) 在云服务器（Ubuntu/Debian）一键部署 FRP 转发服务端
curl -fsSL https://gh-proxy.com/https://raw.githubusercontent.com/luxiaozhouljt/StarChord/main/deploy/vps-oneclick.sh -o vps-oneclick.sh && sudo bash vps-oneclick.sh --mirror https://gh-proxy.com/
```

运行完成后，复制其输出的 PowerShell 命令在存音乐的 Windows 电脑上执行，即可自动装好 `Navidrome + FFmpeg + frpc` 并注册开机静默自启（也支持 `-FfmpegDir` 指定本机已有 FFmpeg 目录）。

> 如已有内网穿透或 [Tailscale](https://tailscale.com/) 组网，直接在「星弦 → 我的 → 设置 → 远程曲库」添加 `http://<主机IP>:4533` 即可。

---

## 工程架构与技术栈

```text
StarChord/
├── core-music/                 # 纯 Kotlin/JVM 核心逻辑与单元测试模块 (com.starchord.app.core)
│   ├── model/                  # Track 复合稳定键、真实音质分级、专辑/歌手分组、远程配置
│   ├── remote/                 # SubsonicProtocol (MD5 鉴权/按需转码/歌词) & WebDavProtocol
│   ├── lyrics/                 # LrcParser (UTF-8 BOM / GBK / 多时间戳 / 双语合并 / 二分查找)
│   ├── playlist/               # M3U / M3U8 / JSON 解析与导入
│   ├── queue/                  # 播放队列状态机（顺序 / 循环 / 单曲 / Fisher-Yates 洗牌 / 插播 / 拖拽）
│   └── library/                # 高音质优先去重、过滤、多字段搜索、今日推荐、RequestSequenceGuard
├── app/                        # Android 原生应用 (com.starchord.app, minSdk 26 / targetSdk 35)
│   ├── data/                   # AtomicFile 拆分原子持久化、MediaStore 扫库、远程客户端
│   ├── player/                 # MediaSessionService、声道平衡处理器、SimpleCache、AudioFX EQ、流恢复
│   ├── viewmodel/              # 状态与高频进度流解耦、单向不可变 StateFlow、离线缓存任务管理
│   └── ui/                     # Jetpack Compose Material 3 深色黑胶界面
├── deploy/                     # 云服务器与 Windows 电脑远程曲库一键部署脚本 & Docker Compose
├── releases/                   # 各版本更新日志
└── .github/workflows/
    └── build-android.yml       # 自动单测 -> Android Lint -> 固定密钥签名 APK -> SHA-256 -> Release
```

| 组件 | 版本 | 开源协议 |
| :--- | :--- | :--- |
| AndroidX Media3 (`exoplayer`, `session`, `datasource-okhttp`, `database`) | `1.11.2` | Apache-2.0 |
| Jetpack Compose BOM / Material 3 | `2026.12.00` | Apache-2.0 |
| Coil 3 / SplashScreen / OkHttp | `3.7.0` / `1.2.0` / `5.5.1` | Apache-2.0 |
| Kotlin / AGP / Gradle | `2.5.0` / `9.5.3` / `9.6.0` | Apache-2.0 |

---

## 下载安装与本地构建

### 真机安装
1. 前往 **[GitHub Releases](https://github.com/luxiaozhouljt/StarChord/releases/latest)** 下载最新的 `StarChord-*-release.apk` 与 `.sha256` 校验文件；
2. 核对 SHA-256 一致后，在 Android 8.0 及以上设备直接安装（包名 `com.starchord.app`，中文系统显示「星弦」、英文系统显示「StarChord」）。

### 本地测试与构建
```bash
# 运行纯 Kotlin/JVM 核心单元测试
./gradlew :core-music:test

# 运行 Android Lint 与 Debug 测试包构建（包名 com.starchord.app.debug，可与正式版共存）
./gradlew :app:lintRelease :app:assembleDebug
```

---

## 开源协议

本项目基于 [MIT License](LICENSE) 开源。
