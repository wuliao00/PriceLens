package com.pricelens.data.remote

import java.util.Locale

/**
 * 拼多多空结果推广的默认配置。
 *
 * 这里**只内置推广位 PID**（公开的推广标识，本身会出现在每一条推广链接里，不属于密钥）。
 * Client ID / Client Secret 绝不内置到 APK：安装包可被反编译，内置的密钥无法保证不泄露；
 * 它们继续由用户在设置页填写，经 SecretStore（AndroidKeyStore AES-256-GCM）只存本机。
 */
object PddPromoDefaults {
    /** 已通过授权备案的推广位（2026-12-18 bind=1）；用户可在设置里覆盖为其它已备案 PID。 */
    const val PID: String = "45030248_319535171"

    /** 设置里填了就用用户的；没填就用内置的公开 PID。 */
    fun pidOrBuiltIn(stored: String?): String = stored?.trim()?.takeIf { it.isNotEmpty() } ?: PID
}

/**
 * 空结果推广的本地缓冲（2026-12）：同一关键词 30 分钟内直接复用上次官方返回，
 * 最多保留 24 个关键词的 LRU；空结果也缓存，避免反复为空词打官方接口。
 * 纯 JVM 可测，时钟可注入；线程安全（@Synchronized）。
 */
class PddPromoCache(
    private val ttlMs: Long = TTL_MS,
    private val maxEntries: Int = MAX_ENTRIES,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    private data class Entry(val atMs: Long, val items: List<PddOfficialItem>)

    private val entries = object : LinkedHashMap<String, Entry>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Entry>?): Boolean = size > maxEntries
    }

    @Synchronized
    fun get(key: String): List<PddOfficialItem>? {
        val e = entries[key] ?: return null
        if (clock() - e.atMs > ttlMs) {
            entries.remove(key)
            return null
        }
        return e.items
    }

    @Synchronized
    fun put(key: String, items: List<PddOfficialItem>) {
        entries[key] = Entry(clock(), items)
    }

    @Synchronized
    fun clear() {
        entries.clear()
    }

    @Synchronized
    fun size(): Int = entries.size

    companion object {
        const val TTL_MS: Long = 30 * 60 * 1000L
        const val MAX_ENTRIES: Int = 24

        /** 缓存键：同一 Client ID + PID + 规范化关键词 共用一份缓冲；切换凭证/推广位不会串用旧结果。 */
        fun key(clientId: String, pid: String, keyword: String): String =
            clientId.trim() + "|" + pid.trim() + "|" + keyword.trim().lowercase(Locale.ROOT)

        /** 进程级共享缓冲（空结果推广与设置页测试互不影响；测试用新实例自行注入时钟）。 */
        val shared = PddPromoCache()
    }
}
