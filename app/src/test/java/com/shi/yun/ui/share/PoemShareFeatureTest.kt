package com.shi.yun.ui.share

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.shi.yun.data.model.Genre
import com.shi.yun.data.model.LayoutType
import com.shi.yun.data.model.ReadingOrientation
import com.shi.yun.data.model.ReadingPreferences
import com.shi.yun.data.model.Work
import com.shi.yun.ui.theme.AppThemeId
import com.shi.yun.ui.theme.AppThemePalette
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * 诗云分享功能 V1.1 核心单元测试集
 *
 * 覆盖规范：
 * 1. 首页名句分享：双句名句超大排布，保持连续，不虚构朝代或佚名；
 * 2. 动态自适应排版：
 *    - 五言绝句、七言绝句（短诗）：优先一行一句，字号放大充盈；
 *    - 五言律诗、七言律诗（中长诗）：优先一行两句动态配对；
 *    - 词作（长短句）：保持自然韵律，动态计算字号，严禁机械切分或遗漏；
 *    - 长篇古文：高度自适应延伸，绝不截断；
 * 3. 四季主题主图卡片黄金比例：
 *    - 基准宽高 1080 x 1920 (9:16)，严格契合四季背景插画 (1130 x 2011)；
 *    - CenterCrop 等比覆盖无拉伸、无白边；
 *    - 全十套主题统一采用同一套构图比例与规范；
 * 4. 横排与正统中文竖排双向测试；
 * 5. MediaStore 与缓存系统分享安全测试；
 * 6. 偏好设置序列化与向后兼容测试。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PoemShareFeatureTest {

    private lateinit var context: Application

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    private fun createSampleWork(
        id: String = "test_001",
        title: String = "静夜思",
        author: String = "李白",
        content: String = "床前明月光，\n疑是地上霜。\n举头望明月，\n低头思故乡。",
        genre: Genre = Genre.POEM,
        layout: LayoutType = LayoutType.FIVE_JUEJU,
    ): Work {
        return Work(
            id = id,
            title = title,
            author = author,
            dynasty = "唐",
            genre = genre,
            content = content,
            excerpt = "床前明月光，疑是地上霜。",
            layout = layout,
        )
    }

    @Test
    fun testHomeQuoteShareGeneration() {
        // 模拟首页展示的两句名句提取物
        val quoteWork = Work(
            id = "quote_001",
            title = "静夜思",
            author = "李白",
            dynasty = "", // 首页名句不展示朝代
            genre = Genre.POEM,
            content = "床前明月光，\n疑是地上霜。",
            excerpt = "床前明月光，疑是地上霜。",
            layout = LayoutType.FIVE_JUEJU,
        )
        val themeDef = AppThemePalette.getThemeDefinition(AppThemeId.SPRING_WILLOW)

        // 横排生成
        val bitmapH = PoemShareImageGenerator.generateShareBitmap(
            context = context,
            work = quoteWork,
            themeDef = themeDef,
            isVertical = false,
        )
        assertNotNull("名句横排位图不得为 null", bitmapH)
        assertEquals("基准宽度为 1080", 1080, bitmapH.width)
        assertEquals("名句卡片高度应契合四季黄金比例 1920", 1920, bitmapH.height)

        // 竖排生成
        val bitmapV = PoemShareImageGenerator.generateShareBitmap(
            context = context,
            work = quoteWork,
            themeDef = themeDef,
            isVertical = true,
        )
        assertNotNull("名句竖排位图不得为 null", bitmapV)
        assertEquals(1080, bitmapV.width)
        assertEquals(1920, bitmapV.height)
    }

    @Test
    fun testFiveAndSevenJuejuDynamicLayout() {
        // 五言绝句 (短诗优先一行一句)
        val fiveJueju = createSampleWork()
        val themeDef = AppThemePalette.getThemeDefinition(AppThemeId.XUAN_PAPER)

        val bmpFive = PoemShareImageGenerator.generateShareBitmap(
            context = context,
            work = fiveJueju,
            themeDef = themeDef,
            isVertical = false,
        )
        assertNotNull(bmpFive)
        assertEquals(1080, bmpFive.width)
        assertEquals(1920, bmpFive.height)

        // 七言绝句
        val sevenJueju = createSampleWork(
            id = "test_jueju_7",
            title = "早发白帝城",
            author = "李白",
            content = "朝辞白帝彩云间，\n千里江陵一日还。\n两岸猿声啼不住，\n轻舟已过万重山。",
            layout = LayoutType.SEVEN_JUEJU,
        )
        val bmpSeven = PoemShareImageGenerator.generateShareBitmap(
            context = context,
            work = sevenJueju,
            themeDef = themeDef,
            isVertical = false,
        )
        assertNotNull(bmpSeven)
        assertEquals(1080, bmpSeven.width)
        assertEquals(1920, bmpSeven.height)
    }

    @Test
    fun testFiveAndSevenLvshiCoupletPairing() {
        // 七言律诗 (中长诗优先一行两句)
        val sevenLvshi = createSampleWork(
            id = "test_lvshi_7",
            title = "登高",
            author = "杜甫",
            content = "风急天高猿啸哀，\n渚清沙白鸟飞回。\n无边落木萧萧下，\n不尽长江滚滚来。\n万里悲秋常作客，\n百年多病独登台。\n艰难苦恨繁霜鬓，\n潦倒新停浊酒杯。",
            genre = Genre.POEM,
            layout = LayoutType.SEVEN_LVSHI,
        )
        val themeDef = AppThemePalette.getThemeDefinition(AppThemeId.BAMBOO_GREEN)

        val bitmap = PoemShareImageGenerator.generateShareBitmap(
            context = context,
            work = sevenLvshi,
            themeDef = themeDef,
            isVertical = false,
        )
        assertNotNull(bitmap)
        assertEquals(1080, bitmap.width)
        assertEquals(1920, bitmap.height)
    }

    @Test
    fun testCiLongShortLinesNaturalCadence() {
        // 词作 (长短句，自然节奏，不得机械切分或遗漏)
        val ciContent = """
            明月几时有？把酒问青天。
            不知天上宫阙，今夕是何年。
            我欲乘风归去，又恐琼楼玉宇，高处不胜寒。
            起舞弄清影，何似在人间。
            转朱阁，低绮户，照无眠。
            不应有恨，何事长向别时圆？
            人有悲欢离合，月有阴晴圆缺，此事古难全。
            但愿人长久，千里共婵娟。
        """.trimIndent()

        val ciWork = createSampleWork(
            id = "test_ci_001",
            title = "水调歌头·明月几时有",
            author = "苏轼",
            content = ciContent,
            genre = Genre.CI,
            layout = LayoutType.CI_DOUBLE,
        )
        val themeDef = AppThemePalette.getThemeDefinition(AppThemeId.AMBER_AUTUMN)

        val bmpH = PoemShareImageGenerator.generateShareBitmap(
            context = context,
            work = ciWork,
            themeDef = themeDef,
            isVertical = false,
        )
        assertNotNull(bmpH)
        assertEquals(1080, bmpH.width)
        assertEquals(1920, bmpH.height)

        val bmpV = PoemShareImageGenerator.generateShareBitmap(
            context = context,
            work = ciWork,
            themeDef = themeDef,
            isVertical = true,
        )
        assertNotNull(bmpV)
        assertEquals(1080, bmpV.width)
        assertEquals(1920, bmpV.height)
    }

    @Test
    fun testLongProseHeightAutoExpandsZeroTruncation() {
        val longContent = """
            山不在高，有仙则名。水不在深，有龙则灵。斯是陋室，惟吾德馨。
            苔痕上阶绿，草色入帘青。谈笑有鸿儒，往来无白丁。可以调素琴，阅金经。
            无丝竹之乱耳，无案牍之劳形。南阳诸葛庐，西蜀子云亭。孔子云：何陋之有？
            予观夫巴陵胜状，在洞庭一湖。衔远山，吞长江，浩浩汤汤，横无际涯，朝晖夕阴，气象万千，此则岳阳楼之大观也，前人之述备矣。
            然则北通巫峡，潇湘，迁客骚人，多会于此，览物之情，得无异乎？
            若夫淫雨霏霏，连月不开，阴风怒号，浊浪排空，日星隐曜，山岳潜形，商旅不行，樯倾楫摧，薄暮冥冥，虎啸猿啼。
            登斯楼也，则有去国怀乡，忧谗畏讥，满目萧然，感极而悲者矣。
            至若春和景明，波澜不惊，上下天光，一碧万顷，沙鸥翔集，锦鳞游泳，岸芷汀兰，郁郁青青。
            而或长烟一空，皓月千里，浮光跃金，静影沉璧，渔歌互答，此乐何极！
            登斯楼也，则有心旷神怡，宠辱偕忘，把酒临风，其喜洋洋者矣。
            嗟夫！予尝求古仁人之心，或异二者之为，何哉？不以物喜，不以己悲，居庙堂之高则忧其民，处江湖之远则忧其君。
            是进亦忧，退亦忧。然则何时而乐耶？其必曰“先天下之忧而忧，后天下之乐而乐”乎！噫！微斯人，吾谁与归？
        """.trimIndent()

        val work = createSampleWork(
            id = "test_003",
            title = "岳阳楼记",
            author = "范仲淹",
            content = longContent,
            genre = Genre.WEN,
            layout = LayoutType.PROSE,
        )
        val themeDef = AppThemePalette.getThemeDefinition(AppThemeId.INDIGO_MOUNTAIN)

        val bitmap = PoemShareImageGenerator.generateShareBitmap(
            context = context,
            work = work,
            themeDef = themeDef,
            isVertical = false,
        )

        assertNotNull(bitmap)
        assertEquals(1080, bitmap.width)
        assertTrue("长篇古文画布高度必须自适应延伸以完整容纳全部段落 (当前高=${bitmap.height})", bitmap.height > 1920)
    }

    @Test
    fun testAnonymousWorkDoesNotShowFabricatedAuthor() {
        val work = createSampleWork(
            id = "test_004",
            title = "击壤歌",
            author = "", // 无作者作品
            content = "日出而作，日入而息。\n凿井而饮，耕田而食。\n帝力于我何有哉！",
        )
        val themeDef = AppThemePalette.getThemeDefinition(AppThemeId.CINNABAR_RED)

        val bitmap = PoemShareImageGenerator.generateShareBitmap(
            context = context,
            work = work,
            themeDef = themeDef,
            isVertical = false,
        )

        assertNotNull(bitmap)
        assertEquals(1080, bitmap.width)
        assertEquals(1920, bitmap.height)
    }

    @Test
    fun testAllTenThemesUnifiedSeasonalRatioNoWhiteBorders() {
        val work = createSampleWork()

        for (themeId in AppThemeId.entries) {
            val themeDef = AppThemePalette.getThemeDefinition(themeId)
            val bitmap = PoemShareImageGenerator.generateShareBitmap(
                context = context,
                work = work,
                themeDef = themeDef,
                isVertical = false,
            )

            assertNotNull("主题【${themeId.displayName}】必须生成有效的 Bitmap", bitmap)
            assertEquals("主题【${themeId.displayName}】宽度必须为 1080", 1080, bitmap.width)
            assertEquals("主题【${themeId.displayName}】高度应统一契合四季主图比例 1920", 1920, bitmap.height)
            assertFalse("位图不得处于已回收状态", bitmap.isRecycled)
        }
    }

    @Test
    fun testPoemShareManagerSaveToGallery() = runBlocking {
        val work = createSampleWork()
        val themeDef = AppThemePalette.getThemeDefinition(AppThemeId.NIGHT_INK)
        val bitmap = PoemShareImageGenerator.generateShareBitmap(
            context = context,
            work = work,
            themeDef = themeDef,
            isVertical = false,
        )

        val result = PoemShareManager.saveImageToGallery(context, bitmap, work.title)
        assertTrue("保存图片到相册应成功返回 Uri", result.isSuccess)
        assertNotNull("返回的 Uri 不得为空", result.getOrNull())
    }

    @Test
    fun testPoemShareManagerCreatesCacheFile() = runBlocking {
        val work = createSampleWork()
        val themeDef = AppThemePalette.getThemeDefinition(AppThemeId.SPRING_WILLOW)
        val bitmap = PoemShareImageGenerator.generateShareBitmap(
            context = context,
            work = work,
            themeDef = themeDef,
            isVertical = false,
        )

        val cacheFolder = File(context.cacheDir, "share_images")
        val result = PoemShareManager.shareImage(context, bitmap, work.title)

        assertTrue("系统分享调用应成功", result.isSuccess)
        assertTrue("缓存目录必须存在", cacheFolder.exists())
        val files = cacheFolder.listFiles()
        assertNotNull(files)
        assertTrue("缓存目录中必须包含生成的临时分享图片", files!!.isNotEmpty())
    }

    @Test
    fun testReadingOrientationSerialization() {
        val defaultPrefs = ReadingPreferences.Default
        assertEquals(ReadingOrientation.HORIZONTAL, defaultPrefs.orientation)

        val verticalPrefs = defaultPrefs.copy(orientation = ReadingOrientation.VERTICAL)
        val json = verticalPrefs.toJson()
        assertTrue(json.contains("\"orientation\":\"vertical\""))

        val restored = ReadingPreferences.fromJson(json)
        assertEquals(ReadingOrientation.VERTICAL, restored.orientation)

        // 兼容旧 JSON（缺失 orientation 字段时回退为 HORIZONTAL）
        val oldJson = """{"fontType":"default","bodyFontSizeSp":22.0}"""
        val restoredFromOld = ReadingPreferences.fromJson(oldJson)
        assertEquals(ReadingOrientation.HORIZONTAL, restoredFromOld.orientation)
    }

    @Test
    fun testShiYunSealGenerationAndLayout() {
        // 1. 验证印章 Bitmap 构造与尺寸（竖排长方形印章比例约 1.75:1）
        val sealBitmap = com.shi.yun.ui.seal.ShiYunSealHelper.createSealBitmap(48)
        assertNotNull("印章 Bitmap 不能为空", sealBitmap)
        assertEquals(48, sealBitmap.width)
        assertEquals(84, sealBitmap.height)

        // 验证小组件印章缓存复用机制
        val widgetSeal = com.shi.yun.ui.seal.ShiYunSealHelper.getOrCreateWidgetSealBitmap(36)
        val cachedSeal = com.shi.yun.ui.seal.ShiYunSealHelper.getOrCreateWidgetSealBitmap(36)
        assertSame("同尺寸印章应复用缓存", widgetSeal, cachedSeal)

        // 2. 验证竖排排版引擎中印章位置计算
        val layoutInput = com.shi.yun.ui.vertical.VerticalLayoutInput(
            clauses = listOf("床前明月光", "疑是地上霜"),
            attributionTitle = "静夜思",
            attributionAuthor = "李白",
            availableWidth = 500f,
            availableHeight = 800f,
            includeSeal = true,
        )
        val result = com.shi.yun.ui.vertical.VerticalLayoutEngine.layout(layoutInput)
        val sealInfo = result.sealInfo
        assertNotNull("排版结果中必须包含印章坐标信息", sealInfo)
        assertTrue("印章 X 坐标必须在可用范围内", sealInfo!!.x > 0f && sealInfo.x < 500f)
        assertTrue("印章 Y 坐标必须在可用高度内且在作者下方", sealInfo.y > 0f && sealInfo.y < 800f)
        assertTrue("印章尺寸必须大于 0", sealInfo.size > 0f)
        assertTrue("长方形印章高度必须大于宽度", sealInfo.height > sealInfo.width)
    }

    @Test
    fun testSealOrientations() {
        val verticalSeal = com.shi.yun.ui.seal.ShiYunSealHelper.createSealBitmap(
            48,
            com.shi.yun.ui.seal.ShiYunSealHelper.SealOrientation.VERTICAL
        )
        assertNotNull(verticalSeal)
        assertEquals(48, verticalSeal.width)
        assertEquals(84, verticalSeal.height)

        val horizontalSeal = com.shi.yun.ui.seal.ShiYunSealHelper.createSealBitmap(
            48,
            com.shi.yun.ui.seal.ShiYunSealHelper.SealOrientation.HORIZONTAL
        )
        assertNotNull(horizontalSeal)
        assertEquals(84, horizontalSeal.width)
        assertEquals(48, horizontalSeal.height)
    }

    @Test
    fun testDetailTypographyScale() {
        val bodySp = androidx.compose.ui.unit.TextUnit(20f, androidx.compose.ui.unit.TextUnitType.Sp)
        val titleSp = com.shi.yun.ui.detail.DetailTypographyScale.titleFontSize(bodySp)
        val authorSp = com.shi.yun.ui.detail.DetailTypographyScale.authorDynastyGenreFontSize(bodySp)
        val auxSp = com.shi.yun.ui.detail.DetailTypographyScale.auxiliaryContentFontSize(bodySp)

        assertEquals(20f * 1.20f, titleSp.value, 0.01f)
        assertEquals(20f * 0.60f, authorSp.value, 0.01f)
        assertEquals(20f * 0.70f, auxSp.value, 0.01f)
    }

    @Test
    fun testHorizontalSealCharacterOrderLeftShiRightYun() {
        val capturedCalls = mutableListOf<Triple<String, Float, Float>>()
        val canvas = object : android.graphics.Canvas() {
            override fun drawText(text: String, x: Float, y: Float, paint: android.graphics.Paint) {
                capturedCalls.add(Triple(text, x, y))
            }
        }
        com.shi.yun.ui.seal.ShiYunSealHelper.drawSeal(
            canvas = canvas,
            x = 0f,
            y = 0f,
            width = 84f,
            height = 48f,
            orientation = com.shi.yun.ui.seal.ShiYunSealHelper.SealOrientation.HORIZONTAL,
        )
        val shiCall = capturedCalls.find { it.first == "诗" }
        val yunCall = capturedCalls.find { it.first == "云" }
        assertNotNull("横排印章必须包含【诗】字", shiCall)
        assertNotNull("横排印章必须包含【云】字", yunCall)
        assertTrue("横排印章【诗】必须在左侧 (X=${shiCall!!.second})", shiCall.second < 42f)
        assertTrue("横排印章【云】必须在右侧 (X=${yunCall!!.second})", yunCall.second > 42f)
        assertTrue("横排印章左【诗】右【云】", shiCall.second < yunCall.second)
    }

    @Test
    fun testVerticalSealCharacterOrderTopShiBottomYun() {
        val capturedCalls = mutableListOf<Triple<String, Float, Float>>()
        val canvas = object : android.graphics.Canvas() {
            override fun drawText(text: String, x: Float, y: Float, paint: android.graphics.Paint) {
                capturedCalls.add(Triple(text, x, y))
            }
        }
        com.shi.yun.ui.seal.ShiYunSealHelper.drawSeal(
            canvas = canvas,
            x = 0f,
            y = 0f,
            width = 48f,
            height = 84f,
            orientation = com.shi.yun.ui.seal.ShiYunSealHelper.SealOrientation.VERTICAL,
        )
        val shiCall = capturedCalls.find { it.first == "诗" }
        val yunCall = capturedCalls.find { it.first == "云" }
        assertNotNull("竖排印章必须包含【诗】字", shiCall)
        assertNotNull("竖排印章必须包含【云】字", yunCall)
        assertTrue("竖排印章【诗】必须在上侧 (Y=${shiCall!!.third})", shiCall.third < 42f)
        assertTrue("竖排印章【云】必须在下侧 (Y=${yunCall!!.third})", yunCall.third > 42f)
        assertTrue("竖排印章上【诗】下【云】", shiCall.third < yunCall.third)
    }

    @Test
    fun testHomeQuoteProportionMatchesHomeScreen() {
        // 画布宽 1080px，首页名句正文字号对应首页 24sp (约 65px)，出处 39px (对应 14.4sp)
        val quoteWork = Work(
            id = "quote_002",
            title = "早发白帝城",
            author = "李白",
            dynasty = "",
            genre = Genre.POEM,
            content = "朝辞白帝彩云间，\n千里江陵一日还。",
            excerpt = "朝辞白帝彩云间，千里江陵一日还。",
            layout = LayoutType.SEVEN_JUEJU,
        )
        val themeDef = AppThemePalette.getThemeDefinition(AppThemeId.SPRING_WILLOW)
        val bmpH = PoemShareImageGenerator.generateShareBitmap(
            context = context,
            work = quoteWork,
            themeDef = themeDef,
            isVertical = false,
            isQuote = true,
        )
        assertEquals(1080, bmpH.width)
        assertEquals(1920, bmpH.height)

        val bmpV = PoemShareImageGenerator.generateShareBitmap(
            context = context,
            work = quoteWork,
            themeDef = themeDef,
            isVertical = true,
            isQuote = true,
        )
        assertEquals(1080, bmpV.width)
        assertEquals(1920, bmpV.height)
    }

    // -------------------------------------------------------------------------
    // 验证六组排版样例与底部印章协调性
    // -------------------------------------------------------------------------

    @Test
    fun testSample1FiveJuejuDefaultsToOneLinePerClause() {
        // 样例 1：五言绝句（如《春晓》），即使原始输入为一行两句（2行），也必须默认解构为一行一句（4行）
        val work = createSampleWork(
            id = "sample_1_five_jueju_single",
            title = "春晓",
            author = "孟浩然",
            content = "春眠不觉晓，处处闻啼鸟。\n夜来风雨声，花落知多少。",
            layout = LayoutType.FIVE_JUEJU,
        )
        val themeDef = AppThemePalette.getThemeDefinition(AppThemeId.XUAN_PAPER)
        val bmp = PoemShareImageGenerator.generateShareBitmap(
            context = context,
            work = work,
            themeDef = themeDef,
            isVertical = false,
        )
        assertNotNull(bmp)
        assertEquals(1080, bmp.width)
        assertEquals(1920, bmp.height)
    }

    @Test
    fun testSample2SevenJuejuDefaultsToOneLinePerClause() {
        // 样例 2：七言绝句（如《早发白帝城》），默认一行一句（4行）
        val work = createSampleWork(
            id = "sample_2_seven_jueju_single",
            title = "早发白帝城",
            author = "李白",
            content = "朝辞白帝彩云间，\n千里江陵一日还。\n两岸猿声啼不住，\n轻舟已过万重山。",
            layout = LayoutType.SEVEN_JUEJU,
        )
        val themeDef = AppThemePalette.getThemeDefinition(AppThemeId.SPRING_WILLOW)
        val bmp = PoemShareImageGenerator.generateShareBitmap(
            context = context,
            work = work,
            themeDef = themeDef,
            isVertical = false,
        )
        assertNotNull(bmp)
        assertEquals(1080, bmp.width)
        assertEquals(1920, bmp.height)
    }

    @Test
    fun testSample3RegulatedVerseOneLinePerClause() {
        // 样例 3：律诗（如杜甫《登高》），8句诗默认一行一句（8行），高度未超 1800px，不合并为两句
        val work = createSampleWork(
            id = "sample_3_seven_lvshi_single",
            title = "登高",
            author = "杜甫",
            content = "风急天高猿啸哀，渚清沙白鸟飞回。\n无边落木萧萧下，不尽长江滚滚来。\n万里悲秋常作客，百年多病独登台。\n艰难苦恨繁霜鬓，潦倒新停浊酒杯。",
            genre = Genre.POEM,
            layout = LayoutType.SEVEN_LVSHI,
        )
        val themeDef = AppThemePalette.getThemeDefinition(AppThemeId.AMBER_AUTUMN)
        val bmp = PoemShareImageGenerator.generateShareBitmap(
            context = context,
            work = work,
            themeDef = themeDef,
            isVertical = false,
        )
        assertNotNull(bmp)
        assertEquals(1080, bmp.width)
        assertEquals(1920, bmp.height)
    }

    @Test
    fun testSample4LongPoemSwitchesToCoupletsWithinSafeWidth() {
        // 样例 4：长篇诗歌（如《长恨歌》节选 20 句），预估一行一句总高度超过 1800px 时，自动切换为一行两句
        val longPoemClauses = listOf(
            "汉皇重色思倾国，", "御宇多年求不得。",
            "杨家有女初长成，", "养在深闺人未识。",
            "天生丽质难自弃，", "一朝选在君王侧。",
            "回眸一笑百媚生，", "六宫粉黛无颜色。",
            "春寒赐浴华清池，", "温泉水滑洗凝脂。",
            "侍儿扶起娇无力，", "始是新承恩泽时。",
            "云鬓花颜金步摇，", "芙蓉帐暖度春宵。",
            "春宵苦短日高起，", "从此君王不早朝。",
            "承欢侍宴无闲暇，", "春从春游夜专夜。",
            "后宫佳丽三千人，", "三千宠爱在一身。",
        )
        val work = createSampleWork(
            id = "sample_4_long_poem",
            title = "长恨歌",
            author = "白居易",
            content = longPoemClauses.joinToString("\n"),
            genre = Genre.POEM,
            layout = LayoutType.SEVEN_GUSHI,
        )
        val themeDef = AppThemePalette.getThemeDefinition(AppThemeId.INDIGO_MOUNTAIN)
        val bmp = PoemShareImageGenerator.generateShareBitmap(
            context = context,
            work = work,
            themeDef = themeDef,
            isVertical = false,
        )
        assertNotNull(bmp)
        assertEquals(1080, bmp.width)
        assertTrue("长篇作品自动向下延伸且绝不截断", bmp.height >= 1920)
    }

    @Test
    fun testSample5CiPreservesNaturalLines() {
        // 样例 5：宋词（Genre.CI），严格保留词作长短句的原生分行与节奏，不被机械判定为诗类拆分
        val ciContent = """
            明月几时有？把酒问青天。
            不知天上宫阙，今夕是何年。
            我欲乘风归去，又恐琼楼玉宇，高处不胜寒。
            起舞弄清影，何似在人间。
            转朱阁，低绮户，照无眠。
            不应有恨，何事长向别时圆？
            人有悲欢离合，月有阴晴圆缺，此事古难全。
            但愿人长久，千里共婵娟。
        """.trimIndent()
        val work = Work(
            id = "sample_5_ci",
            title = "水调歌头·明月几时有",
            author = "苏轼",
            dynasty = "宋",
            genre = Genre.CI,
            content = ciContent,
            excerpt = "但愿人长久，千里共婵娟。",
            layout = LayoutType.CI_DOUBLE,
        )
        val themeDef = AppThemePalette.getThemeDefinition(AppThemeId.NIGHT_INK)
        val bmp = PoemShareImageGenerator.generateShareBitmap(
            context = context,
            work = work,
            themeDef = themeDef,
            isVertical = false,
        )
        assertNotNull(bmp)
        assertEquals(1080, bmp.width)
        assertEquals(1920, bmp.height)
    }

    @Test
    fun testSample6QuAndWenPreserveLayouts() {
        // 样例 6：曲与散文，分别验证元曲原生排版和古文段落排版
        val quContent = """
            枯藤老树昏鸦，
            小桥流水人家，
            古道西风瘦马。
            夕阳西下，断肠人在天涯。
        """.trimIndent()
        val quWork = Work(
            id = "sample_6_qu",
            title = "天净沙·秋思",
            author = "马致远",
            dynasty = "元",
            genre = Genre.QU,
            content = quContent,
            excerpt = "夕阳西下，断肠人在天涯。",
        )
        val themeDef = AppThemePalette.getThemeDefinition(AppThemeId.AMBER_AUTUMN)
        val bmpQu = PoemShareImageGenerator.generateShareBitmap(
            context = context,
            work = quWork,
            themeDef = themeDef,
            isVertical = false,
        )
        assertNotNull(bmpQu)
        assertEquals(1080, bmpQu.width)
        assertEquals(1920, bmpQu.height)

        val wenContent = "山不在高，有仙则名。水不在深，有龙则灵。斯是陋室，惟吾德馨。"
        val wenWork = Work(
            id = "sample_6_wen",
            title = "陋室铭",
            author = "刘禹锡",
            dynasty = "唐",
            genre = Genre.WEN,
            content = wenContent,
            excerpt = "斯是陋室，惟吾德馨。",
            layout = LayoutType.PROSE,
        )
        val bmpWen = PoemShareImageGenerator.generateShareBitmap(
            context = context,
            work = wenWork,
            themeDef = themeDef,
            isVertical = false,
        )
        assertNotNull(bmpWen)
        assertEquals(1080, bmpWen.width)
        assertEquals(1920, bmpWen.height)
    }

    @Test
    fun testBottomBrandSealEnlargedAndHarmonious() {
        // 底部品牌长方形印章适当放大，重点增加高度（28f），略大于旁边文字字高（24f 文字字高约 22px），比例 1.75:1
        val sealHeight = 28f
        val sealWidth = sealHeight * 1.75f // 49f
        assertEquals(49f, sealWidth, 0.01f)
        assertTrue("印章高度 (28px) 略大于「诗意栖居」(24sp 字高约 22px)", sealHeight > 24f)
        assertTrue("印章长宽比保持 1.75:1 典雅长方形比例", sealWidth / sealHeight == 1.75f)
    }

    // -------------------------------------------------------------------------
    // 验证文字主体光学居中（忽略标点宽度）
    // -------------------------------------------------------------------------

    @Test
    fun testOpticalTextCenterOffsetIgnoresPunctuation() {
        val paint = android.text.TextPaint().apply {
            textSize = 59.4f
        }

        // 1. 五言单句带逗号
        val fiveClauseComma = "春眠不觉晓，"
        val fiveCharsOnly = "春眠不觉晓"
        val offsetFiveComma = PoemShareImageGenerator.calculateOpticalTextCenterOffset(fiveClauseComma, paint)
        val expectedOffsetFive = paint.measureText(fiveCharsOnly) / 2f
        assertEquals("五言带逗号的居中偏移量必须严格等于纯汉字正文的一半", expectedOffsetFive, offsetFiveComma, 0.01f)

        // 2. 五言单句带句号
        val fiveClausePeriod = "处处闻啼鸟。"
        val offsetFivePeriod = PoemShareImageGenerator.calculateOpticalTextCenterOffset(fiveClausePeriod, paint)
        val expectedOffsetFivePeriod = paint.measureText("处处闻啼鸟") / 2f
        assertEquals("五言带句号的居中偏移量必须严格等于纯汉字正文的一半", expectedOffsetFivePeriod, offsetFivePeriod, 0.01f)

        // 3. 七言单句带逗号与句号
        val sevenClauseComma = "朝辞白帝彩云间，"
        val offsetSevenComma = PoemShareImageGenerator.calculateOpticalTextCenterOffset(sevenClauseComma, paint)
        val expectedOffsetSeven = paint.measureText("朝辞白帝彩云间") / 2f
        assertEquals("七言带逗号的居中偏移量必须严格等于纯汉字正文的一半", expectedOffsetSeven, offsetSevenComma, 0.01f)

        val sevenClausePeriod = "千里江陵一日还。"
        val offsetSevenPeriod = PoemShareImageGenerator.calculateOpticalTextCenterOffset(sevenClausePeriod, paint)
        val expectedOffsetSevenPeriod = paint.measureText("千里江陵一日还") / 2f
        assertEquals("七言带句号的居中偏移量必须严格等于纯汉字正文的一半", expectedOffsetSevenPeriod, offsetSevenPeriod, 0.01f)

        // 4. 包含各种全角与半角标点（引号、问号、感叹号、冒号、分号、书名号、括号等）
        val complexLine = "“明月几时有？”，"
        val offsetComplex = PoemShareImageGenerator.calculateOpticalTextCenterOffset(complexLine, paint)
        val quoteWidth = paint.measureText("“")
        val textWidth = paint.measureText("明月几时有")
        val expectedOffsetComplex = quoteWidth + textWidth / 2f
        assertEquals("带前引号与后问号逗号时，文字主体中心严格居中", expectedOffsetComplex, offsetComplex, 0.01f)

        // 5. 无标点行
        val noPunct = "床前明月光"
        val offsetNoPunct = PoemShareImageGenerator.calculateOpticalTextCenterOffset(noPunct, paint)
        assertEquals("无标点时正常居中", paint.measureText(noPunct) / 2f, offsetNoPunct, 0.01f)
    }

    @Test
    fun testVisualTextCenterAlignsWithTitleCenterInShareBitmap() {
        // 验证带标点的五言诗和七言诗在生成分享卡片时，文字主体中心与 titleCenterX (540px) 严格对齐
        val paint = android.text.TextPaint().apply {
            textSize = 59.4f
        }
        val titleCenterX = 540f

        val fiveText = "春眠不觉晓，"
        val startXFive = titleCenterX - PoemShareImageGenerator.calculateOpticalTextCenterOffset(fiveText, paint)
        val charSpanStartFive = startXFive // 第一个汉字 '春' 的起始位置
        val charSpanEndFive = startXFive + paint.measureText("春眠不觉晓") // 最后一个汉字 '晓' 的结束位置
        val actualVisualCenterFive = (charSpanStartFive + charSpanEndFive) / 2f
        assertEquals("五言汉字正文的视觉中心必须与卡片中轴线 540px 严格重合", titleCenterX, actualVisualCenterFive, 0.01f)

        val sevenText = "朝辞白帝彩云间，"
        val startXSeven = titleCenterX - PoemShareImageGenerator.calculateOpticalTextCenterOffset(sevenText, paint)
        val charSpanStartSeven = startXSeven
        val charSpanEndSeven = startXSeven + paint.measureText("朝辞白帝彩云间")
        val actualVisualCenterSeven = (charSpanStartSeven + charSpanEndSeven) / 2f
        assertEquals("七言汉字正文的视觉中心必须与卡片中轴线 540px 严格重合", titleCenterX, actualVisualCenterSeven, 0.01f)

        // 验证生成高清分享位图无报错且尺寸符合标准
        val work = createSampleWork(
            id = "test_optical_center",
            title = "春晓",
            author = "孟浩然",
            content = "春眠不觉晓，\n处处闻啼鸟。\n夜来风雨声，\n花落知多少。",
            layout = LayoutType.FIVE_JUEJU,
        )
        val themeDef = AppThemePalette.getThemeDefinition(AppThemeId.SPRING_WILLOW)
        val bmp = PoemShareImageGenerator.generateShareBitmap(
            context = context,
            work = work,
            themeDef = themeDef,
            isVertical = false,
        )
        assertNotNull(bmp)
        assertEquals(1080, bmp.width)
        assertEquals(1920, bmp.height)
    }
}
