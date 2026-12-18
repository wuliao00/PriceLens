package com.pricelens.domain

import com.pricelens.domain.OfficialOfferConfidence.Confidence
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [OfficialOfferConfidence] 的纯 JVM 行为测试 + 固定标注基准。
 *
 * 基准集说明（诚实声明）：
 *  - 这是一个**固定的人工标注/合成样本集**（40 条 = 17 条相关 + 23 条不相关），不是线上流量抽样，
 *    也不是独立留出集（hold-out）。其中「耳机」相关的部分标题取自 2026-12 实测 `pdd.ddk.goods.search`
 *    搜索「耳机」返回的真实商品标题形态，其余为按拼多多/京东常见标题风格编写的合成标题。
 *  - 标签口径：标题描述的商品就是关键词要找的品类，并满足关键词里的品牌/型号/关键属性 → relevant；
 *    不同品类、缺关键属性（如「降噪耳机」对普通蓝牙耳机）或型号不对（iPhone 15 vs iPhone 14、
 *    华为 Mate 60 vs Mate 50）→ irrelevant。
 *  - 基线 = 旧逻辑「接口返回什么都展示」（全部预测为可展示）；守卫 = [OfficialOfferConfidence.isDisplayable]。
 *  - 规则与样本由同一轮工作编写，结果偏乐观；这里的 +50 个百分点只证明本守卫在这份固定样本上有效，
 *    不能等同于真实线上流量的精度提升，后续应以真实曝光/点击/举报回流做独立复测。
 */
class OfficialOfferConfidenceTest {

    // ---------- 标注基准：17 条相关 + 23 条不相关 = 40 条 ----------

    private fun rel(keyword: String, title: String): LabeledOffer = LabeledOffer(keyword, title, relevant = true)

    private fun irr(keyword: String, title: String): LabeledOffer = LabeledOffer(keyword, title, relevant = false)

    private val benchmark: List<LabeledOffer> = listOf(
        // 相关（17）：中文整词、英文品牌、型号、混合大小写、bigram 部分命中
        rel("耳机", "【弱水时砂】Budsfeel MK2无线耳机主动降噪游戏低延迟半入耳耳机"),
        rel("耳机", "【QCY】 A30天穹降噪矩阵V8降噪豆真无线蓝牙耳机入耳式运动游戏新款"),
        rel("耳机", "【漫步者】FitBuds Turbo主动降噪入耳式无线低延时AI翻译蓝牙耳机"),
        rel("蓝牙耳机", "【倍思】MC2S蓝牙耳机AI翻译开放式不入耳运动通话长续航舒适耳夹"),
        rel("降噪耳机", "【弱水时砂】Budsfeel MK2无线耳机主动降噪游戏低延迟半入耳耳机"),
        rel("开放式耳机", "【倍思】 Eli系列 Sport 1 开放式真无线耳机运动骑车行走可颈挂耳机"),
        rel("QCY A30", "【QCY】 A30天穹降噪矩阵V8降噪豆真无线蓝牙耳机入耳式运动游戏新款"),
        rel("budsfeel mk2", "【弱水时砂】Budsfeel MK2无线耳机主动降噪游戏低延迟半入耳耳机"),
        rel("FitBuds Turbo", "【漫步者】FitBuds Turbo主动降噪入耳式无线低延时AI翻译蓝牙耳机"),
        rel("iphone 15", "Apple iPhone 15 128GB 蓝色 5G手机 全网通"),
        rel("iPhone 15 Pro", "Apple/苹果 iPhone 15 Pro 256GB 原色钛金属 5G手机"),
        rel("华为 mate 60", "华为Mate 60 Pro 12GB+512GB 雅川青 鸿蒙智能手机"),
        rel("机械键盘", "狼蛛F87 机械键盘 有线无线三模 热插拔 客制化游戏键盘"),
        rel("猫粮", "【官方正品】渴望六种鱼猫粮 成猫幼猫通用 5.4kg 无谷高蛋白"),
        rel("洗面奶", "芙丽芳丝净润洗面霜 氨基酸洗面奶 温和清洁 敏感肌 100g"),
        rel("switch oled", "任天堂 Switch OLED 游戏机 日版 续航加强版 白色"),
        rel("耳机", "高品质有线耳机 3.5mm 入耳式 带麦 电脑手机通用"),
        // 不相关（23）：跨品类、近品类但缺关键属性、型号/数字不对、乱码关键词
        irr("耳机", "新疆阿克苏冰糖心苹果 新鲜水果 10斤装 脆甜多汁"),
        irr("耳机", "秋冬加厚珊瑚绒睡衣女 法兰绒家居服套装 可外穿"),
        irr("耳机", "【官方正品】纯棉袜子男中筒袜 10双装 透气吸汗运动袜"),
        irr("耳机", "不锈钢保温杯大容量 便携车载水杯 500ml"),
        irr("蓝牙耳机", "蓝牙音箱 户外便携重低音小音响 防水插卡"),
        irr("降噪耳机", "无线蓝牙耳机 入耳式运动防水长续航"),
        irr("机械键盘", "罗技 M720 无线鼠标 办公静音 多设备连接"),
        irr("猫粮", "狗狗零食 磨牙棒 成犬幼犬洁齿棒 100支"),
        irr("洗面奶", "海飞丝去屑洗发水 控油蓬松 750ml"),
        irr("iphone 15", "Apple iPhone 14 128GB 蓝色 5G手机"),
        irr("iphone 15", "小米14 Ultra 16GB+512GB 徕卡光学镜头 5G手机"),
        irr("QCY A30", "QCY A31 真无线蓝牙耳机 入耳式降噪"),
        irr("Budsfeel MK2", "弱水时砂 Budsfeel MK3 无线蓝牙耳机 主动降噪"),
        irr("FitBuds Turbo", "漫步者 FitBuds Pro 真无线蓝牙耳机"),
        irr("switch oled", "索尼 PS5 Slim 光驱版 游戏主机 国行"),
        irr("switch oled", "任天堂 Switch 续航版 游戏机 红蓝手柄"),
        irr("fajfafj", "【官方正品】新疆阿克苏冰糖心苹果 新鲜水果 10斤装"),
        irr("fajfafj", "Apple iPhone 15 128GB 蓝色 5G手机"),
        irr("华为 mate 60", "华为 Mate 50 Pro 256GB 曜金黑 鸿蒙手机"),
        irr("苹果手机", "红富士苹果 新鲜水果 脆甜多汁 当季整箱"),
        irr("咖啡豆", "咖啡机家用小型 全半自动 意式浓缩 研磨一体"),
        irr("洗衣机", "洗衣液 薰衣草香 持久留香 2kg"),
        irr("机械键盘", "机械手表 男款 全自动机械表 防水")
    )

    @Test
    fun `benchmark baseline versus guarded meets fifty point gain with recall`() {
        val cases = benchmark
        val relevantCount = cases.count { it.relevant }
        val irrelevantCount = cases.size - relevantCount
        val baseline = Metrics.from(cases) { true }
        val guarded = Metrics.from(cases) { OfficialOfferConfidence.isDisplayable(it.keyword, it.title) }
        val mismatches = cases.filter { it.relevant != OfficialOfferConfidence.isDisplayable(it.keyword, it.title) }

        println("OfficialOfferConfidence benchmark: n=${cases.size}, relevant=$relevantCount, irrelevant=$irrelevantCount")
        printMetrics("baseline", baseline)
        printMetrics("guarded", guarded)
        println(
            String.format(
                Locale.ROOT,
                "delta(guarded - baseline) in percentage points: precision=%+.2f recall=%+.2f accuracy=%+.2f f1=%+.2f",
                (guarded.precision - baseline.precision) * 100.0,
                (guarded.recall - baseline.recall) * 100.0,
                (guarded.accuracy - baseline.accuracy) * 100.0,
                (guarded.f1 - baseline.f1) * 100.0
            )
        )
        println("curated-set mismatches: ${mismatches.size}")
        mismatches.forEach { case ->
            val result = OfficialOfferConfidence.evaluate(case.keyword, case.title)
            println(
                "  mismatch: expected relevant=${case.relevant} actual=${result.confidence} (${result.reason}) " +
                    "keyword=${case.keyword} title=${case.title}"
            )
        }

        assertTrue("benchmark needs at least 24 labeled pairs, got ${cases.size}", cases.size >= 24)
        assertTrue("benchmark needs both labels", relevantCount > 0 && irrelevantCount > 0)
        val requiredPrecision = baseline.precision + 0.50
        val requiredAccuracy = baseline.accuracy + 0.50
        assertTrue(
            "guarded precision ${guarded.precision} must be >= baseline ${baseline.precision} + 0.50",
            guarded.precision + EPSILON >= requiredPrecision
        )
        assertTrue(
            "guarded accuracy ${guarded.accuracy} must be >= baseline ${baseline.accuracy} + 0.50",
            guarded.accuracy + EPSILON >= requiredAccuracy
        )
        assertTrue(
            "guarded recall on relevant offers ${guarded.recall} must be >= 0.8",
            guarded.recall + EPSILON >= 0.8
        )
        assertFalse("guarded recall must be a valid fraction", guarded.recall.isNaN())
    }

    // ---------- 分级行为：HIGH / MEDIUM / LOW / IRRELEVANT ----------

    @Test
    fun `exact chinese keyword is high and displayable`() {
        val title = "【QCY】 A30真无线蓝牙耳机 入耳式降噪"
        val result = OfficialOfferConfidence.evaluate("蓝牙耳机", title)
        assertEquals(Confidence.HIGH, result.confidence)
        assertEquals(100, result.score)
        assertTrue(result.isDisplayable)
        assertTrue(OfficialOfferConfidence.isDisplayable("蓝牙耳机", title))

        val mixed = OfficialOfferConfidence.evaluate("QCY蓝牙耳机", "QCY A30 真无线蓝牙耳机 入耳式降噪")
        assertEquals(Confidence.HIGH, mixed.confidence)
        assertEquals("全部关键词命中", mixed.reason)
    }

    @Test
    fun `english brand and model tokens match case insensitively`() {
        val title = "【QCY】 A30天穹降噪矩阵V8降噪豆真无线蓝牙耳机入耳式运动游戏新款"
        assertEquals(Confidence.HIGH, OfficialOfferConfidence.evaluate("qcy a30", title).confidence)
        assertEquals(Confidence.HIGH, OfficialOfferConfidence.evaluate("QCY A30", title).confidence)
        assertEquals(Confidence.HIGH, OfficialOfferConfidence.evaluate("QcY  a30", title).confidence)
    }

    @Test
    fun `iphone model tokens require the numeric qualifier and match compact or spaced forms`() {
        val title = "Apple iPhone 15 128GB 蓝色 5G手机 全网通"
        val spaced = OfficialOfferConfidence.evaluate("iPhone 15", title)
        assertEquals(Confidence.HIGH, spaced.confidence)
        assertEquals(100, spaced.score)
        assertEquals(Confidence.HIGH, OfficialOfferConfidence.evaluate("iphone15", title).confidence)

        val wrongModel = OfficialOfferConfidence.evaluate("iPhone 15", "Apple iPhone 14 128GB 蓝色 5G手机")
        assertEquals(Confidence.LOW, wrongModel.confidence)
        assertFalse(wrongModel.isDisplayable)
    }

    @Test
    fun `hyphenated and full width model numbers are normalized`() {
        val hyphen = OfficialOfferConfidence.evaluate("MK2", "【弱水时砂】Budsfeel MK-2 无线耳机主动降噪")
        assertEquals(Confidence.HIGH, hyphen.confidence)

        val fullWidth = OfficialOfferConfidence.evaluate("ＱＣＹ　Ａ３０", "【QCY】 A30天穹降噪矩阵V8降噪豆真无线蓝牙耳机入耳式运动游戏新款")
        assertEquals(Confidence.HIGH, fullWidth.confidence)
    }

    @Test
    fun `partial chinese bigram coverage yields medium`() {
        val result = OfficialOfferConfidence.evaluate(
            "降噪耳机",
            "【弱水时砂】Budsfeel MK2无线耳机主动降噪游戏低延迟半入耳耳机"
        )
        assertEquals(Confidence.MEDIUM, result.confidence)
        assertEquals(67, result.score)
        assertTrue(result.isDisplayable)

        val openEar = OfficialOfferConfidence.evaluate(
            "开放式耳机",
            "【倍思】 Eli系列 Sport 1 开放式真无线耳机运动骑车行走可颈挂耳机"
        )
        assertEquals(Confidence.MEDIUM, openEar.confidence)
        assertEquals(75, openEar.score)
        assertTrue(openEar.isDisplayable)
    }

    @Test
    fun `most tokens matched yields medium when no hard qualifier is missing`() {
        val result = OfficialOfferConfidence.evaluate(
            "QCY A30 蓝牙耳机",
            "【QCY】 A30天穹降噪豆真无线入耳式运动游戏新款"
        )
        assertEquals(Confidence.MEDIUM, result.confidence)
        assertEquals(67, result.score)
        assertTrue(result.isDisplayable)
    }

    @Test
    fun `missing model qualifier caps otherwise high coverage at low`() {
        val result = OfficialOfferConfidence.evaluate("华为 mate 60", "华为 Mate 50 Pro 256GB 曜金黑 鸿蒙手机")
        assertEquals(Confidence.LOW, result.confidence)
        assertTrue("score should stay below medium band, got ${result.score}", result.score <= 59)
        assertTrue("reason should name the missing qualifier, got ${result.reason}", result.reason.contains("60"))
        assertFalse(result.isDisplayable)

        val wrongEarbud = OfficialOfferConfidence.evaluate("Budsfeel MK2", "弱水时砂 Budsfeel MK3 无线蓝牙耳机 主动降噪")
        assertEquals(Confidence.LOW, wrongEarbud.confidence)
        assertFalse(wrongEarbud.isDisplayable)
    }

    @Test
    fun `unrelated titles gibberish keywords and weak overlap are not displayable`() {
        val unrelated = OfficialOfferConfidence.evaluate("耳机", "新疆阿克苏冰糖心苹果 新鲜水果 10斤装 脆甜多汁")
        assertEquals(Confidence.IRRELEVANT, unrelated.confidence)
        assertEquals(0, unrelated.score)
        assertFalse(unrelated.isDisplayable)

        val gibberish = OfficialOfferConfidence.evaluate("fajfafj", "无线蓝牙耳机 入耳式运动防水长续航")
        assertEquals(Confidence.IRRELEVANT, gibberish.confidence)
        assertFalse(OfficialOfferConfidence.isDisplayable("fajfafj", "Apple iPhone 15 128GB 蓝色 5G手机"))

        val weakOverlap = OfficialOfferConfidence.evaluate("降噪耳机", "无线蓝牙耳机 入耳式运动防水长续航")
        assertEquals(Confidence.LOW, weakOverlap.confidence)
        assertTrue(weakOverlap.score in 1..59)
        assertFalse(weakOverlap.isDisplayable)
    }

    @Test
    fun `blank short stopword or numeric only keywords are irrelevant`() {
        val apple = "新疆阿克苏冰糖心苹果 新鲜水果 10斤装"
        assertEquals(Confidence.IRRELEVANT, OfficialOfferConfidence.evaluate("", apple).confidence)
        assertEquals(Confidence.IRRELEVANT, OfficialOfferConfidence.evaluate("   ", apple).confidence)
        assertEquals(Confidence.IRRELEVANT, OfficialOfferConfidence.evaluate("的", apple).confidence)
        assertEquals(Confidence.IRRELEVANT, OfficialOfferConfidence.evaluate("包邮", apple).confidence)
        assertEquals(Confidence.IRRELEVANT, OfficialOfferConfidence.evaluate("the", apple).confidence)
        assertEquals(Confidence.IRRELEVANT, OfficialOfferConfidence.evaluate("a", apple).confidence)
        assertEquals(Confidence.IRRELEVANT, OfficialOfferConfidence.evaluate("耳机", "").confidence)
        assertEquals(Confidence.IRRELEVANT, OfficialOfferConfidence.evaluate("15", "iPhone 15 128GB").confidence)
        assertEquals(0, OfficialOfferConfidence.evaluate("的", apple).score)
    }

    @Test
    fun `filter and rank drops hidden items and sorts high before medium stably`() {
        val medium = "主动降噪无线耳机"
        val high1 = "降噪耳机 入耳式 主动降噪蓝牙耳机"
        val high2 = "头戴式降噪耳机 无线蓝牙"
        val high3 = "游戏降噪耳机 低延迟"
        val low = "无线蓝牙耳机 入耳式运动防水长续航"
        val irrelevant = "新疆阿克苏冰糖心苹果 新鲜水果"

        val ranked = OfficialOfferConfidence.filterAndRank(
            keyword = "降噪耳机",
            items = listOf(low, medium, irrelevant, high1, high2, high3)
        ) { it }

        assertEquals(listOf(high1, high2, high3, medium), ranked.map { it.item })
        assertEquals(
            listOf(Confidence.HIGH, Confidence.HIGH, Confidence.HIGH, Confidence.MEDIUM),
            ranked.map { it.evaluation.confidence }
        )
        assertTrue(ranked.all { it.evaluation.isDisplayable })
        assertTrue(OfficialOfferConfidence.filterAndRank("耳机", listOf("苹果", "香蕉")) { it }.isEmpty())
    }
}

private const val EPSILON = 1e-9

private data class LabeledOffer(val keyword: String, val title: String, val relevant: Boolean)

private data class Metrics(val tp: Int, val fp: Int, val fn: Int, val tn: Int) {
    val precision: Double get() = ratio(tp, tp + fp)
    val recall: Double get() = ratio(tp, tp + fn)
    val accuracy: Double get() = ratio(tp + tn, tp + fp + fn + tn)
    val f1: Double get() = if (precision + recall <= 0.0) 0.0 else 2.0 * precision * recall / (precision + recall)

    companion object {
        fun from(cases: List<LabeledOffer>, predicted: (LabeledOffer) -> Boolean): Metrics {
            var tp = 0
            var fp = 0
            var fn = 0
            var tn = 0
            for (case in cases) {
                val positive = predicted(case)
                when {
                    case.relevant && positive -> tp++
                    !case.relevant && positive -> fp++
                    case.relevant -> fn++
                    else -> tn++
                }
            }
            return Metrics(tp, fp, fn, tn)
        }
    }
}

private fun ratio(numerator: Int, denominator: Int): Double = if (denominator == 0) 0.0 else numerator.toDouble() / denominator

private fun printMetrics(name: String, metrics: Metrics) {
    println(
        String.format(
            Locale.ROOT,
            "%-9s precision=%.4f recall=%.4f accuracy=%.4f f1=%.4f tp/fp/fn/tn=%d/%d/%d/%d",
            name,
            metrics.precision,
            metrics.recall,
            metrics.accuracy,
            metrics.f1,
            metrics.tp,
            metrics.fp,
            metrics.fn,
            metrics.tn
        )
    )
}
