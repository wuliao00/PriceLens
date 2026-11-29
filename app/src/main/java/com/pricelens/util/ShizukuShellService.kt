package com.pricelens.util

import android.os.Binder
import com.pricelens.BuildConfig
import java.util.concurrent.TimeUnit

/** 命令执行超时（秒）：防止挂起命令永久阻塞 Shizuku 的 Binder 线程 */
private const val EXEC_TIMEOUT_SECONDS = 10L

/** 调用方校验里 `pm list packages -U` 的超时（秒）：pm 异常时默认拒绝，不挂起 */
private const val CALLER_CHECK_TIMEOUT_SECONDS = 3L

/**
 * Shizuku UserService 实现：运行在 Shizuku 的 shell（ADB）权限下，必须有无参构造。
 *
 * 安全边界（2026-11 安全审计 P0 修复）：
 *  - 本服务不校验调用方就等于"设备上任何持有 Shizuku 权限的应用都能借本应用执行 shell"。
 *    Shizuku UserService 的 provider 是公开机制，恶意应用可以 bind 同一个类并直接调 [exec]；
 *    所以每次 [exec] 先过 [isCallerTrusted]：用 `Binder.getCallingUid()` + `pm list packages -U`
 *    反查调用方 UID 是否属于本应用（见 [ShellCallerGuard]），不通过直接返回固定文案并记日志。
 *  - 这里**仍然保留任意 shell**：自定义脚本/预置脚本是用户显式创建并点击运行的本地功能；
 *    安全边界靠"调用方必须是本应用"，而不是靠命令白名单（白名单会把用户脚本功能砍掉）。
 *  - 校验失败只写日志，不抛异常穿过 Binder（避免把异常细节暴露给调用方）。
 *
 * 绑定的生命周期由 [ShizukuHelper] 管理。
 */
class ShizukuShellService : IShellService.Stub() {

    override fun exec(command: String): String {
        val callingUid = Binder.getCallingUid()
        if (!isCallerTrusted(callingUid)) {
            LogT.w("Shizuku exec 拒绝：调用方 uid=$callingUid 不属于 ${BuildConfig.APPLICATION_ID}")
            return ShellCallerGuard.FORBIDDEN_MESSAGE
        }
        val process = ProcessBuilder("sh", "-c", command)
            .redirectErrorStream(true)
            .start()
        val out = process.inputStream.readBytes().toString(Charsets.UTF_8)
        // 限时等待退出：无超时的 waitFor() 在命令挂起时会永久阻塞 Binder 线程
        val finished = process.waitFor(EXEC_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        if (!finished) {
            process.destroy()
            return "$out\n[pricelens] 执行超时（${EXEC_TIMEOUT_SECONDS}s），进程已终止"
        }
        return out
    }

    /**
     * 调用方校验：`pm list packages -U <本应用包名>` 的输出里必须有一行
     * `package:<本应用包名> uid:<callingUid>`。
     *
     * 只把**本应用包名**作为 filter，输出很小，读完再等退出不会顶满管道缓冲区；
     * `pm` 异常/超时一律返回 false（默认拒绝）。服务进程本身就有 shell 权限，`pm` 可用，
     * 不需要 Context/PackageManager 的隐藏 API。
     */
    private fun isCallerTrusted(callingUid: Int): Boolean {
        if (callingUid <= 0) return false
        return try {
            val process = ProcessBuilder("pm", "list", "packages", "-U", BuildConfig.APPLICATION_ID)
                .redirectErrorStream(true)
                .start()
            // 先等退出再读：filter 只命中本应用包名，输出很小（不会顶满管道缓冲区），
            // 这样 pm 卡住时最多等 CALLER_CHECK_TIMEOUT_SECONDS，不会让 Binder 线程永久阻塞。
            if (!process.waitFor(CALLER_CHECK_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                process.destroy()
                return false
            }
            val output = process.inputStream.readBytes().toString(Charsets.UTF_8)
            ShellCallerGuard.isAllowedCaller(output, BuildConfig.APPLICATION_ID, callingUid)
        } catch (e: Exception) {
            LogT.w("Shizuku 调用方校验异常：${e.javaClass.simpleName} ${e.message}")
            false
        }
    }

    override fun destroy(): Int = 0
}
