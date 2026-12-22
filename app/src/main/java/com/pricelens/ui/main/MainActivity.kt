package com.pricelens.ui.main

import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PriceCheck
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.outlined.ChatBubble
import androidx.compose.material.icons.outlined.PriceCheck
import androidx.compose.material.icons.outlined.QueryStats
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pricelens.BuildConfig
import com.pricelens.R
import com.pricelens.accessibility.OverlayManager
import com.pricelens.data.repository.SettingsRepository
import com.pricelens.ui.accuracy.accuracyViewOf
import com.pricelens.ui.accuracy.toEngineKind
import com.pricelens.ui.autotrack.AutoTrackViewModel
import com.pricelens.ui.autotrack.toCardState
import com.pricelens.ui.autotrack.toRunView
import com.pricelens.ui.components.AppTopBar
import com.pricelens.ui.components.PageTransition
import com.pricelens.ui.components.StripReveal
import com.pricelens.ui.layout.Adaptive
import com.pricelens.ui.layout.rememberWindowWidthBucket
import com.pricelens.ui.onboarding.OnboardingFlow
import com.pricelens.ui.onboarding.SetupHintBar
import com.pricelens.ui.onboarding.rememberPermissionStates
import com.pricelens.ui.overview.SearchViewModel
import com.pricelens.ui.product.ProductSection
import com.pricelens.ui.theme.MotionDurations
import com.pricelens.ui.theme.PriceLensEasing
import com.pricelens.ui.theme.PriceLensTheme
import com.pricelens.ui.update.ForcedUpdateDialog
import com.pricelens.ui.update.SkippableUpdateDialog
import com.pricelens.update.UpdateRepository
import com.pricelens.update.UpdateState
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.delay

/**
 * 一次"要搜索的入口"（文档 §4.3）：分享、浏览器打开、无障碍浮窗的 focus_title 都汇到这里。
 *
 * 为什么要 nonce：Compose 的 `LaunchedEffect(key)` 在 key 相等时不会重跑，
 * 而"同一段文本再来一次"（比如用户又分享了一次同一个链接）必须能再次触发搜索。
 */
data class IncomingSearch(val text: String, val nonce: Long, val signature: String? = null)

/**
 * 从商品详情页「我买了 → 加入价保」带进价保页的预填信息。
 * 只带商品名/平台键/现价，不预填实付价（用户自己知道花了多少，界面不替他猜）。
 */
data class ProtectionPrefill(val title: String, val platform: String, val price: Double)

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    /** 阶段2：设置单点收口（动态取色 / 免责声明），不再裸取 prefs */
    @Inject
    lateinit var settings: SettingsRepository

    /** v2.6.0：更新闸门（清单拉取 + 判定 + 下载安装状态都收口在这里） */
    @Inject
    lateinit var updateRepository: UpdateRepository

    private var incomingSearch by mutableStateOf<IncomingSearch?>(null)

    /** 小组件点击「打开盯价页」（文档 §七）：nonce 保证重复点击也切一次 tab */
    private var openWatchTabNonce by mutableStateOf(0L)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        handleIntent(intent)
        setContent {
            // 设置页的“动态取色”开关在 Activity 级生效
            val dynamicColor by settings.dynamicColor.collectAsStateWithLifecycle()
            PriceLensTheme(dynamicColor = dynamicColor) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainScreen(
                        incomingSearch = incomingSearch,
                        openWatchTabNonce = openWatchTabNonce,
                        overlayPermissionAvailable = !OverlayManager.canDrawOverlays(this),
                        settings = settings,
                        updateRepository = updateRepository
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    /**
     * 分享 / 浏览器打开 / 浮窗"去比价"（focus_title）三合一。
     * 不在这里解析链接：短链跳转要联网，交给搜索流程（它已有 SKU 解析与历史价加载）。
     *
     * 小组件点击（文档 §七）另走 [EXTRA_OPEN_WATCH_TAB]：请求切到盯价 tab。
     * 必须在文本解析之前处理：小组件点击没有文本，放在后面会被提前 return 吞掉。
     */
    private fun handleIntent(intent: android.content.Intent?) {
        if (intent?.getBooleanExtra(EXTRA_OPEN_WATCH_TAB, false) == true) {
            openWatchTabNonce = System.currentTimeMillis()
        }
        val text = when (intent?.action) {
            android.content.Intent.ACTION_SEND -> intent.getStringExtra(android.content.Intent.EXTRA_TEXT)
            android.content.Intent.ACTION_VIEW -> intent.dataString
            else -> intent?.getStringExtra("focus_title")
        }?.trim()
        if (text.isNullOrBlank()) return
        // 只有浮窗"去比价"那条路会带签名（分享/浏览器进来的没有"刚才那一页"可言）
        incomingSearch = IncomingSearch(text, System.currentTimeMillis(), intent?.getStringExtra("focus_signature"))
    }

    companion object {
        /** 小组件点击传给本 Activity 的 extra key（与 widget 包的 ActionParameters.Key 名称一致） */
        const val EXTRA_OPEN_WATCH_TAB = "open_watch_tab"
    }
}

private enum class Tab(@StringRes val labelRes: Int) {
    OVERVIEW(R.string.tab_overview),
    PRICE(R.string.tab_price),
    COMMUNITY(R.string.tab_community),
    PROFILE(R.string.tab_profile)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    incomingSearch: IncomingSearch?,
    openWatchTabNonce: Long,
    overlayPermissionAvailable: Boolean,
    settings: SettingsRepository,
    updateRepository: UpdateRepository
) {
    // 阶段2：搜索编排集中在 SearchViewModel（Activity 作用域单例，跨标签共享）
    val searchViewModel: SearchViewModel = hiltViewModel()
    val priceWatchViewModel: com.pricelens.ui.price.PriceWatchViewModel = hiltViewModel()
    // 自动追价 / 价保（2026-11 新增）：同一 Activity 作用域，盯价 tab、自动化中心、价保页共享一份状态
    val autoTrackViewModel: AutoTrackViewModel = hiltViewModel()
    val accuracySnapshot by searchViewModel.accuracy.collectAsStateWithLifecycle()
    val accuracy = accuracyViewOf(accuracySnapshot)
    val autoTrackState by autoTrackViewModel.autoTrack.collectAsStateWithLifecycle()
    val protectionState by autoTrackViewModel.protection.collectAsStateWithLifecycle()
    val autoTrackRuns by autoTrackViewModel.runs.collectAsStateWithLifecycle()
    val autoTrackWifiOnly by autoTrackViewModel.wifiOnly.collectAsStateWithLifecycle()
    val autoTrackQuietPause by autoTrackViewModel.quietPause.collectAsStateWithLifecycle()
    val autoTrackCard = autoTrackState.toCardState(autoTrackWifiOnly, autoTrackQuietPause)
    val protectionCard = protectionState.toCardState()
    // 活跃盯价目标数（自动追价状态契约里没有这个字段，由盯价 VM 提供；概览小卡/中心页共用）
    val watchTargets by priceWatchViewModel.watchTargets.collectAsStateWithLifecycle()
    val autoTrackCardWithTargets = remember(autoTrackCard, watchTargets) {
        autoTrackCard.copy(targetCount = watchTargets.count { it.active })
    }
    val keyword by searchViewModel.keyword.collectAsStateWithLifecycle()
    // 搜索框聚焦时展示的历史 chips（文档 UX）——「我的」页搜索历史同一数据源
    val recentSearches by searchViewModel.recentSearches.collectAsStateWithLifecycle()

    // 顺从原则：顶栏随内容滚动自动隐去（enterAlways），向下滚动立即回归
    val topBarState = rememberTopAppBarState()
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior(topBarState)
    // 深度原则：Tab 转场微位移量（12dp，落在 8-16dp 区间）
    val tabShiftPx = with(LocalDensity.current) { 12.dp.roundToPx() }

    var tab by rememberSaveable { mutableStateOf(Tab.OVERVIEW) }
    // 2026-12：两道声明闸门，各自独立存键 —— 使用范围声明是**准入**（没同意进不来），
    // 免费声明只是"看一眼"（可关掉继续用）。老用户升级上来也得重新读一遍使用范围。
    var showScope by remember { mutableStateOf(!settings.usageScopeAgreed) }
    var showDisclaimer by remember { mutableStateOf(!settings.disclaimerAgreed) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var searchFocused by rememberSaveable { mutableStateOf(false) }
    var showKeepAlive by rememberSaveable { mutableStateOf(false) }
    var showScripts by rememberSaveable { mutableStateOf(false) }
    // 2026-11 新增两个全屏页：自动化中心 / 价保助手（沿用 showSettings + PageTransition 的覆盖路由）
    var showAutoTrack by rememberSaveable { mutableStateOf(false) }
    var showPriceProtection by rememberSaveable { mutableStateOf(false) }
    // 从商品详情页「我买了」进入价保页时的预填（null = 直接进价保页，无预填）
    var protectionPrefill by remember { mutableStateOf<ProtectionPrefill?>(null) }
    // §十一 商品详情页：底部导航 6→4 后，B站/找券都在这一页里；路由沿用 [showSettings] 那种全屏覆盖
    var showProduct by rememberSaveable { mutableStateOf(false) }
    // 「先按这个关键词搜、再把详情页盖上来」。nonce 是为了同一个商品再点一次也能重跑一次搜索
    var productRequest by remember { mutableStateOf<Pair<String, Long>?>(null) }
    // 从哪个入口进详情页就落哪一段：引导卡说"看评测"就必须落在评测段，不能落在价格段让人自己找
    var productSection by rememberSaveable { mutableStateOf(ProductSection.PRICE) }
    // 首启引导：完成/跳过后持久化 onboardingDone，之后只从设置页"重新查看新手引导"进入
    var showOnboarding by rememberSaveable { mutableStateOf(!settings.onboardingDone) }
    var setupHintDismissed by rememberSaveable { mutableStateOf(false) }

    val updateState by updateRepository.state.collectAsStateWithLifecycle()
    val downloadState by updateRepository.downloadState.collectAsStateWithLifecycle()
    val permissionStates = rememberPermissionStates()

    // 通知权限（Android 13+ 需运行时申请，盯价提醒依赖它）
    var notificationAsked by remember { mutableStateOf(false) }
    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    val context = androidx.compose.ui.platform.LocalContext.current
    val notifGranted = androidx.core.content.ContextCompat.checkSelfPermission(
        context, Manifest.permission.POST_NOTIFICATIONS
    ) == PackageManager.PERMISSION_GRANTED

    // 声明确认后顺手请求通知权限（引导进行中不打断，引导结束再问）
    LaunchedEffect(showDisclaimer, notifGranted) {
        if (!showDisclaimer && !showOnboarding && !notificationAsked && !notifGranted) {
            notificationAsked = true
            if (android.os.Build.VERSION.SDK_INT >= 33) {
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    // 更新闸门只在冷启动判定一次（versionCode 由外部传入，判定逻辑不读 BuildConfig）
    LaunchedEffect(Unit) {
        updateRepository.checkOnColdStart(BuildConfig.VERSION_CODE)
    }

    // 分享 / 浏览器 / 浮窗入口：每次带 nonce 的请求都切回概览并搜索
    LaunchedEffect(incomingSearch) {
        val text = incomingSearch?.text
        if (!text.isNullOrBlank()) {
            tab = Tab.OVERVIEW
            searchViewModel.search(text)
            // 顺序要紧：search() 会把身份连同上一个商品的实时价一起复位（#73），
            // 所以"这一次是检测带上来的"必须在它之后登记。
            incomingSearch.signature?.let { searchViewModel.adoptDetectionContext(it) }
        }
    }

    // 小组件点击「打开盯价页」（文档 §七）：key 用 nonce，重复点击也能再切一次
    LaunchedEffect(openWatchTabNonce) {
        if (openWatchTabNonce > 0L) tab = Tab.PRICE
    }

    // §十一 详情页入口：带着被点条目的标题/关键词先搜一轮，再全屏盖上详情页。
    // nonce 让"同一个商品再点一次"也能重跑（同 key 不重跑是 LaunchedEffect 的语义）。
    LaunchedEffect(productRequest) {
        val text = productRequest?.first
        if (!text.isNullOrBlank()) searchViewModel.search(text)
    }
    val openProduct: (String, ProductSection) -> Unit = { text, section ->
        productRequest = text.ifBlank { keyword } to System.currentTimeMillis()
        productSection = section
        showProduct = true
    }
    // 详情页是"页"不是"弹窗"：返回键必须先关它，不能直接把 App 退掉
    BackHandler(enabled = showProduct) { showProduct = false }
    // 自动化中心 / 价保助手同样是"页"：返回键先关页，不退出 App
    BackHandler(enabled = showAutoTrack) { showAutoTrack = false }
    BackHandler(enabled = showPriceProtection) { showPriceProtection = false }

    // 应用启动补登记自动追价链 + 价保周期任务（幂等；用户没打开过中心页也要按时跑）
    LaunchedEffect(Unit) { autoTrackViewModel.ensureScheduled() }

    // 「粘贴链接比价」主 CTA：把剪贴板当成搜索输入（与顶栏搜索同一个入口，不另造一条链路）。
    // 剪贴板为空时明确告诉用户去哪拿链接，而不是点了没反应。
    val pasteAndSearch: () -> Unit = {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val text = clipboard.primaryClip?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)?.coerceToText(context)?.toString()?.trim()
        if (text.isNullOrBlank()) {
            Toast.makeText(context, R.string.rd_hero_clipboard_empty, Toast.LENGTH_SHORT).show()
        } else {
            tab = Tab.OVERVIEW
            searchViewModel.search(text)
        }
    }

    // 剪贴板识别（文档 §4.2）：回前台时读一次，认出商品链接就在概览页顶部给一条横条。
    // Android 10+ 只有前台应用能读剪贴板，所以必须挂在 ON_RESUME 上；同一段内容只提示一次。
    var clipboardLink by remember { mutableStateOf<com.pricelens.domain.LinkParser.ParsedLink?>(null) }
    val clipboardLifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(clipboardLifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && settings.clipboardDetectEnabled) {
                clipboardLink = com.pricelens.ui.common.ClipboardDetector.detect(context)
            }
        }
        clipboardLifecycleOwner.lifecycle.addObserver(observer)
        onDispose { clipboardLifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // 阻断层严格互斥、顺序固定：使用范围声明 → 免责声明 → 强制更新 → 新手引导。
    // 同一时刻只存在一个阻断面，绝不叠两层（强制更新排在声明之后，避免用户还没看完声明就被锁）。
    if (showScope) {
        UsageScopeDialog(
            onAgree = {
                settings.setUsageScopeAgreed(true)
                showScope = false
            },
            onRefuse = {
                // 不同意就不许进应用：直接退到桌面（不写"已同意"，下次打开还要重新读）
                (context as? android.app.Activity)?.finishAffinity()
            }
        )
        return
    }

    if (showDisclaimer) {
        DisclaimerDialog(
            onDismissRequest = { showDisclaimer = false },
            onAgree = {
                settings.setDisclaimerAgreed(true)
                showDisclaimer = false
            }
        )
        return
    }

    val forced = updateState as? UpdateState.Forced
    if (forced != null) {
        ForcedUpdateDialog(
            offer = forced.offer,
            download = downloadState,
            repository = updateRepository
        )
        return
    }

    if (showOnboarding) {
        OnboardingFlow(
            settings = settings,
            onFinish = {
                showOnboarding = false
                setupHintDismissed = false
            }
        )
        return
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            AppTopBar(
                keyword = keyword,
                onKeywordChange = searchViewModel::updateKeyword,
                onSearch = {
                    searchFocused = false
                    // 搜索框在顶栏、四个 tab 都在；结果只在概览页。真机复核（2026-10-07）：
                    // 在「我的」页输入关键词回车，搜索确实跑了，但人还停在原页面上——
                    // 看上去就是"按了没反应"。发起搜索这个动作必须连带把结果页带出来。
                    tab = Tab.OVERVIEW
                    searchViewModel.search(keyword)
                },
                onOpenSettings = { showSettings = true },
                onFocusChanged = { searchFocused = it },
                scrollBehavior = scrollBehavior
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                // §2.1 底部导航选中态（文档"6 tab 收敛后每格要有反应"）：
                // 未选中 Outlined / 选中 Filled 交叉淡入 + 图标 0.92→1.0 缩放，实现在 NavTabItem
                Tab.entries.forEach { t ->
                    val (selectedIcon, unselectedIcon) = when (t) {
                        Tab.OVERVIEW -> Icons.Filled.QueryStats to Icons.Outlined.QueryStats
                        Tab.PRICE -> Icons.Filled.PriceCheck to Icons.Outlined.PriceCheck
                        Tab.COMMUNITY -> Icons.Filled.ChatBubble to Icons.Outlined.ChatBubble
                        // Person 属于 material-icons-core，core 只出 Filled 变体（jar 清单实测
                        // 没有 icons/outlined/PersonKt），所以这一格没有可配的同形 Outlined 图标：
                        // 传 null = 只做缩放，不换形状。换图标语义（Person→AccountCircle 一类）
                        // 不是动效该顺手决定的事。
                        Tab.PROFILE -> Icons.Filled.Person to null
                    }
                    NavTabItem(
                        selected = tab == t,
                        label = stringResource(t.labelRes),
                        iconSelected = selectedIcon,
                        iconUnselected = unselectedIcon,
                        onClick = { tab = t }
                    )
                }
            }
        }
    ) { inner ->
        // 自适应布局（2026-10-03）：折叠屏展开 / 平板 / 桌面自由窗口下把内容限宽并水平居中，
        // 手机竖屏（COMPACT）拿到的还是"没有上限"，与改造前逐像素一致。
        val contentMaxDp = Adaptive.contentMaxWidthDp(rememberWindowWidthBucket())
        Column(
            modifier = Modifier
                .padding(inner)
                // 限宽 + 居中：必须 fillMaxWidth 在前、wrapContentWidth 在后，缺 fillMaxWidth 时居中是空转。
                // 这段判据是**两次真机取证**换来的，别再按"看起来对"改顺序：
                //  ① `widthIn → fillMaxHeight → wrapContentWidth`（8cc2a44 之前的写法）：限宽生效（正文在 600dp 处
                //     换行），整列贴左。当时我以为把 wrapContentWidth 提到 widthIn 之前就能居中。
                //  ② `wrapContentWidth → widthIn`（8cc2a44 的写法）：**同样贴左**。同一台 PLB110、
                //     `wm density 280` ⇒ 窗口 1256px，量到内容列 `[0,252][1050,2592]`
                //     —— 左边距 0、右边距 206（1050px 正好是 600dp@280dpi，证明限宽这条一直是对的）。
                // 原因：`wrapContentWidth(align)` 是把内容**包紧**后再在"自己占到的宽度"里对齐；
                // 没有谁逼它占满父宽时，它占到的就等于内容宽，对齐量恒为 0 ⇒ 贴左。
                // `fillMaxWidth()` 先把自己撑到父给的最大宽，后面的 wrap 才有 206px 可以分。
                .fillMaxWidth()
                .wrapContentWidth(androidx.compose.ui.Alignment.CenterHorizontally)
                .then(if (contentMaxDp == null) Modifier else Modifier.widthIn(max = contentMaxDp.dp))
                .fillMaxHeight()
        ) {
            // 剪贴板横条：只在概览页、只在认出商品链接时出现；「忽略」= 同一段内容不再提示
            val detected = clipboardLink
            // 淡出期间 detected 已经被置 null：内容读这份快照，否则横条会在退场动画中途先空成一格
            val bannerSnapshot = remember { mutableStateOf<com.pricelens.domain.LinkParser.ParsedLink?>(null) }
            LaunchedEffect(detected) { if (detected != null) bannerSnapshot.value = detected }
            StripReveal(visible = tab == Tab.OVERVIEW && detected != null) {
                val banner = bannerSnapshot.value ?: return@StripReveal
                androidx.compose.material3.Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    shape = MaterialTheme.shapes.small
                ) {
                    androidx.compose.foundation.layout.Row(
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 12.dp, end = 4.dp)
                    ) {
                        Text(
                            text = stringResource(
                                R.string.clipboard_banner_text,
                                banner.platform?.label ?: stringResource(R.string.clipboard_banner_unknown)
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = {
                            val target = banner.url.ifBlank { banner.raw }
                            com.pricelens.ui.common.ClipboardDetector.markIgnored(banner.raw)
                            clipboardLink = null
                            tab = Tab.OVERVIEW
                            searchViewModel.search(target)
                        }) {
                            Text(stringResource(R.string.clipboard_banner_go))
                        }
                        TextButton(onClick = {
                            com.pricelens.ui.common.ClipboardDetector.markIgnored(banner.raw)
                            clipboardLink = null
                        }) {
                            Text(stringResource(R.string.clipboard_banner_ignore))
                        }
                    }
                }
            }
            // 搜索框聚焦时展示搜索历史 chips（文档 UX）：最近搜过的一步直达
            StripReveal(visible = tab == Tab.OVERVIEW && searchFocused && recentSearches.isNotEmpty()) {
                SearchHistoryStrip(recentSearches) { kw ->
                    searchFocused = false
                    searchViewModel.research(kw)
                }
            }
            // 引导跳过/完成后仍缺必要权限：首页顶部给一条可关闭的提示条（含"重开引导"入口）
            StripReveal(visible = tab == Tab.OVERVIEW && !permissionStates.essentialsReady && !setupHintDismissed) {
                SetupHintBar(
                    missing = permissionStates.missingEssentials,
                    onReopenOnboarding = {
                        setupHintDismissed = false
                        showOnboarding = true
                    },
                    onDismiss = { setupHintDismissed = true }
                )
            }
            // 深度原则：Tab 切换转场——交叉淡入 + 微位移（克制，250ms 标准时长）
            AnimatedContent(
                targetState = tab,
                transitionSpec = {
                    val fadeSpec = tween<Float>(MotionDurations.Standard, easing = PriceLensEasing)
                    val slideSpec = tween<IntOffset>(MotionDurations.Standard, easing = PriceLensEasing)
                    (fadeIn(fadeSpec) + slideInVertically(slideSpec) { tabShiftPx })
                        .togetherWith(fadeOut(fadeSpec) + slideOutVertically(slideSpec) { -tabShiftPx })
                },
                label = "tabSwitch"
            ) { targetTab ->
                when (targetTab) {
                    Tab.OVERVIEW -> com.pricelens.ui.overview.OverviewScreen(
                        searchViewModel,
                        // B站不再是独立 tab：引导卡的「查看B站评测」落到详情页的评测段
                        onGoBilibili = { openProduct(keyword, ProductSection.REVIEW) },
                        // 结果区的「看详情」是常规入口，落在价格段
                        onOpenProduct = { openProduct(it, ProductSection.PRICE) },
                        // 首屏主 CTA：粘贴链接比价 / 打开自动追价
                        onPasteLink = pasteAndSearch,
                        onOpenAutoTrack = { showAutoTrack = true },
                        accuracy = accuracy,
                        onReportAccuracyIssue = { issue ->
                            searchViewModel.reportAccuracyIssue(issue.toEngineKind())
                        },
                        // 首屏追价状态小卡（点开进自动化中心）
                        autoTrack = autoTrackCardWithTargets
                    )
                    Tab.PRICE -> com.pricelens.ui.price.PriceScreen(
                        searchViewModel,
                        priceWatchViewModel,
                        onOpenProduct = { openProduct(it, ProductSection.PRICE) },
                        // 自动追价中心：状态 + 动作全部经 AutoTrackViewModel（与全屏页同一份状态）
                        autoTrack = autoTrackCard,
                        protection = protectionCard,
                        autoTrackRuns = autoTrackRuns.map { it.toRunView() },
                        onAutoTrackToggle = autoTrackViewModel::setEnabled,
                        onAutoTrackRunNow = autoTrackViewModel::runNow,
                        onOpenAutoTrackCenter = { showAutoTrack = true },
                        onAutoTrackInterval = autoTrackViewModel::setIntervalMinutes,
                        onAutoTrackWifiOnly = autoTrackViewModel::setWifiOnly,
                        onAutoTrackQuietPause = autoTrackViewModel::setQuietPause,
                        onOpenPriceProtection = {
                            protectionPrefill = null
                            showPriceProtection = true
                        },
                        onGoSearch = { tab = Tab.OVERVIEW }
                    )
                    Tab.COMMUNITY -> com.pricelens.ui.community.CommunityScreen(searchViewModel)
                    Tab.PROFILE -> com.pricelens.ui.profile.ProfileScreen(
                        onOpenSettings = { showSettings = true },
                        // 见 ProfileScreen 的注释：搜完要连结果页一起给，否则这一页上
                        // 点历史词/点收藏行都是"按了没反应"
                        onSearchKeyword = {
                            tab = Tab.OVERVIEW
                            searchViewModel.research(it)
                        },
                        onOpenScripts = { showScripts = true },
                        onOpenAutoTrack = { showAutoTrack = true },
                        onOpenPriceProtection = {
                            protectionPrefill = null
                            showPriceProtection = true
                        }
                    )
                }
            }
        }
    }

    // 两级可跳过的更新提示：主界面之上，随时能走（与阻断层互斥，此处必然已在主界面）
    when (val state = updateState) {
        is UpdateState.StrongHint -> SkippableUpdateDialog(
            offer = state.offer,
            strong = true,
            download = downloadState,
            repository = updateRepository
        )
        is UpdateState.Optional -> SkippableUpdateDialog(
            offer = state.offer,
            strong = false,
            download = downloadState,
            repository = updateRepository
        )
        else -> {}
    }

    // 设置页：全屏覆盖，权限 / 外观 / 数据 / 关于
    // PageTransition 而不是 if (showSettings)：调用方要常驻组合，exit 动画才有载体（见组件注释）
    PageTransition(visible = showSettings) {
        com.pricelens.ui.settings.SettingsScreen(
            settings = settings,
            updateRepository = updateRepository,
            onBack = { showSettings = false },
            onReplayOnboarding = {
                showSettings = false
                showOnboarding = true
            },
            onOpenKeepAlive = {
                showSettings = false
                showKeepAlive = true
            },
            // 设置页新增两组：自动追价（只读状态 + 去中心页）/ 数据源可信度（只读健康板）
            autoTrack = autoTrackCard,
            sourceBoard = accuracy?.sources.orEmpty(),
            onOpenAutoTrack = {
                showSettings = false
                showAutoTrack = true
            }
        )
    }

    // 后台保活引导页（文档 §12）：从设置页进入，返回时回到设置页
    PageTransition(visible = showKeepAlive) {
        com.pricelens.ui.settings.KeepAliveScreen(
            onBack = {
                showKeepAlive = false
                showSettings = true
            }
        )
    }

    // 自定义脚本页：Shizuku ADB 级 shell 执行
    PageTransition(visible = showScripts) {
        com.pricelens.ui.scripts.ScriptScreen(onBack = { showScripts = false })
    }

    // §十一 商品详情页（价格 / 找券 / 评测）：与设置页、保活页同一套全屏覆盖路由，不引入 Navigation
    PageTransition(visible = showProduct) {
        com.pricelens.ui.product.ProductDetailScreen(
            searchViewModel = searchViewModel,
            initialSection = productSection,
            onBack = { showProduct = false },
            accuracy = accuracy,
            onReportAccuracyIssue = { issue ->
                searchViewModel.reportAccuracyIssue(issue.toEngineKind())
            },
            // 「我买了 → 加入价保」：带着商品名/平台/现价进价保页预填
            onAddToPriceProtection = { title, platform, price ->
                protectionPrefill = ProtectionPrefill(title, platform, price)
                showProduct = false
                showPriceProtection = true
            },
            // 评测段「AI 恰饭鉴定」没配 Key 时的出口：回设置页配 Key（同一套全屏覆盖路由）
            onOpenSettings = { showSettings = true }
        )
    }

    // 自动化中心（2026-11 新增全屏页）：完整控制台 + 运行历史 + 来源健康
    PageTransition(visible = showAutoTrack) {
        com.pricelens.ui.autotrack.AutoTrackScreen(
            onBack = { showAutoTrack = false },
            onOpenPriceProtection = {
                showAutoTrack = false
                protectionPrefill = null
                showPriceProtection = true
            },
            sourceBoard = accuracy?.sources.orEmpty()
        )
    }

    // 价保助手（2026-11 新增全屏页）：录入购买 / 价保列表；从详情页进来时带预填
    PageTransition(visible = showPriceProtection) {
        com.pricelens.ui.autotrack.PriceProtectionScreen(
            onBack = {
                showPriceProtection = false
                protectionPrefill = null
            },
            initialTitle = protectionPrefill?.title,
            initialPlatform = protectionPrefill?.platform,
            initialPrice = protectionPrefill?.price
        )
    }
}

/**
 * 使用范围声明（2026-12）：只供学校交流使用，不同意不得进入应用。
 *
 * 与 [DisclaimerDialog] 的三点区别（这也是它必须是独立组件、不能复用的原因）：
 *  1. **不可绕过** —— `onDismissRequest` 空实现：点弹窗外面、按返回键都关不掉，
 *     否则"不允许就不能进应用"这句话就是假的；
 *  2. **两个按钮** ——「我已阅读并同意」才写标记并进应用，「不同意并退出」直接退到桌面，
 *     且**不写已同意**，下次打开还得重新读一遍；
 *  3. **读秒** —— 15 秒内同意按钮禁用，比免费声明（30s）短，因为条款更短、
 *     但性质更重（准入），该读的还是要读。
 */
@Composable
private fun UsageScopeDialog(onAgree: () -> Unit, onRefuse: () -> Unit) {
    var countdown by remember { mutableStateOf(15) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        while (countdown > 0) {
            delay(1_000)
            countdown--
        }
    }

    AlertDialog(
        // 闸门：空实现 —— 这一句就是"不允许就不能进应用"的技术落点
        onDismissRequest = { },
        title = { Text(stringResource(R.string.scope_title)) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    stringResource(R.string.scope_body),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onAgree,
                enabled = countdown == 0
            ) {
                Text(
                    if (countdown > 0) {
                        stringResource(
                            R.string.scope_ok_countdown,
                            stringResource(R.string.scope_agree),
                            countdown
                        )
                    } else {
                        stringResource(R.string.scope_agree)
                    }
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onRefuse) {
                Text(stringResource(R.string.scope_refuse))
            }
        }
    )
}

/**
 * 免费声明弹窗：正文可滚动，30 秒倒计时结束前「同意」按钮禁用，
 * 倒计时期间用户只能阅读和滚动。
 */
@Composable
private fun DisclaimerDialog(onDismissRequest: () -> Unit, onAgree: () -> Unit) {
    var countdown by remember { mutableStateOf(30) }
    // 倒计时：每秒递减，归零后按钮启用；弹窗销毁时协程随组合自动取消
    androidx.compose.runtime.LaunchedEffect(Unit) {
        while (countdown > 0) {
            delay(1_000)
            countdown--
        }
    }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(stringResource(R.string.disclaimer_title)) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    stringResource(R.string.disclaimer_body),
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onAgree,
                enabled = countdown == 0
            ) {
                Text(
                    if (countdown > 0) {
                        stringResource(R.string.disclaimer_ok_countdown, stringResource(R.string.disclaimer_ok), countdown)
                    } else {
                        stringResource(R.string.disclaimer_ok)
                    }
                )
            }
        }
    )
}
