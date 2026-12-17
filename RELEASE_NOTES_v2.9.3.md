# PriceLens 2.9.3

> 官方数据源接入（第一阶段）：设置页新增「官方数据源（京东联盟）」。本机加密保存 appkey / secretkey / 推广位 PID，
> 用**已实测可用**的京东联盟官方基础接口 `jd.union.open.goods.jingfen.query` 拉「京东官方精选 · 实时热销榜」，
> 展示官方返回的商品名 / 推广参考价 / 券面额 / 佣金率。与 2.9.2 同一把 release 密钥，可直接覆盖升级（versionCode 31）。

## 新增

- **京东联盟官方 API 客户端 `JdUnionOfficialApi`**
  - 官方 MD5 签名（参数名升序拼接，`secret + 拼接串 + secret` 后取大写 MD5）；
  - `POST https://api.jd.com/routerjson`，`method=jd.union.open.goods.jingfen.query`，业务参数 `goodsReq.eliteId=22`（实时热销榜）/`pageSize=6`，可选 `pid`；
  - 解析 `queryResult.data[]`：`priceInfo.price`（缺失回退 `lowestPrice`，两者都无则跳过该条，不显示 ¥0）、`couponInfo.couponList[].discount` 取最大券、`commissionInfo.commissionShare`、`imageInfo`；
  - 业务 `code != 200` 时抛出带 code 与 message 的 `JdUnionApiException`，界面直接显示失败原因；不打印密钥。
- **设置页 ·「官方数据源（京东联盟）」**（`OfficialSourcesSection`）
  - AppKey、AppSecret（默认掩码，可切换显示）、推广位 PID（可选，带格式提示）；
  - 保存走 `SecretStore`（AndroidKeyStore AES-256-GCM，仅本机、不参与备份、不进日志）；
  - 「测试并拉取京东精选」在 IO 线程请求，展示实时热销榜精选列表；有加载中、错误、空结果三类独立状态。
  - 文案明确：精选价/券为联盟推广参考口径，不是商详实时到手价；仅本机请求。
- `SecretKeys.JD_UNION_APP_KEY / JD_UNION_APP_SECRET / JD_UNION_PID` 三个加密键。
- JVM 单测 `JdUnionOfficialApiTest`：签名确定性（含固定向量）、官方响应包装解析、券/佣金/图片字段、缺价条目跳过、业务错误抛出。

## 本轮官方申请进展（与代码同步）

- **京东联盟**：导购媒体「PriceLens 比价助手」（ID `4111893855`）已创建，appkey/secretkey 已生成，推广位「PriceLens 商品搜索」（ID `3112396449`，PID `2038926359_4111893855_3112396449`）已创建；基础权限接口包自动开通 20 个接口，证书流量 300,000 次/天。
  - 实测 `goods.jingfen.query` 返回 code 200；关键词接口 `goods.query` 403 无权限 → 已在 groupApply 提交权限申请（推广模式 导购；用户体量简介/补充描述如实写明纯本地、暂无订单；附真实 GitHub 仓库截图 52 stars/1 fork），**待审批**。
- **拼多多**：开发者资质申请已通过（多多进宝推手）；应用「PriceLens 比价助手」（多多客联盟）创建成功并已上线，`client_id = e621b65e492843689be3fa73238be971`，client_secret 需短信验证后查看；已绑定多多进宝账户（绑定成功）。本版未包含 PDD 适配（等拿到 secret 后再接）。
- **淘宝联盟**：开发者入驻已完成；「联盟通用应用」类目资质已提交并通过（可创建）；App 客户端媒体备案已提交（APP 名称 PriceLens比价助手、Android、电商购物、总用户 0–1 万、日活 0–1000、上传 v2.9.2 APK 与 GitHub Releases 下载地址），系统提示**预计 1–7 个工作日审核**。备案通过后才能创建应用拿 appkey；本版未含淘宝适配。

## 验证

- 开发分支 CI：单元测试 / 找券流水线门禁 / ktlint / Debug 构建（见本轮 run）。
- 真机：本版未重拍截图（测试机未连接）；设置页新条目通过编译、单测、ktlint 与代码审阅，待真机复核。
- 官方接口实测：用本轮申请到的京东 appkey 在开发机调用 `goods.jingfen.query` 返回 code 200（非本机单测，属申请阶段验证）。

## 未变 / 已知限制

- 京东关键词搜索接口仍待审批；审批前「官方精选」是频道榜单（实时热销榜/数码家电等），不等于关键词搜索价，也不冒充商详到手价。
- PDD / 淘宝未出现在 UI；不提供空开关或假输入框。
- `update.json` 随 2.9.3 产物生成后回填。
