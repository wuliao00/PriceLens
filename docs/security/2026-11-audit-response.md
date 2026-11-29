# 2026-11 外部审计 · 处置记录与事实核对

> 审计对象：`wuliao00/PriceLens` 全仓（Android / Electron / 扩展）。
> 本记录对应修复版本：**2.9.1（versionCode 29，2026-11-29）**。
> 原则：能代码修的直接修并给证据；需要外部凭据/密钥托管的进路线图，不引入半套安全机制。

## 1. 逐条处置

| 审计编号 | 结论 | 处置 | 证据 |
|---|---|---|---|
| P0-1 Shizuku 无限制 shell | **成立** | 每次 `exec` 校验调用方 UID：`Binder.getCallingUid()` + shell 侧 `pm list packages -U <包名>` 反查（`ShellCallerGuard`）。整行精确匹配，dev/release 包不串；`pm` 3s 超时默认拒绝；失败只记日志。 | `ShizukuShellService.kt`、`ShellCallerGuard.kt`、`ShellCallerGuardTest`（7 例） |
| P1-2 BootCompletedReceiver 导出 | **成立** | `android:exported="false"`（系统广播照常投递）。 | `AndroidManifest.xml` |
| P1-3 桌面凭证明文落盘 | **成立** | `safeStorage`（DPAPI）加密三个敏感字段，`enc:v1:` 格式；旧明文启动迁移、坏密文清空告警、不可用明文回退（只 warn 一次）；原子写 + 串行化。 | `desktop/src/main/cache/storage.js`、`desktop/_unit_check.js`（6 例） |
| P1-4 MmbHistory 缺域名锁 | **成立** | 补 `shouldOverrideUrlLoading`；与登录页共用 `ManmanbuyHosts`（http/https + `manmanbuy.com` 及子域）；拒绝 `evilmanmanbuy.com`、`manmanbuy.com.evil.com`、`javascript:` 等。 | `MmbHistoryActivity.kt`、`ManmanbuyLoginActivity.kt`、`ManmanbuyHosts.kt`、`ManmanbuyHostsTest`（4 组） |
| P1-5 远程清单无签名 | **成立，未在本版实现** | `update.json` / `rules/manifest.json` 仍为 HTTPS + sha256 信任模型。加签需要先定密钥托管/轮换（仓库 secret、离线密钥、CI 签名步骤），否则会做出"看起来安全但密钥在仓库里"的假修复。见 §3 路线图。 | `rules/RuleSyncRepository.kt`、`rules/manifest.json`、`docs/DEVELOPMENT.md` |
| P2-6 LAN token 长期复用 | **成立** | 每次启用、每次启动恢复都重新生成 token（运行中立即生效），落盘自动加密；旧 token 失效，需重新复制给手机。 | `desktop/src/main/ipc-handlers.js` |
| Pages 404 | **成立（但原因不同）** | CI **本来就有** `docs-deploy` 步骤（`upload-pages-artifact path: docs` → `deploy-pages`）；缺的是 `docs/index.html`，所以根路径 404。本版补了落地页并加 README 入口。 | `.github/workflows/ci-cd.yml`（docs-deploy job）、`docs/index.html` |

## 2. 对审计报告的几处事实更正

1. **"CI 工作流里没有 Pages 部署步骤"不成立**：`ci-cd.yml` 的 `docs-deploy` job 会部署 `docs/`；
   404 是缺索引文件，不是缺步骤。
2. **P0 建议的修复片段不可直接用**：Shizuku UserService 进程运行在 **shell UID** 下，
   `Process.myUid()` 不等于本应用 UID；`Shizuku.getCallingUid()` 也不是给 UserService 端用的 API。
   实际可用的是 `Binder.getCallingUid()` + 反查 UID 归属（本版实现）。
3. **`MmbHistoryActivity` 路径**是 `app/src/main/java/com/pricelens/ui/settings/MmbHistoryActivity.kt`
   （不是 `ui/main/`），内容与审计描述一致（确实缺域名锁）。
4. **"拼多多 min_group_price 单位是分"**：本仓库当前**没有接入拼多多官方 API**，
   也没有 `min_group_price` 的读取代码；该条属于"未来接入时要注意"，不是现存缺陷。
5. **"关键词搜索 referenceOnly=false"是设计而非疏漏**：2.9.0 的自动追价对非京东平台只有关键词通道，
   若一刀切改成 referenceOnly，自动追价会失去通知能力。本版的折中是保留通道 + 增加
   `KeywordCandidateGuard`（二手/多机型/规格组合不一致拦截），并在通知文案保留「同款搜索价」标注。
6. 品类词数量确认只有 7 个（手机/平板/笔记本/手表/耳机/相机/电视），本版扩到 49 个并两端同步。

## 3. 路线图（需要用户/产品决策或外部凭据）

### 3.1 官方 API 与 ID 匹配（准确性根因）

- 淘宝客（`taobao.tbk.dg.material.optional`，需 appkey/secret）、京东联盟
  （`jd.union.open.goods.query`，需 appKey/appSecret）、多多客（`pdd.ddk.goods.search`，需
  clientid/clientsecret）都需要**账号与密钥**，且联盟价是"推广价"、与页面价有差，UI 仍需标参考价。
- 跨平台同款对齐：`skuId ≠ item_id ≠ goods_id`，无法自动对齐；建议"用户确认一次映射 + 本地缓存 +
  按 ID 追踪"，标题匹配只用于候选推荐、不用于触发通知。这需要改产品交互与 DB schema，不是小补丁。
- 密钥落点：Android 用现有 `SecretStore`（AndroidKeyStore），桌面用 `safeStorage`（本版已具备）。

### 3.2 远程清单签名

- 建议方案：Ed25519/ECDSA 离线签名 + 公钥编进 APK；`update.json` 与 `rules/manifest.json` 旁挂
  `<name>.sig`；CI 只做验签（公钥在仓库），发布人用离线私钥签名；私钥不进仓库、不进 CI。
- 需要先确定：私钥保管人、轮换策略、旧版本兼容窗口（新客户端严格要求验签，老客户端保持 HTTP+sha256）。
- 未在本版实施，避免"签名密钥在仓库/GitHub secret 里却号称端到端可信"。

### 3.3 其他

- 京东 p.3.cn / item 端点不可达：短期只能继续"直查优先、同款搜索价补缺"，文案已标注来源；
  恢复需等上游或改用官方联盟 API。
- SMZDM 的 Googlebot UA 伪装：长期应转用户辅助抓取（用户粘贴/分享链接），避免 ToS 与失效风险。
- LAN 同步可加自签名 HTTPS；当前内网 + 随机 token + 每次轮换已把抓包窗口压到单次会话。

## 4. 本版验证记录（2026-11-29）

- **CI**：开发分支（`develop`）单元测试 / 找券流水线门禁 / ktlint / Debug 构建全绿；
  主分支（含 `update.json` 校验与 Pages 部署）全绿；`v2.9.1` tag 触发的签名构建 + Create Release 成功。
- **产物**：`PriceLens-2.9.1.apk` 3,689,348 B，sha256
  `aa7c76fa5ff2e2d4dc711ddf0c7ecb93e3f7d78b1e2cad8751e2a80e1de04991`；GitHub Release 资产摘要、
  Gitee raw 下载、`update.json` 三处逐字节一致。
- **签名**：`apksigner verify --print-certs` 与 `apksig` 独立校验均为 verified，
  证书 `CN=wuliao00, OU=PriceLens`、SHA-256 `c759cbb8…05b5e0`（与 2.7.0–2.9.0 同一把）。
- **真机**：vivo V2156A 从 2.9.0 覆盖安装 2.9.1（versionCode 27→29，
  `firstInstallTime` 保持 2026-10-07，数据保留）。
- **Pages**：`https://wuliao00.github.io/PriceLens/` 返回 200 并渲染落地页；截图资源
  `verification-2.9.0/...` 也 200（页面按 Actions 产物根路径解析相对资源）。
- **发布通道**：`v2.9.1` tag → CI 用正式 release keystore 签名 → Release 正文自动追加 APK sha256/size。

## 5. 路线图执行建议（按性价比排序）

1. 先接**官方联盟 API + 用户确认一次商品映射**（准确性根因），从京东/淘宝开始；无密钥时保持现有降级。
2. 再做**远程清单签名**（update.json + rules manifest 一起），先定私钥托管方式，再改客户端与 CI。
3. 最后处理 SMZDM UA 与 LAN HTTPS 这类"体验/合规"项；它们不影响当前主流程安全边界。

