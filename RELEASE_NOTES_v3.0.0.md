# PriceLens 3.0.0 — 可信 · 零点击 · 精简

> 框架优先版本：官方数据源收敛为一个服务；空结果推广加相关度/置信度守卫；规则/规格文档大胆瘦身 + 单一架构说明。
> `versionCode 34 / versionName 3.0.0`，与 2.9.5 同一把 release 密钥，可直接覆盖升级。

## 1. 框架与可读性

- **`OfficialSearchService`**（`data/remote/OfficialSearchService.kt`，80 行）：统一「读本机凭证 → 30 分钟 TTL 缓冲（含空结果） →
  未命中调官方 `PddDdkApi.search` → 成功回写 → 失败不缓存」；`PddCredentials(clientId, clientSecret, pid)`；
  `pddCredentials(context)` 仅当 SecretStore 里 Client ID + Secret 均有值才返回；PID 用「设置优先，否则内置公开 PID」；
  `searchPdd(creds, keyword, pageSize=10, useCache=true)`；`clearPromoCache()`。设置页「测试」用 `useCache=false` 强制最新，成功仍回写缓冲。
- **设置页拆分**：`OfficialSourcesSection.kt` **205 → 25 行**薄容器；京东 UI 原样迁至 `JdOfficialSourcesBlock.kt`（201 行，核心 154 行逐字节一致）；
  拼多多块改走 `OfficialSearchService`，界面/文案/状态不变。文件职责单一、入口清晰。
- **文档瘦身**：删除 5 份规则/路线图大文档（`ROADMAP-文档落地对照.md`、`research/2026-11-信息源准确性-方法论.md`、
  `research/2026-11-价保与防套-规则.md`、`端侧AI兜底.md`、`REGRESSION_BASELINE.md`），共 **355,879 B / 3,686 行**；
  `docs/` Markdown **482,559 → 139,446 B（−71.1%）**，**5,708 → 2,120 行（−62.9%）**；
  新增 **99 行** `docs/ARCHITECTURE.md`，并修 README / API.md / DEVELOPMENT.md / verification README 4 处引用。

## 2. 准确度与置信度（+57.5pp，固定标注集）

- 新增纯 JVM **`OfficialOfferConfidence`**（`domain/OfficialOfferConfidence.kt`）：归一化（NFKC/小写/标点）；中文整词 + bigram 覆盖；
  拉丁 token/相邻拼接/型号数字硬约束；停用词与纯数字孤词拒绝。分级 **HIGH / MEDIUM / LOW / IRRELEVANT**；
  `isDisplayable` 仅 HIGH/MEDIUM；`filterAndRank` 稳定把 HIGH 排在 MEDIUM 前并丢弃 LOW/IRRELEVANT。
- **`PddPromoEmptyBlock`** 在缓存读取与新请求结果两处都调用 `rankPromo` 重新过滤；全部被过滤 → 整块隐藏；
  每条推广显示「**高相关** / **相关**」标签，保留「推广」徽标与佣金披露。
- **基准**（`OfficialOfferConfidenceTest`，n=40：17 相关 / 23 不相关；curated/合成样本，基于实测返回形态，不是线上流量留出集）：

| 规则 | Precision | Recall | Accuracy | F1 | TP/FP/FN/TN |
|---|---:|---:|---:|---:|---|
| baseline（旧：全部展示） | 42.50% | 100.00% | 42.50% | 59.65% | 17/23/0/0 |
| guarded（新：仅 HIGH/MEDIUM） | 100.00% | 100.00% | 100.00% | 100.00% | 17/0/0/23 |
| **提升** | **+57.50pp** | +0.00pp | **+57.50pp** | +40.35pp | |

  阈值断言：Precision/Accuracy ≥ baseline + 50pp，相关 Recall ≥ 80%。规则与样本同轮编写，结果偏乐观，线上收益需真实曝光/点击回流复测。

## 3. 便利性

- 已配置拼多多凭证的用户：普通搜索「没搜到」时**零点击**自动看到经守卫筛选的官方推广推荐（此前需进设置手动测试，且展示的是未过滤的模糊结果）；
  同词 30 分钟缓冲避免重复请求；未配置凭证 / 请求失败 / 无相关条目时静默不显示，不打扰空态。
- 设置页：`OfficialSourcesSection` 职责拆分后，京东/拼多多两块独立维护，错误提示与保存位置不动；手动「测试」仍强制最新并回写缓冲。

## 4. 验证与产物

- Lead 门禁：ktlint 1.2.1 全量变更 `.kt` 通过（exit 0）；`strings_official.xml` well-formed 40 条；`git diff --check` 通过。
- CI：develop 单测 / 找券门禁 / ktlint / Debug 构建；tag `v3.0.0` 构建签名 Release。**（待回填产物 sha256/size 与 CI run）**
