# 星弦远程曲库一键部署指南（云服务器转发 + 家里电脑曲库）

把音乐存在另一台电脑上，通过一台廉价轻量云服务器做转发，手机在外面 **无需开 VPN / 无需公网 IP**，打开「星弦」直接流畅播放电脑里的无损音乐库（Wi-Fi 无损直出、4G/5G 自动转码省流量）。

---

## 一、云服务器选购建议

- **地域**：选择离你手机日常所在城市近的国内区域（如上海/广州/北京/成都），延迟最低；
- **配置**：最低配 **1核 1G 或 2核 2G** 即可（转发几乎不吃 CPU/内存，几十 MB 内存足够）；
- **带宽（最关键）**：
  - 手机外网主要听 **320kbps / 192kbps** 转码：`3 Mbps` 及以上完全流畅；
  - 手机外网直接拉取 **FLAC 原码无损**（约 800~1200 kbps）：建议 **5 Mbps 及以上**（阿里云/腾讯云/雨云等轻量应用服务器一般自带 3~10 Mbps 峰值带宽 + 月流量包，每年几十到一百多元）；
- **系统镜像**：选 **Ubuntu 24.04 / 22.04 LTS** 或 **Debian 12**；
- **是否需要域名？**
  - **不需要也可以！** 直接用 `http://<云服务器IP>:4533` 就能连，星弦已原生支持；
  - **如果有域名**：加 `--domain music.你的域名.com` 参数，脚本自动装好 Caddy 并申请免费 HTTPS 证书，访问 `https://music.你的域名.com`。

---

## 二、第一步：云服务器一键部署（1 分钟）

SSH 登录你的云服务器后，执行一条命令：

- **无域名直连版（国内服务器推荐带加速镜像）**：
  ```bash
  curl -fsSL https://gh-proxy.com/https://raw.githubusercontent.com/luxiaozhouljt/StarChord/main/deploy/vps-oneclick.sh -o vps-oneclick.sh && sudo bash vps-oneclick.sh --mirror https://gh-proxy.com/
  ```
- **有域名自动 HTTPS 版**（先将域名 A 记录解析到云服务器 IP）：
  ```bash
  curl -fsSL https://gh-proxy.com/https://raw.githubusercontent.com/luxiaozhouljt/StarChord/main/deploy/vps-oneclick.sh -o vps-oneclick.sh && sudo bash vps-oneclick.sh --domain music.yourdomain.com --mirror https://gh-proxy.com/
  ```

> **记得在云厂商控制台的「防火墙 / 安全组」放行 TCP 端口**：
> - 无域名版：放行 `7000` 和 `4533`
> - 域名 HTTPS 版：放行 `7000`、`80` 和 `443`

脚本运行结束后，会自动打印一条 **带好 IP 和随机密钥的 Windows 电脑一键命令**。

---

## 三、第二步：在存音乐的 Windows 电脑一键部署（1 分钟）

在另一台存有本地音乐的 Windows 电脑上，右键开始菜单打开 **PowerShell**，把上一步云服务器输出的命令直接粘贴回车运行即可（脚本会提示你输入音乐文件夹路径，如 `D:\Music`）。

也可以把本目录的 `pc-windows-oneclick.ps1` 复制到那台电脑上直接运行：
```powershell
powershell -ExecutionPolicy Bypass -File .\pc-windows-oneclick.ps1 -MusicFolder "D:\Music" -VpsHost "你的云服务器IP" -Token "云服务器输出的Token" -MirrorPrefix "https://gh-proxy.com/"
```

脚本会自动完成：
1. 下载官方轻量音乐服务端 **Navidrome** 与 **frpc**（默认装在 `D:\StarChord-Server`，不污染 C 盘）；
2. 自动准备 **FFmpeg**（支持 `-FfmpegDir` 指定，或自动查找 `PATH` 与 `D:\Music\tools\ffmpeg\bin`；若新机未安装则自动下载静态精简版至 `ffmpeg\bin`），并在 `navidrome.toml` 与启动脚本中自动配置（转码缓存上限 `100MB`：选原始音质直出原档，选 `320 / 192 / 128 kbps` 按需实时转码）；
3. 开启 **TLS 加密隧道** 将本地 `127.0.0.1:4533` 安全映射到云服务器；
4. 自动静默后台启动并注册开机自启（随时可双击 `stop.bat` 停止）。

---

## 四、第三步：创建账号并接入「星弦」

1. 在存音乐的那台电脑浏览器打开 `http://127.0.0.1:4533`，设置一个管理员用户名和密码（Navidrome 会立即后台扫描你的音乐目录、封面和歌词）；
2. 手机打开 **星弦 → 我的 → 设置 → 远程曲库 → 右上角 `+`**；
3. 类型选 **Navidrome**，填入地址（`http://<云服务器IP>:4533` 或 `https://music.yourdomain.com`）与第 1 步设置的账号密码，点击保存即可自动同步全部曲库与封面！

> 如需在 Linux 电脑 / NAS 上通过 Docker 部署，可直接使用同目录下的 `docker-compose.yml`。

---

## 五、进阶：域名自动 HTTPS 加固 + 轻量反馈接收服务（Bug / 缺歌登记）

若希望把远程服务器稳定分享给亲友使用，同时配合 App 的 **「设置 → 反馈与建议」** 收集 Bug 报告与缺歌清单，推荐按以下 3 步加固：

1. **准备域名并配置 DNS 解析**：
   - 在域名服务商（阿里云 / 腾讯云 / Cloudflare / Porkbun 等）添加一条 **A 记录**：例如主机记录 `music`，记录值填你的云服务器公网 IP。
2. **在云服务器运行一键 HTTPS + 反馈服务脚本**：
   ```bash
   curl -fsSL https://gh-proxy.com/https://raw.githubusercontent.com/luxiaozhouljt/StarChord/main/deploy/vps-https-feedback-setup.sh -o vps-https-feedback-setup.sh
   sudo bash vps-https-feedback-setup.sh --domain music.你的域名.com --mirror https://gh-proxy.com/
   ```
   - 如需收到反馈时自动推送到飞书 / 钉钉 / 企业微信群，可额外加 `--webhook "你的机器人Webhook地址"`（Webhook 仅存在 VPS 环境变量里，**绝不写入 APK**）。
   - 如果暂时还没买域名、想先测试反馈接口，可先跑 `sudo bash vps-https-feedback-setup.sh --ip-only --mirror https://gh-proxy.com/`（监听 `4534` 端口）。
3. **防火墙收口与最小权限账号**：
   - 切到 HTTPS 后，在云厂商安全组放行 `80 / 443 / 7000`，**关闭公网 `4533` 与 `4534`**，所有音乐流与反馈统一走 `443` 加密传输；
   - 在 Navidrome 后台为亲友创建**普通非管理员账号**（严禁把管理员账号密码写进 APK）。
   - App 内置固定门户地址（默认 `https://music.lumastar.top`），自动对接 `/api/feedback`（反馈）、`/api/client-config`（动态曲库地址）、`/api/register`（邀请码自助注册）与 `/api/app/latest`（版本更新推送）。
   - 管理员可随时打开脚本输出的 `https://music.你的域名.com/admin/feedback?token=你的管理Token`：
     - 查看、标为已处理、删除或清空反馈与缺歌记录；
     - **一键生成一次性 / 限次 / 限时邀请码**（带一键复制、作废与清理，注册失败绝不消耗次数；移除环境变量 `INVITE_CODE` 后即切换为纯一次性动态码模式）；
     - 查看或手动修改客户端版本更新推送配置。
   - **GitHub Actions 自动上传 APK + 自动发版**：
     - **免绑卡 1-Secret 模式（推荐）**：只需在 GitHub 仓库 Secrets 配置 `PORTAL_ADMIN_TOKEN`，每次推送 `v*` 标签（或手动触发勾选 `publish_update`）自动将签名 APK 上传至本机 `https://music.lumastar.top/downloads/`（带 SHA-256 校验，自动仅保留最近 3 个版本）并自动调用 `/admin/app/latest` 推送给全部客户端；
     - **可选 Cloudflare R2 模式**：若额外配置 `R2_ACCOUNT_ID`、`R2_ACCESS_KEY_ID`、`R2_SECRET_ACCESS_KEY`、`R2_BUCKET`、`R2_PUBLIC_BASE_URL`，则自动优先上传至 R2。
   - 如使用 Cloudflare Tunnel，按路径转发 `/api/(feedback|client-config|register|app)`、`/admin/(feedback|app)` 与 `/downloads` 至 `http://127.0.0.1:4534`（保留根路径指向 `127.0.0.1:4533` Navidrome 网页端）。

---

## 六、电脑曲库老旧 MP3 乱码源头一键清洗

若音乐文件夹里存在早期 GBK / Big5 / Shift-JIS / UTF-8 误写的老 MP3 标签，建议直接从源头批量转为标准 **ID3v2.4 UTF-8**（Navidrome 网页端与所有客户端永久告别乱码）：

```bash
pip install mutagen
# 1) 默认安全预览（不改文件，先核对修复清单）
python deploy/fix-mp3-tags.py "D:\你的音乐目录"
# 2) 确认无误后正式写回 UTF-8 标签，再到 Navidrome 执行一次全量扫描（Full Scan）
python deploy/fix-mp3-tags.py "D:\你的音乐目录" --apply
```
