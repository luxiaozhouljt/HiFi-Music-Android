# VinylHiFi (`HiFi-Music-Android`) v2.0

一款免费、无广告、无内置失效外链、**奢华暗黑黑胶 + 流光毛玻璃**沉浸风的 Android 原生 Hi-Fi 音乐播放器。原生支持 **手机本机无损曲库** + **电脑远程曲库直连（Navidrome / OpenSubsonic & WebDAV）**，出门在外即可畅听家里电脑的无损音乐并一键离线缓存。

---

## 一、核心亮点（v2.0 旗舰重构）

1. **奢华暗黑黑胶 + 流光毛玻璃 UI 与交互**
   - **动态封面流光背景**：全局曜石黑 `#07090E` + 琥珀金 `#E5A93B`，播放页与专辑详情页根据当前专辑封面实时生成高半径模糊背景与 Palette 呼吸光晕；
   - **写实黑胶唱机 + 三态沉浸舞台**：
     - **黑胶唱机态**：微纹唱片、金属拉丝盘缘、双高光反射、阻尼落针唱臂，支持**左右横滑直接切歌**与细腻触觉反馈（Haptic）；
     - **母带仪表态**：大尺寸圆角封面 + **零录音权限真实 PCM 音频可视化**（通过 Media3 内部 `AudioSpectrumProcessor` 直采音频能量，支持 **16 频段峰值保持频谱柱** 与 **复古双声道 L/R 模拟 VU 指针表** 一键切换）；
     - **沉浸逐行歌词态**：Apple Music 风格景深渐隐（当前行高亮放大、远行柔和渐隐）、双语同步渲染、手指滑动毛玻璃时间轴一键跳转与 3.5 秒自动恢复跟随；
   - **Hi-Fi 音频信号链面板**：点击播放页音质胶囊，直观展示「音源 → 缓存/传输 → 解码采样率与码率 → 硬件 AudioFX 均衡器 → AudioTrack」全链路真实参数；
   - **手势与微交互**：底部悬浮毛玻璃播控条支持**左右横滑切歌、上滑拉起全屏页**；全屏播放页支持**下拉跟手收起**、进度条拖动弹出放大时间气泡；
   - **2 列黑胶封套专辑墙 & 圆形歌手墙**：告别单调纯文字列表，专辑封面带黑胶微露边设计，点击进入全屏模糊专辑详情页。

2. **电脑本地音乐库外网播放方案（原生集成）**
   - **Navidrome / OpenSubsonic 协议（主力推荐）**：支持盐值 MD5 Token 安全鉴权、实时连通性测速（显示 ms 延迟）、完整专辑/歌手/封面同步、OpenSubsonic 同步歌词与星标收藏双向同步；支持 **Wi-Fi 原码无损直出（FLAC/WAV）+ 移动网络自动省流转码（320k/192k/128k）**；
   - **WebDAV 协议（补充）**：原生 `PROPFIND` 递归扫描 Alist / OpenList / Caddy / Rclone / 群晖与飞牛 NAS 目录，自动匹配同目录 `cover.jpg` 封面与同名 `.lrc` 歌词，ExoPlayer 与 Coil 透明注入 Basic Auth；
   - **整张专辑 / 单曲一键离线缓存**：基于 Media3 `SimpleCache` + `CacheWriter`，出门前可把电脑里的无损专辑缓存到手机，地铁/飞行模式零流量流畅播放。

3. **纯净零内置失效曲库**
   - 已彻底移除失效外网演示曲库与冗余占位音频，包体更轻、首启零报错，直接引导扫描手机本地音乐或接入电脑 Navidrome / WebDAV。

---

## 二、如何在手机出门在外连接电脑本地音乐库？

推荐零公网 IP、最省心安全的成熟组合：

1. **电脑端部署音乐服务**：
   - 下载开源轻量服务端 **[Navidrome](https://www.navidrome.org/)**（Windows 单文件直接运行，内存仅约 30 MB），将音乐目录指向电脑本地音乐文件夹（如 `D:\Music`），默认监听端口 `4533`；
   - 或使用 **Alist / OpenList / NAS WebDAV** 暴露音乐目录。
2. **打通手机与电脑外网连接（任选其一）**：
   - **方案 A（强烈推荐，无需公网 IP）**：电脑与手机分别安装 **[Tailscale](https://tailscale.com/)** 并登录同一账号，电脑获得固定内网 IP（如 `100.x.y.z`），手机打开 VinylHiFi → 「远程」→ 添加服务器填入 `http://100.x.y.z:4533` 与账号密码即可；
   - **方案 B（手机免开 VPN）**：若家宽有公网 IPv6 或自备轻量 VPS（FRP），配置 DDNS + HTTPS 域名后，直接填入 `https://music.yourdomain.com` 即可直连。

---

## 三、工程架构与核心依赖

```text
HiFi-Music-Android/
├── core-music/                 # 纯 Kotlin/JVM 模块（25 项纯逻辑单测本地 & CI 全绿）
│   ├── model/                  # Track 复合稳定键、真实音质分级、专辑/歌手分组、远程服务器配置
│   ├── remote/                 # SubsonicProtocol (MD5 鉴权/转码/歌词解析) & WebDavProtocol (XML PROPFIND)
│   ├── lyrics/                 # LrcParser (UTF-8 BOM / GBK / 多时间戳 / 双语合并 / 二分查找)
│   ├── playlist/               # M3U / M3U8 / JSON 解析与回写导出
│   ├── queue/                  # 队列状态机（顺序 / 循环 / 单曲 / Fisher-Yates 无重复洗牌 / 插播 / 拖拽 / 删除边界）
│   └── library/                # 优先高音质去重、短音频与目录过滤、多字段搜索、RequestSequenceGuard 防串数据
├── app/                        # Android 原生应用（minSdk 26 / targetSdk 35 / compileSdk 37.1）
│   ├── data/                   # AtomicFile 原子持久化、MediaStore 本地扫库、Navidrome & WebDAV 客户端
│   ├── player/                 # MediaSessionService、AudioSpectrumProcessor (零权限 PCM FFT/VU)、SimpleCache、AudioFX EQ
│   ├── viewmodel/              # 单向不可变 StateFlow、自适应网络画质、离线预缓存进度、精细错误恢复
│   └── ui/                     # Jetpack Compose Material 3 奢华暗黑黑胶 UI 与手势交互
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

1. 从 GitHub Releases 下载已签名的 `VinylHiFi-v2.0.0-release.apk` 与 `.sha256` 校验文件；
2. 校验 SHA-256 一致后直接安装至 Android 8.0+（API 26+）真机（已含 v1/v2/v3 标准签名，支持配置仓库 Secrets 使用固定正式 Keystore）。
3. 本项目基于 [MIT License](LICENSE) 开源。
