package com.shi.yun.ui.share

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.ui.graphics.toArgb
import com.shi.yun.common.log.AppLogger
import com.shi.yun.data.model.Genre
import com.shi.yun.data.model.LayoutType
import com.shi.yun.data.model.Work
import com.shi.yun.ui.detail.PoemTypography
import com.shi.yun.ui.theme.AppThemeDefinition
import com.shi.yun.ui.theme.PaperTextureCache
import com.shi.yun.ui.theme.ThemeBackgroundStyle
import com.shi.yun.ui.vertical.VerticalLayoutEngine
import com.shi.yun.ui.vertical.VerticalLayoutInput
import kotlin.math.max

/**
 * 诗云分享图片独立生成引擎 V1.2
 *
 * 核心规范：
 * 1. 采用纯 Kotlin 与 Android 原生 Graphics (Canvas / TextPaint / StaticLayout) 离线渲染；
 * 2. 输出超高清分享位图 (基准宽 1080px，基准高 1920px，统一 9:16 四季黄金比例)；
 * 3. 严格适配诗云十套主题色彩与纸张底色纹理（SolidWithTexture 与 ImagePattern）；
 *    - 四季主图采用 CenterCrop 智能等比缩放覆盖，绝不拉伸变形，绝不漏出白边；
 * 4. 详情页分享卡片采用固定画布宽度比例计算统一字号（以 1080px 为基准）：
 *    - 正文：画布宽度的 5.5%（约 59px，59.4px）；
 *    - 标题：正文的 120%（约 71px，71.28px）；
 *    - 作者：正文的 60%（约 35px，35.64px）；
 *    - 朝代：正文的 60%（约 35px，35.64px）；
 *    - 五言、七言、绝句、律诗、宋词统一以 59.4px 为正文基准；
 *    - 优先一行一句；若一行两句超出左右安全边距（820px），自动恢复为一行一句，绝不无故缩小或放大正文；
 * 5. 首页名句分享：
 *    - 严格以首页当前诗句实际字号（24sp 对应 1080px 像素约 65px）为基准，落款 39px（对应 14.4sp）；
 *    - 删除作者旁边的印章，保持古典雅致；
 * 6. 底部品牌印章落款：
 *    - 用朱红色长方形印章（左「诗」右「云」）替换原普通文字「诗云」，与「 · 诗意栖居」组合为统一居中品牌标识；
 *    - 全卡片唯一，绝不重复出现多余印章。
 */
object PoemShareImageGenerator {

    const val CANVAS_WIDTH = 1080f
    const val BASE_CANVAS_HEIGHT = 1920f
    private const val HORIZONTAL_PADDING = 90f
    private const val USABLE_WIDTH = CANVAS_WIDTH - (HORIZONTAL_PADDING * 2f) // 900f
    private const val SAFE_TEXT_WIDTH = USABLE_WIDTH - 80f // 820f (左右各 40px 安全留白)

    /**
     * 生成高清分享图片
     *
     * @param context 上下文
     * @param work 作品实体
     * @param themeDef 当前主题定义
     * @param isVertical 是否采用竖排排版
     * @param typeface 指定字体（若为 null 则使用 Typeface.SERIF 衬线字体保障中式雅韵）
     * @param isQuote 是否为首页名句推荐分享
     * @return 高清 Bitmap 实例
     */
    fun generateShareBitmap(
        context: Context,
        work: Work,
        themeDef: AppThemeDefinition,
        isVertical: Boolean = false,
        typeface: Typeface? = null,
        isQuote: Boolean = false,
    ): Bitmap {
        val startMs = System.currentTimeMillis()
        val activeTypeface = typeface ?: Typeface.SERIF

        val isProse = work.genre == Genre.WEN || work.layout == LayoutType.PROSE
        val actualIsQuote = isQuote || (!isProse && work.dynasty.isBlank() && work.content.split('\n').filter { it.isNotBlank() }.size <= 2)

        val bitmap = if (isVertical) {
            renderVerticalShareImage(context, work, themeDef, activeTypeface, actualIsQuote)
        } else {
            renderHorizontalShareImage(context, work, themeDef, activeTypeface, actualIsQuote)
        }

        val duration = System.currentTimeMillis() - startMs
        AppLogger.i("Share", "分享图片渲染完成: 标题=${work.title}, 排版=${if (isVertical) "竖排" else "横排"}, 尺寸=${bitmap.width}x${bitmap.height}, 耗时=${duration}ms")
        return bitmap
    }

    // =========================================================================
    // 1. 横排分享图片渲染实现
    // =========================================================================

    private fun renderHorizontalShareImage(
        context: Context,
        work: Work,
        themeDef: AppThemeDefinition,
        typeface: Typeface,
        isQuote: Boolean = false,
    ): Bitmap {
        val titleColor = themeDef.customTokens.titleText.toArgb()
        val authorColor = themeDef.customTokens.secondaryText.toArgb()
        val bodyColor = themeDef.customTokens.bodyText.toArgb()

        // 动态排版正文
        val isProse = work.genre == Genre.WEN || work.layout == LayoutType.PROSE
        val bodyPlan = planHorizontalBodyLayout(
            content = work.content,
            isProse = isProse,
            usableWidth = USABLE_WIDTH,
            typeface = typeface,
            bodyColor = bodyColor,
            isQuote = isQuote,
            genre = work.genre,
            layoutType = work.layout,
        )
        val bodyFontSize = bodyPlan.bodyPaint.textSize

        // 字号基准规则：
        // 首页名句分享（isQuote）：正文约 65px (对应首页 24sp)，标题/作者 39px (对应首页 14.4sp)
        // 详情页常规作品：以画布宽度 1080px 为基准：
        //   正文：画布宽度的 5.5% (约 59px)
        //   标题：正文的 120% (约 71px)
        //   作者：正文的 60% (约 35px)
        //   朝代：正文的 60% (约 35px)
        val titleFontSize = if (isQuote) 39f else (bodyFontSize * 1.20f)
        val authorFontSize = if (isQuote) 39f else (bodyFontSize * 0.60f)

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = Typeface.create(typeface, Typeface.BOLD)
            this.textSize = titleFontSize
            this.color = titleColor
            this.textAlign = Paint.Align.CENTER
        }

        val authorPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            this.textSize = authorFontSize
            this.color = authorColor
            this.textAlign = Paint.Align.CENTER
        }

        val rawAuthor = work.author.trim()
        val hasAuthor = rawAuthor.isNotEmpty() && rawAuthor != "null" && rawAuthor != "佚名"
        val dynastyStr = work.dynasty.trim().let { if (it.isNotEmpty()) "〔$it〕" else "" }
        val authorDynastyDisplay = when {
            isQuote -> if (hasAuthor) rawAuthor else ""
            dynastyStr.isNotEmpty() && hasAuthor -> "$dynastyStr$rawAuthor"
            hasAuthor -> rawAuthor
            dynastyStr.isNotEmpty() -> dynastyStr
            else -> ""
        }
        val hasAuthorInfo = authorDynastyDisplay.isNotEmpty()

        // 测量标题高度
        val titleLines = wrapTextIntoLines(work.title, titlePaint, USABLE_WIDTH)
        val titleLineHeight = titlePaint.fontSpacing * 1.25f
        val titleTotalHeight = titleLines.size * titleLineHeight

        // 测量作者与朝代高度
        val authorHeight = if (hasAuthorInfo) authorPaint.fontSpacing * 1.2f else 0f

        // 底部品牌落款高度
        val footerHeight = 160f
        val contentSpacingTop = 60f
        val contentSpacingBottom = 60f

        val calculatedHeight = HORIZONTAL_PADDING + titleTotalHeight +
                (if (hasAuthorInfo) 20f + authorHeight else 0f) +
                contentSpacingTop + bodyPlan.totalHeight + contentSpacingBottom + footerHeight

        // 四季主图黄金长方形保底高度 (1920px)，长篇作品自然无限向下延伸绝不裁切
        val finalCanvasHeight = max(BASE_CANVAS_HEIGHT, calculatedHeight)
        val isShortOrMedium = finalCanvasHeight > calculatedHeight

        val bitmap = Bitmap.createBitmap(CANVAS_WIDTH.toInt(), finalCanvasHeight.toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // 绘制主题背景（CenterCrop 智能铺满无白边）
        drawThemeBackground(canvas, CANVAS_WIDTH, finalCanvasHeight, themeDef, context)

        // 若为诗作短篇，计算垂直居中偏移，保持上下呼吸留白
        val verticalOffset = if (isShortOrMedium) {
            (finalCanvasHeight - calculatedHeight) * 0.40f
        } else {
            0f
        }

        var currentY = HORIZONTAL_PADDING + verticalOffset

        // 1. 绘制标题（支持超长标题自适应换行，居中排版）
        val titleCenterX = CANVAS_WIDTH / 2f
        for (line in titleLines) {
            currentY += titleLineHeight
            canvas.drawText(line, titleCenterX, currentY - (titlePaint.fontMetrics.descent * 0.5f), titlePaint)
        }

        // 2. 绘制作者与朝代（删除作者旁边的重复印章，保持纯净作者信息）
        if (hasAuthorInfo) {
            currentY += 22f + authorHeight
            val authorY = currentY - authorPaint.fontMetrics.descent
            canvas.drawText(authorDynastyDisplay, titleCenterX, authorY, authorPaint)
        }

        // 装饰分隔微痕
        currentY += 34f
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = authorColor
            alpha = 40
            strokeWidth = 1.2f
        }
        val dividerHalfWidth = 50f
        canvas.drawLine(titleCenterX - dividerHalfWidth, currentY, titleCenterX + dividerHalfWidth, currentY, linePaint)

        currentY += contentSpacingTop - 34f

        // 3. 绘制正文（统一基准字号，安全边界内居中排布）
        if (isProse) {
            val estimatedCharsPerLine = (USABLE_WIDTH / bodyPlan.bodyPaint.textSize).toInt().coerceAtLeast(10)
            val fallbackLineHeight = bodyPlan.bodyPaint.textSize * 1.75f

            for (paragraphLayout in bodyPlan.paragraphs) {
                canvas.save()
                canvas.translate(HORIZONTAL_PADDING, currentY)
                paragraphLayout.draw(canvas)
                canvas.restore()
                val textLength = paragraphLayout.text.length
                val estLines = (textLength + estimatedCharsPerLine - 1) / estimatedCharsPerLine
                val pHeight = max(paragraphLayout.height.toFloat(), estLines * fallbackLineHeight)
                currentY += pHeight + 36f
            }
        } else {
            val bodyPaint = bodyPlan.bodyPaint
            bodyPaint.textAlign = Paint.Align.LEFT
            val verseLineHeight = bodyPlan.lineHeight

            for (item in bodyPlan.verseItems) {
                when (item) {
                    is VerseRenderItem.Line -> {
                        // 忽略标点符号所占宽度，以汉字文字主体的实际视觉中心严格对齐卡片与上方标题中线
                        val textStartX = titleCenterX - calculateOpticalTextCenterOffset(item.text, bodyPaint)
                        canvas.drawText(item.text, textStartX, currentY + verseLineHeight * 0.78f, bodyPaint)
                        currentY += verseLineHeight
                    }
                    is VerseRenderItem.CoupletGap -> {
                        currentY += item.gapPx
                    }
                }
            }
        }

        // 4. 绘制底部品牌标识（用朱红长方形印章替换普通文字「诗云」，与「 · 诗意栖居」组合为统一印章标识）
        drawFooterBrand(canvas, CANVAS_WIDTH, finalCanvasHeight - 70f, themeDef, typeface)

        return bitmap
    }

    // =========================================================================
    // 2. 竖排分享图片渲染实现
    // =========================================================================

    private fun renderVerticalShareImage(
        context: Context,
        work: Work,
        themeDef: AppThemeDefinition,
        typeface: Typeface,
        isQuote: Boolean = false,
    ): Bitmap {
        val titleColor = themeDef.customTokens.titleText.toArgb()
        val authorColor = themeDef.customTokens.secondaryText.toArgb()

        val rawClauses = work.content.split('\n')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .ifEmpty { listOf(work.content.trim()) }

        val rawAuthor = work.author.trim()
        val hasAuthor = rawAuthor.isNotEmpty() && rawAuthor != "null" && rawAuthor != "佚名"
        val dynastyStr = work.dynasty.trim().let { if (it.isNotEmpty()) "〔$it〕" else "" }
        val cleanTitle = work.title.trim().removePrefix("《").removeSuffix("》").trim()
        val cleanAuthor = when {
            isQuote -> if (hasAuthor) rawAuthor else ""
            hasAuthor && dynastyStr.isNotEmpty() -> "$dynastyStr$rawAuthor"
            hasAuthor -> rawAuthor
            dynastyStr.isNotEmpty() -> dynastyStr
            else -> ""
        }

        val maxCharsInColumn = rawClauses.maxOfOrNull { it.length } ?: 7

        // 竖排字号规则：
        // 首页名句分享（isQuote）：正文约 65px (对应首页 24sp)，出处 39px (对应首页 14.4sp)
        // 详情页竖排：正文固定为画布宽度的 5.5% (59.4px，约 59px)，出处为正文的 60% (35.64px，约 35px)
        val (baseFontSize, columnSpacing, attrFontSize) = if (isQuote) {
            Triple(65f, 76f, 39f)
        } else {
            Triple(CANVAS_WIDTH * 0.055f, 68f, CANVAS_WIDTH * 0.055f * 0.60f)
        }

        val lineSpacing = 13f
        val charHeight = baseFontSize * 1.15f

        val paddingTop = if (isQuote) 260f else 140f
        val paddingBottom = if (isQuote) 260f else 160f
        val paddingRight = if (isQuote) 140f else 100f
        val paddingLeft = if (isQuote) 140f else 100f

        val estimatedColHeight = maxCharsInColumn * charHeight + (maxCharsInColumn - 1) * lineSpacing
        val totalVerticalHeight = if (isQuote) {
            BASE_CANVAS_HEIGHT
        } else {
            max(BASE_CANVAS_HEIGHT, estimatedColHeight + paddingTop + paddingBottom)
        }

        val columnCount = rawClauses.size + 1
        val estimatedTotalWidth = paddingLeft + paddingRight + (columnCount * baseFontSize) + ((columnCount - 1) * columnSpacing)
        val finalCanvasWidth = if (isQuote) {
            CANVAS_WIDTH
        } else {
            max(CANVAS_WIDTH, estimatedTotalWidth)
        }

        val layoutInput = VerticalLayoutInput(
            clauses = rawClauses,
            attributionTitle = cleanTitle,
            attributionAuthor = cleanAuthor,
            availableWidth = finalCanvasWidth,
            availableHeight = totalVerticalHeight,
            baseFontSizePx = baseFontSize,
            attributionFontSizePx = attrFontSize,
            columnSpacingPx = columnSpacing,
            lineSpacingPx = lineSpacing,
            attrLineSpacingPx = 4f,
            attrTitleAuthorGapPx = 16f,
            paddingTopPx = paddingTop,
            paddingRightPx = paddingRight,
            paddingLeftPx = paddingLeft,
            paddingBottomPx = paddingBottom,
            filterPunctuation = isQuote,
            typeface = typeface,
            includeSeal = false, // 删除作者旁边的重复印章
        )

        val layoutResult = VerticalLayoutEngine.layout(layoutInput)

        val bitmap = Bitmap.createBitmap(finalCanvasWidth.toInt(), totalVerticalHeight.toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        drawThemeBackground(canvas, finalCanvasWidth, totalVerticalHeight, themeDef, context)

        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            this.textAlign = Paint.Align.CENTER
        }

        for (col in layoutResult.columns) {
            for (glyph in col.glyphs) {
                textPaint.textSize = glyph.fontSizePx
                textPaint.color = if (glyph.isAttribution) authorColor else titleColor

                if (glyph.rotationDegrees != 0f) {
                    canvas.save()
                    canvas.rotate(glyph.rotationDegrees, glyph.x, glyph.y)
                    canvas.drawText(glyph.char.toString(), glyph.x, glyph.y, textPaint)
                    canvas.restore()
                } else {
                    canvas.drawText(glyph.char.toString(), glyph.x, glyph.y, textPaint)
                }
            }
        }

        // 底部绘制品牌水印印章组合落款（唯一品牌印章）
        drawFooterBrand(canvas, finalCanvasWidth, totalVerticalHeight - 70f, themeDef, typeface)

        return bitmap
    }

    // =========================================================================
    // 3. 背景与纹理渲染（全十套古风主题通用比例，无白边、无拉伸变形）
    // =========================================================================

    private fun drawThemeBackground(
        canvas: Canvas,
        width: Float,
        height: Float,
        themeDef: AppThemeDefinition,
        context: Context,
    ) {
        when (val bgStyle = themeDef.customTokens.backgroundStyle) {
            is ThemeBackgroundStyle.SolidWithTexture -> {
                val solidColor = bgStyle.solidColor
                canvas.drawColor(solidColor.toArgb())

                try {
                    val textureBitmap = PaperTextureCache.getTextureBitmap(context, bgStyle.textureResId)
                    val textureAlpha = bgStyle.textureAlpha

                    val scale = 2f * textureAlpha
                    val rOffset = (solidColor.red - textureAlpha) * 255f
                    val gOffset = (solidColor.green - textureAlpha) * 255f
                    val bOffset = (solidColor.blue - textureAlpha) * 255f

                    val colorMatrix = ColorMatrix(
                        floatArrayOf(
                            scale, 0f, 0f, 0f, rOffset,
                            0f, scale, 0f, 0f, gOffset,
                            0f, 0f, scale, 0f, bOffset,
                            0f, 0f, 0f, 1f, 0f,
                        )
                    )

                    val textureShader = BitmapShader(textureBitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = textureShader
                        this.colorFilter = ColorMatrixColorFilter(colorMatrix)
                    }
                    canvas.drawRect(0f, 0f, width, height, paint)
                } catch (e: Exception) {
                    AppLogger.w("Share", "纸张纹理渲染降级为纯色: ${e.message}")
                }
            }

            is ThemeBackgroundStyle.ImagePattern -> {
                canvas.drawColor(bgStyle.fallbackBaseColor.toArgb())

                try {
                    val options = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
                    val patternBitmap = BitmapFactory.decodeResource(context.resources, bgStyle.drawableResId, options)
                    if (patternBitmap != null) {
                        val scale = max(width / patternBitmap.width.toFloat(), height / patternBitmap.height.toFloat())
                        val scaledW = patternBitmap.width * scale
                        val scaledH = patternBitmap.height * scale
                        val dx = (width - scaledW) / 2f
                        val dy = (height - scaledH) / 2f
                        val dstRect = RectF(dx, dy, dx + scaledW, dy + scaledH)

                        val patternPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            alpha = (bgStyle.alpha * 255).toInt()
                        }
                        canvas.drawBitmap(patternBitmap, null, dstRect, patternPaint)

                        if (bgStyle.scrimAlpha > 0f) {
                            val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = bgStyle.scrimColor.toArgb()
                                alpha = (bgStyle.scrimAlpha * 255).toInt()
                            }
                            canvas.drawRect(0f, 0f, width, height, scrimPaint)
                        }
                    }
                } catch (e: Exception) {
                    AppLogger.w("Share", "四季插画背景渲染降级: ${e.message}")
                }
            }

            is ThemeBackgroundStyle.Gradient -> {
                canvas.drawColor(bgStyle.topColor.toArgb())
            }
        }
    }

    // =========================================================================
    // 4. 底部品牌印章水印（用朱红印章替换文字「诗云」，形成【诗云印章 · 诗意栖居】）
    // =========================================================================

    private fun drawFooterBrand(
        canvas: Canvas,
        width: Float,
        baselineY: Float,
        themeDef: AppThemeDefinition,
        typeface: Typeface,
    ) {
        val centerX = width / 2f
        val brandColor = themeDef.customTokens.secondaryText.toArgb()

        val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            this.textSize = 24f
            this.color = brandColor
            this.alpha = 130
            this.textAlign = Paint.Align.LEFT
        }

        // 用朱红色长方形印章替换普通文字「诗云」，与「 · 诗意栖居」组合为统一的底部品牌落款
        val sloganText = " · 诗意栖居"
        val sloganWidth = brandPaint.measureText(sloganText)

        // 底部品牌印章适当放大，重点增加高度（由 22f 调整为 28f），高度略大于「诗意栖居」(24f 字号字高约 22px)，视觉更协调
        val sealHeight = 28f
        val sealWidth = 49f // 28f * 1.75f = 49f
        val sealGap = 10f

        val totalWidth = sealWidth + sealGap + sloganWidth
        val startX = centerX - (totalWidth / 2f)

        val fontMetrics = brandPaint.fontMetrics
        val textHeight = fontMetrics.descent - fontMetrics.ascent
        val textCenterY = baselineY + fontMetrics.ascent + (textHeight / 2f)
        val sealY = textCenterY - (sealHeight / 2f)

        // 1. 绘制替换文字的朱红色长方形印章（左诗右云，小巧精致，比例协调）
        com.shi.yun.ui.seal.ShiYunSealHelper.drawSeal(
            canvas = canvas,
            x = startX,
            y = sealY,
            width = sealWidth,
            height = sealHeight,
            orientation = com.shi.yun.ui.seal.ShiYunSealHelper.SealOrientation.HORIZONTAL,
            typeface = typeface,
        )

        // 2. 绘制品牌标语文字「 · 诗意栖居」
        val textX = startX + sealWidth + sealGap
        canvas.drawText(sloganText, textX, baselineY, brandPaint)
    }

    // =========================================================================
    // 5. 辅助排版与测量工具
    // =========================================================================

    /**
     * 判断字符是否属于标点符号或空白分隔符
     * 涵盖全角中文标点、半角英文标点及所有 Unicode 标点分类
     */
    internal fun isPunctuationChar(c: Char): Boolean {
        return when (c) {
            // 中文全角标点
            '，', '。', '！', '？', '；', '：', '、',
            '“', '”', '‘', '’', '「', '」', '『', '』',
            '（', '）', '〔', '〕', '【', '】', '《', '》', '〈', '〉', '［', '］',
            '—', '…', '～', '·',
            // 英文半角标点及符号
            ',', '.', '!', '?', ';', ':', '\'', '"',
            '(', ')', '[', ']', '{', '}', '<', '>',
            '-', '/', '\\', '~', '@', '#', '$', '%', '^', '&', '*', '_', '+' -> true
            else -> Character.isWhitespace(c) || Character.getType(c).let { type ->
                type == Character.CONNECTOR_PUNCTUATION.toInt() ||
                type == Character.DASH_PUNCTUATION.toInt() ||
                type == Character.START_PUNCTUATION.toInt() ||
                type == Character.END_PUNCTUATION.toInt() ||
                type == Character.INITIAL_QUOTE_PUNCTUATION.toInt() ||
                type == Character.FINAL_QUOTE_PUNCTUATION.toInt() ||
                type == Character.OTHER_PUNCTUATION.toInt()
            }
        }
    }

    /**
     * 计算文字主体视觉中心相对于文本起始位置的水平偏移量
     *
     * 核心规则：
     * 忽略行首与行末标点符号所占宽度，仅以实际汉字正文（首个非标点字符到最后一个非标点字符）为居中基准，
     * 使文字主体的视觉中心严格对齐卡片与上方标题的中轴线。
     */
    internal fun calculateOpticalTextCenterOffset(text: String, paint: TextPaint): Float {
        if (text.isEmpty()) return 0f

        var firstCharIndex = -1
        var lastCharIndex = -1

        for (i in text.indices) {
            if (!isPunctuationChar(text[i])) {
                firstCharIndex = i
                break
            }
        }

        for (i in text.indices.reversed()) {
            if (!isPunctuationChar(text[i])) {
                lastCharIndex = i
                break
            }
        }

        // 若整行无非标点字符，则退化为常规整行中心
        if (firstCharIndex == -1 || lastCharIndex == -1) {
            return paint.measureText(text) / 2f
        }

        val firstCharOffset = if (firstCharIndex > 0) {
            paint.measureText(text.substring(0, firstCharIndex))
        } else {
            0f
        }

        val lastCharEndOffset = paint.measureText(text.substring(0, lastCharIndex + 1))

        return (firstCharOffset + lastCharEndOffset) / 2f
    }

    private fun wrapTextIntoLines(text: String, paint: TextPaint, maxWidth: Float): List<String> {
        val trimmed = text.trim()
        if (paint.measureText(trimmed) <= maxWidth) {
            return listOf(trimmed)
        }

        val lines = mutableListOf<String>()
        var current = ""
        for (char in trimmed) {
            val candidate = current + char
            if (paint.measureText(candidate) <= maxWidth) {
                current = candidate
            } else {
                if (current.isNotEmpty()) lines.add(current)
                current = char.toString()
            }
        }
        if (current.isNotEmpty()) lines.add(current)
        return lines
    }

    private sealed interface VerseRenderItem {
        data class Line(val text: String) : VerseRenderItem
        data class CoupletGap(val gapPx: Float) : VerseRenderItem
    }

    private data class HorizontalBodyPlan(
        val bodyPaint: TextPaint,
        val lineHeight: Float,
        val totalHeight: Float,
        val paragraphs: List<StaticLayout> = emptyList(),
        val verseItems: List<VerseRenderItem> = emptyList(),
    )

    /**
     * 动态计算横排正文排版方案
     *
     * 核心准则：
     * - 详情页常规诗词：严格以画布宽度的 5.5% 为固定基准字号 (1080 * 0.055 = 59.4px，约 59px)；
     * - 诗类作品（Genre.POEM）：
     *   1. 默认规则：一行一句。如五言绝句《春晓》4句必须排为4行（而不是2行）；
     *   2. 超长特例（正文过长时改为一行两句）：在基准字号（59.4px）下计算“一行一句”排版的预估总高度。
     *      如果预估高度超过可用宽度的2倍（usableWidth * 2f = 1800px），且分句数为偶数>=14句，
     *      允许自动切换为一行两句（例如《长恨歌》等长篇古诗）；
     *   3. 一行两句必须保证不超过水平安全边界（SAFE_TEXT_WIDTH = 820px），绝不能溢出或截断；
     * - 词曲作品（Genre.CI, Genre.QU）：严格保留原生分行与韵律，不进行单句机械切分；
     * - 首页名句分享 (isQuote)：以首页实际诗句字号 24sp (对应画布约 65px) 为基准；
     * - 散文古文（Genre.WEN）：首行缩进两全角空格，画布高度无限自适应延伸。
     */
    private fun planHorizontalBodyLayout(
        content: String,
        isProse: Boolean,
        usableWidth: Float,
        typeface: Typeface,
        bodyColor: Int,
        isQuote: Boolean = false,
        genre: Genre? = null,
        layoutType: LayoutType? = null,
    ): HorizontalBodyPlan {
        if (isProse) {
            val rawParagraphs = if (content.contains("\n\n")) {
                content.split("\n\n").map { it.trim() }.filter { it.isNotEmpty() }
            } else {
                content.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
            }

            val totalChars = content.length
            val fontSize = when {
                totalChars < 200 -> 42f
                totalChars < 500 -> 39f
                else -> 36f
            }

            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                this.typeface = typeface
                this.textSize = fontSize
                this.color = bodyColor
            }

            val layouts = rawParagraphs.map { para ->
                val indentedText = "　　$para" // 全角空格首行缩进
                createStaticLayout(indentedText, bodyPaint, usableWidth.toInt())
            }

            val estimatedCharsPerLine = (usableWidth / fontSize).toInt().coerceAtLeast(10)
            val fallbackLineHeight = fontSize * 1.75f
            var calculatedHeight = 0f
            for ((index, para) in rawParagraphs.withIndex()) {
                val layout = layouts[index]
                val estLines = (para.length + 2 + estimatedCharsPerLine - 1) / estimatedCharsPerLine
                val pHeight = max(layout.height.toFloat(), estLines * fallbackLineHeight)
                calculatedHeight += pHeight
            }

            val totalHeight = calculatedHeight + ((layouts.size - 1).coerceAtLeast(0) * 36f)
            return HorizontalBodyPlan(
                bodyPaint = bodyPaint,
                lineHeight = fallbackLineHeight,
                totalHeight = totalHeight,
                paragraphs = layouts,
            )
        }

        val rawLines = content.split("\n").map { it.trim() }.filter { it.isNotEmpty() }

        // 1. 首页名句分享 (isQuote = true)
        // 严格以首页当前诗句实际字号 (24sp) 换算为 1080px 画布像素 (约 65px) 为基准
        if (isQuote) {
            val quoteFontSize = 65f
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                this.typeface = typeface
                this.textSize = quoteFontSize
                this.color = bodyColor
            }
            val lineHeight = quoteFontSize * 1.65f
            val items = mutableListOf<VerseRenderItem>()
            for (i in rawLines.indices) {
                items.add(VerseRenderItem.Line(rawLines[i]))
                if (i == 0 && rawLines.size > 1) {
                    items.add(VerseRenderItem.CoupletGap(36f))
                }
            }
            val totalH = rawLines.size * lineHeight + (if (rawLines.size > 1) 36f else 0f)
            return HorizontalBodyPlan(
                bodyPaint = bodyPaint,
                lineHeight = lineHeight,
                totalHeight = totalH,
                verseItems = items,
            )
        }

        // 2. 详情页分享卡片及所有常规作品基准参数：
        // 严格以画布宽度的 5.5% 为固定基准字号 (1080 * 0.055 = 59.4px，约 59px)
        val baseVerseFontSize = CANVAS_WIDTH * 0.055f // 59.4f
        val safeTextWidth = SAFE_TEXT_WIDTH // 820f (左右各 40px 安全呼吸边距)
        val heightThreshold = usableWidth * 2f // 1800f

        val testPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            this.textSize = baseVerseFontSize
        }

        val isPoem = genre == Genre.POEM || layoutType in setOf(
            LayoutType.FIVE_GUSHI, LayoutType.SEVEN_GUSHI,
            LayoutType.FIVE_LVSHI, LayoutType.SEVEN_LVSHI,
            LayoutType.FIVE_JUEJU, LayoutType.SEVEN_JUEJU,
        )

        val effectiveLines: List<String>
        val coupletGapToUse: Float

        if (isPoem) {
            // 诗类作品：默认一行一句（例如《春晓》4 句必须排为 4 行）
            val singleClauses = rawLines.flatMap { line ->
                PoemTypography.splitIntoClauses(line).ifEmpty { listOf(line) }
            }

            // 在基准字号 (59.4px) 下计算一行一句预估高度
            val singleLineHeight = baseVerseFontSize * 1.70f
            val singleCoupletGap = when {
                singleClauses.size == 4 -> 32f
                singleClauses.size == 8 -> 20f
                else -> 0f
            }
            val singleCoupletGapsHeight = if (singleCoupletGap > 0f) {
                ((singleClauses.size / 2) - 1).coerceAtLeast(0) * singleCoupletGap
            } else {
                0f
            }
            val estimatedSingleClauseHeight = singleClauses.size * singleLineHeight + singleCoupletGapsHeight

            // 超长特例：若一行一句预估高度超过 2 倍可用宽度 (1800px)，且分句为偶数>=14句，切换为一行两句（如《长恨歌》）
            val shouldUseCouplets = estimatedSingleClauseHeight > heightThreshold &&
                    singleClauses.size >= 14 &&
                    singleClauses.size % 2 == 0

            if (shouldUseCouplets) {
                effectiveLines = singleClauses.chunked(2) { it.joinToString("") }
                coupletGapToUse = 0f
            } else {
                effectiveLines = singleClauses
                coupletGapToUse = singleCoupletGap
            }
        } else {
            // 非诗类（词、曲等）：保留原生换行，不得机械分句或合并
            effectiveLines = rawLines
            coupletGapToUse = 0f
        }

        // 3. 安全宽度校验与统一字号确定：保证不超过安全边界 (820px)，绝不溢出或截断
        val maxMeasuredWidth = effectiveLines.maxOfOrNull { testPaint.measureText(it) } ?: 0f
        val actualFontSize = if (maxMeasuredWidth > safeTextWidth && safeTextWidth > 0f) {
            (baseVerseFontSize * (safeTextWidth / maxMeasuredWidth)).coerceAtLeast(36f)
        } else {
            baseVerseFontSize
        }

        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            this.textSize = actualFontSize
            this.color = bodyColor
        }
        val lineHeight = actualFontSize * 1.70f

        val items = mutableListOf<VerseRenderItem>()
        var extraGapsHeight = 0f
        for (i in effectiveLines.indices) {
            items.add(VerseRenderItem.Line(effectiveLines[i]))
            if (coupletGapToUse > 0f && i % 2 == 1 && i < effectiveLines.size - 1) {
                items.add(VerseRenderItem.CoupletGap(coupletGapToUse))
                extraGapsHeight += coupletGapToUse
            }
        }

        val totalH = effectiveLines.size * lineHeight + extraGapsHeight
        return HorizontalBodyPlan(
            bodyPaint = bodyPaint,
            lineHeight = lineHeight,
            totalHeight = totalH,
            verseItems = items,
        )
    }

    @Suppress("DEPRECATION")
    private fun createStaticLayout(text: CharSequence, paint: TextPaint, width: Int): StaticLayout {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(0f, 1.75f)
                .setIncludePad(false)
                .build()
        } else {
            StaticLayout(text, paint, width, Layout.Alignment.ALIGN_NORMAL, 1.75f, 0f, false)
        }
    }
}
