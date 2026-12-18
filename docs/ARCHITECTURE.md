# PriceLens 架构说明

> 本文按当前代码整理（Android `versionName 3.0.0` / `versionCode 34`）。接口字段与排障细节见 [API.md](API.md)、[DEVELOPMENT.md](DEVELOPMENT.md)，发布流程以仓库脚本与 CI 为准。

## 1. 仓库与模块

| 目录 | 职责与关键落点 |
|---|---|
| `app/` | Android 客户端（Kotlin + Jetpack Compose + Hilt + Room + OkHttp），包根 `com.pricelens` |
| `desktop/` | Electron 桌面端：主进程 `src/main`（窗口/托盘、`crawlers/`、`cache/`、`scripts/`、`mobile-sync-server`、`ipc-handlers`、`preload`）与 `src/renderer`（原生 JS/CSS 界面） |
| `extension/` | Chrome/Edge Manifest V3 扩展：商品页浮层、B 站评测/商单标记，经 `pricelens://` 唤起桌面端（`manifest.json` / `content.js` / `background.js` / `rules.json`） |

`app/src/main/java/com/pricelens/` 主要包：

- `ui/`：Compose 页面与分片 ViewModel —— `overview/SearchViewModel`（搜索编排）、`price/PriceWatchViewModel`、`autotrack/AutoTrackViewModel`、`profile/ProfileViewModel`、`settings/*`（含官方数据源）；`components/` 通用组件、`theme/` 设计令牌、`common/AsyncValue`（`Idle / Loading / Success / Error(fallback)`）。
- `data/remote/`：数据源客户端与解析器 —— `JdApi`、`JdUnionOfficialApi`、`PddDdkApi`、`OfficialSearchService`、`PddPromoCache`、`DangdangApi`、`ShihuoApi`、`SmzdmApi`、`GwdangApi`、`ManmanbuyApi`、`BiliApi`、`LinkstarsApi`、`ApiClient`、`CrawlerResult`。
- `data/repository/`：取数编排 —— `PriceRepository`（三级缓存）、`KeywordPriceSearch`（同款搜索取价）、`AutoTrackRepository`、`PriceProtectionRepository`、`SettingsRepository`、`CacheCodec(s)`、`Singleflight`、`SourceHealth`、`CurveMerge`。
- `data/local/` 与 `data/cache/`：Room `AppDatabase`、实体/DAO、`DayCurve`；`TLRUCache` 与 `CacheCleanupWorker`；`data/backup/` 为备份编解码与 WebDAV。
- `domain/`：纯逻辑 —— `ProductCandidateResolver`、`AutoTrackPolicy`、`PriceProtection`、`WatchTargetPolicy`、`CandidateRanking`、`KeywordCandidateGuard`、`OfficialOfferConfidence`、`PriceAdvice`、`PriceSample` 等。
- `util/`：`SecretStore`、`RateLimiter`、`QueryRelevance`、`SearchQueryCleaner`、`WbiSigner`、`PriceFormatter`、`ShizukuHelper` 等。
- 其他：`accuracy/`（准确性引擎）、`accessibility/`（无障碍读价/浮窗）、`worker/`（盯价/自动追价/清理/开机）、`coupon/`（找券与 AI 接缝）、`rules/`（规则提取/合并/同步）、`widget/`、`service/`、`keepalive/`、`update/`、`community/`、`di/AppModule`。

## 2. 搜索流水线

1. **入口**：`SearchViewModel.search(keyword)` 提交即搜；新搜索取消旧 `searchJob`，并复位实时价/来源/到手价/准确性快照。关键词由 `SearchQueryCleaner` 清洗；能识别出京东 SKU 时走 SKU 精查。
2. **候选解析**：纯关键词先 `ProductCandidateResolver.resolvePrimary`（当当 → 值得买爆料），识货在并行任务中按需兜底；京东链接走 `PriceRepository.getJdProduct`。展示层对候选做相关性门控，旧商品候选不会挂到新关键词上。
3. **并行取数**：每路独立 `AsyncValue` —— 京东直查、历史价（慢慢买 + 本机自采曲线，`getPriceHistory`；历史 URL 只认本轮候选自己的 SKU）、B 站评测、找券、值得买爆料、识货；到手价由 `NetPrice.of(candidate.price, coupons)` 计算。
4. **收尾**：全部 `jobs.join()` 后关闭 loading、刷新来源结局，再调用 `buildAccuracySnapshot` 生成准确性快照（见下节）。
5. **后台同款搜索**：`KeywordPriceSearch` 将“商品标题 → 关键词 → 既有搜索源候选（当当/识货/值得买）→ 严格同款校验 → 带来源样本”收口到一处；京东目标优先直查（`JdApi` → `LinkstarsApi` 兜底），直查没有 live 价才用关键词搜索补缺。候选必须过 `AutoTrackPolicy.matchOffer`（`QueryRelevance` 严格相关性）与比值带 `0.5~2.0`，否则本轮无价；单轮失败源闩锁、每轮目标数有上限。产出 `PriceSource.KEYWORD_SEARCH`（「同款搜索价」），供 `WatchCheckRunner`（盯价）与 `PriceProtectionRepository`（价保）复用。
6. **缓存与降级**：`PriceRepository` 的每个方法声明 `CachedSource`：L1 内存 `TLRUCache`（8MB）→ L2 Room（结构化 `products` + 通用 `cache_entries`）→ L3 网络；`Singleflight` 合并同 key 并发请求；`SourceHealth` 连续失败后进入冷却并回退旧快照；`staleKeys` 向 UI 暴露降级旧数据。缓存 key 如 `jd:product:<sku>`、`mmb:history:<url>`、`gwd:coupon:<kw>`、`smz:search:<kw>`、`dd:search:<kw>`、`sh:search:<kw>`、`bili:search:<kw>`。
7. **失败语义**：`CrawlerResult` 显式区分 `Success / Empty / Blocked / Network`；关键词列表通道把 `Blocked/Network` 作为类型化失败冒泡，不伪装成空结果。

## 3. 准确性 / 置信度引擎（`accuracy/`）

- **唯一出口**：`PriceAccuracyEngine.evaluate(AccuracyInput): AccuracySnapshot` 是纯函数（无 Android 依赖、无 I/O、无时钟/随机）；`SearchViewModel.buildAccuracySnapshot` 在并行任务全部 join 后调用；UI 只消费不可变的 `AccuracySnapshot`。
- **证据与口径**：`PriceBasis` 区分 `PAGE`（无障碍页面实时价，最高信任）、`NET`（到手价）、`COUPON_AFTER`（券后价）、`REFERENCE`（历史最低等参考值）、`UNKNOWN`（候选价、历史当前价等）。只接受有限且 >0 的真实价格，不补 0、不补旧价。`AccuracyInput` 还带 `sourceCells` 来源健康板。
- **准入守卫**：候选价不过 `RelevanceGuard.isLikelySameProduct`（关键词相关 + 无配件/资源机等否定词 + 价格比值带）时相关度压到 0.2，被引擎按 `RELEVANCE_FLOOR = 0.6` 剔除；值得买爆料价是参考值，不进现价共识；识货等额外远端价须文本同款且与参照价比值在 `0.5~2.0`，没有参照价则整表不收。
- **共识与冲突**：可比现价两两相对差 ≤ `CONSISTENT_DIFF = 5%` 记一致，≥ `CONFLICT_DIFF = 15%` 记硬冲突，中间记口径差异；券口径另有 `AccuracyConflict` 检查。
- **离群与时鲜**：中位数 + MAD（修正 Z 阈值 `3.5`）判离群，小样本用 `max/min > 2.0` 兜底；数据年龄 > `24h` 记 stale 并降档，时刻未知不算新鲜。
- **档位**：`ConfidenceLevel.HIGH / MEDIUM / LOW / UNKNOWN`（多源新鲜一致 → HIGH；单源新鲜、两源一致但时鲜或相关性不足、可解释口径差异 → MEDIUM；只有历史或参考值、来源冲突、过期 → LOW；无可用价格 → UNKNOWN）。
- **输出**：0..100 可解释评分（一致性 40 / 相关性 20 / 时鲜 20 / 来源多样 10 / 无冲突 10）、≤14 字 `headline`、≤3 条带具体数字与来源名的 `reasons`、冲突列表 `conflicts`、`evidence`、来源健康板 `sourceBoard`（`SourceState`: `OK / DEGRADED / BLOCKED / STALE / UNKNOWN`）。
- **反馈**：`AccuracyFeedbackStore` 把「这条不对」追加写入本机 `filesDir/accuracy_feedback.jsonl`，不上传。

## 4. 官方数据源与安全边界

### 4.1 京东

- **基础查价**：`JdApi.getPrices` 调 `p.3.cn/prices/mgets` 批量查价，`getProduct` 解析 `item.m.jd.com/product/<sku>.html` 的标题/主图；`p.3.cn` 不可达时保持「无价」，不猜。`KeywordPriceSearch` 里京东直查另有 `LinkstarsApi.lookupSku` 兜底。
- **京东联盟官方 API**：`JdUnionOfficialApi.fetchJingfen` 调 `https://api.jd.com/routerjson` 的 `jd.union.open.goods.jingfen.query`（基础权限包的联盟精选商品池，不是关键词搜索；`goods.query` 未获批不调用），MD5 签名。目前仅设置页 `JdOfficialSourcesBlock` 用于保存凭证、拉取精选、展示推广参考价/券/佣金率。

### 4.2 拼多多

- **官方客户端**：`PddDdkApi.search` 调 `https://gw-api.pinduoduo.com/api/router` 的 `pdd.ddk.goods.search`；签名 `MD5(client_secret + 按参数名升序拼接的 k+v + client_secret)` 转大写；参数含 `client_id`、`timestamp`、`keyword`、`page_size`(10–100)、`pid`（已授权备案的推广位）。金额字段以分返回，`promotion_rate` 为千分比。价格/券是多多进宝推广口径，不是 App 结算价。
- **统一服务**：`OfficialSearchService.searchPdd(creds, keyword, pageSize, useCache)` 收敛「读本机凭证 → 查本地缓冲 → 未命中调官方 → 成功后回写」；命中（含空列表）直接返回；失败以 `Result.failure` 返回且不写缓存。`pddCredentials(context)` 要求 Client ID 与 Secret 均非空，PID 为空回退内置公开 PID。设置页 `PddOfficialSourcesBlock` 用 `useCache = false` 手动测试（成功后仍回写缓冲）。
- **本地缓冲**：`PddPromoCache.shared` 是进程级内存 LRU：TTL 30 分钟、最多 24 条，key = `clientId|pid|规范化关键词`；空结果也缓存；无磁盘持久化。
- **空结果推广**：`OverviewScreen` 仅在空态成因为 `NO_MATCH`（搜过但没匹配上）时渲染 `PddPromoEmptyBlock`。未配置凭证不请求；失败或无可展示条目时静默隐藏，不打断空态。有结果时以「推广」徽标 + 佣金披露展示（最多 4 条），不影响搜索结论。展示前经 `OfficialOfferConfidence.filterAndRank(keyword, items)` 做「关键词 vs 标题」相关度守卫：只放行 HIGH/MEDIUM，HIGH 排在 MEDIUM 前；缓存只存官方原始条目，每次读取重新过滤。当前推广块与设置页共用同一个 `PddPromoCache.shared`。

### 4.3 凭证与 SecretStore 安全边界

- **只存本机**：凭证统一经 `SecretStore`（`AndroidKeyStore` 内生成的不可导出 AES-256-GCM 密钥，alias `pricelens_secret_key`）加密；密文按 `IV || CipherText` Base64 写入 `SharedPreferences("secret_prefs")`；解密失败按“无凭证”返回 `null`，不抛异常。旧明文 prefs 的 `mmb_cookie` / `linkstars_apikey` 在启动时一次性迁入并删除明文。`AndroidManifest.xml` 设置 `android:allowBackup="false"`；凭证不进备份、不写日志、不上传自有服务器。
- **受管键**：`SecretKeys` 包含慢慢买 Cookie、星罗 apikey、WebDAV 地址/账号/密码、京东联盟 `JD_UNION_APP_KEY / JD_UNION_APP_SECRET / JD_UNION_PID`、拼多多 `PDD_DDK_CLIENT_ID / PDD_DDK_CLIENT_SECRET / PDD_DDK_PID`。
- **APK 内置物**：只内置公开的推广位 PID（`PddPromoDefaults.PID`，本身会出现在每条推广链接中，不属于密钥，用户可在设置里覆盖）。**Client ID / Client Secret 以及京东联盟 appkey/secretkey 绝不内置进 APK**，均由用户在本机设置页填写后经 `SecretStore` 加密保存；缺 Client ID/Secret 时空结果推广完全不发请求。
- **端侧 AI 边界**：`coupon/ai` 只交付接缝与策略（`FallbackExtractor`、`OnDeviceAiPolicy.eligible(...)` 默认关闭）及 `assets/ai/` 提示词/GBNF 语法；仓库不携带模型权重或预编译 `.so`，原生推理默认不编译（仅显式传 `-Ppricelens.llamaDir` 才启用 CMake/NDK）。

## 5. 构建与测试

**Android**（JDK 17；`compileSdk`/`targetSdk` 35，`minSdk` 26；debug 包名后缀 `.dev`）：

```powershell
.\gradlew.bat test                    # JVM 单元测试
.\gradlew.bat ktlintCheck             # 代码风格门禁
.\gradlew.bat :app:assembleDebug      # 调试包（com.pricelens.dev）
.\gradlew.bat :app:assembleRelease    # 发布包；签名从 local.properties 读取
```

Linux/macOS 用 `./gradlew` 替换 `.\gradlew.bat`；签名键为 `PRICLENS_STORE_FILE / PRICLENS_STORE_PASSWORD / PRICLENS_KEY_ALIAS / PRICLENS_KEY_PASSWORD`（未配置时 release 不签名）。Windows 出包脚本为 `build-apk.ps1`。

**桌面端**（Node >= 18）：

```powershell
cd desktop
npm ci
npm test            # node _unit_check.js
npm run lint        # node build/lint.js
npm run dev         # Electron 开发模式（electron . --dev）
npm run build       # electron-builder：NSIS 安装器 + ZIP 便携版
```

**浏览器扩展**：无构建步骤，Chrome/Edge 开发者模式加载 `extension/` 目录（Manifest V3）。

**CI**：`.github/workflows/ci-cd.yml` 执行 `./gradlew test --no-daemon`、`ktlintCheck`、`:app:assembleDebug`、`:app:assembleRelease`，以及桌面端 `npm ci`、`npm run lint`、`npm test --if-present`、`npm run build`。

## 6. 延伸阅读

- [README](../README.md)：功能、安装、使用与 FAQ
- [API.md](API.md)：数据源接口、缓存键与 IPC 说明
- [DEVELOPMENT.md](DEVELOPMENT.md)：环境搭建、调试技巧与发布流程
- [verification-2.9.0](verification-2.9.0/README.md)：真机验证记录
- [PRIVACY.md](../PRIVACY.md) · [SECURITY.md](../SECURITY.md) · [CHANGELOG.md](../CHANGELOG.md)
