# PriceLens 开发指南

**版本**：v1.1  
**适用版本**：Android v2.5.0+ / Desktop v2.0.0+  
**更新日期**：2026-08-26

---

## 🛠️ 环境搭建

### 通用要求

| 工具 | 版本要求 | 安装方式 |
|------|----------|----------|
| Git | ≥ 2.30 | [git-scm.com](https://git-scm.com/) |
| JDK | 17 (Temurin/OpenJDK) | `winget install EclipseAdoptium.Temurin.17.JDK` |
| Node.js | ≥ 18.18 (LTS) | 推荐 [nvm-windows](https://github.com/coreybutler/nvm-windows) |
| Android Studio | Koala | 2024.1.1+ | [developer.android.com](https://developer.android.com/studio) |
| Gradle | 8.5+ | 随 Android Studio 自动管理 |

### Android 端专用

```bash
# 1. 克隆仓库
git clone https://github.com/wuliao00/PriceLens.git
cd PriceLens

# 2. 配置 Android SDK 路径
echo "sdk.dir=$ANDROID_HOME" > local.properties
# 或 Windows PowerShell:
# "sdk.dir=$env:ANDROID_HOME" | Out-File -Encoding utf8 local.properties

# 3. 验证环境
./gradlew --version
# 应输出：Gradle 8.x, Kotlin 1.9.x, AGP 8.x
```

### Desktop 端专用

```bash
cd desktop

# 1. 安装依赖（含自动生成图标）
npm install

# 2. 验证构建
npm run build
# 产出：dist/PriceLens-2.0.0-win.zip
```

### 可选工具（推荐）

| 工具 | 用途 | 安装 |
|------|------|------|
| `ktlint` | Kotlin 格式化 | `./gradlew ktlintFormat` |
| `detekt` | Kotlin 静态分析 | `./gradlew detekt` |
| `eslint` + `prettier` | JS/TS 格式化 | `npm run lint` |
| `adb` | 真机调试/日志 | Android SDK Platform-Tools |
| `scrcpy` | 手机投屏调试 | `scoop install scrcpy` |

---

## 📦 项目结构详解

```
PriceLens/
├── app/                          # Android 模块
│   ├── build.gradle.kts
│   ├── proguard-rules.pro
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/pricelens/
│       │   │   ├── accessibility/    # 无障碍服务核心
│       │   │   │   ├── PriceMonitorService.kt     # 无障碍服务入口（监听/分发）
│       │   │   │   ├── PriceNodeMatcher.kt        # 关键：控件 ID 匹配表
│       │   │   │   ├── OverlayManager.kt          # 悬浮窗渲染/拖动/自动消失
│       │   │   │   └── PriceEvents.kt             # 事件模型
│       │   │   ├── data/
│       │   │   │   ├── local/        # Room 数据库（v2）
│       │   │   │   │   ├── dao/
│       │   │   │   │   ├── entity/
│       │   │   │   │   └── AppDatabase.kt
│       │   │   │   ├── remote/       # 解析器 + 统一管线（无统一 Crawler 接口）
│       │   │   │   │   ├── ApiClient.kt        # HTTP 管线：限流/熔断/singleflight
│       │   │   │   │   ├── CrawlerResult.kt    # 四态结果（Success/Empty/Blocked/Network）
│       │   │   │   │   ├── JdApi.kt / ManmanbuyApi.kt / BiliApi.kt /
│       │   │   │   │   │   GwdangApi.kt / SmzdmApi.kt / DangdangApi.kt / ShihuoApi.kt
│       │   │   │   ├── cache/        # L1 内存 TLRU + 清理 Worker
│       │   │   │   │   └── TLRUCache.kt
│       │   │   │   └── repository/   # 声明式三级缓存编排 + 源健康降级
│       │   │   │       ├── PriceRepository.kt  # CachedSource 编排（L1→L2→L3）
│       │   │   │       ├── CacheCodec.kt / CacheCodecs.kt  # L2 编解码器
│       │   │   │       └── SourceHealth.kt     # 连续失败降级旧快照
│       │   │   ├── domain/           # 领域层（阶段2 拆出）
│       │   │   │   └── ProductCandidateResolver.kt  # 商品候选解析（多源兜底）
│       │   │   ├── ui/
│       │   │   │   ├── main/         # MainActivity（分片 ViewModel，无上帝 VM）
│       │   │   │   ├── overview/     # 概览/搜索页 + SearchViewModel
│       │   │   │   ├── bilibili/     # B站页
│       │   │   │   ├── price/        # 价格页 + PriceWatchViewModel
│       │   │   │   ├── coupon/       # 优惠券页
│       │   │   │   ├── community/    # 社区页
│       │   │   │   ├── profile/      # 个人页 + ProfileViewModel
│       │   │   │   ├── settings/     # 设置页
│       │   │   │   ├── scripts/      # 自定义脚本页（Shizuku）
│       │   │   │   ├── common/       # AsyncValue 等共享状态模型
│       │   │   │   ├── components/   # 通用组件（AppTopBar/PriceCard/SourceStatusRow…）
│       │   │   │   └── theme/        # 设计令牌：Color/Type/Shape/Motion/Badge
│       │   │   ├── worker/           # PriceCheckWorker（盯价）+ BootCompletedReceiver
│       │   │   ├── util/             # 工具类（RateLimiter/PriceFormatter/LogT…）
│       │   │   └── di/               # Hilt 依赖注入
│       │   └── res/
│       └── test/                     # 单元测试
│
├── desktop/                       # Electron 桌面端
│   ├── package.json
│   ├── electron-builder.yml
│   ├── vite.config.js
│   ├── build/
│   │   ├── generate-icon.js
│   │   ├── icon.ico
│   │   └── installer.nsh
│   ├── src/
│   │   ├── main/                  # 主进程
│   │   │   ├── index.js           # 入口 + pricelens:// 协议
│   │   │   ├── preload.js         # 预加载脚本
│   │   │   ├── ipc-handlers.js    # IPC 处理器（含手机联动服务）
│   │   │   ├── mobile-sync-server.js # 局域网 WebDAV（v2.6）
│   │   │   ├── crawlers/          # 爬虫实现 (与 Android 同源)
│   │   │   │   ├── index.js       # 搜索/历史/社区调度（识货兜底在此接入）
│   │   │   │   ├── jd.js
│   │   │   │   ├── bilibili.js    # WBI 签名 + 商单/夸大 risk 注入
│   │   │   │   ├── smzdm.js
│   │   │   │   ├── manmanbuy.js
│   │   │   │   ├── gwdang.js
│   │   │   │   ├── linkstars.js
│   │   │   │   ├── shihuo.js      # m 站搜索兜底（v2.2.0）
│   │   │   │   └── ...
│   │   │   ├── cache/             # JSON 文件 LRU/TTL（不是 SQLite）
│   │   │   │   ├── manager.js
│   │   │   │   └── storage.js     # settings.json / watches[] 迁移与原子写
│   │   │   └── utils/
│   │   │       ├── http-client.js
│   │   │       ├── rate-limiter.js
│   │   │       ├── logger.js
│   │   │       ├── sanitizer.js
│   │   │       ├── relevance.js   # 与 Android QueryRelevance 同规则
│   │   │       ├── ranking.js     # 跨源候选打分
│   │   │       ├── content-risk.js # 商单/夸大规则（v2.2.0，含否定豁免）
│   │   │       ├── price-advice.js # 历史分位购买建议（v2.3.0）
│   │   │       ├── watch-state.js  # 盯价状态机（v2.3.0，到价一次/回升再武装）
│   │   │       ├── platform-compare.js # 同款多平台聚合（v2.4.0）
│   │   │       ├── backup.js       # 盯价目标备份/恢复（v2.4.0）
│   │   │       ├── android-backup.js # Android 备份格式 ↔ 桌面目标（v2.6.0）
│   │   │       └── deep-link.js    # pricelens:// 深链（v2.5.0）
│   │   └── renderer/              # 渲染进程
│   │       ├── index.html
│   │       ├── package.json
│   │       ├── js/
│   │       │   ├── app.js         # 入口
│   │       │   ├── router.js      # 简易路由
│   │       │   ├── components/    # UI 组件
│   │       │   └── utils/
│   │       └── css/
│   │           ├── tokens.css     # 设计令牌
│   │           ├── base.css
│   │           ├── layout.css
│   │           ├── components.css
│   │           └── animations.css
│   └── dist/                      # 构建产物
│
├── extension/                     # Chrome/Edge MV3 扩展
│   ├── manifest.json              # 商品页匹配 + 最小权限
│   ├── background.js              # B站 WBI / 内容风险 / 10min 缓存
│   ├── content.js                 # Shadow DOM 商品页浮层
│   ├── popup.html/css/js          # 扩展弹窗
│   └── icons/                     # 16/48/128 图标
│
├── build.gradle.kts               # 根构建脚本
├── settings.gradle.kts
├── gradle.properties
├── gradlew / gradlew.bat
├── LICENSE
├── README.md
├── RELEASE_NOTES_v2.3.0.md
├── PRIVACY.md
├── .github/
│   └── dependabot.yml
├── docs/
│   ├── API.md
│   └── DEVELOPMENT.md
└── assets/                        # README 截图目录 (需手动创建)
```

---

## 🔧 核心模块深度解析

### 1. 无障碍服务 - 价格自动读取的核心

**关键文件**：`app/src/main/java/com/pricelens/accessibility/PriceNodeMatcher.kt`

```kotlin
// 三张 ID 表：包名 → 控件 ID 列表
// 1. PRICE_IDS: 价格控件
// 2. TITLE_IDS: 标题控件
// 3. CONTAINER_IDS: 商品页根容器（用于判断是否在商品页）

// 启发式兜底逻辑：
// - 文本含 "¥"/"￥"/"价格"/"现价" 且靠近顶部
// - 兄弟节点含 "原价"/"划线价"
// - 父容器 resource-id 含 "price"/"goods"/"detail"
```

**维护指南**：
1. 电商 App 版本更新后，用 **Layout Inspector** 抓取商品页 UI 树
2. 更新对应平台的 ID 表
3. 运行 `:app:connectedAndroidTest` 验证

### 2. 爬虫管线（解析器 + 统一 HTTP 管线 + 仓储编排）

**Android**：`data/remote/*Api.kt` + `data/remote/ApiClient.kt` + `data/repository/PriceRepository.kt`  
**Desktop**：`desktop/src/main/crawlers/*.js`

```mermaid
graph LR
    A[PriceRepository 三级缓存编排] --> B[JdApi]
    A --> C[ManmanbuyApi]
    A --> D[BiliApi]
    A --> E[GwdangApi]
    A --> F[SmzdmApi]
    A --> G[DangdangApi / ShihuoApi]

    B --> I[ApiClient: CrawlerResult + 限流 + 熔断 + singleflight]
    C --> I
    D --> I
    E --> I
    F --> I
    G --> I
```

> ⚠️ Android 端**没有**统一 `Crawler` 接口（旧文档描述已过时）：
> 各 `*Api` 是无状态解析器，统一能力（限流/熔断/重试/四态结果）全部沉淀在 `ApiClient`，
> 缓存编排声明在 `PriceRepository` 的 `CachedSource`（见 `docs/API.md`）。

**新增平台步骤**：
1. Android 新建 `XxxApi.kt`（参考 `JdApi.kt`），通过构造注入 `ApiClient` 发请求、自行解析
2. 在 `PriceRepository` 增加一个 `kvSource(...)` 声明式缓存方法（选配合适的 `CacheCodec`）
3. Desktop 新增同名 JS 爬虫 → `jd.js` 参考
4. 更新 `RateLimiter` 域名配置
5. 编写测试用例

### 3. 三级缓存架构

```
┌─────────────────────────────────────────┐
│           CacheManager.get(key)         │
└─────────────────┬───────────────────────┘
                  │
        ┌─────────▼─────────┐
        │   L1: 内存 TLRU   │ ← 命中即返回 (ms)
        │   8MB / 500 条    │
        └─────────┬─────────┘
                  │ Miss
        ┌─────────▼─────────┐
        │  L2: Room/SQLite  │ ← 命中回填 L1 (10-50ms)
        │   10MB / 2000 条  │
        └─────────┬─────────┘
                  │ Miss
        ┌─────────▼─────────┐
        │  L3: 网络请求     │ ← 爬虫抓取 (500-3000ms)
        │  OkHttp/undici    │
        └─────────┬─────────┘
                  │
            写入 L2 → 写入 L1 → 返回
```

**缓存键规范**（`PriceRepository` 实际使用）：
```
jd:product:100012345678      → 京东商品详情（L2 结构化 products 表）
mmb:history:<商品页 URL>      → 价格历史（慢慢买）
bili:search:<关键词>          → B站视频搜索
gwd:coupon:<关键词>           → 优惠券（购物党）
smz:search:<关键词>           → 值得买帖子
dd:search:<关键词>            → 当当商品搜索（主源）
sh:search:<关键词>            → 识货商品搜索（兜底源）
```
> 非结构化结果统一落 `cache_entries` 表（L2），商品详情落结构化 `products` 表。

### 4. 端侧 AI 兜底：接缝与上机准入策略（v2.9.0 批次，无模型）

`app/src/main/java/com/pricelens/coupon/ai/` 只交付三件能被本机证伪的东西：
`FallbackExtractor` 接缝（`null` 的含义是"我没参与"，不是"我失败了"）、
`OnDeviceAiPolicy.eligible(...)` 七标量纯函数（默认关 / 6GB 机型永久降级回规则 / 电量与空闲内存走排队 /
计费网络只挡下载不挡推理）、以及 `assets/ai/` 下的 prompt 模板与 GBNF 语法（带自洽性单测）。
**没有权重、没有 `.so`、没有 llama.cpp/MNN 依赖**——本机编不出也验不了机的东西不进仓库。
判据出处、与"缓存上限 30MB / 凭证绝不出库"人设的取舍、grammar 硬约束 vs CPU prefill 的 trade-off、
以及留给后续任务的 7 项接线清单，全部在 **[docs/端侧AI兜底.md](端侧AI兜底.md)**。

---

## 🧪 测试策略

### 单元测试

```bash
# Android（Linux/macOS）
./gradlew test                    # 单元测试（当前 49 用例全绿）
./gradlew connectedAndroidTest    # 仪器化测试 (需真机/模拟器)
```

```powershell
# Android（Windows PowerShell，注意用 ; 而非 && 分隔命令）
.\gradlew.bat test                # 单元测试
.\gradlew.bat :app:assembleDebug  # 调试包验证
.\gradlew.bat test ktlintCheck :app:assembleDebug  # 提交前完整门禁
```
# Desktop
npm test                          # Jest 单元测试
```

### 关键测试场景

| 模块 | 测试重点 |
|------|----------|
| `PriceNodeMatcher` | 各平台 ID 表匹配率、启发式兜底不误触发 |
| `RateLimiter` | 限流准确性、熔断触发/恢复、并发安全 |
| `TLRUCache` / 三级缓存 | 三级回落、TTL 过期、容量淘汰、并发一致性 |
| `*Api` 解析器 | 解析健壮性、异常 HTML 容错、反爬应对 |
| `AsyncValue` / ViewModel | 状态机流转、Blocked → Error 映射 |

### 集成测试清单

- [ ] 真机安装 Debug APK，开启无障碍 → 打开京东/淘宝/拼多多商品页 → 浮窗弹出
- [ ] 真机安装 Release APK，Shizuku 授权 → 一键开启全套权限
- [ ] Windows 解压 ZIP → 双击运行 → 搜索商品 → 价格曲线渲染
- [ ] 离线模式 → 读取缓存数据 → 价格曲线/历史正常显示
- [ ] 切换暗色模式 → 两端 UI 同步适配
- [ ] 盯价任务创建 → 30min 后 WorkManager 触发 → 通知到达

---

## 📐 找券评测集（量具，不参与 App 构建）

「找券准确率」的任何改动都要先能量出「改这一条模板救回了几条、弄坏了几条」。量具是
`tools/eval_coupons.py` + `tools/golden/coupons.jsonl`，纯 Python 标准库，**不需要 gradle、不出包**。
CI 侧由 `.github/workflows/coupon-eval.yml` 在 `tools/golden/**` 或 `tools/eval_coupons.py` 变化时跑。

### 怎么跑

```bash
python3 tools/eval_coupons.py --self-test                        # ① 量具自己有没有坏
python3 tools/eval_coupons.py --lint tools/golden/coupons.jsonl  # ② golden 的文案/金额是不是编的
python3 tools/eval_coupons.py golden.jsonl pred.jsonl            # ③ 纯测量（不设门禁）
python3 tools/eval_coupons.py golden.jsonl pred.jsonl baseline.json   # ④ 带回归门禁
```

Windows 本机把 `python3` 换成 `py`（`python` 是 Microsoft Store 存根，跑了什么都不做）。
控制台是 GBK，报告含中文时加 `--reports 路径` 另存 UTF-8 文件，或先把 stdout 转 UTF-8（脚本自己会转）。

退出码：`0` 通过 / `1` 门禁红（相对 baseline 回退 > 容差，或 `--expect-perfect` 未达标）/
`2` 输入与数据错误（文件读不到、JSON 行坏、schema 不合、pred 出现 golden 里没有的 id、重复 id）/
`3` 自测或 `--lint` 失败。**没有"静默成功"这一档**：被跳过的行、缺失的条目、n/a 的 source 都会点名并计数。

### 判据（写死，改动等于改指标定义）

- **券级命中 = 面额 `discount` 与门槛 `threshold` 都精确相等**，双 `null` 视为相等。
  `scope`/`state` 不参与命中判定，只进 slot 错误榜当诊断——一个措辞差异不该把 P/R 一起搅浑。
- `threshold` 的 `0.0` 与 `null` 是两件事：`0.0` = 文案显式写了「无门槛」，`null` = 文案没给门槛。
  把 `null` 当 `0` 会算出错误的到手价，所以判据上它们不等价。
- 分母为空：`tp+fp+fn == 0` → P/R/F1 全 `None`，报告显示 `n/a`（本轮**不可判定**，不参与门禁）；
  `tp == 0` 但有多检或漏检 → `F1 = 0.0`。用 `--require-source page_node` 声明"这个 source 本轮必须有券可测"，
  否则把某个 source 的 golden 删空之后自反性照样全绿——这是这套东西最容易自我欺骗的地方。
- 门禁：任一 source 的 F1 相比 baseline 回退 **> tolerance（默认 0.01）** ⇒ exit 1。恰好回退 0.01 不红（判据是 `>`）。
  baseline 里某个 source 从有分掉成 `n/a` 也算回退。

### 数据格式

`golden` 与 `pred` 都是 JSONL（一行一条），`pred` 是同一格式的**子集**（`raw` 可省，其余键必须齐）：

```json
{"id":"jd-guobu-01","source":"page_node","raw":"领后减¥1500 立即领",
 "coupons":[{"discount":1500.0,"threshold":null,"scope":"国补","state":"立即领","expiry":null,"url":null}],
 "price":{"final":null,"list":null,"drop":null},"user_mark":null,
 "origin":{"kind":"fixture","file":"app/src/test/resources/fixtures/jd_detail_guobu_plb110_20261003.xml"},
 "note":"按钮行同时给了面额和领取动作；门槛没写，所以是 null 而不是 0"}
```

- `source` 只有三个取值：`page_node`（无障碍树节点文案）/ `clipboard`（剪贴板口令、短链）/ `community`（爆料与数据源正文）。
- `coupons` 里的键**必须全部存在**，没有就用 `null` 写明——省略键会被判数据错误（退出码 2）。
- 金额只收数字，`"8"` 这种字符串面额一律拒。`origin`/`note` 是 `--lint` 用的扩展字段，打分时忽略。

### 怎么加条目

1. **raw 必须是从真实文件里"取"出来的，不是抄的、更不是发明的。** 每条要写 `origin`：
   `page_node` 指 `app/src/test/resources/fixtures/*.xml`（真机 uiautomator 树），
   `clipboard` 指 `app/src/test/java/com/pricelens/` 下的链接解析用例，
   `community` 指 `smzdm_*.html` / `live_candidate_pools.json` / `shihuo_search.json` 这些夹具。
2. 标注口径（与 App §6.3「只认显式券文案、宁缺毋滥」一致）：
   - 有确定金额（元）的券/补贴/礼金 → 记一条 coupon；
   - **不产券**：百分比折扣（`1件8.5折`、`至高省15%`）、上限（`至高减500元`、`预估¥9535`）、
     后返（`下单返9折券`、`最高返574京豆`）、积分抵扣（`淘金币可抵扣0.19元`）、
     分期免息、满赠/换购、频道入口标签。这些条目 `coupons` 留 `[]`，`note` 写清为什么——
     它们是"幻觉检测"的样本，产出一张券就是 FP。
   - 文案有券但没金额（`领券`、`试用专享券`）→ 记一条四个槽全 `null` 的券。
3. `id` 稳定且可读：`jd-guobu-01`、`clip-jd-short-01`、`cm-youhui-03`。id 一旦进过 pred 就别改，
   改名等于把所有历史指标作废。
4. 加完跑 `--lint`：它会逐字节核对每条 `raw` 确实存在于 `origin.file`，核对每个非 null 的
   `discount`/`threshold`/`price.*` 数字都能在 raw 里找到（`threshold=0` 例外，但要求 raw 里出现「无门槛」），
   并核对 `scope`/`state` 的字样来自那个文件本身。**lint 红就是编造，不许绕**。
5. 再跑一次自反性（`golden golden --expect-perfect`），确认新条目自己不自相矛盾。

### baseline 怎么来

`baseline.json` **必须**来自一次真实 pred 的运行，不能拿 golden-vs-golden 的满分当基线（那会让第一次真实运行直接红）：

```bash
python3 tools/eval_coupons.py tools/golden/coupons.jsonl pred.jsonl --write-baseline tools/golden/baseline.json
```

同时把当次 pred 一起提交（`app/build/coupon-predictions.jsonl` 的内容，作为 artifact 留存即可）。
门禁现在长在 **ci-cd.yml 的 "Android Build & Test"** 里：那里跑完 `./gradlew test` 才有一份
**来自当前代码**的 `app/build/coupon-predictions.jsonl`，这一步拿它对着 `tools/golden/baseline.json` 打分，
两个文件缺任何一个都**直接红**。

> 2026-10-05 之前它长在 coupon-eval.yml 里，条件是"baseline 不存在就 skip"、比对的又是同一次运行
> 存下来的两份拷贝（`pred.latest.jsonl` vs `baseline.json`）—— 那是一道永远绿、实际从来没跑过的闸。
> skipped 的步骤在页面上和 passed 长得一样，所以"有没有真的在把关"必须看步骤**执行**了没有。

### 错例上报包（与 golden 同格式）

用户从「我的 → 数据」导出的错例包用的就是**上面那套 JSONL**，多一个 `user_mark` 字段（其余键完全相同）：
`user_mark` 是用户在 App 里对这条结果点的标记（`null` = 没标；其余取值是"券不对"/"没找到券"之类的用户动作），
它不参与判分，只告诉标注人哪条最值得先看。

- **每周人工注入**：把导出包里的 `raw`/`user_mark` 与 pred 结果对齐后人工补 `coupons` 标注，
  过 `--lint` + 自反性，再作为新条目进 `tools/golden/coupons.jsonl`（id 按上面的命名给新的，不改历史条目）。
- **隐私口径（必须保持）**：这个 App **不上传任何数据**。上报数据只来自**用户本机导出的文件**，
  由用户自己决定要不要发出来；仓库侧的 golden 只保留文案与金额，不含账号、设备标识、地理位置、Cookie。
  进 golden 前先看一眼 raw 里有没有用户名/手机号/订单号，有就删掉这条而不是打码。

### 当前 golden 的已知缺口（别把量具当成全知）

- `clipboard` 12 条**全是零券样本**：仓库里现有的剪贴板用例（`LinkParserTest`）只有裸链接与纯口令，
  文案里没有任何金额，所以这个 source 的 F1 恒为 `n/a`，只能测幻觉（产一张券即 P=0）。
  要让它可判分，得先攒"分享文案里带满 X 减 Y"的真样本。
- `tb_detail_plb110_20261003.xml` 里没有任何券/促销文案（半屏未加载完），所以 golden 里没有淘宝页面树条目。
- `url` 与 `expiry` 两个槽首批全部 `null`：夹具里 URL 与我抄的正文没有可机器核对的对应关系，
  凭印象填会让"来源可查"这条保证失效，所以宁可不标。
- `community` 有 1 条口径待定：`参与补贴15%起减500元` 按"比例+上限"判为不产券（`cm-faxian-04`）。
  如果以后确认它其实是确定减 500，改标注要连带重生成 baseline。

---

## 🚀 发布流程

### Android 发布

```bash
# 1. 更新版本号
# app/build.gradle.kts: versionCode, versionName
# RELEASE_NOTES_vX.Y.Z.md

# 2. 签名：release 包一律走正式密钥库（2.7.0 起，不再用 debug.keystore 出正式包）
#   2a. 本机出包：仓库根 local.properties（已被 .gitignore 排除，keystore 绝不入库）写四行，
#       指向本机 ~/.android/PriceLens-release.keystore：
PRICLENS_STORE_FILE=<你的用户目录>\.android\PriceLens-release.keystore
PRICLENS_STORE_PASSWORD=****
PRICLENS_KEY_ALIAS=pricelens
PRICLENS_KEY_PASSWORD=****
#       build-apk.ps1 读这四行签名，且不再回写版本号——版本唯一真源是 app/build.gradle.kts。
#   2b. CI 出包：GitHub Actions 用 secret PRICLENS_STORE_B64（正式密钥库的 base64），
#       在流水线里 base64 -d 落成文件后签名；本地没有该密钥也不影响构建，release 门控才需要它。
#       ⚠ 2026-10-07 实测：**维护机上走不通 2a**——`~/.android/` 里只有 debug.keystore，
#       没有 PriceLens-release.keystore，所以正式包只能走 2b（切 GitHub Release 触发
#       `release: published` → android-build 签名 → release job 传产物）。
#       用 debug.keystore 顶是错的：签名不同 ⇒ 老用户覆盖安装直接失败，只能卸载重装。
#   2c. 出包后必做的一条：核**签名身份**而不是只核哈希。
#       `apksigner verify --print-certs` 对新旧两版各跑一次，证书 SHA-256 必须相同
#       （2.7.0/2.8.0/2.8.0.1/2.8.0.2 已逐版核过，同为 c759cbb8… 前缀，DN `CN=wuliao00, OU=PriceLens`；
#       2.6.5 及更早是 `CN=Android Debug`，与"≤2.6.5 需卸载重装"那句互相印证）。
#       再核两条：`aapt2 dump badging` 读包内 versionCode/versionName，
#       `unzip -p app-release.apk assets/rules/jd.json` 读**包内**规则版本——
#       远端 `rules/jd.json` 会盖住内置资产，两边版本不一致就是"验的不是跑的那份"。

#   ⚠ 签名身份必须长期固定：换 key 后老设备无法覆盖安装，只能先卸载（丢本地数据）。
#   📜 历史注记：2.6.5 及更早的对外包其实是用 %USERPROFILE%\.android\debug.keystore（公开常识口令）
#       签的，无法作为可信更新通道；自 v2.7.0 起改用上面的正式 release 密钥。因此 ≤2.6.5（debug 签名）
#       覆盖安装 2.7.0（正式签名）会失败，用户需卸载重装一次。

# 3. 构建 Release（本机实测约束，见下方"本机构建环境"）
./gradlew :app:assembleRelease

# 4. 产物
# app/build/outputs/apk/release/app-release.apk

# 5. 上传 GitHub Release
gh release create vX.Y.Z app/build/outputs/apk/release/app-release.apk ...

# 5.0（2026-11 起）CI 直发版：推 tag 即可，不需要本机 gh token
#   git tag vX.Y.Z && git push origin vX.Y.Z && git push gitee vX.Y.Z
#   tag push 会触发 ci-cd.yml：
#     android-build 用 secret PRICLENS_STORE_B64 签名 → Create Release job 自动建 Release，
#     附上 PriceLens-X.Y.Z.apk + desktop 分发包；正文取仓库里的 RELEASE_NOTES_<tag>.md，
#     并把 CI 实际构建 APK 的 sha256/size 自动追加到正文（不再手抄哈希）。
#   原 release 事件通道仍然兼容；没有签名 secret 时 CI 只会打 notice、不产出正式包。

# 5.1 【v2.6.0 起必做】把签名后的 release 包放到两个远端的**孤儿分支 dist** 上，
#     用 raw 直链对外提供（Gitee 附件上传要登录态，SSH 与 CI 都推不上去；2.2 MB 在
#     Gitee raw 免登录的 10 MB 上限内，所以走 dist 分支而不是发行版附件）：
git checkout --orphan dist
git rm -rf --quiet .        # 只在**首次**建分支时需要：orphan 会把整棵树带进 index
cp /path/to/PriceLens-X.Y.Z.apk ./PriceLens-X.Y.Z.apk
git add PriceLens-X.Y.Z.apk && git commit -m "dist: PriceLens X.Y.Z 安装包"
git push origin dist && git push gitee dist
git checkout main
#     dist 上只放 apk 且**累加**——以后发新版用 `git checkout dist` + 拷新包 + add/commit/push，
#     不要再 git rm，这样老版本的直链一直有效（回滚旧清单时旧包仍可下载）。
#     然后核对下载侧：curl 下来的 sha256 必须与 update.json 一致（不一致就是 CDN 还在吃旧缓存）。
#     计算 sha256：sha256sum xxx.apk 或 PowerShell Get-FileHash -Algorithm SHA256。

# 5.2 回填仓库根 update.json：latest.versionCode/versionName/releaseDate、sha256（64 位小写十六进制）、
#     sizeBytes、apkUrls（顺序即优先级：Gitee dist raw → GitHub Release → 下载页）、notes。
#     需要真正拦住旧版本时才提高 minSupportedVersionCode（见下方"强制更新开关"）。

# 5.3 同步 Gitee 镜像（客户端只认 Gitee 为主源，国内实测 github/raw.githubusercontent 直连不通）
#     正常情况这就是一次快进推送，不需要 --force，也不需要任何合并：
git remote add gitee git@gitee.com:wuliao11541/PriceLens.git   # 一次性；SSH 已授权（Hi wuliao00(@wuliao11541)）
git fetch gitee main:refs/remotes/gitee/main
git merge-base --is-ancestor gitee/main main && git push gitee main
#     ⚠ 判断"两条历史是否分叉"之前先看本地是不是浅克隆：`test -f .git/shallow`。
#     浅克隆里 `git merge-base` 会**没有输出**，看起来像"两条互不相干的历史"，于是去做
#     --allow-unrelated-histories 合并、甚至想 --force 推——都是被量具骗了。
#     2026-09-28 就被骗过一次：当时 `git rev-list --count main` 报 16，`git log main | tail`
#     只到 `docs: add English & Russian README`；`git fetch --unshallow origin` 之后同一个
#     分支报 61 个提交、一直数到 `197dfef chore: initial commit - PriceLens v2.3 开源版`，
#     而 Gitee 的 tip `0746936` 本来就在这条线上（`--is-ancestor` 为真、落后 0 个提交）。
#     也就是说 GitHub 与 Gitee 从来就是同一条历史，直接快进即可（v2.6.0 那次因为已经推上去
#     了一个 no-op 的 `-s ours` 合并提交，就不回退了——改写已发布的分支比多一个合并提交更糟）。
# 验证清单可达（404=还没同步；200 且 Content-Length 对得上=OK）
curl -sI "https://gitee.com/wuliao11541/PriceLens/raw/main/update.json?v=13&t=1" | head -5
# Gitee CDN 有 60s 服务端缓存，客户端已用 ?v=&t=（t=nowMs/60000，即分钟桶）破缓存，清单发布后约 1 分钟客户端可见。
```

#### 本机构建环境（2026-09-28 实测，绕开这三点才能出包）

- **`./gradlew` 在这台机器上不可用**：wrapper 要下载 gradle-8.11-bin.zip，走代理时证书校验失败
  （`PKIX path building failed`）。改用本机已缓存的发行版：
  `E:\dev\gradle-home\wrapper\dists\gradle-8.11-bin\*\gradle-8.11\bin\gradle`
  （`GRADLE_USER_HOME=E:\dev\gradle-home`，`JAVA_HOME=E:\dev\jdk`，`ANDROID_HOME=E:\dev\android-sdk`，
  apksigner 在 `E:\dev\android-sdk\build-tools\35.0.0\`）。
- **仓库路径含中文（`Desktop\项目`）**：`test` 任务必报 `ClassNotFoundException`（编译和 :run 都正常）。
  解法是把树复制到纯 ASCII 目录再跑，例如 `robocopy PriceLens %TEMP%\pl-verify /MIR /XD .git build
  node_modules .gradle /XF settings.gradle.kts local.properties`。
  **必须带 `/MIR`**——增量复制会静默留下目标侧旧文件，于是"测过的那棵树"不等于"要提交的这棵树"；
  复制后逐个文件 `md5sum` 双向比对再启动门禁。
- **`maven.google.com` 不可达**：ASCII 副本里的 `settings.gradle.kts` 换成
  `maven.aliyun.com/repository/{google,central,gradle-plugin}`（该文件用 `/XF` 排除在同步之外，
  所以本地 patch 不会污染仓库）。

签名与产物实测尺寸：`assembleDebug` ≈ 19.7 MB；`assembleRelease`（R8 混淆 + 资源收缩）
未签名 ≈ 2.2 MB，用正式 release 密钥库（`~/.android/PriceLens-release.keystore`）签完即最终交付包
（v2.7.0 交付包 2,262,413 字节）。**发布用 release 包，绝不再用 debug.keystore 出正式包**——debug 包带
`android:debuggable`，而且 CI 每轮 runner 的 debug keystore 是随机生成的，彼此签名不同，用户侧永远只能
卸载重装、应用内更新也装不上；v2.7.0 起改用固定的正式密钥签名，此后各版本可互相覆盖安装（≤2.6.5 因签名不
同需先卸载重装一次，见上方“历史注记”）。

#### 强制更新开关（update.json 语义）

| 字段 | 作用 | 客户端行为 |
|------|------|------------|
| `schemaVersion` | 清单结构版本 | 不等于 `1` → 按"无更新"静默（绝不误伤） |
| `generatedAt` | 清单生成时刻 | 距今 > 30 天 → 视为陈旧 → 静默（防弃更仓库永久锁死安装量） |
| `latest.{versionCode,versionName,releaseDate}` | 最新版本 | 版本比较**只用整数 versionCode**，不比较 versionName 字符串 |
| `minSupportedVersionCode` | **唯一**的阻断阈值 | `current < 它` 且清单可信 → 阻断弹窗（只有"立即更新/复制下载链接/我已升级仍提示我"） |
| `forceBelow` | 次级强提示阈值 | `current < 它` → 可跳过的强提示，受 `rolloutPercent` 灰度 |
| `rolloutPercent` | 灰度百分比 0..100 | 只作用于强提示/可选提示；**不作用于阻断层**（安全底线不该被桶号绕过） |
| `apkUrls[]` | `{label,url,kind}`，`kind=apk\|page` | 数组顺序即优先级；`page` 只开浏览器，不进自动下载链路 |
| `sha256` | 安装包 64 位小写十六进制 | 空 → 不允许阻断；非十六进制（占位符）→ 下载按钮自动退化为"打开下载页" |
| `sizeBytes` | 包体积 | 进度显示与超限保护 |
| `notes[]` | 更新说明 | 弹窗逐条展示 |
| `cooldownHours` | "以后再说"静默时长 | 本地 `skip_until_ms` 记住，最长 720 小时 |

不可绕过的本地静音只有两个（都可在设置页手动"检查更新"立即穿透）：
`last_checked_generated_at`（同一 `generatedAt` 只提示一次，避免每次冷启强弹）
和 `skip_until_ms`（"我已升级仍提示我"逃生口 = 24 小时；"以后再说" = `cooldownHours`）。

**回滚 = revert `update.json` 这一个文件并推 Gitee 镜像**——不改代码、不重新打包。
把 `minSupportedVersionCode` 调回旧值即可立刻解除阻断；极端情况下（镜像也来不及推）
客户端仍受"清单 30 天新鲜度 + fail-open + 连续 3 次安装失败降级"三层兜底保护。

> ⚠ 注意：清单只会被 **2.6.0 及以后**的客户端读取（更早版本没有这套代码）。
> 因此首版写 `minSupportedVersionCode: 14` 实际阻断不到任何人，是"占好形、随时可用"的初值；
> 真要强推时把它抬到当时的最新版 versionCode 即可。


### Desktop 发布

```bash
cd desktop

# 1. 更新版本号
# package.json: version

# 2. 单测 + 构建
npm test
npm run build

# 3. 产物
# dist/PriceLens-X.Y.Z-x64.exe
# dist/PriceLens-X.Y.Z-x64.zip

# 4. 上传 GitHub Release（桌面端用 -desktop 后缀，避免与 Android 同名 tag 冲突）
gh release create vX.Y.Z-desktop dist/PriceLens-X.Y.Z-x64.exe dist/PriceLens-X.Y.Z-x64.zip
```

> **Windows/Git Bash 构建提示**：electron-builder 会通过 PowerShell 调用 `npm` 读取依赖树。
> 如果 `PATH` 里的 `npm` 是不带 `.cmd` 的 Bash 脚本（例如自建的 `~/bin/npm`），PowerShell
> 拿不到任何输出，构建会以 `No JSON content found in output` 失败。确保 PATH 中能解析到
> Node.js 官方的 `npm.cmd`（`where npm` 应包含 `npm.cmd`）后再构建。

### 浏览器扩展发布

```bash
# 1. 本地验收：chrome://extensions → 开发者模式 → 加载已解压的扩展程序 → 选择 extension/
# 2. 分发 zip（解压后加载或提交商店）
cd extension
mkdir -p dist
zip -r dist/PriceLens-Extension-1.0.0.zip manifest.json background.js md5.js risk.js rules.json content.js popup.html popup.css popup.js icons
```

> 扩展依赖桌面端 v2.5.0+ 的 `pricelens://` 协议；桌面安装器已通过 electron-builder `protocols` 声明。

### 同步发布检查清单

- [ ] Android `versionCode` 递增，`versionName` 语义化
- [ ] Desktop `package.json` version 同步
- [ ] `RELEASE_NOTES_vX.Y.Z.md` 完整
- [ ] `update.json` 已回填 latest/sha256/sizeBytes/apkUrls，并推 Gitee 镜像（需要强推时才抬 `minSupportedVersionCode`）
- [ ] CI secrets `GITEE_MIRROR_TOKEN`（必需）/ `GITEE_MIRROR_USERNAME`（默认 `wuliao11541`）——未配置时镜像步骤自动跳过，不影响流水线
- [ ] 两端爬虫同步更新（如有平台改版）
- [ ] 截图/GIF 更新到 `assets/`
- [ ] GitHub Release 描述引用 Release Notes
- [ ] 蓝奏云/夸克网盘上传并更新 README 链接

---

## 🐛 调试技巧

### Android 日志分析

```bash
# 过滤 PriceLens 标签
adb logcat -s PriceLens:* *:S

# 无障碍服务事件（v2.5.0 起服务类名为 PriceMonitorService）
adb logcat -s AccessibilityService:V PriceMonitorService:V

# 网络请求（统一 TAG：LogT 封装，日志前缀均为 PriceLens）
adb logcat -s PriceLens:V | findstr "ApiClient\|Api"

# 盯价 Worker（PriceCheckWorker）
adb logcat -s PriceLens:V WorkManager:V
```

### Desktop 日志分析

```bash
# 开发模式查看控制台
npm run dev

# 生产版日志位置
# %APPDATA%\PriceLens\logs\main.log
# %APPDATA%\PriceLens\logs\renderer.log

# 启用详细日志
set DEBUG=pricelens:* && npm run dev
```

### 常见问题排查

| 现象 | 排查方向 |
|------|----------|
| 浮窗不显示 | 1. 无障碍服务是否开启 2. `PriceNodeMatcher` ID 表是否匹配 3. 悬浮窗权限 |
| 价格读取错误 | 1. Layout Inspector 对比控件 ID 2. 启发式兜底逻辑是否误判 |
| 爬虫返回空 | 1. 目标站 HTML 结构变化 2. 反爬拦截 (403/验证码) 3. 选择器失效 |
| 构建失败 | 1. Gradle/AGP 版本兼容 2. 依赖冲突 (`./gradlew dependencyInsight`) 3. Node.js 版本 |

---

## 📈 性能基准

### 目标指标

| 指标 | 目标 | 当前 (v2.3.0) | 测量方法 |
|------|------|---------------|----------|
| 冷启动时间 | < 800ms | ~650ms | `adb shell am start -W` |
| UI 帧率 | 60fps | 58-60fps | `adb shell dumpsys gfxinfo` |
| APK 大小 | < 20MB | ~18MB | `ls -lh app/build/outputs/` |
| 内存占用 | < 100MB | ~75MB | `adb shell dumpsys meminfo` |
| 缓存命中率 | > 80% | ~85% | `CacheManager.stats()` |
| 网络请求成功率 | > 95% | ~97% | 日志统计 |

### 性能分析工具

```bash
# Android Studio Profiler
# - CPU: 采样模式定位热点
# - Memory: 堆转储分析泄漏
# - Network: 请求时间线
# - Energy: 电量消耗

# Macrobenchmark (CI 集成)
./gradlew :app:connectedAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.pricelens.benchmark.StartupBenchmark
```

---

## 🔒 安全审计清单

发布前自检：

- [ ] `local.properties`、`*.keystore`、`*.apk` 在 `.gitignore`
- [ ] 签名配置从 `local.properties` 读取，无硬编码密码
- [ ] `AndroidManifest.xml` 无 `android:debuggable="true"`
- [ ] `proguard-rules.pro` 启用混淆，保留关键类
- [ ] 网络请求强制 HTTPS，证书校验不降级
- [ ] 无第三方统计/广告/推送 SDK
- [ ] 敏感数据 (如 Cookie) 仅内存保存，不持久化
- [ ] WebView (如用) 禁用 JavaScript 接口注入风险
- [ ] IPC 通信验证发送方，防止恶意调用

---

## 🤝 贡献工作流

```mermaid
graph LR
    A[Fork 仓库] --> B[创建分支 feat/xxx]
    B --> C[本地开发+测试]
    C --> D[本地检查 ktlint/detekt/lint]
    D --> E[提交: feat: 简短描述]
    E --> F[推送分支]
    F --> G[发起 PR]
    G --> H[CI 自动检查]
    H --> I[Code Review]
    I --> J[合并到 main]
    J --> K[自动触发 Release 流程]
```

### 分支命名规范

| 类型 | 前缀 | 示例 |
|------|------|------|
| 新功能 | `feat/` | `feat/jd-coupon-support` |
| Bug 修复 | `fix/` | `fix/bili-wbi-sign-fail` |
| 文档 | `docs/` | `docs/api-documentation` |
| 重构 | `refactor/` | `refactor/cache-layer` |
| 性能 | `perf/` | `perf/startup-optimization` |
| 测试 | `test/` | `test/crawler-unit-tests` |
| 维护 | `chore/` | `chore/update-dependencies` |

### 提交信息规范

```
<type>(<scope>): <subject>

<body>

<footer>
```

示例：
```
feat(crawler): 添加拼多多百亿补贴价格解析

- 新增 PddCrawler.parseHundredBillionSubsidy()
- 更新 PriceNodeMatcher PDD_IDS 表
- 增加单元测试覆盖百亿补贴页面

Closes #123
```

---

## 📚 学习资源

### 官方文档
- [Android Developers](https://developer.android.com/) - Jetpack Compose, Room, WorkManager, Hilt
- [Electron](https://www.electronjs.org/docs/latest) - 主进程/渲染进程, IPC, 安全
- [Vite](https://vitejs.dev/guide/) - 构建配置, 环境变量, 插件
- [Kotlin](https://kotlinlang.org/docs/home.html) - 协程, Flow, 密封类

### 架构参考
- [Google 官方架构指南](https://developer.android.com/topic/architecture)
- [Clean Architecture](https://blog.cleancoder.com/uncle-bob/2012/08/13/the-clean-architecture.html)
- [Effective Kotlin](https://github.com/MarcinMoskala/EffectiveKotlin)

### 爬虫/反爬
- [Chrome DevTools Protocol](https://chromedevtools.github.io/devtools-protocol/)
- [Playwright](https://playwright.dev/docs/intro) - 动态渲染页面
- [反爬虫技术对抗](https://github.com/iridium-soda/anti-anti-spider)

---

## 📝 更新日志

| 版本 | 日期 | 变更内容 |
|------|------|----------|
| v1.0 | 2026-08-24 | 初始版本发布 |
| v1.1 | 2026-08-26 | 文件名对齐新架构（PriceMonitorService / 分片 ViewModel / *Api 解析器），补充 Windows 测试命令 |

---

**Happy Coding! 🚀**  
如有疑问，欢迎提 [Issue](https://github.com/wuliao00/PriceLens/issues) 或发起 [Discussion](https://github.com/wuliao00/PriceLens/discussions)。