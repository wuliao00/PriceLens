package com.pricelens.ui.settings

import java.net.URI

/**
 * 慢慢买 WebView 的域名白名单（纯函数，便于 JVM 单测）。
 *
 * 背景（2026-11 安全审计 P1）：`MmbHistoryActivity` 把用户粘贴的商品链接拼进
 * `tool.manmanbuy.com/HistoryLowest.aspx?url=...` 并用 WebView 打开，同时把用户慢慢买 Cookie
 * 注入 CookieStore。只要页面/开放重定向把 WebView 导航到站外，站内页面就可能把用户带去钓鱼页；
 * 而 `ManmanbuyLoginActivity` 早就有这条域名锁，历史页却漏了。
 *
 * 规则：只允许 http/https + `manmanbuy.com` 及其子域（与登录页一致）；
 * `javascript:` / `data:` / `intent:` / 站外域名一律判 false。
 */
object ManmanbuyHosts {

    /** 白名单根域 */
    private const val ROOT_DOMAIN = "manmanbuy.com"

    fun isAllowed(rawUrl: String?): Boolean {
        if (rawUrl.isNullOrBlank()) return false
        val uri = runCatching { URI(rawUrl.trim()) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase() ?: return false
        if (scheme != "https" && scheme != "http") return false
        val host = uri.host?.lowercase() ?: return false
        return host == ROOT_DOMAIN || host.endsWith(".$ROOT_DOMAIN")
    }
}
