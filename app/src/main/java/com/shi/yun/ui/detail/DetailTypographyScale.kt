package com.shi.yun.ui.detail

import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * 详情页字号集中比例联动工具
 *
 * 规范要求：以正文字号 (100%) 为唯一基准：
 * - 主标题：120%
 * - 作者、朝代、体裁：80%
 * - 注释正文、注释释义、译文、赏析：70%
 *
 * 另外导航标签（注释 · 译文 · 赏析）固定为 15sp，不参与 70% 缩放。
 */
object DetailTypographyScale {
    const val TITLE_RATIO = 1.20f
    const val SUBTITLE_RATIO = 1.00f
    const val AUTHOR_DYNASTY_GENRE_RATIO = 0.60f
    const val AUXILIARY_CONTENT_RATIO = 0.70f

    fun titleFontSize(bodyFontSize: TextUnit): TextUnit =
        (bodyFontSize.value * TITLE_RATIO).sp

    fun authorDynastyGenreFontSize(bodyFontSize: TextUnit): TextUnit =
        (bodyFontSize.value * AUTHOR_DYNASTY_GENRE_RATIO).sp

    fun auxiliaryContentFontSize(bodyFontSize: TextUnit): TextUnit =
        (bodyFontSize.value * AUXILIARY_CONTENT_RATIO).sp

    fun auxiliaryLineHeight(bodyFontSize: TextUnit): TextUnit =
        (bodyFontSize.value * AUXILIARY_CONTENT_RATIO * 1.6f).sp
}
