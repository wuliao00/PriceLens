package com.pricelens.util

/**
 * Shizuku UserService 的调用方校验（纯函数，便于 JVM 单测）。
 *
 * 背景（2026-11 安全审计 P0）：`ShizukuShellService` 跑在 Shizuku 的 shell（ADB）UID 下，
 * 对外暴露的是 `IShellService.exec(String)`。Shizuku 的 UserService 由 **任何持有 Shizuku 权限**
 * 的应用都能绑定（provider 机制如此），所以只靠"服务由本应用启动"并不等于"调用方只能是本应用"：
 * 恶意应用可以 bind 同一个 UserService 类并直接调 `exec`，从而借本应用拿到 shell。
 *
 * 收口方式：在服务端用 `Binder.getCallingUid()` 拿调用方 UID，再用 shell 自己的
 * `pm list packages -U <包名>` 反查"这个 UID 是否确实属于本应用"。`pm` 是系统包管理器命令，
 * 输出由框架生成、调用方无法伪造；本应用不声明 sharedUserId，因此不存在同 UID 的其它应用。
 *
 * 本文件只做**纯字符串判定**，不依赖 Android 类，测试直接喂 `pm` 的真实输出格式。
 */
object ShellCallerGuard {

    /** 调用被拒绝时回给调用方的固定文案（不泄露内部校验细节） */
    const val FORBIDDEN_MESSAGE = "[pricelens] 调用方校验失败：只允许 PriceLens 本应用调用"

    /**
     * `pm list packages -U <filter>` 的一行输出形如：
     * `package:com.pricelens uid:10234`
     * 也可能是带空行的多行（filter 命中 dev/正式两个包时）。这里按"整行精确匹配"判定，
     * 避免 `com.pricelens` 误匹配 `com.pricelens.dev`（反过来同理）。
     */
    fun isAllowedCaller(pmListPackagesOutput: String?, expectedPackage: String, callingUid: Int): Boolean {
        if (pmListPackagesOutput.isNullOrBlank()) return false
        if (expectedPackage.isBlank() || callingUid <= 0) return false
        val expectedLine = "package:$expectedPackage uid:$callingUid"
        return pmListPackagesOutput.lineSequence().any { it.trim() == expectedLine }
    }
}
