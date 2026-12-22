# Changelog

本项目所有显著变更记录于此文件。

格式基于 [Keep a Changelog](https://keepachangelog.com/zh-CN/1.1.0/)，
版本号遵循 [SemVer](https://semver.org/lang/zh-CN/)。

## [3.1.0] - 2026-12-22

> 把「评测视频的商单识别」从词库标记升级成抓字幕 + 大模型判案（移植开源项目「诚实豆沙包」的判案逻辑）；
> 新增「只供学校交流使用」的首启准入声明。
> Android `versionCode 35 / versionName 3.1.0`；与 3.0.0 同一把 release 密钥，可直接覆盖升级。

### 新增

- **AI 恰饭鉴定**（评测段逐条视频）：`BiliApi.fetchVideoDetail` 抓判案材料
  （简介 / 标签 / 字幕 / 同期撞车簇 / 互动数据）；`SponsorJudgePrompt` 移植判案哲学、四个思想实验、
  判例锚点与语气铁律，附数据面「生死线」判定（弹幕率 < 0.1%、新视频豁免、工具形态豁免）；
  `SponsorVerdict` 承接本地确定性纪律（B/C 档固定鼓励语、S/A 恒有嫌疑、C 档不给嘴替、A 档不许定罪词、
  嘴替时间戳必须在字幕里真实存在）；7 天结论缓存；`SponsorVerdictSheet` 判词 / 证据时间点跳转 / 嘴替 /
  依据充分度 / 免责脚注。
- **多服务商接入层** `LlmProviders` + `LlmClient`：DeepSeek / Anthropic / Kimi / Gemini / Qwen 五家统一出口；
  自定义 Base URL 只允许 https + 官方域名白名单（UI 与网络层各校验一次）；90s 读超时；
  API Key 走 `SecretStore`（KeyStore AES-GCM）。
- **设置页新增「AI 恰饭鉴定」**：服务商 / 模型 / 接口地址 / Key 脱敏 / 测试连通；评测列表卡片新增
  档位胶囊（情商 S/A/B/C）与「AI 鉴定」入口。
- **首启「使用范围声明」**：只供学校交流使用；15 秒读秒后才能同意；不可点外部或返回键绕过；
  「不同意并退出」→ 退到桌面且不写已同意；老用户升级也要重读；设置页「关于」可随时重看。

### 修复

- `BiliApi` 字幕轨获取补上 wbi 签名版（免签名 `/x/player/v2` 只有残缺预览轨）。

### 测试

- 新增 `SponsorVerdictParserTest` / `LlmProvidersTest` / `SponsorJudgePromptTest` 共 27 例。

### 文档

- `PRIVACY.md` 补充「AI 恰饭鉴定」数据流与安全边界。

## [3.0.0] - 2026-12-18

> 框架优先的「可信 · 零点击 · 精简」版本：官方数据源收敛为一个 `OfficialSearchService`；空结果推广加
> **相关度/置信度守卫**（只展示高相关/相关条目并显式标级）；规则/规格文档大胆瘦身并新增单一架构说明。
> Android `versionCode 34 / versionName 3.0.0`；与 2.9.5 同一把 release 密钥，可直接覆盖升级。

### 框架与可读性

- **`OfficialSearchService`**（`data/remote`）：把「读取本机凭证 → 查 30 分钟 TTL 缓冲（含空结果）→ 未命中才调
  `PddDdkApi.search` → 成功后回写 → 失败不缓存」收敛到一处；`pddCredentials(context)` 只认 SecretStore 里本机保存的
  Client ID / Secret（任一为空返回 null），PID 用「设置值优先，否则内置公开 PID」。
- **设置页官方数据源拆分**：`OfficialSourcesSection.kt` 从 205 行混合体收成 **25 行**薄容器
  （`JdOfficialSourcesBlock` + 分隔线 + `PddOfficialSourcesBlock`）；京东 UI/状态原样迁移到 `JdOfficialSourcesBlock.kt`（201 行，
  核心 154 行逐字节一致）；拼多多测试按钮改走 `OfficialSearchService.searchPdd(useCache = false)`，界面/文案/状态不变。
- **文档瘦身（大胆删除规则/路线图累赘）**：删除 5 份大文档——`docs/ROADMAP-文档落地对照.md`、`docs/research/2026-11-信息源准确性-方法论.md`、
  `docs/research/2026-11-价保与防套-规则.md`、`docs/端侧AI兜底.md`、`docs/REGRESSION_BASELINE.md`，合计 **355,879 B / 3,686 行**；
  `docs/` 下 Markdown 总字节 **482,559 → 139,446（−71.1%）**，总行数 **5,708 → 2,120（−62.9%）**；
  新增 **99 行** `docs/ARCHITECTURE.md` 作为单一架构入口，并修正 README / API.md / DEVELOPMENT.md / verification README 4 处引用。
  （`CHANGELOG.md` 历史记录与 5 处代码注释仍提到旧文档名，属历史引用，不影响构建。）

### 准确度与置信度（实证口径）

- 新增纯 JVM **`OfficialOfferConfidence`** 相关度守卫：NFKC/大小写/标点归一；中文整词命中 + 长度≥3 的 bigram 覆盖率；
  拉丁 token/相邻拼接与型号数字硬约束（`iPhone 15`/`MK2`/`MK-2` 可命中，`15` 不误配 `150`/`128GB`）；
  有效词长度≥2 且排除停用词/纯数字孤词。
- 分级：**HIGH** = 全部关键词命中；**MEDIUM** = 覆盖率 ≥60% 且未缺型号/数字限定词；**LOW / IRRELEVANT** 一律不展示。
  `filterAndRank` 稳定把 HIGH 排在 MEDIUM 前；空结果推广每次从缓存或接口拿到条目都重新过滤，全部被过滤则整块隐藏。
- 推广卡片每条新增「**高相关** / **相关**」置信标签；保留「推广」徽标与佣金披露；不再把拼多多模糊匹配返回的无关商品当推荐。
- **固定人工标注基准**（`OfficialOfferConfidenceTest`，n=40：17 相关 / 23 不相关；curated/合成样本，源自实测返回形态，**不是线上流量留出集**）：
  - baseline（旧：全部展示）：Precision 42.5% · Recall 100% · Accuracy 42.5% · F1 59.65%（17 TP / 23 FP / 0 FN / 0 TN）；
  - guarded（新：仅 HIGH/MEDIUM）：CI 已通过程序化断言 —— **Precision ≥ 92.5%、Accuracy ≥ 92.5%（即较 baseline 提升 ≥ 50 个百分点）、相关 Recall ≥ 80%**；
  - 按规则逐条推演的预期为 100%（17 TP / 0 FP / 0 FN / 23 TN）；CI 断言的是上述下界，真实提升幅度与线上收益需曝光/点击/举报回流复测。
  - 说明：规则与样本同轮编写，结果偏乐观。
- 便利性：已配置拼多多凭证的用户在「普通搜索没搜到」时，**零点击**自动看到经守卫筛选的官方推广推荐（0 次额外操作 vs
  此前需进入设置手动测试；且 30 分钟同词缓冲避免重复请求）；未配置凭证/请求失败/无相关条目时静默不显示，不打扰原空态。

### 未变 / 待审批

- 京东 `goods.query` 仍待审批（已开通基础接口与「京东官方精选·实时热销榜」可用）；淘宝 App 媒体备案被驳回；抖音开放平台无商品比价 API。
- 所有凭证仍仅在本机 `SecretStore`；**APK 只内置公开 PID，不内置任何 Client Secret / AppSecret**。

## [2.9.5] - 2026-12-18

> 空结果推广（拼多多官方推荐）+ 本地缓冲：普通搜索**没搜到**（NO_MATCH）时，在空态下方多一块明确标注「推广」的
> 拼多多官方推荐商品卡片；预置已授权备案的公开推广位 PID，凭证仍只存本机；同关键词结果缓存 30 分钟。
> Android `versionCode 33 / versionName 2.9.5`；与 2.9.4 同一把 release 密钥，可直接覆盖升级。

### 新增

- **空结果推广 `PddPromoEmptyBlock`**（只挂在 `OverviewScreen` 的 `EmptyStateCause.NO_MATCH` 空态下）：
  - 仅当本机设置里已填拼多多 Client ID / Client Secret 才请求；未配置、请求失败或官方无结果 → 什么都不显示，不打扰空态；
  - 用同一搜索关键词调官方 `pdd.ddk.goods.search`，取前 4 条展示：商品名、团购参考价、券、佣金率、已拼；
  - 卡片顶部有「推广」徽标 + 标题「没搜到？看看拼多多官方推荐」+ 披露「含本应用推广位，可能带来佣金；团购价/券/佣金为联盟口径，仅供参考」；
  - 不改变搜索本身结论与准确性引擎；仅「搜过但没匹配上」出现，未搜索/源不可达不出现。
- **内置公开推广位 PID**（`PddPromoDefaults.PID = 45030248_319535171`，已授权备案 bind=1）。
  - **只内置 PID**（公开推广标识，本身出现在每条推广链接中）；**不内置 Client ID / Client Secret**——
    APK 可反编译，内置密钥无法保证不泄露；凭证继续由用户在设置页填写，经 SecretStore 加密只存本机、不进备份/日志。
  - 拼多多设置页的 PID 输入框默认预填该内置 PID，用户可覆盖为其它已备案 PID；空结果推广也按「设置值优先、否则内置 PID」取用。
- **本地缓冲 `PddPromoCache`**：同关键词（Client ID + PID + 规范化关键词 为键）**TTL 30 分钟**；最多 24 条 **LRU**；
  空结果也缓存（避免反复为空词请求官方接口）；进程级共享；切换凭证/PID 不串用旧结果。
- 单测 `PddPromoCacheTest`：内置 PID 回退与 trim、缓存键规范化与凭证隔离、TTL 过期边界、空结果缓存、LRU 淘汰。

### 验证

- ktlint：新增/修改 `.kt` 文件通过；XML 资源校验通过；构建/单测/发布产物见后续回填。
- 真机：待发版后安装 2.9.5，用已填写的凭证搜一个无结果的词复核「推广」卡片与缓存行为。

## [2.9.4] - 2026-12-18

> 官方数据源第二阶段：**拼多多多多进宝**接入。设置页「官方数据源（京东联盟 / 拼多多）」新增拼多多凭证区与官方搜索：
> 用已通过授权备案的推广位 PID 调 `pdd.ddk.goods.search`（已实测可用）。Android `versionCode 32 / versionName 2.9.4`；
> 与 2.9.3 同一把 release 密钥，可直接覆盖升级。

### 新增

- **`PddDdkApi` 官方客户端**
  - 签名：`MD5(client_secret + 参数名升序的 k+v 拼接 + client_secret)` 转大写；
  - `POST https://gw-api.pinduoduo.com/api/router`，`type=pdd.ddk.goods.search`，公共参数 `client_id/timestamp/data_type=JSON`，
    业务参数 `keyword/page/page_size(10–100)/sort_type/pid`（**参数名必须是 pid**；带未备案的 `custom_parameters` 会 60001）；
  - 解析 `goods_search_response.goods_list`：`min_group_price`/`coupon_discount` 分→元（去无意义尾零），
    `promotion_rate` 千分比→百分比（30→3%），`goods_sign`、`goods_thumbnail_url`、`sales_tip`；`min_group_price≤0` 跳过；
  - `error_response` 抛 `PddDdkApiException(code, "[sub_code] sub_msg")`，界面直接显示官方失败原因（不打印密钥）。
- **设置页拼多多区块 `PddOfficialSourcesBlock`**：Client ID / Client Secret（默认掩码，可显示）/ 已授权 PID / 搜索关键词（默认「耳机」）；
  「保存」走 `SecretStore`（新增 `PDD_DDK_CLIENT_ID / PDD_DDK_CLIENT_SECRET / PDD_DDK_PID` 三键，AES-256-GCM 仅本机、不进备份）；
  「测试并拉取拼多多官方搜索」在 IO 线程请求，展示商品名 / 团购参考价 / 券 / 佣金率 / 已拼；加载中、错误、空结果均有独立文案。
  分组标题改为「官方数据源（京东联盟 / 拼多多）」。
- JVM 单测 `PddDdkApiTest`：签名固定向量与顺序无关、分→元（17800→178，1990→19.9）、千分比→%（30→3%，186→18.6%）、
  `coupon_discount=0` 无券、缺价条目跳过、`error_response` 抛带 sub_code 的异常、空列表、`yuan` 去尾零。

### 实测与审核状态（2026-12-18）

- **拼多多**：开发者资质通过；多多客应用「PriceLens 比价助手」已上线（`client_id e621b65e…`）；已绑定多多进宝；
  授权备案 PID **`45030248_319535171`**（媒体 `11428644564`「社交默认」，审核通过）；`pdd.ddk.member.authority.query` 返回 `bind=1`；
  `goods.search` 关键词「耳机」返回 `total_count=1000`、首屏 6 条（含价格/券/佣金字段）。另两个 PID（`…319922675`、`…319535665`）`bind=0`，不使用。
  关键词「手机 / iPhone / iPhone 15」当前该账号返回 `total_count=0`（接口正常，不代表 App 无数据）。
- **京东**：关键词接口 `jd.union.open.goods.query` 的 groupApply 12-18 下午重新提交后状态为 **「待审批」**，API 仍 403 无权限；
  已开通的 20 个基础接口不受影响（2.9.3 的「京东官方精选·实时热销榜」继续可用）。
- **淘宝**：App 客户端媒体备案被驳回（具体原因待用户提供/复核），appkey 仍未拿到；本版未含淘宝。
- **抖音开放平台**：已登录（个人身份、超级管理员）；移动应用/网站应用提示个人身份不支持创建，小程序可创建；
  但抖音开放平台不提供商品比价/联盟价格 API（此类在抖店/精选联盟/百应，需企业或联盟准入），本版不接入。
- 所有凭证仅保存在开发机仓库外 `E:\项目\_secrets\`，未进仓库、未打印到日志。

## [2.9.3] - 2026-12-17

> 官方数据源接入（第一阶段）：设置页新增「官方数据源（京东联盟）」——本机加密保存 appkey / secretkey / 推广位 PID，
> 用已实测可用的官方基础接口 `jd.union.open.goods.jingfen.query` 拉「京东官方精选 · 实时热销榜」，展示官方返回的
> 商品名 / 推广参考价 / 券面额 / 佣金率。Android `versionCode 31 / versionName 2.9.3`；与 2.9.2 同一把 release 密钥。

### 新增

- **京东联盟官方 API 客户端**（`JdUnionOfficialApi`）：MD5 官方签名（参数升序拼接，secret 前后包裹）；走
  `https://api.jd.com/routerjson` 的 `jd.union.open.goods.jingfen.query`，解析 `queryResult.data[]` 的
  `priceInfo` / `couponInfo.couponList` / `commissionInfo.commissionShare` / `imageInfo`；业务 code≠200 抛出含 code 与
  message 的 `JdUnionApiException`，界面直接显示失败原因（不打印密钥）。
- **设置页「官方数据源（京东联盟）」**：AppKey / AppSecret（默认掩码，可显示）/ 推广位 PID（可选）输入；保存走
  `SecretStore`（AndroidKeyStore AES-256-GCM，仅本机、不进备份）；「测试并拉取京东精选」按钮在 IO 线程请求并展示
  实时热销榜（eliteId=22）前 6 条；错误、加载、空结果都有独立文案。
- 新增常量 `SecretKeys.JD_UNION_APP_KEY / JD_UNION_APP_SECRET / JD_UNION_PID`。
- 新增 JVM 单测 `JdUnionOfficialApiTest`：签名确定性、官方响应包装解析、券/佣金/图片字段、缺价条目跳过、业务错误抛出。

### 尚未接入（资质在审）

- 京东关键词商品查询接口 `jd.union.open.goods.query` 已提交权限申请（groupApply，待审批）；审批前只用已开通的精选/热销榜基础接口。
- 拼多多：开发者资质已通过、应用「PriceLens 比价助手」已上线并绑定多多进宝；client_secret 需短信校验后由用户填写，未写入本版。
- 淘宝联盟：开发者入驻与类目资质已通过；App 媒体备案已提交（预计 1–7 个工作日审核），备案通过后再创建应用拿 appkey。
- 因此本版仅京东官方源可实际请求；PDD / 淘宝凭证输入与适配留待拿到 secret / appkey 后接入，不放假输入框。

## [2.9.2] - 2026-12-17

> UI 细节打磨（不改数据与安全语义；与 2.9.1 同一把 release 密钥，可直接覆盖升级）。
> Android `versionCode 30 / versionName 2.9.2`。
> **正式包已发布**：3,692,248 B，`sha256 = 88e213cea634cfa32f8899024111e92263c26c373f2c700d138290a35ae34eac`；
> 与 2.9.1 同一把 release 密钥（证书 `c759cbb8…05b5e0`），可直接覆盖升级。
> 由 `v2.9.2` tag 触发 CI 签名构建（run 50061104029），已同步 update.json / Gitee dist / GitHub Release 附件 / Gitee 镜像。

### 界面优化

- **盯价页 · 自动追价卡**：「运行频率 / 仅 WiFi / 夜间暂停」收进一条可展开的「运行设置」摘要行，默认折叠；
  摘要始终显示当前值（如「每 60 分钟 · 仅 WiFi 关 · 夜间暂停 开」），点整行（≥48dp）展开/收起；
  自动化中心页保持全部平铺。首屏少占约 200dp，价保助手入口进入首屏。
- **概览 · 各源报价**：有价的「爆料价」（什么值得买社区爆料原值，不参与现价/准确性判定）从金色价格 +
  绿色「正常」改为次要色价格 + 中性「参考」徽标；无价或反爬/失败的爆料行仍按原状态显示。
- **概览「最近搜索」与 我的 ·「搜索历史」**：统一为暖金 tonal 胶囊（无描边），与「熔金行情」配色调和。
- **概览首屏金卡副标题**：收敛为「历史价 · 优惠券 · 真实评测」，避免窄屏 / 大字号下「一屏收齐」被拆成孤字换行。

### 验证

- 开发分支 CI：单元测试 / 找券流水线门禁 / ktlint / Debug 构建全绿。
- 本版未重拍真机截图（测试机当前未连接），界面改动以编译、资源校验与代码审阅为准；真机观感待装包复核。

## [2.9.1] - 2026-11-29

> 安全与准确性补丁（外部审计 2026-11 的 P0/P1/P2 修复 + 匹配逻辑收紧 + Pages 落地页）。
> Android `versionCode 29 / versionName 2.9.1`，与 2.9.0 同一把 release 密钥签名，可直接覆盖升级。
> **正式包已发布**：3,689,348 B，`sha256 = aa7c76fa5ff2e2d4dc711ddf0c7ecb93e3f7d78b1e2cad8751e2a80e1de04991`；
> 由推 `v2.9.1` tag 触发的 CI 签名构建，已同步 update.json / Gitee dist / GitHub Release 附件 / Gitee 镜像。

### 安全

- **P0 修复：Shizuku UserService 调用方校验**：`ShizukuShellService.exec()` 现在先校验
  `Binder.getCallingUid()` 是否属于本应用——服务端用 shell 自己的 `pm list packages -U <包名>` 反查
  （`ShellCallerGuard` 纯函数、整行精确匹配；`com.pricelens` 与 `com.pricelens.dev` 不互相串）。
  不通过返回固定文案并记日志；`pm` 3s 超时默认拒绝。此前任何持有 Shizuku 权限的应用都能 bind 本服务
  并执行任意 shell，现已收口；自定义脚本功能保留（调用方仍必须本应用）。
- **P1 修复：`BootCompletedReceiver` 改为 `exported="false"`**（系统广播照常投递）。
- **P1 修复：慢慢买历史页 WebView 域名锁**：`MmbHistoryActivity` 补 `shouldOverrideUrlLoading`，
  只允许 `manmanbuy.com` 及子域（http/https）；与登录页共用 `ManmanbuyHosts` 白名单，覆盖后缀/前缀陷阱
  与非 http(s) scheme。
- **P1 修复（桌面端）：凭证明文落盘**：`linkstars_apikey`/`mmb_cookie`/`mobileSyncToken` 改用 Electron
  `safeStorage`（Windows DPAPI）加密为 `enc:v1:<base64>`；启动自动迁移旧明文、坏密文清空并告警、
  加密不可用时明文回退且只 warn 一次；仍走 tmp+rename 原子写并串行化。
- **P2 修复（桌面端）：局域网同步 token 轮换**：每次启用 / 每次启动恢复都重新生成随机 token，
  运行中立即生效，落盘自动加密；旧 token 不再长期有效。

### 数据准确性

- 新增 `KeywordCandidateGuard`：仅对 `KEYWORD_SEARCH` 通道的候选再加一道同款闸——拒绝二手/官翻/激活机、
  多机型混卖链接、以及内存+存储组合与目标不一致的候选（支持 1TB→1024GB 归一）；有平台 ID 的直查/
  慢慢买/星罗样本不经过。对应审计「标题模糊匹配 + 0.5–2.0 比值太松」。
- 品类词表从 7 个扩到 49 个（显示器/家电/键鼠/路由/扫地机/鞋服/母婴等），Android 与桌面端同步；
  只用多字词，避免"包装/套餐"误命中。

### 站点与发布

- 新增 `docs/index.html` 落地页（简介 + 下载 + 真机截图 + 功能/隐私 + 宣传片入口），修复
  `https://wuliao00.github.io/PriceLens/` 404（CI 的 Pages 部署步骤原本存在，缺的是根索引文件）；
  README 增加在线介绍页入口。
- CI 支持「推 `v*` tag」直接发版（除原 release 事件外）：tag 触发时读取 `RELEASE_NOTES_<tag>.md` 作为
  Release 正文，并把 CI 实际构建 APK 的 sha256/size 自动追加进正文。
- 新增 `docs/security/2026-11-audit-response.md`：逐条记录审计处置、事实更正与未做路线图。

### 测试

- 新增 JVM 单测：`ShellCallerGuardTest`、`ManmanbuyHostsTest`、`KeywordCandidateGuardTest`。
- 桌面端 `node _unit_check.js` 84 项通过（含 6 条加密/迁移断言）；`npm run lint` 46 个 JS 文件通过。
- CI 门禁：单元测试 / 找券流水线 / ktlint / Debug 构建 / Desktop / Security / Pages。

## [2.9.0] - 2026-11-09

> 大更新：Android 端 UI 整体重做（「熔金行情」品牌化）+ 两个新引擎（信息源准确性、自动追价/价保助手）。
> 真机取证：vivo V2156A / Android 11 / 1080×2408，调试包 `com.pricelens.dev`（与正式包共存），
> 截图与数据证据见 `docs/verification-2.9.0/`。
> **正式包已于 2026-11-09 发布**：versionCode 28，由 GitHub Actions release 流程用正式 release keystore 签名，
> 3,689,348 B，sha256 `056650f5f4b3740eb0f762e93fd7695f1604b729ee63c2a90b85cfd7cf8de9c8`；
> `update.json` / Gitee `dist` 分支 / GitHub Release 附件 / Gitee 镜像四处已同步，宣传片随 Release 附件提供。

### 新增（信息源准确性：`com.pricelens.accuracy`）

- 新包 `accuracy/`：`AccuracyModels.kt`（`AccuracySnapshot` / `PriceEvidence` / `SourceCell` /
  `AccuracyConflict` / `PriceBasis` / `ConfidenceLevel` 等契约类型）、`PriceAccuracyEngine.kt`
  （纯函数：口径分离、5%/15% 双阈值一致性、中位数+MAD 离群、>24h 陈旧与「时刻未知≠新鲜」、
  来源健康板归一、可解释评分 40/20/20/10/10）、`AccuracyFeedbackStore.kt`（本机 JSONL
  「这条不对」纠错，不上传）。
- `SearchViewModel` 在并行数据源全部 join 后组装 `AccuracyInput` 生成 `accuracy: StateFlow`；
  新搜索立刻置 null（不把上一个商品的置信度挂到新结果上）。来源健康板按 6 个真实 domain + 页面格。
- UI：概览结果卡与商品详情页共用「置信徽标 + 一键展开证据面板 + 口径标签 + 冲突说明 + 来源健康板」，
  低置信/口径冲突不再只给一个裸价格；「这条不对」四选一（价格/商品/过时/口径）写本机。
- 数据纪律：0/负/NaN/∞ 一律剔除；爆料价等非同款证据不参与现价一致性（比值带 0.5~2.0），
  避免「配件价把主商品判成离群」的假冲突（真机第一轮实测抓到的缺陷，已修）。

### 新增（自动追价：关键词自动搜索 + 自适应调度）

- **非京东平台终于能自动追价**：京东 p.3.cn 自 2026-09 公网不可达后，旧实现只有京东有查价通道，
  淘宝/拼多多/当当/识货目标建了也永远查不到。新增 `WatchChannel.KEYWORD_SEARCH`：用商品标题清洗出的
  关键词走既有搜索源（当当/识货/值得买 + 京东/星罗直查兜底）找「同款搜索价」，
  严格条件（`QueryRelevance` 相关性 + 正价 + 与历史/目标价比值 0.5~2.0）才允许当本轮现价；
  样本来源记 `PriceSource.KEYWORD_SEARCH`（人读「同款搜索价」），直查样本优先、搜索价只补缺口，
  参考值（星罗券后历史低价）仍不得触发通知/进曲线（F1 纪律不变）。
- `AutoTrackPolicy`（纯函数）：自适应间隔 30/60/120/180/360 分钟（近目标降频、夜间暂停/降频、
  低电 ≥180、仅 WiFi 时等 WiFi）、静默时段、同款匹配、比值带、买前防套信号
  （≤2% 近历史低 / >10% 近 7 天先涨后降 / 单源低置信提示核价）。
- `AutoTrackScheduler`：唯一 WorkManager 一次性链 `auto_track_chain`（完成后按决策重排，
  REPLACE 保证队列里最多 1 个待跑）；`PriceCheckWorker` 30 分钟周期与 `WatchForegroundService`
  循环在链活跃时让路；`WatchCheckRunner.runOnce` 加 Mutex + 60s 合并、`AutoTrackRepository`
  tryLock 合并 —— 同轮不会重复查价/重复发通知/重复写曲线（真机连点「立即运行」验证）。
- 新增 `auto_track_runs` 表与自动追价中心（运行历史、上次/下次、目标/查到价/命中、失败源说明、
  纯本机隐私说明），概览/盯价/我的/设置均有入口。

### 新增（价保助手：买后被套的补救）

- 新增 `purchase_records` 表与 `PriceProtectionRepository` / `PriceProtectionPolicy`（纯函数）：
  按平台档位计算价保窗口（京东自营 7/15/30/90/180/365 天且按签收次日 00:00 保守起算、
  京东第三方 168/360/720/2160 小时、天猫/淘宝 15/30 天、拼多多 7/30/72 小时、唯品会 10 天、
  其他 7 天并注明以平台为准），`可申请金额 = 实付价 − 当前同款最低可信价`（>0 且 ≤实付，
  门槛 max(¥1, 实付×0.5%)，文案写明「名义差额，以平台扣除已退/赠品/返卡后为准」）。
- 价保提醒幂等：每 ¥10 一档只提醒一次，更高档且间隔 ≥12h 才再提醒，剩余 ≤24h 升为高优先级；
  `PriceProtectionWorker` 6 小时巡检；无价保平台只展示价格变化不叫「价保」。
- UI：价保助手全屏页（录入购买/日期、逐条「现价 vs 实付 / 可申请 ¥N / 截止日 / 去平台申请 /
  复制申请文案 / 标记已申请 / 删除」），商品详情页「我买了 → 加入价保」预填入口。
- 购买记录纳入备份 payload（可选 `purchases` 键，schema 仍 1，新旧版本双向兼容）。

### 变更（UI：熔金行情全量重做）

- 品牌色板从「通用蓝」改为「熔金行情」：主色金（亮 #A16207 / 暗 #FBBF24）、亮色暖纸/暗色冷墨、
  29 个 M3 角色显式给值（动态取色默认关，品牌色即默认体验）；语义六色（跌/涨/券/信息…）。
- 卡片圆角 16→20dp、胶囊搜索框、金色品牌标 `ic_brand_mark`、行情曲线（金色主线 + 面积渐变 +
  网格 + 绿/红最低最高虚线）、选中态金胶囊 + 图标形变。
- 概览页重写：金英雄区双 CTA（粘贴链接比价 / 打开自动追价）、最近搜索、结果英雄卡
  （超大价格 + 口径胶囊 + 准确性槽 + 买前防套徽标 + 来源健康板 + 曲线卡 + 详情 CTA），
  折叠引导降级到页尾。盯价页重排为「自动追价中心」：自动追价卡 → 价保卡 → 当前商品曲线 →
  盯价入口 → 目标列表 → 浮窗身份 → 最近自动搜索 → 检查状态。我的/设置/社区/引导/详情全部收口；
  新增「自动化中心」「价保助手」两个全屏路由（沿用 PageTransition，不引入 Navigation）。
- 深色模式逐屏复验；字体缩放与 48dp 触控、contentDescription 补齐。

### 新增（研究文档与证据）

- `docs/research/2026-11-信息源准确性-方法论.md`（51KB）：8+ 源真实探测矩阵（京东系 TLS 失败/超时、
  当当 200 但价格节点缺失、SMZDM 仅 Googlebot UA、识货 null、购物党滑块、慢慢买 404…）、
  M1–M14 方法（每条：原理/实现/缺陷/对应模块/风险）、18 条 if/then 规则、落地顺序与验收指标。
- `docs/research/2026-11-价保与防套-规则.md`（42KB）：各平台价保窗口/起算点/例外/申请入口
  （带官方来源）、20 条 if/then 规则、窗口/金额/截止日/幂等提醒伪代码、单测矩阵与合规风险。
- 原始探测数据与可复现脚本：`docs/research/probe/`。

### 测试

- 新增 `PriceAccuracyTest` 30 条、`AutoTrackPolicyTest` 23 条、`PriceProtectionTest` 16 条；
  `WatchTargetPolicyTest` 38 条（其中 8 条旧断言按「非京东平台可走关键词搜索盯价」更新）。
- 真机取证：自动追价真实运行 2 轮（16:22/16:24）——目标 3、查到价 1、命中 1、同款搜索 3、
  失败源识货；通知栏出现「亚瑟士 GEL-KAYANO 31 … 同款搜索价 ¥829 ≤ 目标价 ¥899」；
  DB `user_version=5`、`auto_track_runs` 8 行（含 2 行真机新增）、`purchase_records` 3 行。

### 版本

- `versionCode 28 / versionName 2.9.0`；**调试包 applicationId 后缀 `.dev` + 应用名 PriceLens Dev**
  （真机验证与用户正式包共存，不覆盖用户数据）。正式包签名与出包流程见 `build-apk.ps1`。

### 已知限制

- 京东 p.3.cn / item 系端点在本机网络仍全部不可达（实测 TLS 失败/超时），京东目标的自动价
  目前优先走「同款搜索价」（当当/识货），到价通知文案会明确标注来源，不冒充京东实时价。
- 关键词搜索的「同款」判定是启发式（相关性 + 比值带 + 否定词），极端营销标题仍可能误判；
  真机可继续按数据调阈值（集中在引擎顶部常量）。
- 已发布正式签名 APK 与 update.json 抬版（`versionCode 28 / versionName 2.9.0`，sha256 见上）；
  签名证书与 2.7.0–2.8.0.6 相同（证书 SHA-256 `c759cbb8…05b5e0`），可直接覆盖升级、数据不丢。

## [Desktop 2.7.0] - 2026-11-07

> 本条目仅涉及 `desktop/`（Windows 桌面端），与上方 Android 版本号序列相互独立。

### 变更（UI 重塑「行情观测站」）

- 全套设计令牌重做：墨绿主色 + 薄荷（降价/到价）、信号红（当前价）、琥珀（券/目标线）、
  青（信息）语义色；亮色冷纸面 / 暗色深墨终端双主题；分层径向光晕 + 细网格背景、
  主题化滚动条、分阶段入场编排（动画 ≤400ms，仅 transform/opacity）。
- 顶栏与侧边栏重塑：品牌区（透镜标识 + 「行情观测站」副题）、导航快捷键角标（1~4）、
  搜索框 Ctrl K 提示、盯价数量徽标（含到价告警态）、底部状态栏盯价摘要、快捷键帮助入口。

### 新增（功能完善）

- **概览仪表盘**（未选商品时的首页）：盯价统计（已到价/盯价中/已暂停）、
  最近搜索快捷芯片（localStorage 真实历史）、盯价 Top5（到价优先）、
  到价提醒动态流（来自 `lastAlertAt` 真实字段）、四步上手指南；盯价推送到达时自动刷新。
- **价格图表增强**：近30天/近90天/全部 区间切换（点数不足时禁用）、区间首末日期与涨跌
  （含「区间持平」分支）、盯价目标参考线（琥珀色点划线，带域外保护）；PNG 导出补白底。
- **盯价列表增强**：全部/已到价/等待降价/已暂停 筛选（带计数）、逐目标进度条
  （「还差 x%」/「已低于目标」）、右键菜单（查看商品/暂停恢复/删除）。
- **B站评测增强**：全部/避坑/推荐/风险标记 筛选（带计数）、相关度/播放量排序、
  空筛选结果态；错误重试改走模块级 `onRetry`（不再整页 reload）。
- **快捷键帮助**：`Ctrl + /` 或顶栏键盘按钮打开快捷键速查弹窗（Esc 关闭）。
- 优惠券视图：券票样式标题 + 数量角标，到手价公式加 `currentPrice > finalPrice` 守卫；
  各视图统一 view-head 标题区。

### 验证

- `npm run lint`：47 个 JS 文件 `node --check` 通过；`npm test`：78/78 断言通过。
- 合成数据 Electron 冒烟走查：亮/暗双主题 + 900px 窄窗共约 20 张截图逐屏目视，
  仪表盘/图表区间/盯价筛选/右键暂停/B站筛选排序/帮助弹窗/主题持久化均实测，console 0 错误。
- 未做真实网络抓取实测；冒烟截图为合成数据，不作实机实况截图入库。

### 产物（GitHub Release `v2.7.0-desktop` 实际附件，校验值为下载后实测）

- `PriceLens-2.7.0-x64.exe`（NSIS 安装器，**本机构建**）— 114,267,915 字节
  sha256 `5ed0fa832e0d3431c8774a4e827d08243edbc58fef3611dfb6c26020631f4d22`
- `PriceLens-2.7.0-x64.zip`（便携版，**仓库 CI 干净构建**，windows-latest 过 lint+test）— 156,943,719 字节
  sha256 `04bc9c90822ef147666e944568603aa22e45200a2a6e90b37041a254afa186dc`
- `PriceLens-2.7.0-desktop.apk`（**CI 附带的签名 Android 包**，非桌面产物；CI release job 按 tag 名命名）— 3,325,827 字节
  sha256 `a784af69a69c95ec493c141dcd6301303da7aca31e5c5a8d87146adf8c4fcdcc`
- 来源说明：发版触发仓库 CI（`.github/workflows/ci-cd.yml` 的 release job），CI 自建 zip 覆盖了本机 zip，
  并按 tag 名附了签名 Android apk；exe 由本机上传（CI 只上传 zip 产物）。三者均源自同一提交 `eaf17d9`。
- 本机构建环境备注：火绒拦截 electron 缓存 zip 读取与 F:\node.exe 执行，
  本机 exe 走 `--config.electronDist=node_modules/electron/dist` + 本地 npm shim + TMP 迁出 C:\Windows\Temp。

## [2.8.0.6] - 2026-10-23

### 新增（端侧模型下载支持国内镜像）

- `ModelRepository.URLS` 改为按 **gh-proxy.com → ghproxy.net → GitHub** 顺序尝试；
  `ModelStore` 逐源回退，任一源下完仍按编译期内置的 sha256 校验，坏文件不安装。
- 新增 `ModelStoreTest` 3 条：首个源 503、镜像返回坏文件、完整 `.part` 直接转正
  （JUnitCore 直跑 3/3 通过）。
- 新增 `docs/模型下载镜像.md`；README 更新四个网盘镜像与模型下载入口。
  镜像实测：gh-proxy.com 完整下载 396,705,472 字节，sha256 与 GitHub Release 一致；
  ghproxy.net 支持 200/206 与 Range，大小一致。

### 维护（桌面依赖安全升级）

- `desktop/package-lock.json` 升级：vite 8.3.5、undici 7.30.1 / 6.29.1、fast-uri 3.1.9、
  source-map-js 1.2.2、brace-expansion 1.1.21 / 2.1.7 / 5.0.12；`npm test` 78/78 通过。
- `http-cache-semantics@4.2.0` 与 `sprintf-js@1.1.3` 上游暂无修复版本，仍是构建期传递依赖；
  本轮不做破坏性的 fork/替换，Dependabot 会继续保留这两条提示。
- 桌面安装器（NSIS）本轮未重发；Release 附带的 2.6.0 便携 zip 已用升级后的依赖重新构建。

### 版本

- `versionCode 27 / versionName 2.8.0.6`；与 2.7.0–2.8.0.5 使用同一把 release 钥匙，
  可直接覆盖升级，本机数据不丢。

## [2.8.0.5] - 2026-10-21

### 修复（真机取证：桌面端「手机联动」在 Android 上被明文策略拦死）

- **实测缺陷**：2026-10-21 在 vivo V2156A / Android 11 上，手机设置页点「测试连接」直接报
  “连不上：地址不通或超时”，而桌面端同一时刻 `PROPFIND http://127.0.0.1:47821/pricelens/` 返回 207。
  根因是 Manifest 按“所有数据源都是 HTTPS”的假设维持了默认禁止明文流量；桌面手机联动只有
  HTTP + Basic Auth ⇒ 2.8.0.4 及更早的 App 在真机上**用不了这个功能**。OkHttp 抛的是
  `CLEARTEXT communication … not permitted`，被 `testConnection()` 的 `IOException` 归类成“连不上”，
  把平台策略拒绝伪装成网络问题。Node 模拟“按 Android 客户端实现验证”覆盖不到这一层。
- **修复**：`usesCleartextTraffic="true"`（只为局域网 WebDAV）；新增 `PrivateHosts` 与
  `WebDavClient` 两道守卫 —— 地址层只放行 localhost/RFC1918/链路本地/ULA/`.local`，公网明文拒绝；
  OkHttp 网络拦截器对每个实际请求（含 30x 跳转）再查一次。`PrivateHostsTest` 4 条。
  版本抬到 **2.8.0.5 / 26**。
- **真机复验（debug `com.pricelens.dev`）**：测试连接“连接成功：WebDAV 可用，认证通过”；
  立即备份“已备份：pricelens-20261021-150736.json”；恢复“0 个收藏 / 3 个盯价目标”；
  手机库 db+`-wal`+`-shm` 读数 4 条盯价（含桌面下发的京东/淘宝，拼多多保留本机）。
  逐条与截图见 `docs/verification-mobile-sync-2026-10-21.md`。
- **桌面 2.6.0 的 skipped 计数同时修掉**：`androidBackupToWatches` 增加 `received`；
  `lastImport` 不再被 `...merged` 把“平台不支持”的跳过数覆盖成 0，`skipped` 取
  “平台不支持 + 超出 20 个上限”之和；日志/设置页文案改为“收到 N 个目标（可用 M）… 跳过 S”。
  `desktop/_unit_check.js` 增加 `received=4` 断言，78 项全通过。
- **边界**：本次 UI 取证是 debug 签名包；2.8.0.5 的 release APK 仍需 CI 用 `c759cbb8…` 出包后
  在真机复验一次。桌面安装包仍是自签名（无 CA 证书），Windows 仍会提示未知发布者。

## [Unreleased]

### 修复（CI：release 产物名被 GitHub 洗成乱码，每次发版都要手工补传附件）

- release job 把 `app-release.apk` 改名成中文长名，GitHub 剥掉非 ASCII 后变成
  `PriceLens._vv2.8.0.3_._.apk`（`v` 还叠成了 `vv`）。这个名字是 `update.json` 的 `apkUrls`
  与 `dist` 分支共同引用的键，2.8.0.2 / 2.8.0.3 两次都靠发版的人**记得**再手工传一枚干净命名的
  附件——靠人记得的事就是没有保障的事 ⇒ 目标名改回纯 ASCII `PriceLens-<版本>.apk`
- 顺带把 `github.event.release.tag_name` 从 `run:` 里的直接内插改成走 `env:` 传参：
  tag 名是事件可控字段，写进命令行就是注入面（本仓库为 `workflow_dispatch` 的 inputs
  立过同一条规矩，这次是把同一条规矩补到漏掉的那一处）
- YAML 用 python 解析过（step 的 `env/if/name/run` 齐全），`${TAG#v}` 的取名逻辑本机跑过

## [Desktop 2.6.0] - 2026-10-21

### Added（桌面端）

- **手机 App 局域网联动**：桌面端新增最小 WebDAV 端点（PROPFIND/MKCOL/PUT/GET/DELETE +
  Basic Auth），复用 Android App 已有的「设置 → 数据与备份 → WebDAV」。
  - 手机「立即备份」→ 桌面接收 `pricelens-<时间>.json`，把京东/淘宝盯价目标合并进桌面；
    拼多多/当当/识货/值得买目标如实计入 skipped。
  - 桌面生成 `pricelens-desktop-sync.json` → 手机「恢复」选中即可把桌面目标写回手机
    （新者胜；只输出京东/淘宝目标）。
  - 设置页展示地址/用户名/随机口令、启停、重新生成口令、上次导入结果；默认关闭，
    只接受私网/回环来源，请求体上限 2MB，不经过任何云。USB 可用 `adb reverse`。
- `utils/android-backup.js`：Android 备份 payload 与桌面 watches 的双向显式字段映射
  （不含 Cookie/apikey；不支持平台跳过而不是伪造目标）。
- `mobile-sync-server.js`：端口占用自动顺延、虚拟网卡过滤、Basic Auth、桌面备份文件自动生成。

### Verification

- `cd desktop && npm test`：78 项通过（新增 Android 备份映射/往返/非法 schema/平台跳过）。
- `npm run lint`：47 个 JS 文件通过语法检查。
- Node 端 WebDAV 全流程（模拟 Android WebDavClient 的精确方法与头部）：
  401 未认证 → PROPFIND 207 → MKCOL 201/405 → PUT 201（新增 1 目标）→
  PROPFIND 列表含上传文件与 `pricelens-desktop-sync.json` → GET 桌面备份 2 个目标 →
  DELETE 204 → GET 404，`RESULT: PASS`。
- Electron 合成数据 UI 冒烟：设置页展示手机联动地址/口令/上次导入，按钮与文案正常，无控制台错误。
- **真机 App 联调未做**：本次执行时没有连接的 Android 设备（`adb devices` 为空），
  因此只验证到「与 Android 客户端同请求序列」；手机端点按备份/恢复这一环尚未现场取证。
- **打包后被控服务实测**：启动 `PriceLens-2.6.0`，通过渲染层 IPC 开启手机联动，得到
  `http://192.168.5.7:47821/`；从 Node 以 Basic Auth 发送 PROPFIND `/`（207）→ MKCOL（405，
  目录已存在）→ PUT 手机备份（201）→ 桌面 `watch.list` 出现
  `jd:100012043978 / target=3888` → PROPFIND `/pricelens` 同时列出手机上传文件与
  `pricelens-desktop-sync.json` → GET 桌面备份 200（1 个目标）→ 关闭服务。
- `npm run build` 产出 `PriceLens-2.6.0-x64.exe`（114,258,061 字节，
  sha256 `47e6d06f0420a1f5d7909740ce0fe7fc97d117d0a2568c9736137b065ba70bbf`）与
  `PriceLens-2.6.0-x64.zip`（157,027,606 字节，
  sha256 `2237f6b3d1c1dff8cf76c5ab02d37377214b14808dfb31052a957c50c8a1b686`）；
  asar 内版本 2.6.0，含 `mobile-sync-server.js` / `android-backup.js`；
  解包后的 `PriceLens.exe` 实启成功（日志版本 2.6.0）。安装包未做代码签名。

## [Desktop 2.5.0 / Extension 1.0.0] - 2026-10-21

### Added（桌面端 + 浏览器扩展）

- **浏览器扩展（Chrome/Edge MV3）**：`extension/` 在京东/淘宝/天猫商品详情页右下角注入
  Shadow DOM 浮层，显示页面标题/价格、B站评测前 6 条、商单/夸大标记；弹窗判断当前页是否受支持。
  扩展只请求 B 站搜索，不读取/上传页面 Cookie 与浏览记录；历史价/找券/盯价仍由桌面端负责。
- **B站结果相关性过滤**：扩展从商品标题提取带数字的型号 token（iPhone 15 → 15；
  WH-1000XM5 → 1000xm5），过滤旧型号、其它机型和配件；无数字型号时退回最长拉丁词。
  内置与桌面端同词库的商单规则（含否定豁免），并在 service worker 里 10 分钟缓存。
- **`pricelens://` 协议联动**：扩展「在桌面端打开」→ `pricelens://product?url=<encoded>`；
  桌面端注册协议、单实例转发、冷启动挂起链接由渲染层 `takePendingOpen` 取走并直接搜索。
  只接受 http/https，拒绝 `file:`/`javascript:`，长度上限 2000。安装器通过 electron-builder
  `protocols` 声明协议。
- 桌面端新增 `utils/deep-link.js`，解析逻辑与启动参数处理可单测；新增 `app:open-product` 事件。

### Verification

- `cd desktop && npm test`：74 项通过（新增 pricelens 深链解析/参数查找）。
- `npm run lint`：45 个 JS 文件通过语法检查；扩展 JS 全部 `node --check` 通过。
- **真实 Chrome（Playwright Chromium 151 + 持久化上下文）加载扩展**：
  - `--load-extension` 成功，service worker 启动；
  - 模拟京东商品页注入浮层，标题 `Apple iPhone 15 5G手机 512GB 黑色`、价格 `¥4,399`、协议链接正确；
  - B站搜索返回 4 条相关评测，控制台零错误；风险规则 `商单+天花板` 命中、`不恰饭/无广告/不是商单` 豁免；
  - 相关性 `iPhone 15` 保留、`iPhone 5c` 剔除、`iPhone 15 手机壳` 剔除；
  - 扩展弹窗加载正常（v1.0.0）。
- **桌面协议实机验证**：打包后的 `PriceLens.exe` 以
  `pricelens://product?url=https%3A%2F%2Fitem.jd.com%2F100012043978.html` 冷启动，
  CDP 读到状态栏「正在搜索…」、版本 `v2.5.0`，且 `takePendingOpen` 已消费；开发态同样通过。
  （测试同时抓出并修复了 `takePendingOpen` 误挂顶层导致启动抛错的 bug。）
- `npm run build` 产出 `PriceLens-2.5.0-x64.exe`（114,251,847 字节，
  sha256 `3cf773a15ca6b4e11f7094d0833c995e167b20eb5c04220537c664af47585def`）与
  `PriceLens-2.5.0-x64.zip`（157,019,988 字节，
  sha256 `1c00abf31956fef2f8bd82b7bdff7c20f97d1c3706d71fa980b21e74c546a3ea`）；
  asar 内版本 2.5.0，含 `deep-link.js` 与 `app:open-product` / `takePendingOpen`；
  解包后的 `PriceLens.exe` 实启成功（日志版本 2.5.0）。安装包未做代码签名。
- 扩展 zip：`PriceLens-Extension-1.0.0.zip`（23,038 字节，
  sha256 `092a490fe50d3c6492807aa75b254319b2ebbc4b3a5eeae551a2b83b4afcb2ca`），
  12 个文件；真实 Chrome 加载同一目录通过验收。

## [Desktop 2.4.0] - 2026-10-21

### Added（桌面端）

- **同款多平台对比**：新增 `utils/platform-compare.js`，把同关键词爆料按平台归一
  （京东/淘宝/拼多多/唯品会/苏宁/抖音/识货等），每个平台取最低价并计算与当前价的差额；
  概览新增「同款多平台」卡片，明确标注「不保证同规格」，只做关键词相关聚合，不把低价说成同款最低。
- **盯价提醒历史**：每个目标记录 `lastAlertAt` / `lastAlertPrice` / `alertCount`，状态机在真正
  触发提醒时写入；盯价列表展示「上次提醒 X 前 @ ¥Y」和「累计提醒 N 次」。
- **盯价目标备份/恢复**：新增 `utils/backup.js` + `sys:export-backup` / `sys:import-backup`，
  设置页提供导出/导入 JSON。备份只含关键词、链接、目标价、暂停状态与 since，
  **不含 Cookie / 星罗 apikey / current / lowest / notified 等运行态**；导入按 URL 合并、
  同 URL 以备份为准并重置提醒闩锁，新目标换发本机 id，上限 20、超出部分跳过并如实提示。

### Verification

- `cd desktop && npm test`：72 项通过（新增平台聚合、备份导出/校验/合并/上限、提醒历史用例）。
- `npm run lint`：44 个 JS 文件通过语法检查。
- Electron UI 冒烟：同款多平台 3 行（拼多多最低 / 京东 / 淘宝）、提醒历史「上次提醒 1 小时前 @ ¥1899」、
  设置页导出/导入按钮与 v2.4.0-smoke 版本、5 个源状态、12 条视频/3 个风险标签、无控制台错误。
- 真实盯价 IPC 端到端：本地曲线 → 加入 → 检查 → 暂停 → 恢复 → 删除，`PASS`。
- `npm run build` 产出 `PriceLens-2.4.0-x64.exe`（114,251,691 字节，
  sha256 `6d06bc6adfe59cf2685d6248dd2e80a6a05816d2acca0393b6b5151865ca10f4`）与
  `PriceLens-2.4.0-x64.zip`（157,018,731 字节，
  sha256 `423f30753cb78dfa65ea5ee85947e787e0c4557cad9414c6be15c86a4530bcf0`）；
  asar 内版本 2.4.0、含 `platform-compare.js` / `backup.js` / `watch-state.js`；
  解包后的 `PriceLens.exe` 实启成功（日志版本 2.4.0）。安装包未做代码签名。

## [Desktop 2.3.0] - 2026-10-20

### Added（桌面端）

- **多商品盯价**：`settings.json` 由单条 `watch` 迁移为 `watches[]`（旧配置自动迁移并落盘），
  最多同时盯 20 个商品；新增 `watch:list/add/update/remove/ack/check-now`，支持逐项暂停/恢复/删除、
  立即检查全部。后台每 30 分钟逐项轮询，到价只提醒一次、回升到目标价 102% 以上再武装；
  单个目标失败只写该目标的 `lastError`，不影响其它目标。盯价查价走与用户查价相同的三源合并通道
  （慢慢买 Cookie / 星罗 / 自建曲线）。
- **历史分位购买建议**：新增 `utils/price-advice.js`，按当前价在历史采样中的分位给出
  「可以考虑入手 / 价格中等 / 建议再等等」；样本少于 8 个点返回「样本不足」，不硬下结论。
  `history.advice` 由主进程统一计算，历史缓存 key 升至 `history:v3:` 以刷新旧缓存。
- **剪贴板商品链接识别**：窗口聚焦时读取本机剪贴板，识别京东/淘宝/B 站商品链接并在内容区顶部提示
  「去比价」；忽略后按商品身份（SKU / 淘宝 id / BV）记住，不再重复打扰。只在本机解析，不上传。
- **数据源健康**：概览新增历史价/B站/找券/值得买/识货五个源的状态（正常/无结果/不可用/加载中），
  点击可跳到对应视图；源失败不再和「确实没结果」混成一句「暂无数据」。
- **盯价页常驻列表**：即使当前商品没有历史曲线，也能查看和管理全部盯价目标；当前商品支持
  保存目标、暂停/恢复、删除，列表支持查看/暂停/删除和立即检查。

### Fixed（桌面端）

- 设置页「关于」原来硬编码 `PriceLens v2.0`，改用 `getAppInfo()` 的实际版本。
- 侧边栏盯价红点的 `hidden` 属性被样式覆盖，未触发时也显示；补 `.nav-dot[hidden]{display:none}`。
- 盯价列表的当前价/目标价/最低价/检查时间改为独立 span，恢复 CSS gap 间距。
- **缓存管理器没有创建 `misc/` 目录**：`history-local:` 自建曲线等未知前缀 key 写入会
  `ENOENT`，导致本地曲线/盯价自采点实际落不了盘。初始化时一并创建 `misc/`（真实 IPC 冒烟抓到）。
  这同时修复了 v2.1 起自建曲线「看似写入、实际失败」的隐患。

### Verification

- `cd desktop && npm test`：66 项通过（新增盯价迁移、购买建议、盯价状态机用例）。
- `npm run lint`：40 个 JS 文件通过语法检查。
- Electron 合成数据 UI 冒烟：剪贴板提示可忽略、5 个源状态正常、购买建议/3 个盯价目标渲染、
  暂停后状态变为「已暂停」、12 条视频与 3 个风险标签、无控制台错误。
- 真实 IPC 端到端（临时 userData + 预置本地曲线）：`watch:add` → 首次检查读到 current=4299 /
  lowest=4199 → 暂停 → 恢复 → 删除，`RESULT: PASS`；同时抓出并修复 `misc/` 缓存目录缺失。
- `npm run build` 产出 `PriceLens-2.3.0-x64.exe`（114,248,817 字节，
  sha256 `a4d4097e5b620235c4d213e10c8680c83fbecd677a7a38ec419687cfa3ca5d24`）与
  `PriceLens-2.3.0-x64.zip`（157,014,825 字节，
  sha256 `4c286c69a34bf9350ae6882228cadf382bba7795c6176619df501fbb4fa653ed`）；
  asar 内版本 2.3.0、含 `watch-state.js` / `price-advice.js` / `content-risk.js`；
  解包后的 `PriceLens.exe` 实启成功（日志版本 2.3.0）。安装包未做代码签名。

## [Desktop 2.2.0] - 2026-10-20

### Added（桌面端）

- **识货同款兜底源**：新增 `desktop/src/main/crawlers/shihuo.js`，解析 `m.shihuo.cn/search?type=goods`
  结构化结果（标题 / 价格 / 品牌 / 销量 / 国补），按 `QueryRelevance` 过滤配件、热榜与其它机型；
  值得买无可用商品候选时用识货补商品头，社区页展示「识货同款」卡片。识货没有稳定商品详情页，
  条目统一跳识货搜索页，**不把搜索页当作历史价/盯价的商品链接**。5 分钟进程内缓存避免搜索与
  社区重复请求同域接口（限流 1 req/3s）。
- **B 站商单/夸大宣传标记**：新增 `desktop/src/main/utils/content-risk.js`，沿用 Android v2.4.4
  的商单词库、夸大话术词库与「联合投稿」信号；B 站搜索解析注入 `risk`，命中视频挂
  「疑似商单 / 夸大宣传」标签并沉底，顶部提示命中数，只标记不删除。
- **否定语境豁免（桌面端先做）**：「不恰饭」「无广告」「不是商单」「并非天花板」不再误标；
  Android 仍是裸子串匹配，待后续同步。
- **社区源级降级**：什么值得买与识货并行取数、失败隔离；`sourceErrors` 区分「源不可达」与
  「确实没结果」，部分失败时仍展示另一源的数据。
- **B 站解析纯函数**：`parseSearchResponse()` 校验业务码（`code != 0` 抛错，不再把风控伪装成空结果），
  并支持固定 JSON 夹具测试。

### Fixed（桌面端）

- 修复图片占位符路径错误（`../assets/placeholder.svg` → `assets/placeholder.svg`）：
  无图/加载失败时不再显示破图图标，商品头、视频卡片、识货卡片统一回退到本地占位图。
- `desktop/_unit_check.js` 的汇总行原先打印在值得买价格用例之前，现移到全部用例之后。

### Verification

- `cd desktop && npm run lint`：40 个 JS 文件通过语法检查。
- `cd desktop && npm test`：56 项解析/规则用例通过（含与 Android 同名的识货、内容风险用例）。
- `_crawler_check.js "iPhone 15"` 实况：值得买 3 条、B 站 12 条可解析；识货接口返回字面量
  `null`（站点匿名限制），应用按空结果降级，未伪造数据。
- Electron 合成数据 UI 冒烟：识货卡片 3 条、风险标签 3 个、沉底顺序与提示文案均正确；
  控制台无错误（脚本 `desktop/_smoke_ui.js`，被 `.gitignore` 忽略）。
- `npm run build` 产出 `PriceLens-2.2.0-x64.exe`（114,241,864 字节，
  sha256 `935733ef985e7b2690dae6becc1a6458fab98b63ba73b8464297e260440ad455`）与
  `PriceLens-2.2.0-x64.zip`（157,005,825 字节，
  sha256 `ce8eb5117c8d9f9cd271c3b40e0b6c3e881d9cc0932ea3cefa96f648526e8ea2`）；
  asar 内已包含 `shihuo.js` / `content-risk.js` 与「12 条全渲染、标记沉底」的改动；
  解包后的 `PriceLens.exe` 实启成功（窗口标题 PriceLens，日志版本 2.2.0）。安装包未做代码签名。

### Known differences

- 本版未改动 Android `ContentRiskRules`，否定语境豁免目前仅桌面端具备。



### 修复（CI 门禁的一条真实缺陷：暖缓存必然假红；详见 §9.31 三）

- 同一棵树，release 事件那次 8m53s **绿**、紧接着推 main 那次 59 秒 **红**，报"预测文件没生成"。
  根因是 `:app:testDebugUnitTest FROM-CACHE` —— Gradle 构建缓存只恢复任务**已声明的输出**，
  而 `coupon-predictions.jsonl` 是测试写进 build 目录的副产物、没被声明 ⇒ 暖缓存那一轮它不存在
- 守卫本身是对的（宁可红，也不要 `if: 文件存在才跑` 那种静默跳过），缺的是把
  **"没测"** 与 **"测过但产物没落盘"** 分开：现在缺文件先 `--rerun` 强制执行那个测试再判，
  既不假绿也不假红

## [2.8.0.4] - 2026-10-08

> 本版是 §9.36 那把尺（"这句话还读不读得出来、这个判定还属不属于这个包"）挪到设置页的结果：
> 两处同类挤压（F13 / F14）加一条**判定串味**的修复（F16）。
> 识别、比价、盯价的判定链与评测本版一字未动；发版用的 CI 产物名也一并改成纯 ASCII（F15，见 [Unreleased]）。
### 优化（界面排布人性化第二批 F13–F14：拿 §9.36 那把尺去量设置页）

- **F13**：「Shizuku 一键授权（可选）」这一行的按钮原来叫「授权 **Shizuku**」——同一个词在一行里
  出现两遍（与 F5「缓存 内存 0 KB」同族），代价是实打实的：按钮宽出约 60dp，把标题挤成两行、
  还断在「可 / 选）」这种半个括号上 ⇒ 三枚动作标签去掉主语（安装 / 打开 / 授权），
  与同排另外三行既有的「去开启」同一写法。引导页复用同三个字符串，其上方已有
  「用 Shizuku 一键开启（推荐）」的标题，去掉主语仍读得通。真机截图已验到标题回到一行
- **F14**：慢慢买 Cookie 那一行是 `Row(SpaceBetween) { 说明文字 ; 按钮 }`，两个孩子都不带 weight
  ⇒ `SpaceBetween` 只分配"剩下的空隙"，按钮被挤到没地方站，「登录自动抓取」断成
  「登录自动抓 / 取」两行 ⇒ 说明文字吃剩余宽（它本来就该换行），按钮保住单行的固有宽度


### 修复（F16：调试包与正式包互相把对方的无障碍开关读成自己的）

- `isPriceLensAccessibilityEnabled` 原来判的是子串：`enabled.contains("com.pricelens") &&
  enabled.contains("PriceMonitorService")`。调试包的 applicationId 是 `com.pricelens.dev`，
  **它同样 contains("com.pricelens")** ⇒ 正式包的无障碍开着，调试包会说"我开着"（反之亦然）。
  同一台机上并装这两个包是本仓库验证流程的常态，不是假想情形
- 改成按 `context.packageName` 拼出**本包自己的组件串**再匹配。留了两处刻意的宽松：
  按 `:` 切逐项匹配、项内用 `contains` 而不是全等——个别 ROM 会在那串后面挂额外字段，
  全等会把"明明开着"判成没开；假阴比假阳更难被发现（用户照着"没开"去开一遍，界面还是说他没开）。
  包名部分不会串味：`com.pricelens/…` 不是 `com.pricelens.dev/…` 的子串，反之亦然


## [2.8.0.3] - 2026-10-08

> 本版两件事，都由真机截图驱动。**一**是界面排布的人性化：把已发布的 2.8.0.2 装回手机逐屏截图，
> 按"这句话还读不读得出来、这个控件还认不认得出是控件"查出并修掉十二处（F1–F12），
> 其中两处（搜索后不跳结果页、源状态徽标被横向滚动藏掉）只有真机驱动才暴露得出来。
> **二**是端侧模型下载的授权主体归位：一条为"App 别偷偷用流量"写的判据，被界面层当成了"用户不许下"，
> 现在改成"能下 + 说清代价 + 点确认才下"。判定链与识别率本版一字未动。

### 优化（界面排布人性化：真机逐屏截图复核，F1–F12；详见 §9.36）

> 判据不是"好不好看"，是**截图上那句话还读不读得出来、那个控件还认不认得出是控件**。
> 做法：把已发布的 2.8.0.2 装回真机（vivo V2156A / 1080×2408），四个 tab + 首启 + 搜索态逐屏截图，
> 再按"改前/改后"两张图判每条改动。

- **F1 引导提示条**：`继续开启` 与 `×` 挤在文字右侧，把两句说明压成**五行窄栏**，同屏下半部大片空白
  → 两行 banner：说明占满整行，动作退到第二行右对齐；关闭键与主按钮同按 48dp 触控下限留位
- **F2 概览空态**：一整句 40 余字的说明当 `titleLarge` 用，"这页怎么了"被埋在冒号后面
  → 拆成短标题（「还没搜索」/「暂时取不到数据」/「没匹配到相关商品」）+ 副文案。
  ⚠ 三条 body 各自携带的真实成因一个字没减（F4 红线：没查过不能说"没匹配到"、没够着不能说"关键词写错"）
- **F3 社区页**：① 「去 GitHub 发帖」右对齐、它的限制条件另起一行贴左 ⇒ 说明像在讲下一块内容。
  中间一版把两者塞进同一行，真机上说明被按钮挤成**四行窄栏**——正是 F1 刚修掉的那个毛病，**截图后当场否掉**；
  最终版：说明占满整行、按钮紧贴其下并与它同左缘。② 「社区还没有帖子」与「请先搜索商品」两段空态叠在一起，
  读不出各属哪个来源 ⇒ 给后者补区块标题「识货商品 · 值得买爆料」。③ 脚注用 `labelSmall`（本主题=12sp **SemiBold**），
  与主句 `bodySmall`（12sp Normal）同尺寸却更粗，次要的一句反而更响 ⇒ 换 `bodySmall`
- **F4 盯价「立即检查一次」禁用态**：M3 把 disabled 的 `TextButton` 标签压到 38% alpha，落在卡片里
  与上面那行说明**长得一模一样**，分不清是控件还是话 ⇒ 改成自绘描边的按钮形状 + 字面写「暂不可用」，
  形状/描边/满不透明字色三通道都在；可用态与禁用态同一个 `Dims.TouchMin` 高度，加目标时不跳版。
  另补 `semantics { role = Role.Button; disabled = true }`——形状是画给眼睛的，
  读屏听到的仍得是"按钮，已禁用"，否则视觉补的那层语义恰好对盲人用户又丢了
- **F5 「我的」统计行**：`缓存` 标签配的值本身是一句「内存 0 KB · 图片 3 MB」⇒ 标签套标签 + 单行放不下
  ⇒ 屏上读到的是「图片 …」。`ProfileViewModel.cacheStats` 从"预拼字符串"改成 `CacheStats(memoryKb, imageMb)`
  两字段（可空=还没算出来，不是 0），个人页拆成 收藏/盯价中/缓存/图片 四格 `FlowRow`，设置页继续用 `asSentence`；
  **先写 `CacheStatsTest`（4 条，含"值里不许再出现标签词"）再写实现**
- **F6 底部导航选中态**：四个页签的标签是裸 `Text`，Material 的 item colors 不作用于它 ⇒ 只靠图标后那枚
  淡紫胶囊区分，室外强光下认不出在哪个页 ⇒ 字重（SemiBold/Normal）+ 前景色双通道；字号仍守 `labelSmall`，
  因为四个页签的宽度预算是按它算的
- **F7 引导卡标题行**触控高度只有 36dp（`titleSmall` 行高 20dp + 上下各 8dp）⇒ `heightIn(min = Dims.TouchMin)`；
  `Dims.TouchMin` 与 `RowBudget.TOUCH_MIN_DP` 同源，不再各写各的
- **F8 「我的」入口行**：标题与说明各占 `weight(1f)` 平分一行 ⇒ **双双**被省略号截断
  （「自定义脚本（S…」「ADB 权限执行，预…」），一屏里没有一句完整话 ⇒ 图标 + 上下两行（主名/次要说明），
  行高仍守在 `Dims.RowCompact` 内
- **F9 引导卡展开区**复用 `EmptyState`，把图标和标题**原样再画一遍** ⇒ 点开后第一行就是刚点那句的复制品
  ⇒ 展开只留「说明 + 动作」，并按标题文字左缘缩进
- **F10 首启免费声明**：标题「免费声明 · 作者：莫」在 AlertDialog 单行标题里被截，而正文第一行又是一句
  「作者：莫」⇒ 同一句话两遍、其中一遍读不完整。标题只留「免费声明」，作者归正文
- **F11 搜索跑了但人没被带过去**（只有真机驱动才暴露）：搜索框在顶栏、四个 tab 都有，结果只在概览页。
  在「我的」页输入关键词回车、点历史词、点收藏行，搜索**确实执行了**，页面却纹丝不动 ⇒ 看上去就是"按了没反应"。
  `onSearch` 与个人页的两个入口现在连带 `tab = Tab.OVERVIEW`；`ProfileScreen` 不再自己取 `SearchViewModel`，
  改成 `onSearchKeyword` 回调——知道 tab 在哪一层，才有权决定"跳过去"
- **F12 数据源状态徽标行**：`Row + horizontalScroll`，六枚徽标在 1080px 屏上只露出 2.5 枚，
  而该组件的注释写的恰恰是"一屏看清每个源的真实结局" ⇒ 改 `FlowRow` 换行，六枚全在眼前
  （被拦的是哪几个源，不该要用户主动 swipe 才看得见）

### 变更（端侧识别的模型下载：移动数据下从"不给下"改成"能下 + 说清代价"）

- 改前：`ModelAdvisor` 在计费网络下把状态判成 `WAIT`（界面只剩一句"现在不适合下载，等条件满足再来"），
  **连下载按钮都不给**。而 `OnDeviceAiPolicy` 里那条 metered 判据的语义是"App 不许自己偷偷用用户流量
  下 397MB"——它是为**自动行为**写的，被界面层原样搬过来当成了"**用户**也不许下"
- 改后：入口照给、按钮照点；点下去先弹一次确认，写明体积与"当前是移动数据 —— 下载会消耗 396 MB 流量"，
  确认才下；平时那一行「当前是移动数据：这 396 MB 会走流量。」挂在按钮上方。
  点按钮时先 `refresh()` 重问一次网络：这一页可能开着几分钟，Wi-Fi 掉成移动数据还按旧状态弹窗，
  就是"提醒说了个假的"
- **策略层一字未改**（`OnDeviceAiPolicyTest` 那两条 metered 用例继续绿）：降级只发生在
  "该给用户看什么"这一层，且**只降级计费网络这一条**——电量/空闲内存不达标仍然 `WAIT`，
  那两条是"下完也跑不动"，用户点确认也变不出内存。`ModelAdvisorTest` 新增 5 条钉住这套契约
  （含"电量+计费同时不达标时不许一起放过"这条反例）
- 顺带：模型体积不再写死在文案里（旧串写「397MB」，真值 396,705,472 字节 = 396MB），改由 `%1$d` 传入
- 自我纠正一处：第一版改法是往 `eligible(...)` 里恒传 `onMeteredNetwork = false`。看着等价，
  实际是让那条判据**在生产里再也没被执行过**——策略层的唯一调用方就是这个 `advice`。
  现在真值照喂，"允许被用户推翻"这件事写在 `QueueUntilIdle` 的分支里，策略本身不撒谎

## [2.8.0.2] - 2026-10-07

> 本版有两条主线。**一**是"去僵硬化"（2026-10-03 审计）：让"下次电商 App 改文案 / 换分辨率 / 改字号"
> 不再需要发版，也不再需要"改一处必须记得改另一处"的口头约定。
> **二**是让"读出来的那一行"可信：找券评测的精确率/召回率/F1 从 0.9474/1.0000/0.9730 到
> **1.0000/1.0000/1.0000**；三条"错标题"判据各钉住一种真机形态（促销行、用户评价行、未布局节点）；
> #73（页面树身份）修到正例与反例都在真机上验过；另有四处"界面在说假话"的修复。
> 判定改动全部由真机样本驱动，每条判据都指得到那份取证。

### 新增

- **CI/CD 支持手动触发**（`workflow_dispatch`）：让"找券真实流水线打分"那道硬门禁能在
  **非 main 分支**上被真正执行一次。它加进来之后一直只在 `main`/`develop` 的 push 与 PR 上触发，
  所以在合并进 main 前**从未在任何真实 runner 上跑过**，手上只有本机 dry-run 绿。
  已在 `feat/2.8.0.2` 上实测（run `37315592207`）：打分步真跑、输出与 baseline 逐位一致
  （page_node 1.0000 / clipboard 0.9333 / community 0.9714 / 合计 0.9730），
  `[价格槽对照]` 诊断也正常渲染；`update-manifest`（推 Gitee 镜像）、`docs-deploy`（发站点）、
  `release`（发版）三个 job 全部 skipped —— "手动触发不会误伤外部状态"从"我读 YAML 的推断"
  变成"观察到的事实"。故意不声明 `inputs`：dispatch 输入是事件字段，被 echo 进 `run:` 就是注入面
- **门控词表可远程改**：`rules/<id>.json` 增加可选 `gate` 块，`PageVocabulary` 承载出厂词表，
  启发式路径的词表跟随该宿主规则。京东国补页那次改底栏文案（2.8.0.1 靠发 APK 修的）现在推一条规则就能修。
  `schemaVersion` 保持 1（可选新增字段 + 未知字段忽略 ⇒ 已出厂版本不会整包拒绝新规则）
- **窗口宽度分档**（`ui/layout/Adaptive.kt`）：按 Material 3 官方 600 / 840dp 分三档，
  折叠屏展开与平板下内容限宽居中；手机档返回"没有上限"而不是"一个很大的上限"，排版逐像素不变
- **小组件按高度决定行数**（`WidgetLayout.kt`）：`SizeMode.Exact` 下拖扁不再把第三行裁半截；
  阈值由"内距 12dp×2 + 16sp 行高 24dp"派生，4x2 承诺形态（minHeight 110dp）仍是 3 行
- **找券统一理解层**（`com.pricelens.coupon`，V1）：`CouponSlot`（券）与 `PriceSlots`（商品价格）
  **拆成两个类型**，"到手价被当成券面额"从类型上不可能再发生；金额角色只看"数字之前、离数字最近的词"
  （`满4999减300` 两个数字各自判对）；状态/范围按词表判、判不出返回 UNKNOWN 而**不默认**；
  三入口（剪贴板 / 社区帖 / 无障碍节点）产出同一个 `Extraction`，只有节点入口带 `nodePath`。
  本版**不上任何模型**，`ExtractorKind` 只产出 RULE
- **找券评测量具**（`tools/eval_coupons.py` + `tools/golden/coupons.jsonl` 54 条 + CI 门禁）：
  按 source 出 P/R/F1 与 slot 错误 TOP；CI 跑"golden vs golden 自反性 F1=1.0"，
  golden 的 raw 只允许从已有真机夹具里逐字节取（控制面复核：54 条全部可溯源，0 条编造）
- **端侧 AI 的接缝与准入策略**（`coupon/ai/`）：`FallbackExtractor` 契约（`extract` 返回 null 只表示
  "我没参与"）、确定性跨候选共识实现（同模板重复命中不算共识；并列取较小面额；冲突保留全部取值只降置信）、
  `OnDeviceAiPolicy` 七标量纯策略（默认关 → 机型 RAM → AI 预算 → 电量 → 空闲内存 → 计费网络），
  以及 prompt 模板与 GBNF 约束解码资产。**本版不 vendor 模型或 .so**（本机编译不了也验不了机）
- **置信三档展示**（`ProductCouponSection` + `ui/product/CouponLocalLogic.kt`）：本机识别出的券与
  Gwdang 远端券列表**并列**展示（远端那条一行未动），按 `Tiers.of(confidence)` 分三档措辞；
  每张券**逐槽位**显示面额/门槛/范围/状态/有效期/券码/链接，读不出的单独标"未识别"
  （不拿别的槽位凑数，也不整张不显示），门槛 `0` 与"没写"是两种措辞；每张卡带自己的**证据句**。
  本版没有核验层，所以 `strings_coupon.xml` 与新代码里"已核验/已确认/verified"这类词
  由 `CouponStringsGuardTest` 扫源码钉住
- **一键"这条不对" → 纯本地导出**（`coupon/MisreadExport.kt`）：点了只改内存清单，不弹窗、不联网、不入库；
  导出 JSONL **逐字段照 `tools/golden/coupons.jsonl`**（能被 `tools/eval_coupons.py` 读回去），
  落盘沿用崩溃日志那条链路（`files/couponmisreads/` + SAF 兜底），脱敏复用 `CrashLog.redact`
  且**逐字段**做（整行脱敏会毁掉 JSON 结构）。默认不自动进 golden —— 要人工放进 `tools/golden/` 才参与回归
- **理解层 ↔ 兜底层唯一一处接线**（`coupon/CouponFallbackBridge.kt`）：入口类型穷尽 `when`（加第四个入口时
  这里编译失败，逼着表态），候选只搬两个金额（scope/state/expiry/url 不许兜底层碰）
- **端侧 AI 引擎进包（llama.cpp，默认关）**：`app/src/main/cpp/` 的 CMake + JNI 只做
  load / run(prompt + GBNF 约束解码) / free / stats；Kotlin 侧 `LlamaNative` + `LlamaRuntime`
  （加载与推理失败一律当"没参与"，不把找券链路带崩）。用 `-Ppricelens.llamaDir=< llama.cpp 源码目录>`
  打开——**默认关**是因为 CI 没有 NDK，无条件开会让 release 链直接红。模型走 split delivery（不进 APK）。
  **真机已验证**：引擎 13-14 tok/s、GBNF 约束下吐完整 JSON；模型从设置页经 GitHub Release 下载
  （397MB，sha256 校验后才改名启用）。debug 包里有 adb 可触发的广播探针（单发 + A/B 两种模式）
- **「模型 vs 规则」A/B 取数口与四道防哑闸**（debug 探针 `--es ab` + `E:/dev/pl-builds/ab-run.sh`）：
  同一把尺子（`tools/eval_coupons.py`）给两臂打分，四轮的账（0.696 → 0.750 → 0.750 → 0.750）与
  "抄格式不抄映射"的单发取证见 `docs/端侧AI兜底.md`。防哑闸含：装包前查 APK 内引擎 `.so`
  （漏 `-Ppricelens.llamaDir` 时构建照常成功、两臂分数"恰好一致"地骗人 —— 第四轮第一跑就栽在这，
  被"raw 全 null + 总耗时 50ms"抓到）、"AB 完成"硬闸、raw 全 null 拒判、预删设备侧旧产物
- **规则层收下"数字在前"和"有券名没金额"两类真样本**（先拿全 golden 出真值表，再写判据）：
  词表加「补贴」（`国家补贴500元`）、excludedNumberWords 加「淘金币」（`再省0.12元起` 不是券）、
  新模板 `subsidy-tail`（`17元外卖餐补` 这种角色词在数字**右侧**的形状，是 `AmountRole.of` 的结构性盲区）、
  新词表 `emptyCouponWords` + 管线空券路径（整句没数字却有券名 ⇒ 产一张全 null、置信 0.5 的券）。
  **全量评测：P 0.926→0.9667，R 0.862→1.0000，F1 0.893→0.9831；page_node 首次满分。**
  真值表同时否掉两件事：「红包/返现/餐补」在全部真样本里没有一次直接领数字（所以不进左侧词表）；
  空券判据不复用 `couponHints` 宽词（否则「满赠」「下单返9折券」也会变成券）
- **判据里的标点必须走生产路径测**（这批最贵的一条）：`subsidy-tail` 的间隙第一版写成"排除全角标点"，
  consume 层单测全绿，但 `PostAdapter.normalize` 会把全角逗号换成半角 ⇒
  `活动售价3499元,参与补贴…` 的 3499（售价）被认领成券、list 槽静默变空，是全量评测的 FP 计数抓到的。
  两处一起修：间隙类改**正向汉字类**（对标点归一化免疫，空格也不许进），并给管线加
  **"价格角色优先"**——尺子认出 售价/原价/到手/券后/降 的数字，模板不许改成券。
  新增生产路径钉子 `售价数字走生产路径也不许变成券面额`（走 `CouponExtractor.fromPost`）
- **浮窗的页面节点树接进找券（#61）**：`PriceMonitorService` 造出的树原本在出口前就被丢掉
  （`PriceEvents.Detected` 只有标量），`CouponExtractor.fromPage` 生产侧零调用者 ⇒ 找券 UI 只能拿
  关键词字符串喂 `fromClipboard`，"入口几乎不可能出券"就是这么来的。现在：
  **单槽 `PageCapture`**（不进 `extraBufferCapacity=4` 的 SharedFlow，否则同时驻留 4 棵树）+
  **纯函数判据 `LocalCouponInputPlanner`**（用树 / 用关键词 / 两路都用；`SystemClock` 不进判据本体）+
  **两路做加法 `CouponExtractor.merge`**（面额与门槛都相同的券只算一张；关键词那一路是 B2 本命，
  不许因为树上有东西就被换掉）+ 组标题下写明**输入出处**，空态回显读的是什么。
  清理点唯一：离开商详两处 + 服务 `onDestroy`。真机取证用 debug 探针新增的
  `--es page_capture`（不加载模型、不动无障碍开关、不依赖联网）：注入 `17元外卖餐补` 渲染成
  「规则提取 · 高置信 / ¥17」，注入 `试用专享券` 渲染成「疑似 · 未核验」+ 七格全未识别
- **接 #61 时撞出的两条真缺陷**：① `couponHints` 缺「补贴/餐补」⇒ 真机角标节点
  `17元外卖餐补` **连候选都不是**（`NodeAdapter.isAnchor` 不放行），上一批把判据修对了也仍然读不到它；
  ② 证据段原本只截到最后一个数字，角色词在数字后面时展示层写成"这句里读出来的：17"
  （看不出抽对没抽对）⇒ 段尾改为延伸到模板实际吃下的原文末尾。
  全量 golden 仍是 **0.9831**（加形状词没有回退），单测 916 条全绿
- **剪贴板一次读取喂两条链（#63）**：`ClipboardDetector.detect()` 原本 `if (parsed != null)` 才返回 ——
  只有认出商品链接才交出结果，于是"京东这个好好用，领券满199减50"这类**没有链接的分享文本**
  永远进不了找券链，而找券段自己再读一次就是第二次读取（重复读剪贴板正是该开关的合规前提不允许的）。
  现在读一次喂两条链：链接照常回横幅，原文进单槽 `ClipboardCapture`（只存内存，不落库不进日志），
  两条链的判断拆成纯函数 `ClipboardTriage`（横幅要"认得链接且没提示过"，找券只要"非空且是新的"）
- **本机找券的输入从"二选一"改成"三路做加法"**：#61 留下的"树有东西就不读关键词"与 A/B 第一轮
  "用模型结果替换规则猜测"是同一个错误（任何一路有东西就把另一路整段换掉）。
  现在页面树 / 剪贴板文本 / 关键词各自判可用性（`LocalCouponInputPlanner.plan` 返回清单），
  产出走 `CouponExtractor.mergeAll` 做加法（同面额同门槛才判为一张，前面的路保留自己的券对象与证据句）；
  组标题下的出处行改为按实际输入拼出（`输入：这一页的节点文案 + 刚复制的文本 + 关键词`），空态共用同一份措辞。
  全量 golden 仍 **0.9831**（只动输入不动判据），单测 **925 条全绿**；
  真机取证（PLB110，10-05）：详情页未搜索⇒关键词为空，注入剪贴板文本后出处行拼成
  `输入：刚复制的文本`，屏上两张 `¥50/满 199`、`¥17（17元外卖餐补）` 只可能来自剪贴板那一路；
  再叠一棵合成页面树，出处行变成 `输入：这一页的节点文案 + 刚复制的文本`、三张券同时在列（做加法验到）
- **到手价认出「低至」**（#68）：`实付低至4999元` 这种写法两条 smzdm 夹具里有 14 句（评测集 9 条），
  此前那个数字**判不出角色**（`实付` 是词，但词与数字之间隔着 `低至`，连接字类里没有「低」），到手价槽一直是空的。
  补法是把 `低至` 登记成词表里的 FINAL 词，连接字类一个字没动
  （它是"词不许认领隔着一段话的数字"的唯一保证，也刻意不放进可远端下发的词表）
- **费率闸从 `%` 扩到「折」**：`国庆出行好物低至5折` 是京东搜索页上的真节点，`低至` 进词表之后它会变成
  "到手 ¥5"（这条红是跑出来的：`5折不许进到手价槽，实际=5.0`）。判据改成"数字紧跟 `%` `％` `折` ⇒ 比率不是金额"，
  位置在角色判定**之前**，对券面额/门槛/价格一视同仁；管线与端侧模型复核原本各有一份同名守卫，
  现在合成 `slots.followedByRatioUnit` 一份（"两处要一起改"靠注释维持过一次，不管用）
- **评测量具开始报告价格**（`eval_coupons.py` 多一段 `[价格槽对照]`，仅诊断、不参与命中判定）：
  此前 pred 里的 `price` 导出来了却没人比 —— 那正是 #68 能藏两周的原因（单测里那句 `assertNull` 读起来像口径，
  其实是没测过）。口径：与 golden 精确相等，`None` 也算一种取值（"没写价格"≠"价格是 0"）。
  本轮 `final` 一致 **40/54 → 49/54**，券级 F1 保持 **0.9831**（29TP/1FP/0FN 一动不动 —— 只动价格该有的形状）
- **剪贴板那一路在评测集里第一次有正样本**（#70）：`clipboard` 原有 12 条全是链接解析样本、期望券数一律 0，
  报告里那行永远是 `0 0 0 n/a` —— 那是"没测到任何东西"，不是"测过且全对"。
  新增 4 条 `clip-copy-*`：把用户真会复制的爆料正文按 `source=clipboard` 重标一份
  （raw 逐字节取自同一条夹具、券与价格标签与对应 `cm-*` 完全相同 ⇒ 两条路一旦不一致责任只能落在适配器上），
  其中一条**故意**是已知误抽（`补贴15%起减500元`），新加的一路不只挑好看的。
  结果：`clipboard 7TP/1FP/0FN F1 0.9333`，且**同一段文本走 `fromClipboard` 与 `fromPost` 逐张一致**
  （连那张误抽也一致）。合计 F1 0.9831→0.9730 **不是回退**：条目 54→58、参与判定的券 29→36、
  同一条文案在两个 source 各暴露一次已知误抽；`baseline.json` 已按新状态重写（门禁按 source 比对）。
  `coupon-eval.yml` 里 `--require-source clipboard` 加回来了 —— 以后谁把这条正样本删空会直接红，
  而不是静默退回 `n/a`。（没动任何判据。）
- **找券回归门禁真的接上了**：`tools/golden/baseline.json` 由本轮真实 pred 生成并入库，打分步骤搬进
  ci-cd.yml 的 "Android Build & Test"（只有那里才有来自当前代码的预测文件），缺 pred 或缺 baseline **直接红**。
  coupon-eval.yml 里原来那道"pred.latest vs baseline + 文件不存在就 skip"拆掉了 —— 那是同一次运行的两份拷贝互比，
  而且从来没跑过，而 skipped 在页面上和 passed 长得一样。反向验证：篡改基线 ⇒ 这一步 exit=1 见红，随即原样恢复。
  本轮全量单测 **930 条全绿**（新增 5 条：角色层 1、管线层 3、模型复核层 1），ktlint 门禁同轮绿
- **找券第一次有真实准确率数字**：新增"真实流水线导出 predictions → `tools/eval_coupons.py` 打分"
  这一环（此前只有 golden 自反性 F1=1.0，那证明的是量具不撒谎）。同一天按它给出的诊断修掉四处
  词表/口径缺口后：**P 0.850→0.926，R 0.586→0.862，F1 0.694→0.893**；`discount` 与 `threshold`
  两栏的槽位错误都降到 0（剩下的 scope/state 差异是标注侧词汇表不统一，不是抽取错误）

### 变更
- **页面树要认出"是哪一次识别的树"才参与**（#73，真机正反例都验过）：`LocalCouponInputPlanner.plan`
  多收一个 `currentSignature`，只有 `capture.signature == 本次商品上下文的签名` 时 `PAGE_TREE` 才进清单，
  `null` 按**已知为否**处理（不是"信息不足就放行"）。签名全链路只留一份算法 ——
  `emitDetection` 原来自己拼 `$pkg|${itemId ?: ""}|${title ?: ""}|$price`，与 `Detected.signature` 的
  `$pkg|${itemId ?: title ?: ""}|$price` 在 `itemId` 为空时**永远不等**（而旧注释写着"同一串"），
  现在去重、发事件、发布页面树三处共用 `event.signature`；浮窗 CTA 跳转多带一个 `focus_signature`，
  补上冷启动时那个无 replay 的 SharedFlow 收不到的缺口。
  **真机正反例仍未取得**（2026-10-05 vivo V2156A：这一路的判据日志在这台机上一条出不来，
  而我先前据两张**概览页**截图误判成"详情页找券段已过闸"，已在文档 §9.21 更正并写清误判成因——
  概览页那行入口「看详情 · 价格 / 找券 / 评测」与详情页分段标签同字）。
  挡"挂错商品"这条行为目前只有单测钉着（`页面树必须与本次商品身份同签名才参与`），真机待补
- **页面树活到新鲜度窗口，出处行开始说树龄**（#72）：`PriceMonitorService` 里"离开商详就 `PageCapture.clear()`"
  那两句删掉（只剩 `onDestroy` 一处）。旧策略让"这一页的节点文案"这一路输入**永远到不了详情页的找券 UI**，
  而用户恰恰是从那一页跳进来的。时效改由 `MAX_AGE_MS`（两分钟）+ 明说树龄兜：
  `输入：这一页的节点文案 · 12 秒前 + 关键词`。档位是纯函数 `TreeAgeLabel`（秒/分钟，边界取 60 秒这个单位），
  标签每 5 秒自己走一次（用户可能停在同一页不动）。真机验收：真实 `ProductDetailActivity` 命中后跳回 App，
  屏上出现 `规则提取 · 高置信 / 面额 ¥700 / 这句里读出来的：单品立减700`，11 秒后树龄从"32 秒前"走到"37 秒前"
- 同一次截图还抓到第二个缺陷：树龄**整段不显示**。`now` 是本组件第一次重组时的快照，
  树是那一瞬之后发布的 ⇒ 算出负龄，被"负龄就是接线错了"那句守卫整个吞掉。
  改成按 0 处理显示"1 秒前"（这里的负龄不是接线问题，planner 里 `isFresh` 管的是另一件事）
- **浮窗尺寸收进单一真相源**（`OverlayMetrics.kt`）：窗口宽 = 内容宽 + 左右外圈**算出来**（值仍是 304），
  不再靠 `OverlayManager` 里那句注释维持跨文件一致；胶囊圆角 = 高度的一半；面板/胶囊宽度改为窗口参与计算，
  窄窗口（分屏 / 折叠半屏）跟着窗口收，平板上不再跟着整块屏长
- `PriceOverlay` 29 处裸 dp、2 处裸动画时长归口到 `Dims` / `Elevations` / `MotionDurations`；
  到手价数字滚动从 500ms 收进 `PriceRoll`(350ms)，骨架 1500ms 有令牌 `ShimmerSweep`（`Motion.kt` 的
  "唯一仍在的历史例外"那条注释随之作废）
- 桌面端 `components.css` 5 个游离在 `--fs-*` 之外的裸字号并入令牌（新增 `--fs-hero/amount/price/subtitle`，值不变）
- **折叠胶囊与展开面板共用同一条宽度上限**：`capsuleMaxWidthDp` 不再自己算 `屏宽 × 0.4`
  （那个 0.4 是没人复核过的凑数比例，在 360dp 手机上把胶囊压到 144dp，而"页面价 ¥11,579 + 收起 + ×"
  需要 ~200dp ⇒ 价格被挤成一个"…"）。现在两态恒等，窄窗口一起收
- **浮窗两条 CTA 从并排改竖排各占一行**：并排 + `weight(1f)/weight(1.4f)` 时两条 14~16 字中文
  在 280dp 面板里各折两行、还在词中间断开（"识别到标 / 题 · 点击"）；主次改由"填充在上 / 描边在下"表达，
  那个 1 : 1.4 的权重比随之删掉

### 修正的既有说法（同一批里我自己写错的部分）
- **§9.17 第四条的观察是假的，已在 §9.18 更正**：那节写着"切回 App 后出处行只有 `输入：关键词`，
  所以是清树策略把页面树挡掉了"。**观察用的是 `uiautomator dump`，它返回的是滞后的旧帧**；
  同一时刻改看像素，屏幕上明明有 `输入：这一页的节点文案` 和券卡。
  清树那段代码读得出来会在离开商详时清空槽（这条结论不依赖那次观察），
  但"UI 因此永远看不到页面树"当时并没有被证明 —— 我却把它写成了根因、进了提交信息和文档。
  立规矩：**判"某块 UI 有没有出现"只认像素，dump 只用来拿坐标**；由 dump 推的根因在落笔前必须另有截图或日志撑着
- **§9.21 初稿（提交 `32719b5` / 合并 `bcf1b03`）里"#73 真机正反例都拿到了"是假的，已在 §9.21 就地重写**：
  那两张被当成"详情页找券段"的截图（`shots/zp-try0.png`、`shots/zr-case2.png`）其实是**概览页**——
  一张正文是"未匹配到…试试更完整的型号名"，一张是空搜索框 + 各源报价。
  误判成因有两条，都得堵：① 工具把截图缩放渲染，肉眼读出的坐标系统性偏小；
  ② 概览页那行入口「看详情 · 价格 / 找券 / 评测」与详情页分段标签**同字**，
  我扫到"找券"就把页面身份认成了详情页，进而把"进不去"在脑子里补成"进去了而且过了"。
  立规矩：**判页面身份不许用"某个词出现在屏幕上"，要用只有那一页才有的结构件**；
  同一条规矩的第三次触发（前两次见 §9.18 与本节上一条）
- "MEDIUM 限宽 600dp **居中**"这句在 §9.5 里是错的：真机只支持"限宽"这一半。
  居中连修两版都不成立（`widthIn→…→wrapContentWidth` 与 `wrapContentWidth→widthIn` 量到同一条
  `[0,…][1050,…]`），第三版 `fillMaxWidth` 在前才成立（`left=103 / right_margin=103`）。
  而 8cc2a44 的提交信息与代码注释都自信地写着"顺序反过来就对了" —— 详见 §9.8
- `OverlayMetricsTest` 里 `capsuleMaxWidthDp(360) == 144` 这条**绿的断言钉的是病灶**，已改

### 修正的审计结论（写下来免得下次又照着做）
- 几何（bounds）判据"商详页结构优先"**被 8 棵真机原树否掉**：首页底部导航栏与商详底栏同形，
  任何收下 5 棵商详又挡掉首页的阈值都是照样本硬凑（数据与判据见 docs/ROADMAP §9.4）
- `taobao.json` / `pdd.json` 不做：手里唯一的淘宝树是加载中帧（75 节点、无价无标题无底栏），
  照它写规则会盖住现在还能工作的启发式路径
- "小圆球上是裸『收』字"不成立：那是 `ovl_ball_collapse`=「收起」的 TextButton

### 修复（真机端到端走查发现，PLB110 / Android 15）
- **「找券」段的本机识别组会被远端状态整段藏掉**（#71）：远端券为空且本机这次也没抽出券时，
  `ProductCouponSection` 在渲染完远端空态后直接 `return`，而本机组的标题与空态写在它**后面** ——
  屏幕上只剩一张"请先搜索商品"的大空卡，怎么划都划不出来，用户分不清"功能没做 / 被我关了 / 这次没识别到"。
  错误分支里还有同一句 `return`（远端挂一次，两条路一起藏）。反面一起修：本机抽出券、远端为空时
  旧代码不显示远端空态，看不出远端那条路查过没有。
  判据搬进纯函数 `CouponSectionShape.of(loading, failed, remoteCouponCount)`，
  `localGroup` 恒真由单测钉住（再加一句 `return` 会先红测试而不是静默于屏幕）；
  失败态不再说成"没有券"（那是把"没连上"说成"查过了确实没有"）。
  真机 RED（dump 里本机组零节点 + 划不动）与 GREEN（装新包复跑同一条原始步骤，
  出处行 `输入：暂时没有可读的内容（既没抓到页面，也没有文本）` 正常出现）都有截图

### 量具新增的一条前提测量
- **真机商详树上 `itemId` 的可得率 = 0/7**（#73 的前提）：`RealDumpItemIdTruthTableTest` 把全部 7 棵
  真机商详夹具（6 京东 + 1 淘宝）逐棵跑 `extractItemId`，全部返回 null。
  这条直接否掉了"页面树按商品身份对齐"最自然的实现方式（会误杀"先搜后进"，而唯一可靠的句柄不存在），
  并把 #73 推到"让跳转自己带身份（浮窗 CTA 手里就有那次检测的 signature）"这条路上。
  测试断言的是**前提**不是愿望：哪天数字不再是 0，它红的意思"#73 可以按 itemId 做了"

### 真机取证撞出来的两件事（只登记，本批不动判据）
- **剪贴板成为输入之后新增的一类误抽**：用户剪贴板里是一条 B 站视频描述，屏幕读出 `疑似 · 未核验 / ¥5`，
  证据句 `…必须背熟,能省5` —— 左邻词 `省` 在非商品文案上照样领走数字。UI 的三档措辞 + 原句回显 + 「这条不对」
  正是为这类东西准备的（不是渲染故障），但口径要单独定 → #69
- **`5元店铺券`（纯"数字+元+券"，无 `领`/`¥`）没出券，本批不加模板**：golden 里 `X元优惠券` 全部长在
  `满N减X元优惠券` 上，这个形状在我采过的真样本里一次没出现过 —— 那条是我自己编的。按第九批纪律记为"待采样本"

### 识别率（2026-10-06 这批：`[价格槽对照]` 的 n/a 收掉，评测里仅剩的两个 FP 清掉；详见 §9.23）
> 结果（同一轮 `test ktlintCheck` + 硬门禁）：券级 page_node / clipboard / community
> **P=R=F1=1.0000**（此前合计 P 0.9474 / R 1.0000 / F1 0.9730，FP 2 个）；
> `[价格槽对照]` **final 53→58 / 58、list 57→58 / 58**；drop 仍 57/58（`降幅8%` 的单位口径未动，见下）。
> 全量 **1890 条**（debug + release 两变体各一份）与 ktlint 同轮绿，
> `tools/eval_coupons.py` 相对 `tools/golden/baseline.json` 无回退（容差 0.01）；
> 同批在**真实 runner** 上重跑一次（run `37407590765`，`feat/2.8.0.2`），打分输出与本机逐位一致，
> 三个会写外部状态的 job 仍全部 skipped。
> golden、baseline、判据容差**一行未改** —— 涨的是识别，不是尺子。
- **新增"价词在数字右边"的尾判**（`Roles.tailOf`）：左邻尺子只看数字**之前**，所以
  `¥92.9，到手价`、`¥11499，国补领后价划线价¥12999`、`人民币1579.90 入会到手价`、
  `0.99元（需用券）` 这一族真机/社区原文一直判不出角色，到手价槽在评测里空着
  （`final 一致 53 / 比对 58`）。两条纪律把它关住：**取值域只有价格三槽**（`500元无门槛券`
  的「无门槛」不许从右边被认领 ⇒ 券级 P/R/F1 不可能因这条改变），**间隙逐字列死**
  （分隔符 + 至多一枚有真样本出处的修饰词「国补/入会」；`995天新低` 的「天」、`256GB` 的「G」、
  `下单1件，实付…` 的「件」都不在列）。次序即闸：`满1000减100，到手价5499元` 的 100
  由左边的「减」先认成券面额，尾判走不到它 —— 这条单独钉了测试
- **`售价为` 登记成词**（`降价前售价为5999.00元`，评测集 cm-faxian-05 的标价槽）：与 `低至` 同一修法，
  不往连接字类里塞一个带语义的「为」
- **比例上限不产券**（`ratioCappedAmount`）：`补贴15%起减500元` 的 500 是"最高减到"的封顶，
  而 `国家补贴15%减500元` 的 500 **要**产券 —— 分野就是那个「起」，两条都在 golden 里，
  所以正反例成对钉。规则层与端侧模型复核层**共用同一个谓词**，否则规则明确拒掉的形状换个入口就漏进来
- **「销量」由整句作废降到邻接作废**（`CouponVocabulary.counterNumberWords` +
  `CouponHints.numberIsCounterMark`）：京东首页把「标题 + 人民币1579.90 入会到手价 + 销量3万+」
  拼进**同一条 content-desc**，整句作废等于把那句里唯一的真价一起吃掉，而 golden 标的就是 1579.9。
  京豆/库存/淘金币留在整句那一档（各有"整句都在讲抵扣/囤货"的真样本与钉子测试，目前无反证）
- **`需用券` 进爆料词表**：社区那条"只说这价要用券、不给面额"的价格标签此前**整条不进抽取**
  （`classifyKind` 认不出它 ⇒ 判成闲聊），到手价槽于是永远空着。**词形连着抄错两次**（先少一个「用」、我又把它读成「需要券」），
  而我的单测两次都是绿的——测试文本与词表是同一只手敲的，两边一起错就自洽；
  只有 golden 那条量具一直把 `0.99 → n/a` 摆在那儿。此后词表与测试原文一律**从夹具用脚本逐字取**，并打印码点自检（详见 §9.23 三之二）
- **没动的口径**：`本次降幅8%` 的 8 是百分点、`降了300` 的 300 是金额，两者共用 `PriceSlots.drop`
  一个槽，单位不同不能混 —— 继续留作口径待定，不为了把那一格对上而把百分点写进金额槽

### 真机量具的一条更正（同批）
- **§9.21 的「这台机此刻的无障碍取树通道坏了」不成立**：重启后 `A11Y-EVT` 探针收到 132–168 条
  **全部 `root=true`**，`uiautomator dump` 2 秒出树（同机同包）。当时是在"浮窗零次 + 日志零条"下
  给出的最好解释，正证据来了就得改。真因是三条叠加：`log.tag.PriceLens` 非持久属性重启即失效 +
  这台机全局 `log.tag=E`（step74 用正对照证）；vivo 后台杀进程（step75）；以及这一轮新撞到的
  **京东账号侧的验证墙** —— 商详 Activity 里那棵树只有 39 个节点，正文是「验证后，购物更轻松~」
  加一个「重新加载」按钮，没有价格节点 ⇒ `NoPrice` ⇒ 检测拒得对，不是 bug。
  验证码是拦自动程序的，**没有代点也不该代点**；换宿主也不通（拼多多要登录；淘宝新版详情
  `detail2/NewDetailActivity` 给无障碍只有 67 节点 / 7 条文本 / 价格 0 条）。
  **#73 仍不算完成**，欠的缩小成一条：账号能正常逛的那天跑 `step79.py`

### 真机：第一条正证据，加一条被自己测试推翻的假设（同批，详见 §9.24）
- **检测在真机上确实成立**：用户过一次京东验证后，从手机分类进完整商详
  （`com.jd.lib.productdetail.ProductDetailActivity`），浮窗窗口出现
  （`Window #0 Window{com.pricelens.dev:96f1612}`，frame 281,284-1048,500），
  展开面板把价格、商品名、来源与「就是这个商品 · 开始记录本机价」都正常渲染出来。
  这是 §9.21 那两轮"连等 12 轮浮窗零次"之后第一条**不依赖日志**的正证据
- **入口变了**：京东首页推荐流的卡片现在一律落**迷你详情页**
  （`productdetailmini.PdMiniImmerseActivity`），而迷你页上浮窗不出现 —— #73 的正例因此今天没走完
  （差的只是"点 CTA 进 App → 详情页找券段 → 看芯片"这一跳，被导航卡住）
- **我给出的解释被自己的测试当场推翻**：原以为是规则页门 `.*ProductDetail.*` 大小写敏感跨不过
  `productdetailmini`。新增 `RealDumpMiniDetailTest`（夹具 = 真机迷你页树
  `jd_detail_mini_pdminiimmerse_20261006.xml`）跑下来，带 Activity 名与不带 Activity 名**两条入口都命中**，
  价格 `¥334` 与商品名都对 ⇒ 判据认这一页，页面也把内容给了无障碍树（111 节点）。
  剩下唯一方向是**判据只见到价格还没填上的那一帧**（迷你页价格异步渲染，之后可能没有再来的
  `TYPE_WINDOW_CONTENT_CHANGED`）；下一轮用探针打"节点数 + 是否存在带 ¥ 的文本"来分开两种解释。
  这个测试留作**回归钉**（迷你页在判据层面必须命中），错诊断写在注释里免得下次照它改正则
- **有机链走通到详情页，但正例没拿到，也没当成反例记**（`step95.py`）：商详 → 浮窗 → 胶囊展开 →
  「识别到标题 · 点击在 App 内搜索」→ `MainActivity` → 「看详情」→ 详情页三芯片 → 「找券」，
  那一刻树龄 27 秒（在 120 秒窗口内），屏上写「输入：关键词」而**没有「页面」芯片**。
  但那一屏的商品（`预订 Apple Cider Vinegar… ¥266`）与点进去的卡片标签（`iPhone17ProMax…`）
  **不是同一件**，且三次尝试量到的「看详情」灰带坐标完全相同 —— 概览页是上一次尝试的残留。
  所以这条只记"链路通了、正例未取"，**不许记成闸的行为**（§9.21 那次"没做成却写成做成了"就是这个形状）。
  当时用读码排除的一条猜测（"CTA 顺序错了，身份被自己发起的搜索清掉"）**后来被证明是对的方向、错的定位**：
  `MainActivity.kt:252-255` 那一处顺序确实是对的，但**详情页入口**另有一次 `search()`
  会无条件清身份 —— 那就是 §9.25 修掉的 bug。教训：排除一条猜测要连"还有第二个调用点"一起排。
  另外证了一条入口变化：**推荐流落迷你页 → 迷你页点「详情」→ 完整商详 → 会弹**，
  所以"推荐流落迷你页"这件事绕得开，不必等迷你页那一帧查完才能验 #73


### 修复（#73 的最后一环：进详情页那一次重搜把身份抹掉了；详见 §9.25）
- **`SearchViewModel.search()` 不再无条件清页面树身份**：概览页那行「看详情」的入口
  （`MainActivity.kt:266-269`）会带着**同一件商品**再搜一轮，而原来那一句
  `_detectedSignature.value = null` 是无条件的 ⇒ 浮窗 CTA 好不容易带上来的 `focus_signature`
  在用户点「看详情」那一瞬间被抹掉，找券段的「页面」芯片**结构上永远出不来**。
  这就是 §9.24 那一轮"整条链走通、屏上只写『输入：关键词』"的真实成因
- 判据抽成 `domain/DetectionContext.survivesSearch(前一句, 这一句, 这一轮候选标题)`：
  同词、或传进来的正是这一轮已站住脚的那件商品的标题 ⇒ 算同一件商品，身份留着；否则作废。
  **必须带候选标题**是因为「看详情」传的是 `product.title`（`OverviewScreen.kt:236`）而不是关键词——
  只按"同词才留"改一版，正例照样出不来。判不准时一律作废（少一路输入），
  不冒"把 A 页的券挂到 B 商品上"的风险；从盯价列表打开另一件商品仍然会作废，
  所以反例那条腿没有被放松。`DetectionContextTest` 四条钉住正反例
- **真机验到了（`2.8.0.2-dev` / vivo V2156A / 15:14）**：整条有机链跑通，找券段写着
  「输入：**这一页的节点文案 · 29 秒前** + 关键词」，并从页面树里真读出一张券
  （`规则提取 · 高置信 / 面额 ¥300 / 门槛 满 4,999 / 这句里读出来的：满4999已减300`）
  ⇒ **#73 的正例成立**。反例那半条**仍只有单测证据**（`.dev` 包盯价列表为空，没进到第二件商品的详情页），
  所以 #73 还没全闭环，补法见 §9.25 五
- **另立一条新缺陷（不混进 #73）**：那一屏的商品标题是「十分满意的一次购物 刚开始在网上买电子产品…」
  —— 是一条**用户评价**被当成了商品名，带着它去搜索就匹配到不相干的商品。
  这是 §9.6「促销行当商品名」的同族新形态（评论行），也解释了 §9.24 那轮"商品对不上"的真正成因
  （不是点错卡，是标题挑错）。判据要单独加一道，另批处理

### 修复（UI 与浮窗四处，读码 + 评审抓出来，每条都指得到行；详见 §9.23 四）
- **`OverlayManager.stop()` 走完死路，导致"这个进程再也不会出浮窗"**：它先把 `serviceScope` 置 null，
  **再**调 `onLeftProductPage()`；球形态走那条 1.5 秒宽限分支时要 `serviceScope?.launch` ⇒ 拿到 null、
  `hide()` 永不执行。OverlayManager 是进程级单例，`overlayView` 不清空，服务被 ROM 重绑之后
  `show()` 撞进 `if (overlayView != null) return`。症状与"检测没命中"一模一样 ——
  本轮排查差点被它带偏，所以这条的价值不止"球关不掉"。改成 stop() 直接拆窗（服务都拆了，宽限没有意义）
- **本机识别组不许被一次网络等待整段藏掉**（#71 那一类病的第三处）：`ProductCouponSection` 里
  `if (blocks.shimmer) { ShimmerList(); return }` 与 `CouponSectionShape` 的纯判据矛盾
  （判据在 loading 时明写 `localGroup = true`，`CouponLocalLogicTest` 钉着）。骨架屏改成列表里的一项
- **到手价不再拿"面额最大的那张券"的门槛当全场的门槛**（新抽出 `domain/NetPrice`）：
  旧写法 `coupons.maxByOrNull { it.amount }` 再判它自己的门槛，于是 `满1000减200` + `无门槛50`、
  商品价 ¥300 时算不出净价，界面写着「当前商品价未达券使用门槛，暂无可算的到手价」——**那是句假话**，
  那张无门槛 50 明明能用。改成"能用上的券里面额最大的那张"（边界取闭区间；
  面额大于整单价时宁可不报也不给负数），补三条测
- **新鲜度闸与树龄读同一个钟**：`plan` 原来只在父组件重组那一刻读一次 `SystemClock.elapsedRealtime()`，
  滴答留在子组件 `LocalGroupHeader` 里 ⇒ 用户在找券页停着不动时，页面树早过了 120 秒窗口，
  「页面」芯片还挂在屏上，与 `CouponLocalLogic` 承诺的"超过 `MAX_AGE_MS` 那一路根本不参与"相反。
  这条对 #73 尤其要紧：**反例的负证据本来就依赖这个窗口**，芯片不消失等于反例白跑

### 修复（用户评价行被当成商品名：判据用句式，不用词表；详见 §9.26）

- 真机 2026-10-06 15:14 取证（`shots/w-case1.png`）：详情页顶上那行是
  「**十分满意的一次购物 刚开始在网上买电子产品 还有些忐忑不安 收到…**」，一条用户评价。
  它同时是 §9.24 那轮"商品对不上"的真正成因——价格与券是从这一页读对的，商品名挑错了，
  于是拿这句话去全网搜回来一件不相干的东西
- `PriceNodeMatcher` 新增 `looksLikeProse`：命中 **≥2 个不同功能词**（的/了/很/还/也/都/就/在/我/些）
  即判"这是一句话，不是商品名"。用句式而不是评价词表，因为评价的用词是开放的；
  阈值取 2 不取 1，因为单个「的」在真实商品名里会出现（`透气舒适的跑鞋`）
- 闸装在 `isPlausibleTitle`（两级共用）而不是 `isDisplayableTitle`：这样启发式第三级会**跳过**评论行
  继续找同一棵树上的真商品名，而不是把评论行当最佳候选交出来再被整条闸滤成 null
  —— 后者会让这一页彻底读不出标题，而读不出标题比显示错标题更糟
- 七条真机商品名（`AccessibilityLabelTest.REAL_PRODUCT_NAMES`，逐字取自六棵树）作 positive control，
  覆盖纯中文、带逗号、带【…】徽章段三种易误杀形态；另钉一条反方向的边界：
  促销行 `叠加以旧换新下单，可再减1964元` 只有一个「了」，**不归这道闸管**，治它的仍是规则/启发式同尺比分
  （同夜更正：这条串改由 §9.28 新增的词表 `可再减` 否决，测试注释与 §9.26 六 都记了这段来龙去脉）
- **本条只有字符串级证据**：样本来自截图，手上没有含评价正文的树夹具，所以没做端到端复验；
  真机复验（§9.25 五 那条有机路）留给下一批，设备已按基线复位

### 真机：迷你详情页不弹浮窗的成因测到了——本批故意不改判据（详见 §9.27）

- 用 TEMP 探针在真机上量了三次，指到具体那一关：`PdMiniImmerseActivity` 那页
  `branch=NotProductPage`，五关里前四关全过（无结算否决、有购买动作、读得出价、读得出标题），
  死在最后一关 —— `buyNow=[]` 且 `detail=[]`
- **放宽门是错的方向**，两条独立观察：① 同一页 uiautomator 视角里「立即购买」既在 Button 的
  content-desc 也在 TextView 的 text 上，而服务的树里根本没有 ⇒ 底栏在**另一个窗口**，
  `rootInActiveWindow` 读不到，词表加多少词都没用；② 服务那棵树是**整条信息流**
  （`nodes=1279`、按长度排的前三条标题来自三件不同商品，屏上那件反而是三条里最短的，
  最长那条连 bounds 都是空的）⇒ 放行必然把推荐位当商品，那正是用户最早抱怨的"读到别的价格"
- 所以这页**不弹浮窗是正确行为**；要真做，缺的是三件结构性的事（多窗口取树、按 viewport 过滤候选、
  以及能代表这页的夹具），全部记在 §9.27 六 未做
- 顺带更正一条我自己的推断：step103 想制造"落定后的第二次评估"，页内开关没找到、
  8 像素微滑也没触发内容变化事件 ⇒ 只能说"这两种碰法都没产生新帧"，**不能**据此说
  "落定帧不产生事件"。那条机制没测到

### 修复（两条从设备库里挖出来的错身份；识别率，详见 §9.28）

- 换了条不依赖日志的取证路：`adb exec-out run-as com.pricelens.dev tar -c databases/` + 本地
  sqlite3 读 Room 库。日志通道在这台机上不可信（本批第二条），而库里的行是 App **真的采纳了**的东西
- 读到两条真错身份（`watch_identity`，含各自带的价）：
  `送货上门·预约送货·部分收货` → ¥120、`叠加以旧换新下单，可再减800元` → ¥3699。
  第一条既不过 §9.26 的句式闸（它不是句子，是三个短语用 `·` 串起来）、也不碰任何既有黑名单词；
  第二条是 §9.6 促销形态的又一个真样本，而 §9.6 那套"同尺比分"**只在真标题也在树里时才有用**
- `TITLE_BLACKLIST_WORDS` 加 `送货上门`、`可再减`（每条真样本只配一个词，不收整句）。
  先红后绿：`15 tests completed, 1 failed` → 全量绿；代价钉在测试里
  （`实木沙发三人位 送货上门` 这种裸写服务承诺的整串否决，真机未见此形态；带【】徽章的不受影响）
- **一条测量结论作废并记下原因**：我据"161 条 A11Y-MISS / 0 条命中"写过"短标题商品不弹浮窗"——
  命中日志是 `LogT.i` 而这台机只出 E 级，"0 命中"是测量装置必然给的假零；同一轮浮窗其实弹了。
  以后判"有没有命中"用窗口或设备库，不用日志
- 同一页几分钟内标题一会儿对（`重磅新品努比亚（nubia）NaviX Ultra…`）一会儿错
  ⇒ 标题选择是**随帧漂移**的；本批收窄了漂移范围，漂到推荐位那一类（§9.27 六 的 viewport 过滤）仍未做
- **词表这条路有上限，记一条不再往词里加**：`search_records` 里还有第三条错标题
  `演唱会后排也能拍清 全靠2亿像素`（广告创意文案）。今天三条（服务条款 / 叠加促销 / 广告创意）
  是同一个来源问题的三种长相：推荐位与广告位的文本漂进标题。再收它就得再加一个词，而词表是
  一条样本一个词地补、补不完 ⇒ 这条留作 §9.27 六 那条结构性改动（viewport 过滤 + 多窗口取树）的
  **测试种子**，本批故意不加词




### 识别率（2026-10-06 深夜这批：补"服务视角"夹具通道，并据此加一条几何判据；详见 §9.29）

- **新夹具通道**：`uiautomator dump` 与判据实际跑的 `rootInActiveWindow` 不是同一棵树
  （同一张京东迷你详情页：19~21 节点 vs 1279~1291 节点，边界框归属也不同），
  所以此前所有真机夹具都测不到"未布局节点漂进标题"这一族。
  加了 TEMP-DUMP（不入库）抓服务自己的树，入库两棵
  `svc_mini_honor_20261006.txt` / `svc_detail_honor_20261006.txt` + 测试侧解析器 `ServiceTreeDump`
- **新判据：标题候选必须有位置。**`extractTitle` 三级与 `DetectionPipeline.pickTitle` 的
  规则路径同时要求 `bounds != null`（只加一边等于给规则兜底选择器 `^[^¥￥]{10,200}$` 留后门）。
  触发它的样本：`排行榜超粉嫩手机榜第2名` 12 字、无冒号、无黑名单词、无功能词，
  **四道闸全过**，现在只因屏上商品名更长才没顶上去——它一直站在门后面；
  而 `送货上门·预约送货·部分收货`（17:43 真变成过 ¥120 盯价身份）在新夹具里就是个 `b=null` 节点
- **默认值也是断言**：这条判据一上，6 个老用例集体报"读不出标题"，根因是合成树
  `NodeFixtures.leaf/container` 的 `bounds` 默认值一直是 null。改成 `LAID_OUT`，
  刻意测"没有坐标"的用例（`NodeAdapterTest` 拼接分支）显式传 null
- 两棵真机树上屏上那件仍然读得出（防退步钉子，与 §9.6 同一条红线：闸门不许把好的帧也弄没）；
  先红有记录：`expected null, but was:<TitleHit(text=排行榜超粉嫩手机榜第2名…)>`
- **一处对上一批的更正**：19:38 那棵迷你页树里 `立即购买` 出现 4 次，而 17:17 那棵 `buyNow=[]`
  ⇒ §9.27 说的"底栏不在服务那棵树上"只对**它那一帧**成立，不能一般化成"迷你页永远读不到底栏"
- 隐私：入库夹具里脱敏一个节点文本（自提点名称，可能关联用户位置）；含十几件商品推荐位的
  信息流那棵（100KB）**不入库**
- #9 还剩一半：视口内但属于别的模块的串（`b=2152` 那种）与多窗口取树都没动


### 更正两处注释 + 一条测量结论（#73 反例其实造得出来；#9 剩下的一半被自己的测量否掉；详见 §9.30）

- **更正 §9.25 五 说过头的话**：当时写"反例真机上不可构造，只能靠单测与代码走查"。
  有机路径那半句对，但**注入钩子一直存在**且造的正是那一格：
  `app/src/debug/` 里的 `LlmProbeReceiver --es page_capture`（只在 debug 源集，正式包不合并）
  发布一棵 `signature = "probe|…"`、时间戳为"现在"的树 ⇒ 先真实检测出 A 再注入，
  `LocalCouponInputPlanner.plan` 就必须把 PAGE_TREE 剔掉。
  `PageCapture.plan` 与 `publishSyntheticPage` 两处注释原先都说"这一路注入验不了"，
  那只说中了**正例**（注入造不出身份归属），已就地改准：正例只能真机验，**反例只能靠注入造**
- **反例已在真机造出来**（2026-10-07 14:38，工单 `step107.py`）。有机路走到详情页找券段后发
  `--es page_capture "满999减500；反例专用注入券ABC"` 注入一棵**更新的、签名不等**的树，截图对照：
  注入前出处行是「输入：**这一页的节点文案** · 26 秒前 **+ 关键词**」，注入后变成「输入：**关键词**」，
  且注入那张券没漏进结果。因为槽里的树是刚注入的（比原树新），"消失"**不可能来自 120s 过期**，
  只能来自签名不等 ⇒ **#73 的反例到此交付**
  （前一晚卡在京东「请阅读并同意《隐私政策》」弹窗上，那一步故意没替用户点，等本人过完登录才跑通）
- 登记一条量具缺陷并改准我自己先前的解释：**我们 App 在前台时 `uiautomator dump` 稳定返回 0 字节**
  （连测 5 次全空；同期京东前台读到 70~120 节点）。可疑原因是骨架屏动画让窗口永不 idle，
  **这条没验**；而"京东前台时读不到浮窗文本"是另一件事（dump 只给活动窗口），我先前把两者混了一句，已分开写
- **#9 剩下的一半按证据结案为"不做"**：两棵已入库的服务视角夹具里，
  "边界框非空但在窗口根之外"的标题级候选 **0 条** ⇒ 视口过滤没有样本支撑，写了就是凭想象加闸；
  多窗口取树唯一的已知收益是让迷你页读到「立即购买」，而 §9.27 已判定迷你页弹浮窗有害
  （一屏多商品，最长标题必挑到推荐位），补进来只会让不该命中的页面命中


## [2.8.0.1] - 2026-10-03

> 本版主题：**把"看一件商品"合成一页，把"不挡手"和"别崩"补齐。**
> 底部导航从 6 收到 4（B站评测与找券进商品详情页），价格浮窗能收成一枚可拖动吸附的小圆球，
> 曲线描线 / 价格滚动 / 卡片按压 / 二级页转场补上动效，概览与设置重排信息密度；
> 换到 Android 15 测试机后抓出**两处已发布版本就存在的崩溃**（见「修复」两条）——
> 其中"后台启动前台服务被拒"那条会让用户陷入崩溃循环，是本版最该升的理由。

### 新增
- **WebDAV 备份/恢复 + SAF 兜底**（文档 §五）：备份 JSON（收藏 + 盯价目标；DTO 与 Room 实体分离，绝不含凭证）可存自建 WebDAV（地址/账号/密码走 `SecretStore`）；恢复按「新者胜」；每周自动备份（仅配置后、距上次成功 > 6.5 天才跑）；没有 NAS 的用户可 SAF 导出/导入同一个文件。`WebDavClient` 用 okhttp 手写（MKCOL/PUT/GET/PROPFIND/DELETE，PROPFIND 解析容忍命名空间前缀变体），27 例单测（MockWebServer 假服务器 + 解析夹具 + 编解码白名单断言）
- **桌面小组件 + QS 磁贴**（文档 §七）：Glance 4x2 组件显示「盯价中 N 个 / 累计降价 M 次 / 上次检查 HH:mm」（每轮检查落盘快照并刷新组件；点组件打开 App 并切到盯价页）；QS 磁贴「立即检查」走与盯价页同一底层路径，副标题显示上次检查时间
- **社区零服务器**（文档 §九）：GitHub Discussions 每小时由 Actions 导出 `community.json`（幂等——无变化不产生提交；同一 workflow 自推 Gitee，因为 GITHUB_TOKEN 的提交不会触发镜像 job）；社区页顶部新增「社区动态」区块（拿不到带原因 / 空社区引导发首帖 / 数据陈旧如实标注），发帖深链 GitHub Discussions。解析层信封严格、单条容错、帖数/回复/长度全设上限
- **盯价列表操作与富通知**（文档 §二 UX）：目标行右滑暂停/恢复、左滑删除、点按改目标价；暂停项显示徽标且不计入「盯价中」；0 目标时「立即检查」置灰并说清原因；有目标时显示「下次检查约 HH:mm」；降价通知带迷你历史曲线缩略图 + 「查看 / 忽略」动作（忽略 = 价格不再更低就不提醒、创新低自动解除）
- **通知闸门**（文档 §二）：设置页新增「通知」区块——仅 WiFi 时提醒 + 免打扰时段（半开区间、跨零点安全、start==end 视为未设置）
- 顶栏搜索框聚焦时展示「最近搜索」chips；概览页三张引导卡改可折叠（默认折起，首屏留给搜索核心路径）；权限行整卡可点

### 变更
- 深色审查收尾（文档 §六 6.2）：图表当前价光晕改向主题表面色混合（暗色下不再泛白）；逐项核查确认语义色调用点已全部走 `LocalSemanticColors`、通知小图标为单色 alpha、主题桥接与 shimmer 骨架屏均双主题合规

### 新增（第三批：彻底完成没做到的，除需要连服务器的）
- **商品详情页 + 底部导航 6→4**（文档 §十一）：新建「商品详情页」，把 B站评测与找券从顶层 tab 降为页内两个分段（价格 / 找券 / 评测），底部导航收敛为 概览 / 盯价 / 社区 / 我的；入口三处——概览「看详情」、盯价身份行、引导卡（引导卡直接落在评测段，文案与落点一致）。评测段新增「近半年」筛选（B站 `pubdate` 打通解析与缓存往返）与「装了 B站 App 就深链直达播放器、否则回落网页」；清单 `<queries>` 补 `tv.danmaku.bili`，否则包不可见、深链永远是回落
- **价格浮窗可收起为小圆球**（文档 §四）：面板收进一枚 56dp 小圆球，球上只显现价与能算出来的 ↑/↓ 百分数；拖动自由、松手吸附最近的左右边缘并记住位置；点球展开回面板。面板与球**共用同一枚悬浮窗**（只换尺寸与坐标，不新增窗体），收起时窗口跟着收成球径以免透明区吃掉商品页的触摸。不采用系统 Bubble API（挂在通知体系上、展开与吸附行为由 ROM 决定、本项目测不到），理由写在代码注释
- **丝滑动画批**：历史曲线改为连续"描线"入场（不再整点跳）、主价格加数字滚动（等宽数字 + 预留格位，滚动时不抖宽）、卡片按压首次有浮起反馈（此前 `Elevations` 三个深度令牌声明了却没人用）、骨架屏→内容做一次性交叉淡入（只在首次数据到达播一次，滚出滚回不重播）、列表项阶梯入场并封顶。全屏二级页（设置 / 保活引导 / 自定义脚本 / 商品详情）加推进与退回转场——原先这些页面是"啪"地出现和消失；底部导航补选中态（未选中描边 / 选中实心交叉淡入 + 图标缩放）
- **排版与信息密度大改**：概览首屏结果头卡紧凑化、各源报价由多张高卡片改成单行紧凑列表（行高由 `RowBudget` 按最窄真机与最坏负载派生，而不是拍一个数）、我的页与设置页统一版式并收成五组（权限+凭证 / 通知 / 数据+备份 / 外观 / 关于+诊断）、社区动态与帖子改「标题 + 摘要 + 元信息」稳定三段；长文本截断改按**字簇**计数（emoji 的代理对、ZWJ 序列、肤色修饰符不会被切成半个）；最小字号 labelSmall 11→12sp 并写明依据、代价与待复核项

### 修复（真机走查发现，PLB110 / Android 15）
- **京东"国补"商品页浮窗不弹**：国补商品的**完整商详页**底栏把「立即购买」换成了「领取补贴购买」（同一商品的迷你沉浸页仍是「立即购买」，所以看起来像"有时弹有时不弹"），而商详门控的立购词表与出厂规则的 `buyNow` 正则都只认旧文案 ⇒ 这一页判不成"有当前价的商品页"。词表与规则同时收进这条完整底栏文案（不收「补贴购买」这种短子串，理由同「立即预约」那条红线），并加一条哨兵：真机首页/搜索页树里出现这五个字时先变红，提示重新校准。规则版本随之由 `tools/gen_rules_manifest.py` 递增到 2 并重算 sha256
- **「我的」页崩溃**：收藏与盯价目标在同一个 `LazyColumn` 里，两段都用商品 id 当 key（`jd:100012043978` 这种形态两边相同），**同一个商品既被收藏又被盯价**时 key 撞车，Compose 抛 `IllegalArgumentException: Key … was already used`。行 key 改为带段前缀（`pin:` / `target:`），并把"两段前缀不许相同"抽成纯函数 `ProfileKeys` 钉住——本仓库没有 Robolectric，这类崩溃只能靠真机撞出来，测试负责让下次改回来时变红。崩溃由应用自己的崩溃日志留证（`files/crashlogs/crash-1790963263664.log`）
- **Android 12+ 后台启动崩溃循环**：无障碍服务把进程在后台拉起后，Room 的目标流一跳变就调 `startForegroundService()`，被系统拒绝并抛 `ForegroundServiceStartNotAllowedException`；调用点在协程 `collect` 里没人接，于是主线程崩、进程被拉起就再崩。现在降级为"记一条日志 + 试普通 `startService` + 本轮放弃常驻通知"（盯价本身由无障碍服务在跑，不该为一条常驻通知赔上进程）。旧测试机是 Android 11，没有这条限制，所以此前从未暴露
- **浮窗把界面提示当商品名，还拿它去全网搜一遍**（用户报"又显示继续滑动查看图文详细"）：真机 logcat 抓到完整链路——`A11Y 命中来源=规则命中 … title=继 续 滑 动 查 看 图 文 详 情` → `搜索开始: [继 续 滑 动 查 看 图 文 详 情]`，京东商详**加载中那一帧**的竖排提示被当成商品名显示，并被当关键词拉了当当/识货/什么值得买各一次 ~90KB HTML、写进搜索历史。根因是 v2.8.0 起"规则优先"，而**规则路径直接 emit、绕过了标题合理性闸**（本版早先那次修复只加在启发式路径上，所以症状没被治好）。现在：规则标题降为**候选**，不过闸就改用启发式的打分结果，两边都拿不出可信标题就判"这一页没有可展示的单商品"、宁可不弹；消费侧另加一道（不可信标题不参与占位与搜索）。同时补四类脏文案判据——竖排逐字（`继 续 滑 动 …`）、读屏说明句（`更多28 按钮`、`图片，按钮。双击可进入详情页。`）、句末标点、`好店` 徽章词。用例是真机原样 dump 的**三棵**节点树 + 加载中那一帧的合成帧，共 12 例。同一台机换第二个商品（10:42）又暴露两个叠在一起的毛病，一并修掉：规则抓到的是 `已选：【免费升级24G】猎刃S …` 这行 **SKU 选择态**（第一版闸门不看冒号，放行了），而那一页真正的商品名带「【白条24期免息】」、`免息` 在标题黑名单里 ⇒ 只修前者的话这一页会**干脆不弹窗**，比显示错标题更糟；所以闸门改为"合理性闸 + 拒规格/选择态行"，黑名单改为"先剥掉【…】徽章段再判、剥空了才否决"（裸写的「12期免息」仍然否决；故意不剥裸写促销语，否则 `12期免息 满3000减300` 这类句子会因为去掉"免息"而失去黑名单词被放进标题）。**同一轮复验又抓到第三形态**：国补页规则确实命中了，标题却是促销行 `叠加以旧换新下单，可再减1964元`（17 字、无冒号、无黑名单词，过得了那道闸），而启发式在同一页抓到的是真商品名 —— 于是"规则过闸就赢"改成"规则标题与启发式标题用同一把尺比分"，因为兜底选择器给的是"BFS 里第一个像句子的东西"，那是树序巧合不是质量判断
- **小圆球拖动不跟手**（本版新增的球，用户复测报"还是不跟手"）：球形态下窗口只有球径大小（这是为了让球不吃商品页的触摸），而拖动实现是"只画 `graphicsLayer.translationX/Y`、松手才搬一次窗口" —— 位移画到窗口边界外会被**窗口表面裁掉**，球最多离开窗口半个身位，手指继续走它就停在原地。上一版把它归因成"局部坐标被窗口位移抵消"，方向错了，所以改完仍然不跟手。现在按同类开源实现（gkd 的 `OverlayWindowService`、EasyFloat 的 `TouchUtils`、yhaolpz/FloatWindow 三家一致）改为：**按下锚定起点 → 每帧用屏幕坐标 `rawPosition` 的累计位移搬窗口 → 松手才吸附最近边**；拖动途中只夹进可用区、绝不半路跳边，吸附也不会和拖动位移重复累加

### 变更（第三批）
- 概览三张引导卡的折叠/展开补上动效（此前只做到"能折"）；散落的 `12.dp/16.dp` 字面量改走 `Dims` 令牌
- `tab_bilibili` 随导航收敛删除（无引用死串）；「切换到 B站」这类与落点不符的文案改为「看这件商品的评测」

## [2.8.0] - 2026-10-02

> 本版主题：**把"凭证"与"入口"这两件事做对。**
> 一条实测结论改了慢慢买通道的形态（登录有效 ≠ 能取数，卡点在"京东授权"，而移动页对任何程序化请求一律弹人机验证），
> 一条安全务实的结论改了凭证的存放方式（明文 → Keystore 加密 + 默认掩码），
> 再加三条入口（分享 / 浏览器 / 剪贴板）与一句决策建议（历史分位）。

### 新增
- **纯本地崩溃日志**（文档 §十三；用户拍板不上传，因此不引入 ACRA、也没有「发送报告」开关——根本没有上传通道）：`CrashHandler` 在 `attachBaseContext` 里尽早安装，未捕获异常连同版本/机型/系统写入 `files/crashlogs/`（最多保留 20 条，只清理自己的 `crash-*.log`，不碰目录里别的文件）；设置页新增「诊断」区：导出（SAF 存文件；导出文本整体脱敏——Cookie / Authorization / apikey / pt_key 等键后的值一律 `***`，logcat 一节同样过筛）与清空；调试包附「测试崩溃」按钮，用于验证崩溃→落盘→导出链路。
- **选择器规则远程订阅（GKD 式热更，文档 §三）**：商详页"哪里是标题、哪里是价格、怎么确认是商品页"从硬编码判定抽出为 JSON 规则，可从远端热更，京东改版不再等发版。仓库侧新增 `rules/jd.json` + `rules/manifest.json`（sha256 清单）+ `tools/gen_rules_manifest.py`（内容变化自动递增版本并重算 sha256）+ `rules-regen` Actions；App 侧冷启动装载 + 每 6 小时同步（ETag + sha256 校验 + 原子替换，失败保留旧规则，全失败回落内置 `assets/rules/jd.json`）。
- 提取引擎支持 `text` / `textRegex`（含捕获组）/ `desc` / `descRegex` / `viewId` 五种选择器与 `allOf`/`anyOf`/`noneOf` 确认条件；规则优先、启发式兜底（规则未命中行为与改造前完全一致，日志写明是谁命中的）。
- 规则侧信任模型与 `update.json` 完全一致（Gitee raw + HTTPS + sha256），详见 `docs/API.md`「选择器规则远程订阅」。
- **国产 ROM 保活引导页**（文档 §12；设置 → 权限 → 后台保活设置）：把「盯价被杀 → 降价提醒不会来」的因果讲清楚，再逐项给出路——
  - 能自动判定的替你判定：通知权限（`areNotificationsEnabled`）、电池优化白名单（`isIgnoringBatteryOptimizations`；查询被 ROM 拒绝时显示「系统不给查」，不猜一个值糊弄）；
  - 没有公开接口的绝不假装能判：「自启动」「后台弹出界面」直接写「系统不给查」；「前台服务 / 定时任务是否在跑」同理，只如实显示本进程最近一轮盯价时间（`WatchCheckRunner.lastRound` 内存快照，不新造持久化）；
  - 分品牌步骤表 + 安全跳转：ROM 识别（小米 / 华为含荣耀 / OPPO 含一加·realme / vivo 含 iQOO / 其它）与「哪段步骤表、哪些跳转候选」是纯函数（`RomDetector` / `KeepAlivePlan`，不碰 Context）；自启动页按候选 `ComponentName` 逐个 `runCatching` 尝试（MIUI / EMUI / ColorOS / OriginOS 各自已知入口，跳不动自动退到「应用信息」页），任何一家 ROM 缺 Activity 都不闪退；电池优化首选 `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`（依赖 `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` 清单权限，已在合并时补上）；
  - 新增两个 JVM 单测类（`RomDetectorTest` / `KeepAlivePlanTest`）钉住品牌映射、步骤表选择与候选链形状；跳转执行本身（`startActivity` 落到各厂商页）没有 Robolectric 写不成测试 —— 已全部兜底到应用详情页。
- **慢慢买「京东授权」三态判定**：新增 `checkJdAuth` 权威查询（页面脚本自己就是这条 JSON），把"未登录 / 已登录但未授权京东 / 已授权"分开说。此前 App 把三者压成一句「登录态无效或已过期」，把"没授权京东"的用户引去重新登录 —— 真机上就是这么误导的
- **「用慢慢买网页取历史价」**（设置页）：在应用内 WebView 里打开慢慢买桌面历史页，由站点自己的 JS 走完"授权检查 → 取数 → 渲染"，我们只读它渲染用的 `flotChart.data` 并写进本机曲线（出处记为慢慢买）。移动端 `m/history.aspx` 实测对任何程序化请求都返回 4,135 字节的阿里云滑块页（带不带 Cookie 都一样），那条路已标注为兜底
- **凭证加密存储** `SecretStore`：AndroidKeyStore AES-256-GCM，零第三方依赖；启动时把历史明文 Cookie/apikey 一次性加密迁移并**删除明文**（回读校验通过才删）。换机恢复后密钥不在 → 读回空串并引导重新获取，是设计行为
- 凭证**默认掩码显示**（前 4 后 4 + 字符数），点「显示」才展开；截图/录屏不再带出完整会话凭证
- **Cookie 到期提醒**：记录抓取时刻，超过 25 天在盯价轮次里发一条低优先级通知（同一次抓取只提醒一次）
- **入口管道**（文档 §4）：`LinkParser` 用例库（京东/淘宝/拼多多 + 短链 + 淘口令）、短链手动跟跳（最多 3 跳、只认 Location）、系统分享 `ACTION_SEND` 与浏览器 `ACTION_VIEW` 接入、回前台剪贴板识别（同内容只提示一次，带开关与说明）
- **购买建议**：用历史分位给一句能拍板的话（接近历史最低 / 好价 / 居中 / 偏高），样本少于 8 个日点不判断

### 修复
- 设置页「检测 Cookie」的结论不再归因错误：未授权京东 ≠ 登录失效；人机验证页的存在也不再被当成"账号有问题"（它对任何人都成立）
- 探针结论新增"已授权"这一档并直接给出「去授权并取历史价」入口，不再让用户自己猜下一步

### 变更
- 检测 Cookie 的请求从 1 次变为 2 次（先问账号状态，再问页面）：未登录/未授权时**提前返回**，反而更省一次注定被拦的请求
- `data/remote/` 与 `accessibility/` 一样属于敏感解析链路：本次新增的解析器全部带夹具/用例库测试

### 修复（2026-10-02 晚，同属本版）
- 值得买价格高亮带括号说明时被"删非数字"拼成天文数字：`284元（淘金币可抵37.14元起）` → 显示 ¥28,437.14（真机复现，两端同源已修，各补同用例测试）
- 慢慢买历史回写不再无条件写「今天 = 最后一个历史价」：序列停在几周前时不再凭空造一条今天的观测；未来日期的脏点被过滤
- 慢慢买序列解析加时间戳下界（2000-01-01）：秒级时间戳不再被当成 1970 年而把整条曲线折成一天
- 取数完成文案的价格改用 PriceFormatter（此前会显示成「最高 ¥1759.0」）
- 应用内取数页注入 Cookie 改为"只补缺失的名字"：不再用旧值覆盖站点刚轮换的新会话

### 未做（留给下一版，避免半成品）
- 选择器远程订阅（GKD 式热更规则）、WebDAV 备份、ACRA 崩溃收集、桌面小组件/磁贴、B 站 tab 合并、图表库替换（Vico）、富通知 —— 见 `docs/regression` 之外的路线图说明

## [2.7.0] - 2026-10-01

> 本版主题：**免凭证时，盯价曲线真的能长出来。** 免凭证取京东现价的三条公开路（p.3.cn、m 站商详、标题换 SKU）实测全部否证后，
> 唯一还活着的免凭证来源就是本机无障碍读到的现价 —— 本版把它变成可入库的曲线点。

### 新增
- 浮窗「就是这个商品」身份确认闸门（TITLE_ONLY 展开面板）：点一次确认商品身份，之后无障碍每次读到的页面价都写成该商品的今日点（收盘语义 + 当日至低，出处记为本机盯价自采）。身份存新表 `watch_identity`（Room v3→v4），键走 `ovl:<摘要>` 命名空间与 `jd:<sku>` 分家；券后价/到手价被口径闸门挡下，防止``历史最低假摔'
- 盯价页新增「浮窗确认的本机身份」管理区：每条身份显示已记天数与最近读数，取消确认会连带删除它的日点（不留孤儿点）

### 修复
- 盯价前台服务每次目标表变动都新起一条 30 分钟循环（N 个目标 = N 条并发轮次，重复请求 / 重复通知 / 重复写点）→ 服务内恒定单条循环，控制器只在``空↔非空'跳变时动作
- singleflight 落败方把胜者的失败（被反爬 / 断网）吞成``合法的空白``：徽标显示正常、空态说``没结果``，真实成因被抹掉 → 异常与取消一律原样透传，并补 5 条并发行为单测钉死
- 旋转 / 分屏 / 折叠展开后浮窗可被拖到屏幕外找不回（拖动边界进程内只算一次）→ 配置变化即时重算并拉回边界内；测量改用 WindowMetrics（API 30+）
- 浮窗 ComposeView 曾以无障碍 Service 实例作 Context（主题上下文错 + 长期持有已销毁服务的风险）→ 改用 applicationContext + Theme_PriceLens 包装
- 盯价页是唯一没有滚动容器的目标页：小屏 / 大字号下曲线卡与入口画到屏幕外且滚不动 → 补纵向滚动
- 迁移守卫的死角：非空断言硬编码只看 2→3，v4 加列不会红 → 改为遍历全部已登记迁移，用``只记录不执行的假库``跑 migrate() 逐条校验语句形态

### 变更
- 浮窗关闭按钮触摸目标 22dp → 48dp（minimumInteractiveComponentSize），符合无障碍最小命中区
- **正式包改用 release keystore 签名，终结 debug 签名对外发布**。从 debug 签的 ≤2.6.5 覆盖安装 2.7.0 release 包会因签名不同失败 —— 需卸载重装一次（本机自采数据会丢，发布说明已写明）
- `build-apk.ps1` 不再回写源码版本号（唯一真源 `app/build.gradle.kts`，杜绝脚本停在旧版本导致``一跑就静默降级'）；缺签名密钥直接报错
- CI：release 事件的``下载/重命名 APK``步骤补上与签名门控一致的 `if`（此前无密钥时下载必失败、release job 长期假红）；setup-android `api-level` 34→35 与 compileSdk 对齐

## [2.6.5] - 2026-09-30
- 新增：粘贴慢慢买 Cookie 后「检测 Cookie」给出明确结论（登录失效 / 被验证码拦 / 链接不匹配 / 正常）；盯价自建曲线（今日点 + 当日至低）；曲线出处脚注；``历史最低'改用当日至低
- 修复：Room v2→v3 迁移未登记 Hilt 建库点致冷启动崩（加静态守卫）；``每天 1 点'从未生效（补 (商品,日期) 唯一索引 + 去重）；脚注把自采点写成``来源未记录'
- 优化：单个采样日不再留 200dp 空白
- 说明：免凭证时京东现价取不到（p.3.cn 私网 DNS、m 站打码），曲线不会有点

## [2.6.4] - 2026-09-30
- 修复：真机京东商详页浮窗不弹 —— 门控不再依赖恒假的``已知主价 ID'；无障碍文本清洗零宽 / 双向控制字符
- 测试：真机实采的京东节点树进回归

## [2.6.3] - 2026-09-30
- 修复：浮窗``90 天最低'与脚注时间口径收口（窗口外老数据不再冒充 90 天断言、抓取时刻不可知时如实说未知）

## [2.6.2] - 2026-09-29
- 修复：空态成因分类补强 —— 区分``源不可达'与``真的没有结果'，全源不可达时不再说``关键词不匹配'
- 测试：RateLimiter 熔断用例不再依赖 120ms 调度窗口





## [2.6.1] - 2026-09-29

> 为什么要单独升一个版本号：下面这两项修复是在 2.6.0 的包**已经发出去之后**才修好的。
> 客户端只用整数 `versionCode` 比较版本，如果继续写 14，那么改了 `update.json` 的 sha256
> 也不会给已装 2.6.0 的手机任何提示 —— 修复就只能靠 adb 侧载，对普通用户等于没有。

### Changed

- `versionCode 14 → 15`、`versionName 2.6.0 → 2.6.1`；`update.json.latest` 同步跟上。
  `minSupportedVersionCode` 仍为 14、`forceBelow` 仍为 13 —— 不阻断 2.6.0 用户，
  只让他们收到一条可跳过的更新提示。
- 随本版一并分发的还有 `ea9747c`（社区「值不值」不再恒为 0）与 `1a06182`
  （盯价页不再被"没有曲线"整页挡在门外）：此前它们只存在于 2.6.0 的换包产物里，
  已装 2.6.0 的设备拿不到。

### Fixed

- **星罗「券后历史低价」不再冒充现价（假降价通知 + 曲线自污染，F1）**：星罗好货接口本身是
  「历史低价榜」（`jd_historyLowPriceRank`），旧实现把它的 `real_money`（券后**历史**低价）
  当成"本轮现价"塞进无标记的 `Map<String, Double>`，于是价格没有下降也会发
  「当前 ¥X ≤ 目标 ¥Y」的降价通知；同一个值还被写成"今天的曲线点"落进历史表，使曲线最低点
  恒 ≤ 它 ⇒ 入手建议几乎恒判「≈ 历史低价 / 可入」。而真正该当现价的 `goods_list_money`
  （在售价）两端都解析、却没有任何消费点。现在：
  - 新增带来源的价格样本 `domain/PriceSample`（`JD_P3CN` / `LINKSTARS_LIST` /
    `LINKSTARS_HISTORY_LOW`），字段选择与资格判定收口在纯函数 `domain/PriceSampling`；
  - 兜底优先取在售价，只有它 ≤0 时才允许退到券后历史低价，并如实标成"参考值"；
  - 参考值**不触发降价通知**、**不写进历史曲线**，计入 `skipped.noPrice`（另记
    `WatchSkipCounts.referenceOnly`），盯价页脚注说明真实成因；
  - 通知文案跟着来源走：非京东在售价时标题改为「已达目标价」，正文写
    「星罗好货在售价 ¥X ≤ 目标 ¥Y · 非实时」，不再冒充「当前价」。
  回归测试 `domain/WatchPriceSourceTest`（3 条，各带对照组）先在"旧行为逐字转录"的实现上
  跑红，再改实现转绿。桌面端同一处缺陷同步修正（`linkstars.toPriceSample/curveWorthy`），
  同规则用例并入 `desktop/_unit_check.js`。
- **当当候选主图恒为灰占位图（F5）**：当当列表页懒加载把真图写在 `data-original`、`src` 是
  `images/model/guan/url_none.png`（2026-09-29 实况 60 条里 59 条如此，`data-src` 出现 0 次），
  旧解析只读 `src`/`data-src` ⇒ 除第一条外每条候选都拿到相对路径的占位图，`AppImage` 的
  `takeIf { it.startsWith("http") }` 于是恒显示灰块。取值顺序改为
  「非占位 `src` → `data-original` → `data-src`」；并把 `DangdangParserTest` 从"只断言
  `items[0]`"（唯一一条 `src` 就是真图的，正好把这个缺陷遮住）改为遍历夹具全部 8 条。

## [2.6.0] - 2026-09-28

> v2.6.0 是"接口内容准确性"的第二轮：把上一轮修的数据源问题在**真机链路**上跑通
> （无障碍识别 → 比价浮窗 → 盯价跟踪），并补齐两项长期缺失的能力——**新手引导**与
> **应用内强制更新（更新源 Gitee）**。方案对标成熟开源实现（Mihon / XUpdate / azhon-AppUpdate /
> Magisk 清单形态），零新增第三方依赖。

### Added

- **新手引导教程**（`ui/onboarding/`）：首启四步分步流——价值说明 → 无障碍授权（有 Shizuku
  则置顶"一键开启"）→ 悬浮窗授权 → 可选凭据（慢慢买 Cookie / 星罗 apikey）。形态照 Mihon
  `OnboardingStep`：每步 `isComplete` 但**权限步骤不阻断完成**，可跳过、可回退；设置页新增
  "重新查看新手引导"；未完成且仍缺必要权限时首页顶部给一条可关闭的提示条（含重开入口）。
- **应用内强制更新（更新源 Gitee）**：
  - 清单 `update.json` 放仓库根，经 Gitee 镜像以 raw 直链提供（国内可达，实测 0.5s）；
    字段含 `latest / minSupportedVersionCode / forceBelow / rolloutPercent / apkUrls[] /
    sha256 / sizeBytes / notes[] / cooldownHours`。
  - **三级弹窗语义**：低于 `minSupportedVersionCode` 才阻断；低于 `forceBelow` 强提示可跳过；
    其余为常规可选更新（受灰度控制）。
  - **一律 fail-open**（对标 Mihon `GetApplicationRelease`）：清单拉不到 / 解析失败 /
    `schemaVersion` 未知 / `sha256` 不是合法十六进制摘要 / 清单超过 30 天 / 时钟异常超前
    —— 任一情况都**不阻断**用户，静默并记原因。
  - 下载链路对标 azhon/AppUpdate：Range 断点续传 → 落 `.part` → **sha256 校验** → rename →
    FileProvider `content://` → 系统安装器；未授予"安装未知应用"时跳系统设置页；
    连续 3 次失败自动降级为普通提示。三级下载源（Gitee 发行版 → GitHub Release → 手动下载页），
    并提供"复制下载链接"与"我已升级仍提示我"24h 逃生口。
  - 灰度桶首启生成后永久固定（避免今天提示明天不提示）；同一 `generatedAt` 只提示一次；
    设置页"关于"区新增"检查更新 / 当前版本"手动入口。

### Fixed

- **相关性过滤的分词回归（上一轮自己引入的缺陷）**：`QueryRelevance` 先归一化删除空白再切
  token，导致 `oppo x8s` 变成一个必须整体连续命中的巨型 token → 站点写 `OPPO Find X8s` 时
  **全源 0 条** → 无候选、无历史价、盯价入口消失（用户报的"搜 oppo x8s / mate 80 显示不准确、
  跟踪错误"主因）。现改为**按段匹配 + 强制段序 + 相邻段间隔 ≤12 字符**：`Mate80 / Mate 80 /
  MATE 80` 互认，逆序巧合串（`EG80MATE33S`）仍被挡住；配件词表补
  `耳机 / 充电宝 / 移动电源 / 电池 / 保护贴 / 手机膜`。两端（Kotlin 与 `relevance.js`）同步。
- **候选商品不再"取第一条带价"**：新增 `domain/CandidateRanking.kt` 跨源打分
  （品类词 / 规格完整度 / 国补·PLUS / 二手信号 / 多机型混卖 / 价格带偏离中位数 /
  后缀不匹配 / 品牌缺写），`ProductCandidateResolver` 与桌面端 `crawlers/index.js` 均改为
  argmax。实测：`mate 80` 候选 ¥8840.95→¥4079.15、`x8s` ¥108.8 纸品→¥2860、
  `iPhone 15` 二手 ¥4248→新机 ¥7561.01；Pro/Max 只降权**不过滤**，仍留在列表里。
- **社区「值不值」等于没显示**（用户报"社区的值不值没显示清楚"，两层原因各占一半）：
  - 数据层：`SmzdmApi` 的注释写着"票数需进文章页拉取，列表页先置 0"，这是**未验证的推断**——
    实况列表页 SSR 里就带着计数（`span.J_zhi_like_fav[data-zhi-type] > span.unvoted-wrap > span`，
    夹具 `smzdm_faxian.html` 里 16 处、实测 15/0、4/1、0/1…）。旧实现因此**每条都渲染
    「值 0 / 不值 0」+ 一根空进度条**，看着像数据坏了。现由 `extractZhiVotes` 直接从列表页取，
    不多打一次请求；同一 item 同方向重复按钮取最大值而不是相加。
  - 展示层：票数挤在价格右侧的剩余宽度里、用 `labelSmall`(≈11sp) 的次要色渲染，
    真机量到行高只有 14px——有票也看不清。现改为整行 `bodySmall` 主色文案
    「社区 80% 说值（4 值 · 1 不值）」+ 下方整行比例条；**一条票都没有时如实写
    「社区还没人投票」**，不再摆空条冒充结论。
  - 桌面端本来就会进文章页拉票数（`fetchArticleMeta`），显示正常，故本轮只改 Android 侧；
    两端"列表页有票就用列表页"的口径差异记在这里备查。
- **两处"假因果"空态（2026-09-28 真机走查发现）**：
  - 概览页从未搜索过也显示「未匹配到与「」直接相关的商品」——既报了没发生过的过滤失败，
    又把空关键词渲染成一对空引号。现按 `keyword.isBlank()` 分流为「还没搜索：输入商品名，
    或直接粘贴京东 / 淘宝 / 拼多多商品链接」；B站引导卡的「搜索「」」同样补无关键词版本。
  - 盯价页在"已搜到商品、但候选归属不到京东 SKU"时也报「请先搜索商品」，用户照提示再搜一次
    仍然空。现分三态：取历史失败 / 没搜过 / 搜过但无京东 SKU，第三种如实说明曲线与入手建议
    为何留空、以及怎样才能拿到（粘贴京东·淘宝链接，或配慢慢买 Cookie / 星罗 apikey）。
  - 同页更严重的一处：`history == null` 时**整页提前 return**，把下面的盯价入口、
    「盯价检查状态」卡、不可盯原因一起挡掉了。而用户搜到的机型候选恰恰多数来自当当/值得买
    （没有京东 SKU），于是"盯价"这两个字在真机上根本点不到——这正是"跟踪错误"的另一半。
    现在只有"正在取历史"才整页骨架，没有曲线时曲线区显示上面那条如实空态、入口与状态卡照常出现。
- **无障碍识别准确性**（本轮"点击购物平台浮窗不准"的主战场）：
  - 标题提取改为三级——商详 `resource-id` + **`contentDescription`** 白名单（京东/淘宝/PDD
    各一套）→ 促销/参数/评价/推荐位黑名单 → 才退回"最长文本"启发式（旧实现只读 `text`
    且排除可点击容器，常把促销长句或**推荐位里别的商品名**当标题）。
  - 价格提取不再把分期数 / 券面额 / 存储容量当价格，并要求标题与价格出自**同一商品卡片祖先**；
    同时输出**价格口径**（页面价 / 券后价 / 到手价）。
  - **商详页门控**：旧实现只按包名过滤，首页/搜索列表页/购物车同样 emit → 读到别家价格；
    现在非商详不 emit 并主动收起浮窗；离开商详不再残留旧浮窗最长 15 秒。
  - 搜索关键词不再 `take(30)` 盲截断（会把 `OPPO Find X8s` 截成 `OPPO Find X8` 去搜旧款价），
    改由 `util/SearchQueryCleaner` 清洗（去【】前缀、去 `数字GB/Hz/寸/mAh` 与颜色词、
    必要时按 token 边界截）。
  - **状态生命周期**：新一轮搜索复位候选 / 实时价 / 来源 / 到手价（旧实现 `_livePrice`
    从不复位 → 搜 B 商品却显示 A 商品的"本机账号实时价"）；浮窗与概览消费 `staleKeys`，
    展示"上一次商品数据"而不是静默回显。
  - 历史价 URL 只取**与关键词相关**的爆料里的京东 SKU，不再从任意一条爆料抓链接当本商品曲线。
- **比价浮窗信息组织重写**（`ui/components/PriceOverlay.kt`）：默认折叠成**胶囊条**
  （不遮商品价与购买按钮），点开才展开五行层级——当前价 + 口径标签 / 历史位置一句 /
  多平台同款胶囊 / 券（门槛 0 显示"无门槛"）/ 底部灰字"来源 · 时间 · 非实时"；
  缺数据的行整行不出现。硬口径：**只有拿到确定性商品 ID 才显示历史价与多平台比价**，
  仅凭标题相似命中时降级为"识别到标题 · 点击在 App 内搜索"，绝不把别的 SKU 的历史价
  当成当前商品价。拖动改用 Compose `pointerInput`，修掉与内部 `AndroidComposeView`
  抢 `ACTION_DOWN` 导致"能拖不能点"的问题。
- **盯价跟踪链路**（"跟踪错误"的直接原因）：
  - 入口判定 `product?.skuId != null` 只做非空判断 → 无平台 ID 的候选也能建目标；现由
    新增的纯函数 `domain/WatchTargetPolicy` 判定"能不能盯 / 以什么平台+ID 入库"，
    不可盯时**显示具体原因**而不是给了个坏目标。
  - 删除硬编码 `platform="jd"`：非京东候选不再被冒充成京东目标；`productId` 主键格式
    严格校验（旧实现空 SKU 会生成 `"jd:"`，配合 `@PrimaryKey + REPLACE`
    **第二个目标直接覆盖第一个**，标题与目标价被偷换）。同 ID 不同标题时改为弹确认。
  - 检查轮次不再静默：新增「盯价检查状态」卡片（目标数 / 查到价 / 达标 / 三类跳过原因计数 /
    立即检查），连续 2 轮零进展时发**一条可点开的说明通知**；顺带修掉 API 26–32 上
    `POST_NOTIFICATIONS` 判定用错导致降价提醒**永远发不出**的旧缺陷。
  - 默认目标价只认**同一 SKU** 的历史数据；来源不一致时不预填并说明原因。
- **数据源内容准确性专项修复（Android + Desktop 同步）**：针对"搜索结果与关键词不符"的一批
  上游变更与历史实现缺陷逐项修复，并新增夹具化解析测试锁定行为。
  - **当当（Android 主候选源）**：列表页价格节点已改为 `span.search_now_price` /
    `span.search_pre_price`，旧选择器（`.price_n` / `.price_r`）恒为空导致该源**静默返回 0 条**；
    现改为"新选择器 → 旧选择器 → 价格文本"三级取价（`DangdangApi`）。
  - **识货**：旧地址 `www.shihuo.cn/search?keywords=` 已 302 到首页，页面数据是**首页热榜**
    （adidas 板鞋、洗发水……），被当成搜索结果展示；现改用 m 站真接口
    `m.shihuo.cn/search?type=goods&keywords=`，结构不符时返回空并记录原因（`ShihuoApi`）。
  - **京东**：`item.jd.com` 对脚本请求返回风控页（`<title>京东验证</title>`）被当成商品名；
    现解析 `item.m.jd.com` 页内 `window._itemInfo.product`（标题/主图），并提供 `<title>` 兜底。
    另：`p.3.cn` 公开查价接口目前在公网 DNS 不再返回可达地址（AliDNS / 腾讯 DoH 实测均为私网 IP），
    查价失败不再整体丢弃商品——标题/主图照常展示、价格如实置空并提示"请在京东 App 查看"
    （`JdApi` / `crawlers/jd.js`）。
  - **找券**：删除"原价−到手价 ⇒ 券面额"的编造逻辑（会把国补/PLUS 价算成不存在的无门槛券）；
    现在只认显式券文案（`满X减Y(元)优惠券` / `领取X元优惠券`），拿不到就不展示（`GwdangApi` / `gwdang.js`）。
  - **相关性过滤**：新增 `QueryRelevance`（Android）/ `utils/relevance.js`（Desktop），
    对搜索类数据源统一过滤配件（壳/膜/线/"适用 xxx"前缀）、图书说明书（guide/manual/指南…）、
    其它品牌与其它机型条目；修复"搜 iPhone 15 得到手机壳或小米手机"的候选错配。
  - **空态与提示如实化**：找券无显式券时展示"未发现优惠券（仅展示爆料中明确写出的券）"；
    有券但当前价未达门槛时不再显示误导性的"到手价 ¥0"，改为说明"未达券使用门槛"；
    概览在京东价格不可得时提示"价格请在京东 App 查看"；桌面端商品头同理（`--` + 说明）。
  - **京东直查**：价格不可得时不再覆盖已有的实时价候选（无症状覆盖真实价格）；
    早于修复时刻写入的 JD 商品 Room 行不再复用（旧版本可能缓存过风控页标题）。
- **新增测试**：`QueryRelevanceTest` 与 5 组夹具化解析测试
  （夹具取自 2026-09-25 上游实况页面，见 `app/src/test/resources/fixtures/`）；
  测试源集引入 `org.json:json` 参考实现（Android 单测下 org.json 为未实现桩）。
- **新增工具**：`desktop/_crawler_check.js`（桌面端爬虫实况自检）、
  `desktop/_unit_check.js`（用同一批夹具校验 JS 解析与相关性规则，防止两端规则漂移）。
- **桌面端检索词对齐 Android**：关键词搜索时找券/B站/社区改用**用户原始关键词**
  （原为商品全名，命中过窄会导致找券误判"未发现隐藏券"）；链接类输入仍用商品标题。

## [2.5.1]

### Fixed

- Android 分发包更新至 v2.5.1：v2.5.0 发布后的修正版本（该版本未单独保留发布说明，
  详见 [GitHub Release](https://github.com/wuliao00/PriceLens/releases) 页面）。

## [2.5.0] - 2026-08-26

> v2.5.0 是一次大型架构重构的收尾版本：不动功能面、不加新特性，
> 集中偿还结构债——设计体系令牌化、状态与错误解耦、数据源稳定性加固、测试安全网建设。

### Added

- **设计令牌体系**：`ui/theme/` 新增 Color / Type / Shape / Motion / Badge 五套令牌，
  六个屏幕全部引用令牌、零硬编码样式；落实「清晰 / 顺从 / 深度 / 极简」四大设计理念。
- **文案资源化**：`strings.xml` 收敛 129 条文案，为国际化铺路。
- **AsyncValue 状态模型**：每个数据切片独立承载 加载中 / 成功 / 空 / 拦截 / 网络错误 五态，
  `SourceStatusRow` 组件实时展示各数据源健康度。
- **CrawlerResult 四态结果**：`Success / Empty / Blocked / Network` 显式建模，
  终结「吞异常一律返回 null」的旧模型。
- **SourceHealth 源健康降级**：连续失败超阈值暂时跳过该数据源，直接回退旧快照。
- **ApiClient singleflight**：同 key 并发取数合并为一次网络请求，保护目标站点。
- **RateLimiter 熔断持久化**：403 解封时间戳落库（Room `domain_penalties` 表），重启后不立即再撞反爬。
- **AppDatabase v2**：新增 `cache_entries`（通用 L2）与 `domain_penalties` 表。
- **测试安全网**：49 个单元测试（TLRUCache / CachedSource / SourceHealth / ContentRisk /
  PriceFormatter / PriceJudgment / RateLimiter）。
- **CI 门禁升级**：`test + ktlintCheck + assembleDebug`；接入 ktlint
  （`org.jlleitschuh.gradle.ktlint` 12.1.2），规则基线沉淀在根目录 `.editorconfig`。

### Changed

- **上帝 ViewModel 拆分**：`MainViewModel` 拆为 `SearchViewModel` / `PriceWatchViewModel` /
  `ProfileViewModel` + 领域层 `ProductCandidateResolver`。
- **PriceRepository 声明式重写**：每个缓存点只声明 `CachedSource`（key / TTL / 编解码器 /
  源名 / 取数钩子），「L1 内存 TLRU → L2 Room → L3 网络 → 写回」由模板统一执行，
  失败降级返回旧快照。
- **PriceCheckWorker 通用化**：由硬编码京东改为按 `platform` 分发；查价失败按 10 分钟
  线性退避重试，30 分钟周期与电量约束保持不变。
- **文档同步**：`docs/API.md`、`docs/DEVELOPMENT.md`、`README.md` 对齐新架构。

### 升级说明

- 数据库由 v1 迁移至 v2（Room 自动迁移），盯价目标、收藏、搜索记录无损保留。
- 无需重新授权无障碍 / 悬浮窗权限。

---

更早版本的详细发布说明：[RELEASE_NOTES_v2.3.0.md](RELEASE_NOTES_v2.3.0.md)。

[Unreleased]: https://github.com/wuliao00/PriceLens/compare/v2.5.1...HEAD
[2.5.1]: https://github.com/wuliao00/PriceLens/compare/v2.5.0...v2.5.1
[2.5.0]: https://github.com/wuliao00/PriceLens/compare/v2.3.0...v2.5.0
### 修复（发布链）
- **`update.json` 的 `apkUrls.kind` 大小写**：2.8.0.1 回填时写成 `"APK"`/`"PAGE"`，与 CI 的字面量校验
  （只收 `apk`/`page`）冲突，`Update Manifest & Gitee Mirror` 从发布那一刻起就是红的，
  并连带**没跑**后面的 Gitee 镜像步。App 侧解析是 `ignoreCase`，所以真机没有任何症状——
  这正是"宽容解析器掩盖写错的数据"。现在清单改回小写，并把 CI 的口径搬成本地门禁
  `UpdateManifestFileContractTest`（4 条：kind 字面量 / 版本闸门自洽 / sha256 必须是小写 64 位十六进制 /
  已出厂解析器接受已发货清单 + 第一目标必须是 Gitee 直链）
