package com.shi.yun.ui.seal

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import java.util.concurrent.ConcurrentHashMap

/**
 * 诗云传统朱红方印绘制与缓存工具
 *
 * 核心章法规范：
 * 1. 采用中国传统小型朱红方印风格，精选深沉庄重的沉稳朱砂色（0xFFA82828）；
 * 2. 内部呈现实体「诗云」两字，右诗左云，严格遵循千年古典两字方印正统章法；
 * 3. 采用微圆角金石质感方形边框与内嵌阴刻微倒角槽线，古朴雅致，杜绝繁复修饰；
 * 4. 统一负责首页 Canvas、桌面小组件 RemoteViews 及分享画卷的印章渲染，保证全局视觉统一。
 */
object ShiYunSealHelper {

    // 传统八宝朱砂红（深沉庄重、温润沉静、不鲜艳刺目）
    const val SEAL_RED_COLOR: Int = 0xFFA82828.toInt()

    // 象牙暖白/宣纸白字色
    const val SEAL_TEXT_COLOR: Int = 0xFFFAF7F0.toInt()

    // 阴刻微倒角暗调（营造金石篆刻雕痕立体感）
    const val SEAL_INNER_BORDER_COLOR: Int = 0xFF8B1E1E.toInt()

    private val bitmapCache = ConcurrentHashMap<Int, Bitmap>()

    /**
     * 印章内部汉字排列方向
     */
    enum class SealOrientation {
        VERTICAL,      // 竖排：上「诗」下「云」（适合首页竖排卡片，与自上而下阅读视线自然顺应）
        HORIZONTAL,    // 横排从左向右：左「诗」右「云」（适合桌面小组件及横排落款）
    }

    /**
     * 根据基准尺寸和排布方向计算协调的长方形印章宽高（约 1.75:1 经典长印比例）
     */
    fun calculateSealDimensions(
        referenceSize: Float,
        orientation: SealOrientation,
    ): Pair<Float, Float> {
        return when (orientation) {
            SealOrientation.VERTICAL -> {
                val width = referenceSize
                val height = referenceSize * 1.75f
                Pair(width, height)
            }
            SealOrientation.HORIZONTAL -> {
                val height = referenceSize
                val width = referenceSize * 1.75f
                Pair(width, height)
            }
        }
    }

    /**
     * 在任意 Canvas 目标区域绘制诗云朱红长方形印章（精确宽高重载）
     *
     * @param canvas 目标 Canvas
     * @param x 印章左上角 X 坐标
     * @param y 印章左上角 Y 坐标
     * @param width 印章宽度
     * @param height 印章高度
     * @param orientation 印章文字排布方向（VERTICAL: 上诗下云，HORIZONTAL: 右诗左云）
     * @param typeface 字体（默认 Typeface.SERIF 呈现传统金石书卷风骨）
     */
    fun drawSeal(
        canvas: Canvas,
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        orientation: SealOrientation = SealOrientation.VERTICAL,
        typeface: Typeface? = Typeface.SERIF,
    ) {
        if (width <= 0f || height <= 0f) return

        val redPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = SEAL_RED_COLOR
            style = Paint.Style.FILL
        }

        val minSide = minOf(width, height)
        val cornerRadius = minSide * 0.14f
        val sealRect = RectF(x, y, x + width, y + height)

        // 1. 绘制朱红印身（微圆角长方形，金石切面温润古朴）
        canvas.drawRoundRect(sealRect, cornerRadius, cornerRadius, redPaint)

        // 2. 绘制内嵌极细雕刻暗槽（增添手工篆刻立体质感）
        val innerMargin = minSide * 0.065f
        val innerRect = RectF(
            x + innerMargin,
            y + innerMargin,
            x + width - innerMargin,
            y + height - innerMargin,
        )
        val innerStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = SEAL_INNER_BORDER_COLOR
            style = Paint.Style.STROKE
            strokeWidth = maxOf(1f, minSide * 0.035f)
        }
        canvas.drawRoundRect(innerRect, cornerRadius * 0.75f, cornerRadius * 0.75f, innerStrokePaint)

        // 3. 计算文字字号与排布，四周留白均匀，内部文字居中
        val charSize = when (orientation) {
            SealOrientation.VERTICAL -> minOf(width * 0.68f, (height - innerMargin * 4f) / 2.2f)
            SealOrientation.HORIZONTAL -> minOf(height * 0.68f, (width - innerMargin * 4f) / 2.2f)
        }

        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = SEAL_TEXT_COLOR
            this.typeface = typeface ?: Typeface.SERIF
            isFakeBoldText = true
            textSize = charSize
            textAlign = Paint.Align.CENTER
        }

        val fontMetrics = textPaint.fontMetrics
        val textHeight = fontMetrics.descent - fontMetrics.ascent
        val baselineOffset = (textHeight / 2f) - fontMetrics.descent

        val centerX = x + (width / 2f)
        val centerY = y + (height / 2f)

        when (orientation) {
            SealOrientation.VERTICAL -> {
                // 首页竖排印章：上「诗」下「云」，文字垂直居中排布，上下留白均匀
                val topCenterY = y + (height * 0.285f)
                val bottomCenterY = y + (height * 0.715f)
                canvas.drawText("诗", centerX, topCenterY + baselineOffset, textPaint)
                canvas.drawText("云", centerX, bottomCenterY + baselineOffset, textPaint)
            }
            SealOrientation.HORIZONTAL -> {
                // 桌面小组件等：左「诗」右「云」，从左向右横排，左右留白均匀
                val baselineY = centerY + baselineOffset
                val shiCenterX = x + (width * 0.285f)
                val yunCenterX = x + (width * 0.715f)
                canvas.drawText("诗", shiCenterX, baselineY, textPaint)
                canvas.drawText("云", yunCenterX, baselineY, textPaint)
            }
        }
    }

    /**
     * 在任意 Canvas 目标区域绘制诗云朱红印章（重载兼容 Typeface 作为第五参数的调用）
     */
    fun drawSeal(
        canvas: Canvas,
        x: Float,
        y: Float,
        size: Float,
        typeface: Typeface?,
    ) = drawSeal(canvas, x, y, size, SealOrientation.VERTICAL, typeface)

    /**
     * 在任意 Canvas 目标区域绘制诗云朱红印章（单尺寸参数兼容入口，自动换算为长方形）
     *
     * @param canvas 目标 Canvas
     * @param x 印章左上角 X 坐标
     * @param y 印章左上角 Y 坐标
     * @param size 印章基准尺寸（根据 orientation 自动扩展为长方形）
     * @param orientation 印章文字排布方向（默认 VERTICAL 上诗下云）
     * @param typeface 字体（默认 Typeface.SERIF 呈现传统金石书卷风骨）
     */
    fun drawSeal(
        canvas: Canvas,
        x: Float,
        y: Float,
        size: Float,
        orientation: SealOrientation = SealOrientation.VERTICAL,
        typeface: Typeface? = Typeface.SERIF,
    ) {
        val (w, h) = calculateSealDimensions(size, orientation)
        drawSeal(canvas, x, y, w, h, orientation, typeface)
    }

    /**
     * 生成指定精确像素尺寸的长方形印章 Bitmap（常用于 RemoteViews 或相册导出）
     */
    fun createSealBitmap(
        widthPx: Int,
        heightPx: Int,
        orientation: SealOrientation = SealOrientation.VERTICAL,
        typeface: Typeface? = Typeface.SERIF,
    ): Bitmap {
        val w = maxOf(widthPx, 16)
        val h = maxOf(heightPx, 16)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawSeal(canvas, 0f, 0f, w.toFloat(), h.toFloat(), orientation, typeface)
        return bitmap
    }

    /**
     * 生成指定像素尺寸的印章 Bitmap（单尺寸兼容，自动换算为长方形）
     */
    fun createSealBitmap(
        sizePx: Int,
        orientation: SealOrientation = SealOrientation.VERTICAL,
        typeface: Typeface? = Typeface.SERIF,
    ): Bitmap {
        val (w, h) = calculateSealDimensions(sizePx.toFloat(), orientation)
        return createSealBitmap(w.toInt(), h.toInt(), orientation, typeface)
    }

    /**
     * 获取或生成缓存的长方形印章 Bitmap（适用于小组件快速渲染，避免重复分配）
     */
    fun getOrCreateWidgetSealBitmap(
        widthPx: Int,
        heightPx: Int,
        orientation: SealOrientation = SealOrientation.HORIZONTAL,
        typeface: Typeface? = Typeface.SERIF,
    ): Bitmap {
        val key = (widthPx * 1000 + heightPx) * 10 + orientation.ordinal
        return bitmapCache.computeIfAbsent(key) { _ ->
            createSealBitmap(widthPx, heightPx, orientation, typeface)
        }
    }

    /**
     * 获取或生成缓存的印章 Bitmap（单尺寸兼容入口）
     */
    fun getOrCreateWidgetSealBitmap(
        sizePx: Int,
        orientation: SealOrientation = SealOrientation.HORIZONTAL,
        typeface: Typeface? = Typeface.SERIF,
    ): Bitmap {
        val (w, h) = calculateSealDimensions(sizePx.toFloat(), orientation)
        return getOrCreateWidgetSealBitmap(w.toInt(), h.toInt(), orientation, typeface)
    }
}
