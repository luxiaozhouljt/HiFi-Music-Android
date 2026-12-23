# 星弦 (`HiFi-Music-Android`) v3.0

一款免费、无广告、纯净极简暗黑 Hi-Fi 风格的 Android 原生音乐播放器。原生支持 **本机无损曲库** 与 **电脑远程曲库直连（Navidrome / OpenSubsonic & WebDAV）**，支持 Wi-Fi 原码无损直出、移动网络自适应码率转码与整张专辑离线缓存。

---

## 一、核心体验（v3.0 极简双栏重构）

1. **极简双栏导航，界面克制纯粹**
   - **「发现」**：顶部直接集成胶囊搜索框（支持歌名/歌手/专辑/音质标签实时防串数据搜索），下方呈现继续聆听、最近播放与 2 列黑胶封套专辑墙；
   - **「我的」**：2×2 清晰入口（全部曲库 / 我喜欢的 / 最近播放 / 离线缓存）、自建与导入歌单（M3U / M3U8 / JSON），以及统一收纳的远程曲库、设置与关于/开源协议；
   - **「设置」**：集中管理远程曲库、本机扫描与短音频/目录过滤、硬件均衡器、睡眠定时、播放倍速与缓存清理，无冗杂装饰与广告弹窗。

2. **沉浸式播放舞台**
   - 动态专辑封面流光氛围背景 + 曜石黑 `#08090D` / 琥珀金 `#E6B45A` 视觉体系；
   - 支持 **封面 / 黑胶 / 歌词** 三态切换：点击封面可切换隐藏或开启 **零录音权限真实 PCM 16 频段频谱 / 复古双声道 VU 指针表**；支持景深渐隐双语歌词、拖动时间线一键跳转、下拉收起与左右横滑切歌；
   - 完整 Media3 前台播放服务（`MediaSessionService`），支持锁屏与通知栏播控、音频焦点管理、拔耳机/断蓝牙自动暂停、队列排序与断点续播。

3. **电脑本地音乐库外网播放**
   - **Navidrome / OpenSubsonic**：支持盐值 MD5 Token 鉴权、实时测速、专辑/歌手/同步歌词与收藏同步，以及 Wi-Fi 原码无损 + 移动网络省流转码；
   - **WebDAV**：原生 `PROPFIND` 递归扫描目录，自动匹配封面与同名 `.lrc` 歌词，透明注入 Basic Auth；
   - **离线缓存**：基于 Media3 `SimpleCache` + `CacheWriter`，支持单曲与整张专辑一键离线缓存。

---

## 二、手机外网连接电脑曲库（常用方案）

1. **电脑端部署服务端**：运行轻量开源的 **[Navidrome](https://www.navidrome.org/)**（指向本地音乐文件夹，默认端口 `4533`）或任意 WebDAV 服务；
2. **外网连接方式（任选其一）**：
   - **Tailscale 异地组网**：电脑与手机安装 [Tailscale](https://tailscale.com/) 并登录同一账号，在「星弦 → 我的 → 远程曲库」添加 `http://100.x.y.z:4533`；
   - **自有云服务器转发（FRP + HTTPS）**：通过 `frps` / `frpc` 配合 Caddy 自动申请 HTTPS 证书，在远程曲库填入 `https://music.yourdomain.com` 即可免 VPN 直连。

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

1. 从 GitHub Releases 下载已签名的 `XingXian-3.0.0-release.apk` 与 `.sha256` 校验文件；
2. 核验 SHA-256 一致后直接安装至 Android 8.0+（API 26+）真机（已含 v1/v2/v3 签名，支持配置仓库 Secrets 固定正式 Keystore）；
3. 本项目基于 [MIT License](LICENSE) 开源。
