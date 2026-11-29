package com.pricelens.ui.settings

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [ManmanbuyHosts] 纯函数单测（2026-11 安全审计 P1：WebView 域名锁）。
 *
 * 除了正常/站外域名，重点覆盖几种真实存在的绕过写法：
 *  - `evilmanmanbuy.com`（后缀不是 `.manmanbuy.com`，不能靠 endsWith 漏判）；
 *  - `manmanbuy.com.evil.com`（前缀陷阱）；
 *  - 非 http(s) scheme（javascript/data/intent/file）。
 */
class ManmanbuyHostsTest {

    @Test
    fun `root domain and subdomains are allowed`() {
        assertTrue(ManmanbuyHosts.isAllowed("https://manmanbuy.com/"))
        assertTrue(ManmanbuyHosts.isAllowed("https://www.manmanbuy.com/login.aspx"))
        assertTrue(ManmanbuyHosts.isAllowed("https://tool.manmanbuy.com/HistoryLowest.aspx?url=x"))
        assertTrue(ManmanbuyHosts.isAllowed("http://m.manmanbuy.com/"))
        assertTrue(ManmanbuyHosts.isAllowed("https://MANMANBUY.COM/"))
    }

    @Test
    fun `lookalike domains are rejected`() {
        assertFalse(ManmanbuyHosts.isAllowed("https://evilmanmanbuy.com/"))
        assertFalse(ManmanbuyHosts.isAllowed("https://manmanbuy.com.evil.com/"))
        assertFalse(ManmanbuyHosts.isAllowed("https://manmanbuy.com@evil.com/"))
        assertFalse(ManmanbuyHosts.isAllowed("https://evil.com/?next=manmanbuy.com"))
    }

    @Test
    fun `non http schemes are rejected`() {
        assertFalse(ManmanbuyHosts.isAllowed("javascript:alert(1)"))
        assertFalse(ManmanbuyHosts.isAllowed("data:text/html,<h1>x</h1>"))
        assertFalse(ManmanbuyHosts.isAllowed("intent://scan/#Intent;scheme=zxing;end"))
        assertFalse(ManmanbuyHosts.isAllowed("file:///sdcard/secret.txt"))
        assertFalse(ManmanbuyHosts.isAllowed("about:blank"))
    }

    @Test
    fun `blank and malformed urls are rejected`() {
        assertFalse(ManmanbuyHosts.isAllowed(null))
        assertFalse(ManmanbuyHosts.isAllowed(""))
        assertFalse(ManmanbuyHosts.isAllowed("   "))
        assertFalse(ManmanbuyHosts.isAllowed("not a url"))
    }
}
