# PriceLens — 极简全网比价助手

[简体中文](README.md) | [English](README.en.md) | [Русский](README.ru.md)

> **三端开源** · **永久免费** · **本地优先** · **MIT License**
>
> Android 无障碍增强版 + Windows Electron 桌面版（安装器 + 便携版）+ Chrome/Edge 浏览器扩展
>
> 作者：**莫** | 版本：Android v2.9.4（UI 细节优化）/ Desktop v2.7.0 / Extension v1.0.0（安装包以 Releases 为准）
>
> **v2.9.4（2026-12-17）UI 细节优化**：盯价页自动追价卡把「运行频率 / 仅 WiFi / 夜间暂停」收进可展开的「运行设置」摘要行
> （默认折叠、当前值始终可见）；「爆料价」改为中性「参考」徽标、不再冒用绿色「正常」；搜索历史胶囊统一为暖金 tonal、
> 首屏副标题收敛。详见 [CHANGELOG](CHANGELOG.md)、[Release Notes v2.9.4](RELEASE_NOTES_v2.9.4.md)。
>
> 🏠 **在线介绍页**：<https://wuliao00.github.io/PriceLens/>（含下载、真机截图、宣传片入口）
>
> **v2.9.1（2026-11-29）安全与准确性补丁**：修复 Shizuku UserService 调用方校验缺失（P0）+ 开机接收器导出 +
> 慢慢买 WebView 域名锁；桌面端凭证明文落盘改 `safeStorage`（DPAPI）加密、局域网同步 token 轮换；
> 关键词同款候选附加闸、品类词表补全。详见 [审计处置记录](docs/security/2026-11-audit-response.md)。
>
> **v2.9.0（2026-11-09 正式发布）大更新**：Android UI 全量重做（「熔金行情」）+ 信息源准确性引擎 + 自动追价/价保助手。
> 详见 [CHANGELOG 2.9.0](CHANGELOG.md) 与 [真机验证记录](docs/verification-2.9.0/README.md)。

[![许可证：MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](https://opensource.org/licenses/MIT)
[![Android](https://img.shields.io/badge/Platform-Android-green.svg)](https://github.com/wuliao00/PriceLens/releases)
[![Windows](https://img.shields.io/badge/Platform-Windows-blue.svg)](https://github.com/wuliao00/PriceLens/releases)
[![Kotlin](https://img.shields.io/badge/Language-Kotlin-7F52FF.svg)](https://kotlinlang.org/)
[![Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4.svg)](https://developer.android.com/jetpack/compose)
[![Electron](https://img.shields.io/badge/Framework-Electron-47848F.svg)](https://www.electronjs.org/)
[![Vite](https://img.shields.io/badge/Build-Vite-646CFF.svg)](https://vitejs.dev/)
[![发布](https://img.shields.io/github/v/release/wuliao00/PriceLens?label=Latest%20Release)](https://github.com/wuliao00/PriceLens/releases)
[![Star数](https://img.shields.io/github/stars/wuliao00/PriceLens?style=social)](https://github.com/wuliao00/PriceLens/stargazers)

---

## 🎯 一句话介绍

**PriceLens 让比价回归本质：打开商品页即时看到全网历史价格、优惠券、社区真实评价——无广告、无埋点、数据不出本机。**

---

## 📱 支持平台对比

| 功能 | Android | Windows 桌面端 |
|------|---------|----------------|
| **京东/淘宝/拼多多** 商品页自动读价 | ✅ 无障碍服务 | ✅ 网页解析 |
| **哔哩哔哩** 翻车/推荐视频识别 · 商单/夸大标记 | ✅ | ✅ |
| **什么值得买/慢慢买** 爬取 · **找券**（值得买券频道） | ✅ | ✅ |
| **识货（shihuo.cn）** 比价兜底源 | ✅ | ✅（匿名接口返回空时如实降级） |
| **商单/夸大宣传标记**（诚实豆沙包规则） | ✅ | ✅（含「不恰饭/无广告」否定豁免） |
| **咕咚/Keep** 运动装备比价 | ✅ | ✅ |
| 价格历史曲线（最低/最高/大促标注） | ✅ | ✅ |
| 优惠券一键复制 | ✅ | ✅ |
| 历史分位购买建议 | ✅ 购买建议徽章 | ✅ 可入手 / 中等 / 再等等（样本 <8 不判断） |
| 同款多平台对比 | ✅ 浮窗多平台胶囊 | ✅ 按平台取最低价 + 与当前价差额（不保证同规格） |
| 盯价目标备份/恢复 | ✅ JSON + WebDAV | ✅ 本机 JSON + 手机 App 局域网 WebDAV 双向同步 |
| 手机 App 局域网联动 | — | ✅ 设置里开启，手机现有备份/恢复指向电脑即可 |
| 剪贴板商品链接识别 | ✅ 回前台横条 | ✅ 窗口聚焦提示 + 一键去比价 |
| 盯价后台任务（自适应 30–360min） | ✅ 自适应链 + WorkManager 兜底 | ✅ 多商品（上限 20）+ 暂停/恢复 + 托盘常驻 |
| **自动追价：关键词自动搜索**（淘宝/拼多多/当当/识货等无直查接口的平台） | ✅ 关键词搜索选「同款搜索价」，来源与口径如实标注 | — |
| **价保助手**（买后自动比价：可申请金额/截止日/幂等提醒） | ✅ 京东/天猫/拼多多/唯品会档位 + 6h 巡检 | — |
| **信息源准确性引擎**（多源共识/口径归一/离群/陈旧/来源健康板/纠错） | ✅ 纯函数引擎 + 真机证据面板 | — |
| **买前防套**（近历史低 / 先涨后降 / 单源核价提示） | ✅ 概览与详情徽标 | ✅（桌面端为购买建议徽章） |
| 自定义脚本 | ✅ Shizuku ADB | ✅ PowerShell 本机执行 |
| 数据存储 | 本机 Room + TLRU | 本机 JSON 缓存（LRU + TTL） |
| 分发方式 | APK（需签名） | NSIS 安装器 + ZIP 便携版；扩展为解压加载/商店包 |

---

## 📸 界面预览（Android 真机截图）

#### v2.9.0「熔金行情」+ 准确性 / 自动追价 / 价保（真机 vivo V2156A / Android 11，2026-11-08）

| 概览 · 金英雄区 | 搜索结果 · 准确性徽标 | 盯价 · 自动追价中心 |
|--------|----------|-------------|
| ![概览](assets/screenshots/android-290-overview.png) | ![准确性](assets/screenshots/android-290-accuracy.png) | ![自动追价中心](assets/screenshots/android-290-autotrack-center.png) |

| 盯价目标列表 | 自动化中心 · 运行历史 | 价保助手 |
|--------|----------|-------------|
| ![盯价目标](assets/screenshots/android-290-watch-targets.png) | ![运行历史](assets/screenshots/android-290-autotrack-history.png) | ![价保助手](assets/screenshots/android-290-protection.png) |

| 到价通知（真机） | 社区（同款过滤） | 我的 · 深色模式 |
|--------|----------|-------------|
| ![到价通知](assets/screenshots/android-290-notification.png) | ![社区](assets/screenshots/android-290-community.png) | ![深色](assets/screenshots/android-290-dark.png) |

> 以上为 v2.9.0 调试包（`com.pricelens.dev`）真机截图，完整证据链（设备/权限/演示数据/DB/通知/问题修复表）见
> [docs/verification-2.9.0/README.md](docs/verification-2.9.0/README.md)。
> 到价通知示例来自**真机自动追价实跑**：关键词自动搜索找到「亚瑟士 GEL-KAYANO 31 … 同款搜索价 ¥829 ≤ 目标价 ¥899」。
> 历史截图（B 站评测 / 社区 · 识货 / 搜索兜底等）保留在下方旧版表格中。

| B 站评测（含商单/夸大标记） | 社区 · 识货信息源 | 搜索 · 识货兜底 |
|--------|----------|-------------|
| ![Bilibili](assets/screenshots/android-bilibili.png) | ![社区实货](assets/screenshots/android-community-shihuo.png) | ![搜索iPhone](assets/screenshots/android-search-iphone.png) |

> 更多界面（价格曲线 / 优惠券 / 桌面端）见 [Releases](https://github.com/wuliao00/PriceLens/releases) 附件；社区贡献截图欢迎 PR 至 `assets/screenshots/`。

#### v2.7.0 免凭证曲线 · 浮窗身份确认（真机 vivo 截图）

| 浮窗展开：双 CTA | 确认后：已记 N 天 + 本机最低 | 盯价页：本机身份管理区 |
|--------|----------|-------------|
| ![浮窗展开](assets/screenshots/android-overlay-expanded.png) | ![已确认](assets/screenshots/android-overlay-confirmed.png) | ![身份管理](assets/screenshots/android-watch-identity.png) |

> 浏览商详页时浮窗自动读出页面价 → 点「就是这个商品」确认一次身份 → 之后每次无障碍读到的页面价都记成该商品的当日点（免凭证、不配 Cookie 曲线也能自己长）。截图摄于 2026-10-02。


#### 桌面端实机截图（v2.1.0 基线；v2.2 新界面待补拍）

| 盯价 | B 站评测 | 找券 | 社区评价 |
|------|----------|------|----------|
| ![桌面端盯价](assets/screenshots/desktop-price.png) | ![桌面端B站评测](assets/screenshots/desktop-bilibili.png) | ![桌面端找券](assets/screenshots/desktop-coupons.png) | ![桌面端社区](assets/screenshots/desktop-community.png) |
| 盯价视图：商品未被慢慢买收录时给出优雅空态，提供「打开商品页 / 换商品搜索」引导 | B 站评测视图：按商品关键词渲染真实视频卡片（标题 / 播放量 / 时长） | 购物党 503 反爬限流时展示具体降级原因与重试入口 | 什么值得买反爬拦截时展示具体降级原因与重试入口 |

> 实机截图摄于 2026-08-27（亮色主题；截图会话已预同意免责协议，画面无首启弹窗遮挡）。截图时部分上游数据源（京东 / 什么值得买）暂不可达，相关视图按设计呈现优雅降级 / 空态；截图脚本见 `desktop/_capture.js`。

---

## 🚀 快速开始

### 国内加速下载（推荐）

| 平台 | Gitee（国内直链，免登录） | GitHub Release |
|------|--------|----------|
| **Android v2.9.4**（最新，UI 细节优化） | [PriceLens-2.9.4.apk](https://gitee.com/wuliao11541/PriceLens/raw/dist/PriceLens-2.9.4.apk) | [Release v2.9.4](https://github.com/wuliao00/PriceLens/releases/tag/v2.9.4)（APK + 桌面端；Release Notes） |
| **Windows v2.7.0** | 本版未制分卷；可直连 GitHub 时用右栏 | [GitHub Release v2.7.0-desktop](https://github.com/wuliao00/PriceLens/releases/tag/v2.7.0-desktop)（安装器/便携 zip） |
| Windows v2.6.0 + **扩展 v1.0.0**（旧版） | [Gitee 分卷签名包（13×9MiB，免登录）](https://gitee.com/wuliao11541/PriceLens/raw/dist/README-desktop-2.6.0.md) | [GitHub Release v2.6.0-desktop](https://github.com/wuliao00/PriceLens/releases/tag/v2.6.0-desktop)（安装器/便携 zip/扩展） |

**🎬 v2.9.0 宣传片（48 秒，1920×1080 / 30fps / −14.2 LUFS）**：
[1080p](https://github.com/wuliao00/PriceLens/releases/download/v2.9.0/PriceLens-2.9.0-promo-1080p.mp4) ·
[720p 分享版](https://github.com/wuliao00/PriceLens/releases/download/v2.9.0/PriceLens-2.9.0-promo-720p.mp4) ·
[封面](https://github.com/wuliao00/PriceLens/releases/download/v2.9.0/PriceLens-2.9.0-promo-poster.png)
（BGM：Kenji - Ooyy；源码在 `motion-showreel` 工程中可重渲）

**网盘镜像（2026-10-23 更新）**

- 蓝奏云：[打开分享](https://www.ilanzou.com/s/PZ4d1SXy)
- 夸克网盘：[打开分享](https://pan.quark.cn/s/5ec02cfc0e12?pwd=MbWW)（提取码 **MbWW**）
- 百度网盘：[打开分享](https://pan.baidu.com/s/1gwvtF4F5nW9yIfEkKcINNQ?pwd=vien)（提取码 **vien**）
- 123 云盘：[打开分享](https://1828156079.share.123pan.cn/123pan/w5lUjv-xtbdh?pwd=tdxH)（提取码 **tdxH**）

网盘内容与版本以分享页为准；能直连 Gitee 时优先用上面的直链，
下载后比对下面对应版本的 sha256。端侧模型的国内镜像见
[docs/模型下载镜像.md](docs/模型下载镜像.md)。

**v2.9.4 的正式包**在 Gitee 的 `dist` 孤儿分支（应用内更新的主源，
已回读校验：Gitee raw 下载回来的文件与 CI 签名产物 sha256 逐字节相同），
包体 3,724,340 字节，
`sha256 = 9f76aa82c5930acb700dc64eed35e56c6a2c0d798fb8a3fc7e58c67683838427`
（这个值与 `update.json` 里的 `sha256` 必须一致；每次重新出包都三处同步：清单、
`dist` 分支的包、GitHub Release 附件）。
⚠️ **v2.7.0 起改用正式 release 密钥签名**（此前 ≤2.6.5 的对外包为 debug 密钥签名）：从 ≤2.6.5 覆盖安装 2.7.0
会因签名不同失败，需**卸载重装一次**，本机自采的盯价数据会清空，深表歉意。
**2.7.0 / 2.8.0 / 2.8.0.1 / 2.8.0.2 / 2.8.0.3 / 2.8.0.4 / 2.8.0.5 / 2.8.0.6 / 2.9.0 / 2.9.1 / 2.9.4 十一版已逐版核对为同一枚密钥**
（证书 `CN=wuliao00, OU=PriceLens`，SHA-256 `c759cbb8…05b5e0`），所以这十一版之间可直接覆盖升级、
数据不丢，应用内"检查更新"也能直接升，不再断链。

> **v2.9.4 UI 细节优化（2026-12-17）**：盯价页自动追价卡默认收进「运行设置」摘要行，点开才露出频率 / 仅 WiFi /
> 夜间暂停（自动化中心页仍全展开）；概览「各源报价」的有价爆料价改中性「参考」徽标与次要色价格；最近搜索 /
> 搜索历史统一暖金 tonal 胶囊；首屏金卡副标题收敛。由 `v2.9.4` tag 触发 CI 签名构建并自动建 Release
> （正文自动带 APK sha256）。真机截图待设备接回后补，见 [Release Notes](RELEASE_NOTES_v2.9.4.md)。


---

### 📖 三步上手（Android）

**第 1 步 · 装完先给两个权限**（首启会自动进入新手引导，也可从「我的 → 设置 → 重新查看新手引导」重进）

- **无障碍服务**：引导页点「去开启」会直达系统无障碍设置并定位到 PriceLens，打开即可。
  装了 Shizuku 的话，引导页顶部有「一键开启」，免手动翻设置。
- **悬浮窗**：允许「显示在其他应用上层」，比价结果才能浮在商品页上。
- 通知权限建议允许（盯价到价提醒要用）；慢慢买 Cookie / 星罗 apikey 是**可选项**，
  只影响历史价曲线的完整度，跳过不影响主流程。

**第 2 步 · 两种用法，任选**

- **A（推荐，数据最准）**：直接在手机上看 **京东 / 淘宝 / 拼多多 商品页** → PriceLens 自动识别当前商品并在右上角弹出胶囊浮窗 → 点开看历史位置、多平台同款与券 → 顺手「盯价」设个目标价。价格口径会明确标"页面价 / 券后价 / 到手价"，底部标来源与时间。
- **B**：在 PriceLens 里**粘贴商品链接**（京东 `item.jd.com/…` 或 `item.m.jd.com/product/…` 都认）或**搜索型号**。搜索请尽量写**完整型号**：`OPPO Find X8s`、`华为 Mate 80`、`iPhone 15 256G`。写 `x8s`、`mate80` 这类简写现在也能匹配（按段+顺序匹配），但完整型号命中率更高。

**第 3 步 · 看懂"没数据"是什么意思**（本项目一律如实标注，不拿别的东西凑数）

| 你看到的提示 | 含义 | 能怎么办 |
|---|---|---|
| 「未匹配到与「xxx」直接相关的商品」 | 结果被相关性过滤拦掉了（配件/图书/别的品牌/别的机型不算相关） | 换更完整的型号名，或直接粘贴商品链接 |
| 「京东公开查价暂不可用，价格请在京东 App 查看」 | 京东已下线匿名公开查价接口（`p.3.cn` DNS 已不返回可达地址） | 用无障碍实时价（打开京东商品页即得本机账号价） |
| 「未发现优惠券（仅展示爆料中明确写出的券）」 | 券源只认爆料里写明的券，**不做价差推算** | 看爆料链接里的原文 |
| 「历史价 未查询 / 需在设置填入慢慢买 Cookie」 | 慢慢买公开接口已下线 | 设置里「登录自动抓取」慢慢买 Cookie（应用内登录即可），或填星罗 apikey |
| 「该商品没有可跟踪的平台 ID」 | 只出现在认不出平台的链接上 | 该链接无法确定商品身份，改用商品页无障碍读价或在 App 内搜索 |
| 「同款搜索价 ¥X ≤ 目标价 ¥Y」 | 淘宝/拼多多/当当/识货等无直查接口的平台，靠**关键词自动搜索**找到的同款报价（不是平台实时价） | 文案里已标来源；介意精确度就点开同款核对规格，或直接用商品页浮窗价 |

---

### 🤖 自动追价 / 价保助手怎么用（v2.9.0 新增）

- **自动追价**：盯价页顶部就是开关与频率（30/60/120/180/360 分钟）。开启后按自适应节奏自动搜索
  所有盯价目标（京东走直查 + 同款搜索兜底；淘宝/拼多多/当当/识货走关键词同款搜索），
  到价按免打扰/仅 WiFi/忽略记忆等闸门发本机通知；「立即运行」可当场验证一轮。
  运行历史、失败源都写在自动化中心里，纯本机、不上传。
- **价保助手**：买了东西后录入（平台/商品名/实付价/购买日期），后台每 6 小时用同款搜索查现价，
  按平台档位（京东自营 7/15/30/90/180/365 天、京东第三方 168/360/720h、天猫 15/30 天、
  拼多多 7/30/72h、唯品会 10 天、其他 7 天，**以平台规则为准**）算「名义可申请金额」与截止日，
  可一键复制申请文案、打开平台入口、标记已申请。多次降价可多次申请；提醒幂等、不会刷屏。
- **信息源准确性**：结果卡上的「高/中/低置信」徽标点开就是证据面板——每条来源的价格、口径
  （页面价/券后价/到手价/参考值）、数据年龄、是否陈旧、冲突项、各源可达状态。觉得哪条不对，
  点「这条不对」选类型，记录只写本机（`filesDir/accuracy_feedback.jsonl`），不上传。
- 设计与依据见研究文档：
  [信息源准确性方法论](docs/research/2026-11-信息源准确性-方法论.md) ·
  [价保与防套规则](docs/research/2026-11-价保与防套-规则.md)。

---

### Android 版（手机端）

**下载**：[Release](https://github.com/wuliao00/PriceLens/releases) → PriceLens比价助手_v2.5.1_免费开源_作者莫.apk

**源码构建**：
```bash
# 1. 克隆仓库
git clone https://github.com/wuliao00/PriceLens.git
cd PriceLens

# 2. 配置 SDK
echo "sdk.dir=<你的 Android SDK 路径>" > local.properties

# 3. 调试包（无需签名）
./gradlew :app:assembleDebug

# 4. 签名 Release 包（需在 local.properties 追加签名信息）
# PRICLENS_STORE_FILE=app/pricelens.keystore
# PRICLENS_STORE_PASSWORD=****
# PRICLENS_KEY_ALIAS=pricelens
# PRICLENS_KEY_PASSWORD=****
./gradlew :app:assembleRelease
```

 🔐 **安全**：`local.properties`、`*.keystore` 已在 `.gitignore`，仓库中**无任何密码**。

---

### Windows 版（桌面端）

**下载**：见上方 [国内加速下载](#国内加速下载推荐) 表格，或 [Releases](https://github.com/wuliao00/PriceLens/releases) 中的 NSIS 安装器 / ZIP 便携版

> v2.7.0 桌面端（行情观测站 UI 重塑 + 功能完善）已发布：[GitHub Release](https://github.com/wuliao00/PriceLens/releases/tag/v2.7.0-desktop)；浏览器扩展仍为 v1.0.0，随 2.6.0 Release 分发。
> 旧版 v2.6.0 桌面端与 v1.0.0 扩展：[GitHub Release](https://github.com/wuliao00/PriceLens/releases/tag/v2.6.0-desktop)。
> Gitee 的桌面包已按 **9MiB × 13 卷**重压缩（自签名便携版；Gitee raw >10MB 需登录，9MiB 才能免登录直链）：
> [分卷包说明与校验](https://gitee.com/wuliao11541/PriceLens/raw/dist/README-desktop-2.6.0.md)；
> 下载 `download-desktop-2.6.0.ps1` 可一键下载+校验+解压，或手动下全 13 卷后用 7-Zip 解 `.001`。
> **手机联动需要 Android 2.8.0.5+（已发布）**：2.8.0.4 及更早版本按默认安全策略禁止明文 HTTP，
> 真机上点「测试连接」会报“连不上”（不是网络问题）。2.8.0.5 已在真机上复验：
> 测试连接、恢复 0 收藏/3 盯价目标、立即备份（桌面收到 3 目标）全部通过。
> 取证见 `docs/verification-mobile-sync-2026-10-21.md`。
> 网盘仍是旧版 v2.1.1，不要拿旧包比对 2.6.0 的 sha256。

**源码构建**：
```bash
cd desktop

# 1. 安装依赖（需 Node 18+，推荐使用 nvm 管理版本）
npm install          # 首次安装依赖，自动生成图标

# 2. 开发模式（热重载）
npm run dev          # Electron + Vite 双进程热重载
npm run dev:web      # 仅启动 Vite 开发服务器（http://localhost:5173）

# 3. 生成应用图标（已在 postinstall 自动运行，也可手动）
npm run icon         # 生成 build/icon.ico (256×256 PNG-in-ICO)

# 4. 打包分发版（NSIS 安装器 + ZIP 便携版）
npm run build        # 产出 dist/PriceLens-<version>-x64.exe 与 .zip（免安装）

# 5. 可选：安装 Playwright 用于动态渲染页面爬取
# npm install playwright
# npx playwright install chromium
```

**构建产物说明**：
- `dist/PriceLens-<version>-x64.exe` — NSIS 安装器（可自选安装目录，卸载时询问是否清理数据）
- `dist/PriceLens-<version>-x64.zip` — 便携版，解压即用，无需安装

**配置文件**：
- `electron-builder.yml` — `nsis + zip` 双目标，`asar: true`，排除 `*.map` 体积优化
- `vite.config.js` — 渲染进程构建配置，`base: './'` 保证相对路径可在 ZIP 内运行
- `package.json` — `productName: "PriceLens"`、`version: "2.1.0"` 同步至安装包元数据

> 💡 桌面端爬虫与 Android 端**同源同策略**，解析器复用 `desktop/src/main/crawlers/`。  
> 💡 `optionalDependencies` 中的 `playwright` 仅用于需要 JS 渲染的页面（如 SPA 商品页），未安装时自动降级为静态解析。

---

## ✨ 核心特性（v2.6.0 / v2.1.0）

### 🔍 智能比价
- **全平台覆盖**：京东、淘宝、拼多多、哔哩哔哩、什么值得买、慢慢买、购物党、咕咚、Keep
- **实时读价**：Android 端无障碍服务监听商品页变化；桌面端后台爬虫定时抓取
- **价格曲线**：最低/最高虚线标注、当前价脉冲点、大促灰色区间、先涨后降检测（≥7日均价×1.10）
- **免凭证盯价曲线**：浏览商详页时在比价浮窗底部点一次「就是这个商品」确认身份，之后本机无障碍每次读到的页面价都记成该商品的今日点（出处「本机盯价自采」），不配慢慢买 Cookie 曲线也能自己长出来（v2.7.0 新增）

### 🎯 精准决策
- **B站社区验证**：翻车视频红色标记、推荐视频绿色标记、关键词高亮
- **值得买值/不值进度条**：直观判断商品口碑
- **优惠券一键复制**：自动识别可用券，Snackbar 提示复制成功
- **识货（shihuo.cn）信息源**：解析识货 m 站搜索接口（`m.shihuo.cn/search?type=goods`，2026-09 起替代已废弃的 PC 搜索页），特定商品在社区/找券无数据时兜底补齐，支持国补标签与付款人数；京东/当当均无结果时自动以识货商品兜底展示价格曲线入口（v2.4.4 新增，v2.5.1 修正接口）
- **搜索结果相关性过滤**：所有关键词数据源统一过滤配件（手机壳/膜/数据线/"适用 xxx"前缀）、图书说明书、其它品牌与其它机型条目，搜索"iPhone 15"不会再得到手机壳、说明书或小米手机（v2.5.1 新增，两端同规则）
- **商单/夸大宣传防护**：参考「诚实豆沙包」鉴定思路移植为本地规则引擎——商单词库（商单/恰饭/含广/商务合作…）+ 夸大话术词库（史上最强/天花板/闭眼入…）+ B站联合投稿标记；命中视频挂标签并沉底展示，只标记不删除（v2.4.4 新增）

### 🧭 上手引导与版本更新（v2.6.0 新增）
- **首启新手引导**：四步分步流——① 一屏讲清"打开京东/淘宝/拼多多自动弹比价"的用法；② 无障碍授权（有 Shizuku 时置顶"一键开启"）；③ 悬浮窗授权；④ 可选凭据（慢慢买 Cookie / 星罗 apikey，**明示可跳过**，只影响历史价完整度）。每步可跳过、可回退，**权限没给也不卡完成**；设置页可随时"重新查看新手引导"，缺权限时首页顶部有一条可关闭的提示条。
- **比价浮窗信息层级**：默认折叠成**胶囊条**（不遮商品价与购买按钮），点开才展开——当前价 + **价格口径标签**（页面价/券后价/到手价）、历史位置一句话、多平台同款胶囊、券（门槛 0 显示"无门槛"）、底部灰字**来源与时间**（"来源 慢慢买 · 3 小时前 · 非实时"）。缺数据的行整行不出现；**只有识别到确定性商品 ID 才显示历史价与多平台比价**，仅凭标题相似命中时降级为"识别到标题 · 点击在 App 内搜索"，绝不把别的商品的历史价当成当前商品价。
- **应用内检查更新 / 强制更新（更新源 Gitee）**：清单 `update.json` 经 Gitee 公开镜像以 raw 直链下发（国内实测可达，GitHub raw 在本环境直连不通），下载优先级 Gitee `dist` 分支 raw 直链 → GitHub Release → 手动下载页；三级弹窗语义（阻断 / 强提示可跳过 / 可选），**一律 fail-open**——清单拉不到、解析失败、schemaVersion 未知、sha256 不可信、清单超 30 天，任一情况都不阻断用户。安装包 **sha256 校验后**才交给系统安装器，支持 Range 断点续传与"安装未知应用"授权引导，连续 3 次失败自动降级为普通提示。回滚只需 revert `update.json` 一个文件。

### 🧩 桌面端自动化（v2.1.0 新增）
- **盯价后台任务**：30 分钟周期轮询目标价，低于目标价时系统通知；关闭窗口后托盘常驻继续轮询，重启自动恢复未完成任务，托盘菜单可“立即检查”
- **自定义脚本**：预置 3 个只读安全脚本（系统信息/磁盘空间/本机 IP），自定义脚本可新建/编辑/删除并本地持久化，以 PowerShell 本机权限执行（对应 Android 端 Shizuku），输出实时展示，120 秒超时保护 + 64KB 内容上限 + 200KB 输出截断

### 🖥️ 桌面端识货兜底 + 内容风险（v2.2.0 新增）

- **识货同款兜底**：值得买没有可用商品候选时，桌面端用识货 m 站结构化搜索结果补商品头；
  社区页在爆料前展示「识货同款」卡片（标题 / 价格 / 品牌 / 销量 / 国补）。识货没有稳定商品详情页，
  条目统一跳识货搜索页，**不拿搜索页冒充历史价/盯价链接**。该接口 2026-10 实测对匿名请求常返回
  `null`（站点限制），此时不伪造结果、不回退首页热榜，社区继续展示值得买数据；接口恢复后自动生效。
- **商单/夸大标记**：沿用 Android v2.4.4 的词库与「联合投稿」信号，命中视频挂标签并沉底；
  桌面端额外加入否定语境豁免——「不恰饭」「无广告」「不是商单」「并非天花板」不再误标（Android 待同步）。
- 解析器与规则单测：`cd desktop && npm test`（与 Android 同夹具，55+ 用例）。

### 🎯 桌面端多盯价与购买建议（v2.3.0 新增）

- **多商品盯价**：最多同时盯 20 个商品，逐项暂停/恢复/删除；每个目标记录当前价、历史最低、
  上次检查与失败原因，后台 30 分钟轮询，到价只提醒一次、回升 2% 再武装。盯价页始终展示目标列表。
- **购买建议**：按当前价在历史采样中的分位给出「可以考虑入手 / 价格中等 / 建议再等等」；
  样本少于 8 个点只显示「样本不足」，不拿两三个点冒充历史低位。
- **剪贴板识别与源健康**：窗口聚焦时识别剪贴板里的京东/淘宝/B 站链接并提示去比价（仅本机读取）；
  概览分别展示历史价/B站/找券/值得买/识货的本轮状态，失败不再混成「暂无数据」。

### 📱 桌面端 ↔ 手机 App 联动（v2.6.0 新增）

- **复用手机已有 WebDAV 备份**：桌面设置里开启「手机联动」后，手机 App → 设置 → 数据与备份 →
  WebDAV 填电脑地址/用户名/口令。手机「立即备份」把盯价目标发到电脑；手机「恢复」选
  `pricelens-desktop-sync.json` 把电脑目标写回手机。
- **范围与边界**：只同步京东/淘宝盯价目标（桌面真能查价的平台）；拼多多/当当/识货/值得买目标
  如实跳过。默认关闭、仅局域网访问、Basic Auth、请求体上限 2MB，不经过任何云。
- **USB 也能用**：`adb reverse tcp:47821 tcp:47821`，手机端地址填 `http://127.0.0.1:47821/`。

### 🧩 浏览器扩展（v1.0.0 新增）

- **商品页浮层**：Chrome/Edge MV3 扩展在京东/淘宝/天猫详情页右下角显示「PL 比价」，
  展开是页面价、B站评测前 6 条、商单/夸大标记；历史价/找券/盯价仍交给桌面端。
- **`pricelens://` 联动**：扩展「在桌面端打开」唤起 PriceLens 桌面端（v2.5.0+）并直接搜索同一商品；
  安装器已声明协议。扩展不读取/上传页面 Cookie 与浏览记录。
- **安装**：`chrome://extensions` → 开发者模式 → 加载已解压的扩展程序 → 选择 `extension/`；
  也可以把 `extension/` 压成 zip 后按浏览器商店要求提交。
- **限制**：B站接口可能风控；页面改版会让标题/价格选择器失效；扩展不做历史价和券，避免重复维护反爬。

### 🛍️ 桌面端多平台对比与备份（v2.4.0 新增）

- **同款多平台对比**：概览按爆料平台聚合（京东/淘宝/拼多多等），每个平台取最低价并显示与当前价差额；
  明确标注「不保证同规格」，避免把不同配置当成同款。
- **盯价提醒历史**：每个盯价目标记录上次提醒时间、提醒价和累计次数，列表直接展示。
- **目标备份/恢复**：设置页导出/导入 JSON，只含目标设置，不含 Cookie/apikey/运行态；
  导入按 URL 合并，上限 20 个，超出如实提示。

### ⚡ 极致性能
- **60fps 动画铁律**：`graphicsLayer` + `drawBehind`，时长 ≤ 350ms，无 bounce
- **分级缓存 ≤ 30MB**：L1 内存 TLRU + L2 Room + Coil + OkHttp 精细预算控制
- **反爬规范**：同域名限流、UA 轮换、熔断机制，保护目标站点

### 🎨 设计体系（v2.5.0 重构）

**四大设计理念**，各自有明确的代码落点：
- **清晰**：设计令牌体系（`ui/theme/` 的 Color / Type / Shape / Motion / Badge），颜色、字阶、圆角、动效曲线一处定义，六个屏幕全部引用令牌、零硬编码样式，信息层级一目了然。
- **顺从**：顶栏随滚动自动隐去/浮现，界面顺应用户意图而不争抢注意力；状态一律单向流动，加载 / 空态 / 错误各司其职，绝不阻塞操作。
- **深度**：长按卡片浮起（scale + 阴影微交互）与场景转场动画，在扁平卡片间建立空间层次感，全部走 `graphicsLayer` 绘制通道、时长 ≤ 350ms。
- **极简**：通用组件库（AppTopBar / SearchBar / PriceCard / SourceStatusRow / EmptyState / ShimmerSkeleton 等）六屏复用，同一视觉只实现一次，新页面只做拼装。

### 🏛️ 架构（v2.5.0 同步）

- **分片 ViewModel**：上帝级 `MainViewModel` 拆为 `SearchViewModel` / `PriceWatchViewModel` / `ProfileViewModel` + 领域层 `ProductCandidateResolver`，状态经 `AsyncValue` 解耦（加载/成功/空/拦截/网络错误五态独立建模）。
- **三级缓存**：`PriceRepository` 声明式编排 —— L1 内存 TLRU → L2 Room（结构化商品 + 通用 `cache_entries`）→ L3 网络，命中写回、失效降级返回旧快照。
- **源健康降级**：`SourceHealth` 连续失败计数，超阈值暂时跳过该数据源直接回退旧快照；错误按 `CrawlerResult` 四态（Success/Empty/Blocked/Network）可视化呈现。
- **Material You**：Android 12+ 动态取色，低版本回退品牌蓝；暗色模式跟随系统，圆角 16-12-8、间距 4dp 基准；卡片无投影无粗边框，靠 tonalElevation 色差分层。

### 🛡️ 隐私优先
- **零埋点、零上报**：所有数据仅存本机
- **权限最小化**：Android 仅需无障碍 + 悬浮窗 + 通知（均可一键关闭）
- **开源透明**：MIT 协议，欢迎审计

---

## 🌉 浏览器联动（剪贴板桥）

PriceLens 与浏览器之间不需要任何插件对接，一个剪贴板即可桥接：

1. 在浏览器的商品页（京东 / 淘宝 / 哔哩哔哩等）**复制商品链接**；
2. 切回 PriceLens —— 桌面版会识别剪贴板里的商品链接并提示「去比价」；也可以直接**粘贴到搜索框**回车，
   直接呈现价格曲线 / 优惠券 / 社区评价概览。链接只在本机解析，忽略后同一商品不再重复提示；
3. 进阶玩法：在浏览器安装购物党官方油猴脚本（见下方[致谢](#-致谢)章节）秒查站内历史价格，再回到 PriceLens 完成盯价、评测与社区验证。

> 💡 链接仅用于当次查询，全程本机解析，不上传、不留痕。

---

## 📁 项目结构

```
PriceLens/
├── app/                              # Android 模块
│   └── src/main/java/com/pricelens/
│       ├── accessibility/            # 无障碍服务：监听/匹配/浮窗
│       ├── data/
│       │   ├── remote/               # 解析器：JD/慢慢买/Bili/值得买/找券/当当/识货 + ApiClient 管线 + CrawlerResult
│       │   ├── local/                # Room 数据库 + 实体 + DAO（v2）
│       │   ├── cache/                # TLRU 缓存 + 清理 Worker
│       │   └── repository/           # 声明式三级缓存编排 + SourceHealth 源健康降级
│       ├── ui/
│       │   ├── main/                 # MainActivity（无上帝 ViewModel）
│       │   ├── overview|bilibili|price|coupon|community/  # 分片：Search/PriceWatch ViewModel
│       │   ├── profile|settings|scripts/                  # 个人页 / 设置 / 脚本（ProfileViewModel）
│       │   ├── components/           # 通用组件：AppTopBar/SearchBar/PriceCard/SourceStatusRow/Shimmer…
│       │   └── theme/                # 设计令牌：Color/Type/Shape/Motion/Badge
│       ├── domain/                   # 领域层：ProductCandidateResolver（多源候选解析）
│       ├── worker/                   # 盯价 Worker（按平台分发）+ 开机自启
│       ├── util/                     # RateLimiter / WbiSigner / PriceFormatter
│       └── di/                       # Hilt 依赖注入
│
├── desktop/                          # Electron 桌面端（v2.6.0：手机 App 联动 + pricelens:// + 多盯价）
├── extension/                        # Chrome/Edge MV3 扩展（v1.0.0：商品页浮层 + B站评测/商单标记）
│   ├── src/main/
│   │   ├── crawlers/                 # 同源爬虫：jd/gwdang/bili/smzdm/manmanbuy
│   │   ├── cache/                    # JSON LRU/TTL 缓存 + settings 存储
│   │   ├── scripts/                  # 自定义脚本管理器（PowerShell 执行）
│   │   ├── index.js                  # 主进程：窗口 + 托盘常驻（盯价后台）
│   │   ├── ipc-handlers.js           # 主渲染进程通信（含 30min 盯价轮询）
│   │   └── preload.js                # 安全预加载脚本（白名单 API）
│   ├── src/renderer/
│   │   ├── js/components/            # UI 组件：价格图表/优惠券/脚本页/骨架屏
│   │   ├── css/                      # CSS 变量设计系统
│   │   └── index.html
│   ├── build/                        # 图标生成器 + NSIS 卸载片段 + icon.ico
│   ├── electron-builder.yml          # NSIS 安装器 + zip 便携版
│   └── package.json
│
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── LICENSE
├── README.md                         # 本文件
└── CHANGELOG.md                      # 变更日志（Keep a Changelog）
```

---

## 🔧 爬虫规范（双端共用）

```
同域名 ≤ 1 req/3s
并发域名 ≤ 3
超时 10s 重试 1 次
UA 轮换 ×5 池
403 熔断 5min
```
> 实现位置：Android → `util/RateLimiter.kt` + `data/remote/ApiClient.kt`  
> Desktop → `desktop/src/main/utils/rate-limiter.js` + `http-client.js`

---

## 🧪 验收清单（对照优化文档 §11）

- [x] 无障碍开启后打开京东商品页自动弹浮窗（价格/商品名/按钮）
- [x] 浮窗不遮挡操作、可拖动、可关闭、15s 自动消失
- [x] B站"翻车"红色 Chip / "推荐"绿色 Chip
- [x] 价格曲线：最低/最高虚线 + 当前脉冲点 + 大促灰线
- [x] "先涨后降"检测（≥7日均价 × 1.10）
- [x] 券一键复制 + Snackbar；值得买关键词高亮 + 值/不值进度条
- [x] 动画全部 `graphicsLayer` / `drawBehind` 绘制通道
- [x] 暗色模式跟随系统；后台盯价 30min 周期 + 电量约束
- [x] 缓存分级预算 ≤ 30MB；APK < 20MB（无序列化框架、无图表库）
- [ ] 真机指标（冷启动 < 800ms、60fps、Storage 占用）需实机验证

---

## ⚠️ 已知边界

1. **首次构建需 Android SDK**：本仓库为完整源码，未预编译；请在 Android Studio 中 Sync 后 Build
2. **电商控件 ID 随版本变化**：`PriceNodeMatcher` 三张 ID 表需实机用 Layout Inspector 校准；启发式兜底已保证不至于完全失效
3. **页面解析器随目标站改版需同步调整**：桌面端与 Android 端爬虫同源，改版需双端同步
4. **扩展协议联动需要桌面端 v2.5.0+**：`pricelens://` 在安装器/运行时会注册；未安装桌面端时浏览器会提示没有可处理的应用。扩展只做商品页浮层与 B 站评测，历史价/找券/盯价仍由桌面端本机请求。
5. **手机联动仅限可信局域网**：WebDAV 端点使用 HTTP + Basic Auth，没有 TLS；默认关闭、只接受私网/回环来源，请勿在公共 Wi-Fi 开启。需要同一 Wi-Fi 或 `adb reverse`，Windows 防火墙可能需放行对应端口。
6. **桌面端识货源受站点限制**：桌面端 v2.2.0 已移植识货兜底与商单/夸大标记；但识货 m 站接口 2026-10 实测对匿名请求常返回 `null`，此时桌面端如实降级（不伪造、不回退热榜），不影响值得买/找券/B 站等其它源

---

## 🤝 贡献指南

我们欢迎所有形式的贡献！

### 提交 PR 流程

1. Fork 本仓库
2. 创建特性分支：`git checkout -b feat/your-feature`
3. 提交变更：`git commit -m "feat: your feature"`
4. 推送分支：`git push origin feat/your-feature`
5. 发起 Pull Request

### 欢迎的贡献方向

| 类型 | 示例 |
|------|------|
| 🐛 **Bug 修复** | 爬虫解析失效、UI 异常、崩溃修复 |
| ✨ **新功能** | 新增电商平台支持、新增对比维度 |
| 🎨 **UI/UX 优化** | 动画优化、暗色模式适配、无障碍改进 |
| ⚡ **性能调优** | 启动速度、内存占用、缓存命中率 |
| 📚 **文档完善** | README、API 文档、使用教程、FAQ |
| 🌐 **国际化** | 多语言支持（i18n） |
| 🔧 **工程化** | CI/CD、自动化测试、依赖更新 |

### 代码规范

- **Kotlin**：遵循 [Android 官方代码风格](https://developer.android.com/kotlin/style-guide)，使用 `ktlint` + `detekt`
- **JavaScript**：Node 语法门禁（`npm run lint`，基于 `node --check`）
- **提交信息**：遵循 [Conventional Commits](https://www.conventionalcommits.org/) 规范（`feat:`, `fix:`, `docs:`, `chore:`, `refactor:` 等）

> 💡 提交前请运行本地检查：`./gradlew ktlintCheck detekt` (Android) / `npm run lint` (Desktop)

---

## ❓ 常见问题 (FAQ)

### 安装与运行

<details>
<summary><strong>Q: Android APK 安装后打不开 / 闪退？</strong></summary>

A: 请检查：
1. Android 版本 ≥ 8.0 (API 26)
2. 已授权**无障碍服务**（设置 → 无障碍 → PriceLens → 开启）
3. 已授权**悬浮窗权限**（设置 → 应用 → PriceLens → 显示在其他应用上层）
4. 若使用 Shizuku，请确保 Shizuku 服务正在运行
</details>

<details>
<summary><strong>Q: Windows 版解压后双击无反应？</strong></summary>

A: 请检查：
1. Windows 10/11 (x64)，不支持 32 位系统
2. 杀毒软件可能拦截 Electron 应用，请添加信任/白名单
3. 尝试以管理员身份运行 `PriceLens.exe`
4. 查看 `%APPDATA%\PriceLens\logs\` 下的日志排查
</details>

<details>
<summary><strong>Q: 如何验证下载文件完整性？</strong></summary>

A: Release 页面提供 SHA256 校验值，可用以下命令验证：
```bash
# Windows (PowerShell)
Get-FileHash -Algorithm SHA256 PriceLens-2.1.0-win.zip

# Linux/macOS
sha256sum PriceLens-2.1.0-win.zip
```
</details>

### 功能与使用

<details>
<summary><strong>Q: 为什么某些商品页读不到价格？</strong></summary>

A: 电商 App 控件 ID 随版本频繁变更，`PriceNodeMatcher` 采用启发式兜底匹配，但无法保证 100% 覆盖。遇到失效请提 Issue 并提供：
- 目标 App 版本号
- 商品链接/关键词
- Layout Inspector 截图（可选）
</details>

<details>
<summary><strong>Q: 盯价功能如何工作？会消耗电量吗？</strong></summary>

A: Android 端使用 `WorkManager` 周期性任务（默认 30 分钟），受系统电量优化策略影响，实际执行间隔可能延长。已加入电量约束：仅在充电/电量充足时执行网络请求。
</details>

<details>
<summary><strong>Q: 桌面端能否像手机端一样自动盯价？</strong></summary>

A: **已支持（v2.1.0）**。在「盯价」页设置目标价后，主进程以 30 分钟周期轮询慢慢买当前价，低于目标价时发系统通知；关闭窗口后应用驻留托盘继续轮询，重启后自动恢复任务。托盘右键菜单可「立即检查」或退出。
</details>

<details>
<summary><strong>Q: 数据存储在哪里？如何备份/迁移？</strong></summary>

A: 
- **Android**：`/data/data/com.pricelens/databases/` (Room) + 内存缓存
- **Windows**：`%APPDATA%\PriceLens\` (SQLite + IndexedDB)
- 备份：直接复制对应目录即可；跨设备迁移可导出 JSON（功能开发中）
</details>

### 隐私与安全

<details>
<summary><strong>Q: 会上传我的商品浏览记录吗？</strong></summary>

A: **绝不**。PriceLens 遵循 **本地优先** 原则：所有比价数据、搜索历史、盯价任务仅存储在本机，**零埋点、零上报、无账号体系**。详见 [隐私声明](PRIVACY.md)。
</details>

<details>
<summary><strong>Q: 为什么需要无障碍服务 / Shizuku 授权？</strong></summary>

A: 
- **无障碍服务**：读取商品页 UI 树提取价格/标题，实现"打开即比价"
- **Shizuku (ADB 权限)**：一键授权无障碍+悬浮窗+通知，并支持自定义脚本执行
- 权限最小化：仅在用户主动开启时生效，均可随时关闭
</details>

---

## 📚 文档体系

| 文档 | 说明 | 链接 |
|------|------|------|
| **README** | 项目总览、快速开始、功能介绍 | [README.md](README.md) |
| **变更日志** | 各版本更新记录（Keep a Changelog） | [CHANGELOG.md](CHANGELOG.md) |
| **爬虫规范** | 双端共用的反爬/限流/重试策略 | [README.md#爬虫规范双端共用](README.md#-爬虫规范双端共用) |
| **项目结构** | 代码目录组织与模块职责 | [README.md#项目结构](README.md#-项目结构) |
| **贡献指南** | PR 流程、代码规范、欢迎方向 | [README.md#贡献指南](README.md#-贡献指南) |
| **FAQ** | 常见问题分类解答 | [README.md#常见问题-faq](README.md#-常见问题-faq) |
| **隐私声明** | 数据收集/使用/存储说明 | [PRIVACY.md](PRIVACY.md) |
| **API 文档** | 爬虫接口、缓存层、IPC 通信 | [docs/API.md](docs/API.md)  |
| **开发指南** | 环境搭建、调试技巧、发布流程 | [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md)  |
| **准确性方法论**（v2.9.0） | 信息源不准确的成因、8+ 源实测矩阵、M1–M14 方法与 18 条规则 | [docs/research/2026-11-信息源准确性-方法论.md](docs/research/2026-11-信息源准确性-方法论.md) |
| **价保与防套规则**（v2.9.0） | 各平台价保窗口/起算/例外/入口、算法与单测矩阵 | [docs/research/2026-11-价保与防套-规则.md](docs/research/2026-11-价保与防套-规则.md) |
| **2.9.0 真机验证** | 设备/权限/演示数据/截图/DB/通知证据与问题修复表 | [docs/verification-2.9.0/README.md](docs/verification-2.9.0/README.md) |
| **GitHub Wiki** | 社区维护的扩展文档 | [Wiki](https://github.com/wuliao00/PriceLens/wiki) |

> 📝 标记 `*(待创建)*` 的文档欢迎社区贡献，请参考 [贡献指南](README.md#-贡献指南)

---

## 🙏 致谢

PriceLens 的部分数据来自第三方网站的公开页面，感谢以下项目与平台（各平台页面的解析规则均由本项目自行分析编写，以下平台与插件未向本项目贡献任何代码）：

- **慢慢买**（<https://www.manmanbuy.com/>）：盯价模块的历史价格与当前价数据源；
- **什么值得买**（<https://www.smzdm.com/>）：社区爆料与「优惠券频道」——找券模块当前的数据源（购物党全站风控后，2026-09 切换）；
- **购物党**（<https://www.gwdang.com/>）：历史版本曾作为找券数据源，现已不可用；其官方油猴脚本[《网购比价领券神器—购物党》](https://greasyfork.org/zh-CN/scripts/436876)（作者：购物党，安装量 30 万+，2025-09 仍在更新）仍可作为浏览器伴侣——在浏览器中安装它可秒查站内 365 天历史价格曲线、全网同款比价与隐藏券，再配合 PriceLens 完成盯价、评测与社区验证。注意：该脚本包含官方领券与红包推广内容，请自行判断后使用；追求无推广体验可选《TENG 购物党比价脚本【官方纯净版】》（作者 samisold，无推广内容，但更新频率较低）。
- **京东、当当、识货、哔哩哔哩**等平台的公开页面数据。

> ⚠️ 以上数据均抓取自公开页面，本项目未获得上述平台的官方授权；若侵犯了您的权益，请联系我们删除。

---

## 📄 许可证

**MIT License** - 详见 [LICENSE](LICENSE)

> **永久免费承诺**：没有付费版、没有会员、没有内购。  
> 任何收费分发行为均为欺诈。分发请保留本声明与 LICENSE。

---

## 🔗 相关链接

- **GitHub 仓库**：https://github.com/wuliao00/PriceLens
- **Issue 反馈**：https://github.com/wuliao00/PriceLens/issues
- **Release 下载**：https://github.com/wuliao00/PriceLens/releases
- **变更日志**：[CHANGELOG.md](CHANGELOG.md)
