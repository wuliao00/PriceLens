package com.pricelens.data.remote

import android.content.Context
import com.pricelens.util.SecretKeys
import com.pricelens.util.SecretStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 拼多多多多进宝官方搜索凭证：Client ID / Client Secret / 已授权备案的推广位 PID，均为 trim 后的值。 */
data class PddCredentials(
    val clientId: String,
    val clientSecret: String,
    val pid: String
)

/**
 * 官方数据源搜索服务（2026-12，框架先行重构）。
 *
 * 把「读取本机凭证 → 命中本地缓冲直接复用 → 未命中才调用官方接口 → 成功后回写缓冲」收敛到一处，
 * 供设置页「官方数据源」的手动测试与空结果推广等入口共用：
 *  - 凭证只经 [SecretStore] 加密保存在本机，这里只读不落盘，也不打印；
 *  - 缓冲统一用进程级 [PddPromoCache.shared]（同 Client ID + PID + 规范化关键词 30 分钟 TTL、24 条 LRU），
 *    空结果同样缓存，避免反复为空词/无结果关键词打官方接口；
 *  - 失败（网络异常、官方业务错误 [PddDdkApiException] 等）以 [Result.failure] 返回且**不写缓存**，
 *    避免一次抖动把错误结果锁住 30 分钟。
 */
object OfficialSearchService {
    /**
     * 读取本机保存的拼多多凭证。
     *
     * Client ID / Client Secret 任一为空（或 SecretStore 读取失败）即视为未配置，返回 null；
     * PID 用 [PddPromoDefaults.pidOrBuiltIn] 兜底：设置里填了用用户的，否则用内置公开 PID。
     */
    fun pddCredentials(context: Context): PddCredentials? {
        val clientId = SecretStore.getString(context, SecretKeys.PDD_DDK_CLIENT_ID)?.trim().orEmpty()
        val clientSecret = SecretStore.getString(context, SecretKeys.PDD_DDK_CLIENT_SECRET)?.trim().orEmpty()
        if (clientId.isEmpty() || clientSecret.isEmpty()) return null
        val pid = PddPromoDefaults.pidOrBuiltIn(SecretStore.getString(context, SecretKeys.PDD_DDK_PID))
        return PddCredentials(clientId, clientSecret, pid)
    }

    /**
     * 用官方 `pdd.ddk.goods.search` 搜索推广商品。
     *
     * @param creds 已解析的凭证（见 [pddCredentials]）
     * @param keyword 关键词；传给官方接口时由 [PddDdkApi.search] trim，缓存键由 [PddPromoCache.key] 规范化
     * @param pageSize 每页条数（官方范围 10–100，[PddDdkApi.search] 内部 clamp）
     * @param useCache true：先读 [PddPromoCache.shared]，命中（含空列表）直接返回，未命中再请求并回写；
     *                 false：**跳过读缓存、强制走官方接口**（设置页「测试」用），成功后仍回写缓存，
     *                 让后续搜索与空结果推广立刻复用这次最新结果。
     * @return 成功为官方返回列表（可能为空，空结果也缓存）；失败为 [Result.failure]，不写缓存
     */
    suspend fun searchPdd(
        creds: PddCredentials,
        keyword: String,
        pageSize: Int = 10,
        useCache: Boolean = true
    ): Result<List<PddOfficialItem>> = withContext(Dispatchers.IO) {
        val cacheKey = PddPromoCache.key(creds.clientId, creds.pid, keyword)
        if (useCache) {
            val cached = PddPromoCache.shared.get(cacheKey)
            if (cached != null) return@withContext Result.success(cached)
        }
        try {
            val items = PddDdkApi.search(keyword, creds.clientId, creds.clientSecret, creds.pid, pageSize)
            PddPromoCache.shared.put(cacheKey, items)
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure<List<PddOfficialItem>>(e)
        }
    }

    /** 清空进程级推广缓冲（排查缓存问题或需要强制刷新全部关键词时使用）。 */
    fun clearPromoCache() {
        PddPromoCache.shared.clear()
    }
}
