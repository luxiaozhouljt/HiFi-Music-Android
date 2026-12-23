# 星弦 (`HiFi-Music-Android`) v4.0.0

一款免费、无广告、纯净极简暗黑 Hi-Fi 风格的 Android 原生音乐播放器。原生支持 **本机无损曲库** 与 **电脑远程曲库直连（Navidrome / OpenSubsonic & WebDAV）**，支持 Wi-Fi 原码无损直出、移动网络自适应码率转码与整张专辑离线缓存。

---

## 一、核心体验（v3.0 极简双栏重构）

1. **极简双栏导航，界面克制纯粹**
   - **「发现」**：顶部直接集成胶囊搜索框（支持歌名/歌手/专辑/音质标签实时防串数据搜索），下方呈现继续聆听、最近播放与 2 列黑胶封套专辑墙；
   - **「我的」**：2×2 清晰入口（全部曲库 / 我喜欢的 / 最近播放 / 离线缓存）、自建与导入歌单（M3U / M3U8 / JSON）以及「设置」统一入口；
   - **「设置」**：集中管理远程曲库、本机扫描与短音频/目录过滤、通知栏播控权限、硬件均衡器、睡眠定时、播放倍速、缓存清理与关于/开源协议，无冗余重复项。

2. **Midnight Echo 午夜星紫蓝视觉与沉浸播控**
   - 深邃午夜靛蓝 `#0B0D18` + 星紫电光蓝 (`#8B5CF6` → `#38BDF8`) 玻璃光晕体系，启动页与桌面图标同步重绘；
   - **环形发光轨道唱片播放页**：旋转圆形专辑封面 + 发光星紫电光蓝轨道进度环 + 零权限实时动态声波条 + 发光中心播放球 + 底部毛玻璃胶囊快捷键（歌单 / 歌词 / 音效 / 缓存实时状态），支持播放模式切换顶层轻提示；
   - **竖向滑杆 `EQ Studio`**：原生硬件均衡器竖向发光推子 + 音效预设 + 真实硬件低音增强（`BassBoost`）；
   - 完整 Media3 前台播放服务（`MediaSessionService`），支持锁屏与通知栏播控、音频焦点管理、拔耳机/断蓝牙自动暂停、队列排序与断点续播。

3. **电脑本地音乐库外网播放（支持万级曲库全量同步）**
   - **Navidrome / OpenSubsonic**：采用 OpenSubsonic `search3.view` 全分页高速同步（突破 500 专辑单页限制，支持数千至数万首全量同步）+ `getAlbumList2` 全分页兜底，支持盐值 MD5 Token 鉴权、测速、同步歌词与收藏双向同步，以及 Wi-Fi 原码无损 + 移动网络省流转码；
   - **WebDAV**：原生 `PROPFIND` 递归扫描目录，自动匹配封面与同名 `.lrc` 歌词，透明注入 Basic Auth；
   - **离线缓存**：基于 Media3 `SimpleCache` + `CacheWriter`，支持单曲与整张专辑一键离线缓存。

---

## 二、手机外网连接电脑曲库（一键部署方案）

已内置完整的云服务器 + Windows 电脑一键部署脚本，详见 **[deploy/README.md](deploy/README.md)**：

1. **云服务器转发（推荐，手机免 VPN）**：运行 `deploy/vps-oneclick.sh` 一键部署 `frps`（支持无域名直连或 Caddy 自动 HTTPS），再在存有音乐的 Windows 电脑运行 `deploy/pc-windows-oneclick.ps1` 一键安装启动 `Navidrome + frpc`（含开机静默自启）；
2. **Tailscale 零服务器方案**：电脑与手机安装 [Tailscale](https://tailscale.com/) 组网后，直接在「星弦 → 我的 → 设置 → 远程曲库」添加 `http://100.x.y.z:4533`。

---

## 三、工程架构与核心依赖

```text
HiFi-Music-Android/
├── core-music/                 # 纯 Kotlin/JVM 模块（25 项单元测试）
│   ├── model/                  # Track 复合稳定键、真实音质分级、专辑/歌手分组、远程服务器配置
│   ├── remote/                 # SubsonicProtocol (MD5 鉴权/转码/歌词) & WebDavProtocol (XML PROPFIND)
│   ├── lyrics/                 # LrcParser (UTF-8 BOM / GBK / 多时间戳 / 双语合并 / 二分查找)
│   ├── playlist/               # M3U / M3U8 / JSON 解析与导出
│   ├── queue/                  # 队列状态机（顺序 / 循环 / 单曲 / Fisher-Yates 洗牌 / 插播 / 拖拽）
│   └── library/                # 高音质优先去重、短音频与目录过滤、多字段搜索、RequestSequenceGuard
├── app/                        # Android 原生应用（minSdk 26 / targetSdk 35 / compileSdk 37.1）
│   ├── data/                   # AtomicFile 原子持久化、MediaStore 扫库、Navidrome & WebDAV 客户端
│   ├── player/                 # MediaSessionService、AudioSpectrumProcessor、SimpleCache、AudioFX EQ
│   ├── viewmodel/              # 单向不可变 StateFlow、离线预缓存、精细错误恢复
│   └── ui/                     # Jetpack Compose Material 3 极简暗黑 Hi-Fi UI
└── .github/workflows/
    └── build-android.yml       # 自动单测 -> Android Lint -> 签名 Release APK -> Artifact / Tag Release
```

| 组件 | 版本 | 协议 |
| :--- | :--- | :--- |
| AndroidX Media3 (`exoplayer`, `session`, `datasource-okhttp`, `database`) | `1.11.2` | Apache-2.0 |
| Jetpack Compose BOM / Coil 3 / SplashScreen / Palette | `2026.12.00` / `3.7.0` / `1.2.0` / `1.1.0` | Apache-2.0 |
| Kotlin / AGP / Gradle | `2.5.0` / `9.5.3` / `9.6.0` | Apache-2.0 |

---

## 四、真机安装与开源协议

1. 从 GitHub Releases 下载已签名的 `XingXian-4.0.0-release.apk` 与 `.sha256` 校验文件；
2. 核验 SHA-256 一致后直接安装至 Android 8.0+（API 26+）真机（已含 v1/v2/v3 签名，支持配置仓库 Secrets 固定正式 Keystore）；
3. 本项目基于 [MIT License](LICENSE) 开源。
