package com.pricelens.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [ShellCallerGuard] 纯函数单测（2026-11 安全审计 P0）。
 *
 * 覆盖 `pm list packages -U` 的真实输出形状：整行 `package:<pkg> uid:<uid>`；
 * 判定的关键是「整行精确匹配」——不能让 `com.pricelens` 与 `com.pricelens.dev` 互相串，
 * 也不能让调用方拿别的 UID 蒙混过关。
 */
class ShellCallerGuardTest {

    private val pkg = "com.pricelens"

    @Test
    fun `own package and uid line is allowed`() {
        val output = "package:com.pricelens uid:10234\n"
        assertTrue(ShellCallerGuard.isAllowedCaller(output, pkg, 10234))
    }

    @Test
    fun `different uid is rejected`() {
        val output = "package:com.pricelens uid:10234\n"
        assertFalse(ShellCallerGuard.isAllowedCaller(output, pkg, 10235))
    }

    @Test
    fun `sibling dev package with same uid is rejected`() {
        // 正式包不能被 debug 包（applicationIdSuffix=.dev）冒用，反之亦然
        val output = "package:com.pricelens.dev uid:10234\n"
        assertFalse(ShellCallerGuard.isAllowedCaller(output, pkg, 10234))
        assertFalse(ShellCallerGuard.isAllowedCaller(output, "com.pricelens.dev", 10235))
    }

    @Test
    fun `mixed output still matches only exact line`() {
        val output = """
            package:com.pricelens.dev uid:20001
            package:com.pricelens uid:20002
            package:com.pricelens.other uid:20003
        """.trimIndent()
        assertTrue(ShellCallerGuard.isAllowedCaller(output, pkg, 20002))
        assertFalse(ShellCallerGuard.isAllowedCaller(output, pkg, 20001))
        assertFalse(ShellCallerGuard.isAllowedCaller(output, pkg, 20003))
    }

    @Test
    fun `crlf and surrounding spaces are tolerated`() {
        val output = "  package:com.pricelens uid:7  \r\n"
        assertTrue(ShellCallerGuard.isAllowedCaller(output, pkg, 7))
    }

    @Test
    fun `blank or null output is rejected`() {
        assertFalse(ShellCallerGuard.isAllowedCaller(null, pkg, 1))
        assertFalse(ShellCallerGuard.isAllowedCaller("", pkg, 1))
        assertFalse(ShellCallerGuard.isAllowedCaller("   \n", pkg, 1))
    }

    @Test
    fun `invalid uid is rejected`() {
        val output = "package:com.pricelens uid:0"
        assertFalse(ShellCallerGuard.isAllowedCaller(output, pkg, 0))
        assertFalse(ShellCallerGuard.isAllowedCaller(output, pkg, -1))
    }
}
