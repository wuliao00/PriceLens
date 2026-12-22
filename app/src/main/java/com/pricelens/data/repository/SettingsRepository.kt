package com.pricelens.data.repository

import android.content.Context
import com.pricelens.util.SecretKeys
import com.pricelens.util.SecretStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * 应用设置单点封装（阶段2）：
 * 所有 SharedPreferences("pricelens") 的读写都收口到此处，
 * MainActivity / 设置页不再裸取 prefs。
 *
 *  - [dynamicColor]      Material You 动态取色开关（StateFlow 响应式暴露）
 *  - [disclaimerAgreed] 免责声明已同意标记（同意后不再展示）
 */
@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private val prefs by lazy {
        context.getSharedPreferences("pricelens", Context.MODE_PRIVATE)
    }

    /**
     * Material You 动态取色开关。
     * 2026-11 大改造：默认 **关**——「熔金行情」品牌色板成为默认体验，
     * 不再被壁纸取色覆盖（用户仍可在 设置·外观 打开动态取色）。低版本恒走品牌色。
     */
    private val _dynamicColor = MutableStateFlow(prefs.getBoolean("dynamic_color", false))
    val dynamicColor: StateFlow<Boolean> = _dynamicColor

    fun setDynamicColor(enabled: Boolean) {
        prefs.edit().putBoolean("dynamic_color", enabled).apply()
        _dynamicColor.value = enabled
    }

    /**
     * 回前台时读剪贴板、认出商品链接就给一条"去比价"横条（文档 §4.2）。
     * 默认开；关掉后不再读剪贴板（合规：Android 10+ 只有前台应用能读，且本 App 只在本机判断）。
     */
    val clipboardDetectEnabled: Boolean
        get() = prefs.getBoolean("clipboard_detect_enabled", true)

    fun setClipboardDetectEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("clipboard_detect_enabled", enabled).apply()
    }

    /**
     * 端侧 AI 兜底模型（Qwen3-0.6B GGUF，走分发仓库下载，不进 APK）：
     *  - `ai_model_enabled` = **用户是否同意**启用端侧模型。默认关 ——
     *    第一次往用户手机里放别人的权重、还要占几百 MB，这件事必须用户点头，
     *    与 [com.pricelens.coupon.ai.OnDeviceAiPolicy] 的"默认关"是同一条纪律；
     *  - `ai_device_checked` = 首次进入的那次性能检测**已经跑过**。它只是"别再弹一次"的标记，
     *    **不是权限**：能不能跑每次都由 `DeviceProbe` + `ModelAdvisor` 现算（电量/内存都会变）。
     */
    val aiModelEnabled: Boolean
        get() = prefs.getBoolean("ai_model_enabled", false)

    fun setAiModelEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("ai_model_enabled", enabled).apply()
    }

    val aiDeviceChecked: Boolean
        get() = prefs.getBoolean("ai_device_checked", false)

    fun setAiDeviceChecked(checked: Boolean) {
        prefs.edit().putBoolean("ai_device_checked", checked).apply()
    }

    /**
     * 降价通知闸门（文档 UX「富通知」）：
     *  - 仅 WiFi 时提醒；免打扰时段（[quietStartMinute, quietEndMinute) 半开区间，跨零点自动处理）。
     * 被抑制只是"这一轮不发"，下一轮重新评估（见 worker/NotificationGate）。
     */
    val notifyWifiOnly: Boolean
        get() = prefs.getBoolean("notify_wifi_only", false)

    fun setNotifyWifiOnly(enabled: Boolean) {
        prefs.edit().putBoolean("notify_wifi_only", enabled).apply()
    }

    val quietHoursEnabled: Boolean
        get() = prefs.getBoolean("quiet_hours_enabled", false)

    fun setQuietHoursEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("quiet_hours_enabled", enabled).apply()
    }

    /** 免打扰开始（一天内分钟数；默认 22:00） */
    val quietStartMinute: Int
        get() = prefs.getInt("quiet_start_minute", 22 * 60)

    fun setQuietStartMinute(minute: Int) {
        prefs.edit().putInt("quiet_start_minute", minute.coerceIn(0, 24 * 60 - 1)).apply()
    }

    /** 免打扰结束（默认 08:00） */
    val quietEndMinute: Int
        get() = prefs.getInt("quiet_end_minute", 8 * 60)

    fun setQuietEndMinute(minute: Int) {
        prefs.edit().putInt("quiet_end_minute", minute.coerceIn(0, 24 * 60 - 1)).apply()
    }

    /** 免责声明是否已同意（同意后启动不再弹出） */
    val disclaimerAgreed: Boolean
        get() = prefs.getBoolean("disclaimer_agreed", false)

    fun setDisclaimerAgreed(agreed: Boolean) {
        prefs.edit().putBoolean("disclaimer_agreed", agreed).apply()
    }

    /**
     * 使用范围声明（2026-12，只供学校交流使用）是否已同意。
     *
     * 与 [disclaimerAgreed] 的区别是**阻塞性质**：免费声明是"看一眼就过"，
     * 这一份是准入闸门 —— 没同意就进不了应用（不同意直接退出），
     * 且弹窗不可点外部/返回键绕过。两份声明各自独立存键：老用户升级上来
     * 已经同意过免费声明，但这份新声明必须重新读一遍再点同意。
     */
    val usageScopeAgreed: Boolean
        get() = prefs.getBoolean("usage_scope_agreed", false)

    fun setUsageScopeAgreed(agreed: Boolean) {
        prefs.edit().putBoolean("usage_scope_agreed", agreed).apply()
    }

    // ---------- 2026-12 AI 恰饭鉴定：大模型接入配置（移植自开源项目「诚实豆沙包」） ----------

    /**
     * 大模型服务商 id（见 [com.pricelens.data.remote.LlmProviders]）。
     * 默认 deepseek：OpenAI 兼容 + 按量计费，单次鉴定成本极低。
     */
    val llmProvider: String
        get() = prefs.getString("llm_provider", "deepseek").orEmpty()

    fun setLlmProvider(provider: String) {
        prefs.edit().putString("llm_provider", provider.trim()).apply()
    }

    /**
     * 模型名。空串 = 用该服务商的默认模型（各家的模型名滚动很快，不写死在前端）。
     */
    val llmModel: String
        get() = prefs.getString("llm_model", "").orEmpty()

    fun setLlmModel(model: String) {
        prefs.edit().putString("llm_model", model.trim()).apply()
    }

    /** 大模型 API Key（加密存储；空 = 未配置，鉴定按钮会引导去设置页） */
    val llmApiKey: String
        get() = SecretStore.getString(context, SecretKeys.LLM_API_KEY).orEmpty()

    fun setLlmApiKey(value: String) {
        SecretStore.putString(context, SecretKeys.LLM_API_KEY, value.trim())
    }

    /** 自定义接口地址（加密存储；空 = 该服务商默认地址，保存前后都过白名单校验） */
    val llmBaseUrl: String
        get() = SecretStore.getString(context, SecretKeys.LLM_BASE_URL).orEmpty()

    fun setLlmBaseUrl(value: String) {
        SecretStore.putString(context, SecretKeys.LLM_BASE_URL, value.trim())
    }

    /**
     * 星罗好货开放平台 apikey（可选：历史低价参考 + 盯价兜底）。
     *
     * 2026-10-02 起经 [SecretStore] 加密存取（KeyStore AES-GCM）；换机恢复后密钥不在时读回空串，
     * 按"没配"处理并让 UI 引导重新获取 —— 这是正确的安全行为，不是 bug。
     */
    val linkstarsApiKey: String
        get() = SecretStore.getString(context, SecretKeys.APIKEY_XL).orEmpty()

    fun setLinkstarsApiKey(value: String) {
        SecretStore.putString(context, SecretKeys.APIKEY_XL, value.trim())
    }

    /** 慢慢买登录 Cookie（可选；加密存储，见 [linkstarsApiKey] 的说明） */
    val manmanbuyCookie: String
        get() = SecretStore.getString(context, SecretKeys.COOKIE_MMB).orEmpty()

    /**
     * 保存 Cookie 时**一并记下抓取时刻**：慢慢买的登录态通常 7~30 天有效，
     * 到期提醒靠这个时间戳（见 PriceCheckWorker 的到期检查）。
     */
    fun setManmanbuyCookie(value: String) {
        SecretStore.putString(context, SecretKeys.COOKIE_MMB, value.trim())
        if (value.isNotBlank()) {
            SecretStore.putString(context, SecretKeys.COOKIE_FETCHED_AT, System.currentTimeMillis().toString())
        }
    }

    /** Cookie 的抓取时刻（毫秒）；0 = 没有记录（老数据或从未抓取） */
    val manmanbuyCookieFetchedAt: Long
        get() = SecretStore.getString(context, SecretKeys.COOKIE_FETCHED_AT)?.toLongOrNull() ?: 0L

    // ---------- §五 WebDAV 备份：地址/账号/密码（全部加密存储，绝不入库、绝不进备份 JSON） ----------

    /** WebDAV 服务器地址（如 `https://dav.example.com/dav/`）；空 = 未配置 */
    val webdavUrl: String
        get() = SecretStore.getString(context, SecretKeys.WEBDAV_URL).orEmpty()

    fun setWebdavUrl(value: String) {
        SecretStore.putString(context, SecretKeys.WEBDAV_URL, value.trim())
    }

    /** WebDAV 账号（Basic Auth；可留空表示匿名） */
    val webdavUser: String
        get() = SecretStore.getString(context, SecretKeys.WEBDAV_USER).orEmpty()

    fun setWebdavUser(value: String) {
        SecretStore.putString(context, SecretKeys.WEBDAV_USER, value.trim())
    }

    /** WebDAV 密码（Basic Auth；与账号同生命周期，换机恢复后读回空串按"没配"处理） */
    val webdavPassword: String
        get() = SecretStore.getString(context, SecretKeys.WEBDAV_PASSWORD).orEmpty()

    fun setWebdavPassword(value: String) {
        SecretStore.putString(context, SecretKeys.WEBDAV_PASSWORD, value)
    }

    /**
     * 上次**成功**备份的时刻（毫秒）；0 = 从未成功。
     * 每周自动备份的"是否到期"（> 6.5 天）就按这个判断（见 WebDavBackupWorker）。
     */
    var webdavLastBackupAtMs: Long
        get() = prefs.getLong("webdav_last_backup_at_ms", 0L)
        set(value) = prefs.edit().putLong("webdav_last_backup_at_ms", value).apply()

    /** 这个 fetchedAt 是否已经提醒过到期（同一次抓取只提醒一次） */
    var cookieExpiryNotifiedFor: Long
        get() = prefs.getLong("cookie_expiry_notified_for", 0L)
        set(value) = prefs.edit().putLong("cookie_expiry_notified_for", value).apply()

    // ---------- 强制更新闸门状态（v2.6.0 新增，全部本机持久化，不上传） ----------

    /**
     * 灰度桶（0..99）：首次读取时随机生成并**永久固定**。
     * 必须固定 —— 若每次冷启重摇，同一份清单会"今天提示、明天不提示"，
     * 用户体感是"更新提示抽风"，灰度也失去可复现性。
     */
    val installBucket: Int
        get() {
            val stored = prefs.getInt("install_bucket", -1)
            if (stored in 0..99) return stored
            val generated = kotlin.random.Random.nextInt(0, 100)
            prefs.edit().putInt("install_bucket", generated).apply()
            return generated
        }

    /** 是否已经走完新手引导 */
    val onboardingDone: Boolean
        get() = prefs.getBoolean("onboarding_done", false)

    fun setOnboardingDone(done: Boolean) {
        prefs.edit().putBoolean("onboarding_done", done).apply()
    }

    // ---------- PL-29 浮窗小圆球的位置（纯本机 UI 态，不参与备份/同步） ----------

    /**
     * 球所在窗口的左上角 x（px，TOP|START 坐标系）。
     * -1 = 从没拖过：这时浮窗收起按当前面板位置现算，而不是把球凭空扔到屏幕边上。
     */
    var ballX: Int
        get() = prefs.getInt("ball_x", -1)
        set(value) = prefs.edit().putInt("ball_x", value).apply()

    /** 球所在窗口的左上角 y（px）。哨兵值与 [ballX] 同一个 -1 */
    var ballY: Int
        get() = prefs.getInt("ball_y", -1)
        set(value) = prefs.edit().putInt("ball_y", value).apply()

    /** 上一次已提示过的清单 generatedAt：同一次发布只提示一次（含阻断层） */
    val lastCheckedGeneratedAt: Long
        get() = prefs.getLong("last_checked_generated_at", 0L)

    fun setLastCheckedGeneratedAt(generatedAtMs: Long) {
        prefs.edit().putLong("last_checked_generated_at", generatedAtMs).apply()
    }

    /**
     * 静默截止时间：同时承载两种语义（都是"这段时间内别再弹"）——
     *  - 阻断层逃生口"我已升级仍提示我" → 24 小时
     *  - 可跳过提示的"以后再说" → 清单 cooldownHours
     */
    val skipUntilMs: Long
        get() = prefs.getLong("skip_until_ms", 0L)

    fun setSkipUntilMs(untilMs: Long) {
        prefs.edit().putLong("skip_until_ms", untilMs).apply()
    }

    /** 连续下载安装失败次数：达到阈值后阻断层降级为普通提示，成功一次即清零 */
    val updateFailCount: Int
        get() = prefs.getInt("update_fail_count", 0)

    fun incrementUpdateFailCount(): Int {
        val next = updateFailCount + 1
        prefs.edit().putInt("update_fail_count", next).apply()
        return next
    }

    fun resetUpdateFailCount() {
        if (updateFailCount != 0) prefs.edit().putInt("update_fail_count", 0).apply()
    }

    // ---------- 2026-11 大更新：自动追价 / 价保助手设置（全部 auto_ 前缀，纯本机、不上传） ----------

    /** 自动追价总开关（默认关：开启后才会登记 WorkManager 自适应链） */
    var autoTrackEnabled: Boolean
        get() = prefs.getBoolean(KEY_AUTO_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_ENABLED, value).apply()

    /** 用户选择的巡检间隔档位（分钟）：30/60/120/180/360；非法值夹到 [30,360] */
    var autoTrackIntervalMinutes: Int
        get() = prefs.getInt(KEY_AUTO_INTERVAL, DEFAULT_AUTO_INTERVAL).coerceIn(30, 360)
        set(value) = prefs.edit().putInt(KEY_AUTO_INTERVAL, value.coerceIn(30, 360)).apply()

    /** 仅在 WiFi 下自动追价（省流量；非 WiFi 时链会等 WiFi） */
    var autoTrackWifiOnly: Boolean
        get() = prefs.getBoolean(KEY_AUTO_WIFI_ONLY, false)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_WIFI_ONLY, value).apply()

    /** 夜间（免打扰时段）暂停自动追价；关掉则夜间只是降频，不暂停 */
    var autoTrackQuietPause: Boolean
        get() = prefs.getBoolean(KEY_AUTO_QUIET_PAUSE, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_QUIET_PAUSE, value).apply()

    /** 价保助手总开关（默认开：纯本机通知，可随时关闭） */
    var autoProtectionEnabled: Boolean
        get() = prefs.getBoolean(KEY_PROTECTION_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_PROTECTION_ENABLED, value).apply()

    /** 最近一轮自动追价完成时刻（0 = 从没跑过） */
    var autoTrackLastRunAtMs: Long
        get() = prefs.getLong(KEY_AUTO_LAST_RUN_AT, 0L)
        set(value) = prefs.edit().putLong(KEY_AUTO_LAST_RUN_AT, value).apply()

    /** 下一轮自动追价的预计时刻（链登记时写入；0 = 链未登记/已暂停） */
    var autoTrackNextRunAtMs: Long
        get() = prefs.getLong(KEY_AUTO_NEXT_RUN_AT, 0L)
        set(value) = prefs.edit().putLong(KEY_AUTO_NEXT_RUN_AT, value).apply()

    /** 最近一轮拿到真现价的目标数（自动追价中心展示） */
    var autoTrackLastChecked: Int
        get() = prefs.getInt(KEY_AUTO_LAST_CHECKED, 0)
        set(value) = prefs.edit().putInt(KEY_AUTO_LAST_CHECKED, value).apply()

    /** 最近一轮现价 ≤ 目标价的目标数（"命中"） */
    var autoTrackLastHits: Int
        get() = prefs.getInt(KEY_AUTO_LAST_HITS, 0)
        set(value) = prefs.edit().putInt(KEY_AUTO_LAST_HITS, value).apply()

    /** 最近一轮的一句话说明（失败源/暂停原因；空 = 没有） */
    var autoTrackLastNote: String
        get() = prefs.getString(KEY_AUTO_LAST_NOTE, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_AUTO_LAST_NOTE, value).apply()

    /** 最近一次价保检查完成时刻（0 = 从没查过） */
    var autoProtectionLastCheckAtMs: Long
        get() = prefs.getLong(KEY_PROTECTION_LAST_CHECK_AT, 0L)
        set(value) = prefs.edit().putLong(KEY_PROTECTION_LAST_CHECK_AT, value).apply()

    private companion object {
        const val DEFAULT_AUTO_INTERVAL = 60

        const val KEY_AUTO_ENABLED = "auto_enabled"
        const val KEY_AUTO_INTERVAL = "auto_interval_minutes"
        const val KEY_AUTO_WIFI_ONLY = "auto_wifi_only"
        const val KEY_AUTO_QUIET_PAUSE = "auto_quiet_pause"
        const val KEY_PROTECTION_ENABLED = "auto_protection_enabled"
        const val KEY_AUTO_LAST_RUN_AT = "auto_last_run_at_ms"
        const val KEY_AUTO_NEXT_RUN_AT = "auto_next_run_at_ms"
        const val KEY_AUTO_LAST_CHECKED = "auto_last_checked"
        const val KEY_AUTO_LAST_HITS = "auto_last_hits"
        const val KEY_AUTO_LAST_NOTE = "auto_last_note"
        const val KEY_PROTECTION_LAST_CHECK_AT = "auto_protection_last_check_at_ms"
    }
}
