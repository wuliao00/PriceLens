# PriceLens 3.1.0 — AI 恰饭鉴定 · 学校交流准入声明

> 把「评测视频的商单识别」从词库标记升级成抓字幕 + 大模型判案（移植开源项目「诚实豆沙包」的判案逻辑），
> 并新增「只供学校交流使用」的首启准入声明。
> `versionCode 35 / versionName 3.1.0`，与 3.0.0 同一把 release 密钥，可直接覆盖升级。

## 1. AI 恰饭鉴定（评测段 · 需自备 API Key）

- **数据链** `BiliApi.fetchVideoDetail`：view → tags → related（同期撞车簇）→ player/wbi/v2 → 字幕 JSON；
  每环尽力而为，失败写进材料清单不阻断；字幕 1600 行 / 4 万字封顶；无字幕走**降级判案**并在面板如实说明。
- **判案** `SponsorJudgePrompt`：移植「诚实豆沙包」的判案哲学（无罪推定 / 帮甲方说话 ≠ 恰饭 /
  **植入商单一律判 B** / 苹果·特斯拉白名单）、四个思想实验（学习视频 / 找沉默 / 平行宇宙 / 同期撞车簇）、
  自费声明与自营产品保护、判例锚点、语气铁律与**措辞分级**（「恰饭」二字是 S 档专属）；
  附数据面「生死线」判定（弹幕率 < 0.1%、新视频豁免、工具形态豁免）。
- **本地确定性修正** `SponsorVerdict`：B/C 档鼓励语固定成原文、S/A 恒有嫌疑、C 档不给嘴替、
  A 档嘴替不许出现定罪词、嘴替时间戳必须在字幕里真实存在（±2s）；结论缓存 7 天。
- **接入层** `LlmProviders` + `LlmClient`：DeepSeek / Anthropic / Kimi / Gemini / Qwen 五家统一出口；
  自定义 Base URL 只允许 https + 官方域名白名单（UI 与网络层各校验一次）；90s 读超时；
  API Key 走 `SecretStore`（KeyStore AES-GCM）。
- **UI**：评测卡片档位胶囊（情商 S/A/B/C）+ 判案面板（判词 / 证据时间点跳转 / 嘴替 / 依据充分度 / 固定免责脚注）；
  未配置 Key 时引导到设置页；设置页新增「设置 · AI 恰饭鉴定」：服务商 / 模型 / 接口地址 / Key 脱敏 / 测试连通。

## 2. 首启「使用范围声明」

- `MainActivity.UsageScopeDialog`：首启不可绕过（点外部 / 返回键都关不掉），15 秒读秒后才能点「我已阅读并同意」；
  「不同意并退出」→ `finishAffinity()` 且不写已同意；声明独立存键，老用户升级也要重读；
  顺序：使用范围 → 免责声明 → 强制更新 → 新手引导；设置页「关于」可随时重看。

## 3. 验证与产物

- 新增 27 例单测全绿：`SponsorVerdictParserTest`(11) / `LlmProvidersTest`(7) / `SponsorJudgePromptTest`(9)。
- PR #46 CI（run `51085546296`）：Android Build & Test / Desktop Build & Test / Security Scan 全绿。

## 产物校验（2026-12-22 正式发布）

- `PriceLens-3.1.0.apk` — 3,800,880 B
  - sha256 `6ed44ede01e8a8600c49292b6932bd3b5165e22a4650c2e4747c457c5d19d867`
  - `aapt2 dump badging`：versionCode 35 / versionName 3.1.0
  - 证书 `CN=wuliao00, OU=PriceLens`，SHA-256 `c759cbb8ca2bda75799d75336d615390ec5737d83cb588703bef09821205b5e0`（与 3.0.0 同一把）
  - apksigner：v2 签名验证通过，1 个签名者

## CI 证据

- PR #46 `51085546296`（aafa0f4）：success（Android Build & Test / Desktop Build & Test / Security Scan）。
- tag `v3.1.0` `51086722382`（ef4432a）：success（Release APK 构建签名并自动创建 GitHub Release）。
- main 推送 `51086687018`（ef4432a）：success（含 Update Manifest & Gitee Mirror）。
