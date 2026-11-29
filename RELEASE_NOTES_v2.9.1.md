# PriceLens 2.9.1

> 安全与准确性补丁：修复 Shizuku UserService 调用方校验缺失（P0）、开机接收器导出、WebView 域名锁；
> 桌面端凭证明文落盘改为 safeStorage 加密、局域网同步 token 每次启用/启动轮换；
> 关键词同款候选增加附加闸，品类词表补全。Android 目标：versionCode 29 / 2.9.1。

## 安全修复（来自 2026-11 外部审计）

- **P0 · Shizuku UserService 调用方校验**：`ShizukuShellService` 跑在 shell（ADB）UID 下，
  原来只靠"由本应用 bind"来信任调用方；任何持有 Shizuku 权限的应用都能 bind 同一个 UserService
  并直接调 `exec`，等于借本应用拿到 shell。
  现在每次 `exec` 先校验 `Binder.getCallingUid()`：服务端用 shell 自己的
  `pm list packages -U <本应用包名>` 反查该 UID 是否确实属于 PriceLens（`ShellCallerGuard` 纯函数，
  整行精确匹配，`com.pricelens` 与 `com.pricelens.dev` 不会互相串），不通过直接返回固定文案并记日志。
  校验失败默认拒绝；`pm` 超时 3s，不会阻塞 Binder 线程。自定义脚本功能保留（调用方仍必须是本应用）。
- **P1 · 开机接收器**：`BootCompletedReceiver` 从 `exported="true"` 改为 `false`（BOOT_COMPLETED 是系统广播，
  非导出接收器照常投递；伪造 intent 无意义）。
- **P1 · 慢慢买历史页 WebView 域名锁**：`MmbHistoryActivity` 补 `shouldOverrideUrlLoading`，
  只允许 `manmanbuy.com` 及其子域（http/https）；与登录页共用 `ManmanbuyHosts` 白名单，
  覆盖 `evilmanmanbuy.com`、`manmanbuy.com.evil.com`、`javascript:`/`data:` 等绕过写法。
- **P1 · 桌面端凭证明文落盘**：`settings.json` 里 `linkstars_apikey` / `mmb_cookie` / `mobileSyncToken`
  改用 Electron `safeStorage`（Windows DPAPI）加密，格式 `enc:v1:<base64>`；启动自动迁移旧明文、
  坏密文清空并告警、系统加密不可用时明文回退且只 warn 一次；写入仍走 tmp+rename 原子写并串行化。
- **P2 · 局域网同步 token 长期复用**：手机联动口令改为**每次启用 / 每次启动恢复都重新生成**，
  运行中立即生效，落盘自动加密；旧的抓包 token 不再长期有效（需要重新从设置页复制给手机）。

## 准确性修复（针对审计里的匹配逻辑）

- **关键词同款候选附加闸**（`KeywordCandidateGuard`）：`AutoTrackPolicy.matchOffer` 只做相关性 + 正价、
  比值窗口 0.5–2.0 太松的问题，对 `KEYWORD_SEARCH` 通道再拦三类候选：
  二手/官翻/激活机、多机型混卖链接、内存+存储组合与目标不一致（如目标 16GB+512GB 的候选 8GB+128GB；
  支持 1TB 归一为 1024GB）。有平台 ID 的直查/慢慢买/星罗样本不经过此闸。
- **品类词表补全**（Android `CandidateRanking` 与桌面 `ranking.js` 同步）：从 7 个品类扩到 49 个
  （显示器/家电/键鼠/路由/扫地机/鞋服/母婴等），只用多字词避免误命中"包装/套餐"。

## 站点与发布链路

- **GitHub Pages 404 修复**：新增 `docs/index.html` 落地页（简介 + 下载 + 真机截图 + 功能/隐私说明），
  CI 的 Pages 部署步骤原本就在，缺的是 `docs/` 根索引文件；README 增加在线介绍页入口。
- **发布链路**：CI 现在同时支持「GitHub Release 事件」与「直接推 `v*` tag」两种发版方式；
  tag 触发时用仓库里的 `RELEASE_NOTES_<tag>.md` 作为正文，并把 CI 实际构建出的 APK sha256/size
  自动追加进 Release 正文（避免正文手抄哈希与产物不一致）。

## 测试

- 新增 JVM 单测：`ShellCallerGuardTest`、`ManmanbuyHostsTest`、`KeywordCandidateGuardTest`；
- 桌面端 `node _unit_check.js` 84 项通过（含 6 条加密/迁移断言），`npm run lint` 46 个 JS 文件通过；
- CI：单元测试 / 找券流水线门禁 / ktlint / Debug 构建 / Desktop / Security / Pages 全绿（发布前以 run 为准）。

## 产物校验（2026-11-29 正式发布）

- `PriceLens-2.9.1.apk` — 3,689,348 B
  - sha256 `aa7c76fa5ff2e2d4dc711ddf0c7ecb93e3f7d78b1e2cad8751e2a80e1de04991`
  - 证书 DN `CN=wuliao00, OU=PriceLens, O=PriceLens, L=Internet, C=CN`
  - 证书 SHA-256 `c759cbb8ca2bda75799d75336d615390ec5737d83cb588703bef09821205b5e0`
    （与 2.7.0–2.9.0 同一把 release 密钥，可直接覆盖升级）
  - Gitee 免登录直链：`https://gitee.com/wuliao11541/PriceLens/raw/dist/PriceLens-2.9.1.apk`
  - GitHub Release：`https://github.com/wuliao00/PriceLens/releases/download/v2.9.1/PriceLens-2.9.1.apk`
- 构建链路：推 `v2.9.1` tag 触发 GitHub Actions（ubuntu-latest / JDK 21）：单元测试 → ktlint →
  Debug 构建 → 用正式 release keystore 签名 `assembleRelease` → Create Release（正文自动追加
  APK sha256/size）。真机已验证 2.9.1 覆盖安装 2.9.0（versionCode 27→29，`firstInstallTime` 不变）。
- 站点：`https://wuliao00.github.io/PriceLens/` 落地页随 main 自动部署。


- **官方 API 与 ID 匹配**：淘宝客/京东联盟/多多客的官方 API 需要申请 appkey/secret，跨平台同款需要用户确认
  一次商品映射；这两件不是代码内部能凭空补的，见 `docs/security/2026-11-audit-response.md` 的路线图。
- **远程清单签名**：`update.json` / `rules/manifest.json` 目前仍只靠 HTTPS + sha256，
  加签名需要先确定密钥托管与轮换方式（仓库 secret / 离线密钥），未在本版强行引入半套签名。
- 京东 p.3.cn / item 端点仍不可达；价保金额仍是"名义差额"，以平台规则为准。
