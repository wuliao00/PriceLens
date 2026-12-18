# PriceLens 2.9.4

> 官方数据源第二阶段：**拼多多多多进宝** 接入。设置页「官方数据源（京东联盟 / 拼多多）」新增拼多多凭证区与官方搜索，
> 用已通过授权备案的推广位 PID 调 `pdd.ddk.goods.search`（开发机已实测可用）。`versionCode 32 / versionName 2.9.4`，
> 与 2.9.3 同一把 release 密钥，可直接覆盖升级。

## 新增

- **`PddDdkApi`**
  - 签名 `MD5(client_secret + 参数名升序 k+v + client_secret)` 大写；`POST https://gw-api.pinduoduo.com/api/router`；
  - `type=pdd.ddk.goods.search`，`client_id / timestamp / data_type=JSON`，`keyword / page / page_size(10–100) / sort_type / pid`；
  - 解析 `goods_search_response.goods_list`：`min_group_price`、`coupon_discount`（分→元去尾零），`promotion_rate`（千分比→%，30→3%），
    `goods_sign`、`goods_thumbnail_url`、`sales_tip`；`min_group_price≤0` 跳过；
  - `error_response` → `PddDdkApiException(code, "[sub_code] sub_msg")`，界面展示官方失败原因（不打印密钥）。
- **设置页拼多多区块 `PddOfficialSourcesBlock`**：Client ID / Client Secret（默认掩码，可显示）/ 已授权 PID / 搜索关键词（默认「耳机」）；
  保存到 `SecretStore`（新增 `PDD_DDK_CLIENT_ID / PDD_DDK_CLIENT_SECRET / PDD_DDK_PID`，AES-256-GCM 仅本机、不进备份）；
  「测试并拉取拼多多官方搜索」展示商品名 / 团购参考价 / 券 / 佣金率 / 已拼，有加载/错误/空结果状态；
  分组标题改为「官方数据源（京东联盟 / 拼多多）」。
- 单测 `PddDdkApiTest`：签名向量、顺序无关、分→元、千分比→%、无券、缺价跳过、错误响应、空列表。

## 实测要点（拼多多）

- 应用「PriceLens 比价助手」已上线、已绑定多多进宝；**授权备案 PID `45030248_319535171`**（媒体 `11428644564`「社交默认」，审核通过），
  `pdd.ddk.member.authority.query` 返回 `bind=1`；另两个 PID `bind=0` 不使用。
- `goods.search` 关键词「耳机」→ `total_count=1000`、首屏 6 条（价格/券/佣金字段齐全）；「手机 / iPhone / iPhone 15」当前账号返回 `total_count=0`（接口正常）。
- 踩坑：参数名必须是 **`pid`**（`p_id` 会被忽略并报 60001）；`page_size` 最小 10；传未备案的 `custom_parameters` 会 60001。

## 其他官方源状态（2026-12-18）

- **京东**：`goods.query` groupApply 重新提交后 **待审批**，API 实测仍 403；已开通的 20 个基础接口与 2.9.3 的「京东官方精选 → 实时热销榜」继续可用。
- **淘宝**：App 媒体备案被驳回（原因待复核），appkey 未拿到；本版未含淘宝。
- **抖音开放平台**：已登录（个人身份）；移动应用/网站应用个人不可创建、小程序可创建，但平台不提供商品比价 API，本版不接入。

## 验证

- ktlint：新增/修改 `.kt` 文件通过。
- 构建/单测/CI 与产物校验见发布时回填（本文件后续追加产物校验段）。
- 真机：测试机已重新连接；待 CI 产出后安装 2.9.4 复核设置页两个官方源（京东官方精选 6 条 + 拼多多官方搜索「耳机」）。

## 产物校验（2026-12-18 正式发布）

- `PriceLens-2.9.4.apk` — 3,724,340 B
  - sha256 `9f76aa82c5930acb700dc64eed35e56c6a2c0d798fb8a3fc7e58c67683838427`
  - `aapt2 dump badging`：versionCode 32 / versionName 2.9.4
  - 证书 `CN=wuliao00, OU=PriceLens`，SHA-256 `c759cbb8ca2bda75799d75336d615390ec5737d83cb588703bef09821205b5e0`（与 2.9.3 同一把）
  - apksigner 独立验签通过
