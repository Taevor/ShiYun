package com.shi.yun.ui.detail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.shi.yun.ui.theme.LocalAppFontFamily
import com.shi.yun.ui.theme.LocalAppTheme
import kotlin.math.roundToInt

/**
 * 文本在诗词正文中的行列位置坐标
 */
data class PoemTextPosition(
    val lineIndex: Int,
    val charIndex: Int,
) : Comparable<PoemTextPosition> {
    override fun compareTo(other: PoemTextPosition): Int {
        val lineCmp = lineIndex.compareTo(other.lineIndex)
        if (lineCmp != 0) return lineCmp
        return charIndex.compareTo(other.charIndex)
    }
}

/**
 * 诗词正文选词与文字选择实体
 *
 * @param startLineIndex 选区起始行索引
 * @param startCharIndex 选区在起始行中的起始字符索引（包含）
 * @param endLineIndex 选区结束行索引
 * @param endCharIndex 选区在结束行中的结束字符索引（不包含）
 * @param fullLine 所在行的文本
 * @param selectedText 实际选中的文字（可能包含句中标点或换行）
 * @param cleanKeyword 自动过滤标点与空白后的纯净词汇，用于字典查询
 * @param isLongPressWithHandles 是否为长按触发（为 true 时显示两个选择手柄，为 false 时为普通点按仅显示菜单）
 * @param selectionBoundsInWindow 选中文本在全局窗口中的外接矩形（用于精确定位操作胶囊）
 * @param startHandleRect 起点手柄在全局窗口中的边界矩形
 * @param endHandleRect 终点手柄在全局窗口中的边界矩形
 * @param boundsCalculator 可选的像素矩形动态计算函数
 */
data class PoemSelectedText(
    val startLineIndex: Int,
    val startCharIndex: Int,
    val endLineIndex: Int,
    val endCharIndex: Int,
    val fullLine: String,
    val selectedText: String,
    val cleanKeyword: String,
    val selectionBoundsInWindow: Rect = Rect.Zero,
    val boundsCalculator: ((Int, Int) -> Rect)? = null,
    val isLongPressWithHandles: Boolean = false,
    val startHandleRect: Rect = Rect.Zero,
    val endHandleRect: Rect = Rect.Zero,
) {
    // 单行向后兼容构造函数
    constructor(
        lineIndex: Int,
        startIndex: Int,
        endIndex: Int,
        fullLine: String,
        selectedText: String,
        cleanKeyword: String,
        selectionBoundsInWindow: Rect = Rect.Zero,
        boundsCalculator: ((Int, Int) -> Rect)? = null,
        isLongPressWithHandles: Boolean = false,
        startHandleRect: Rect = Rect.Zero,
        endHandleRect: Rect = Rect.Zero,
    ) : this(
        startLineIndex = lineIndex,
        startCharIndex = startIndex,
        endLineIndex = lineIndex,
        endCharIndex = endIndex,
        fullLine = fullLine,
        selectedText = selectedText,
        cleanKeyword = cleanKeyword,
        selectionBoundsInWindow = selectionBoundsInWindow,
        boundsCalculator = boundsCalculator,
        isLongPressWithHandles = isLongPressWithHandles,
        startHandleRect = startHandleRect,
        endHandleRect = endHandleRect,
    )

    val lineIndex: Int get() = startLineIndex
    val startIndex: Int get() = startCharIndex
    val endIndex: Int get() = if (startLineIndex == endLineIndex) endCharIndex else fullLine.length

    val startPos: PoemTextPosition get() = PoemTextPosition(startLineIndex, startCharIndex)
    val endPos: PoemTextPosition get() = PoemTextPosition(endLineIndex, endCharIndex)

    /**
     * 判断指定行指定字符是否处于当前选区范围内
     */
    fun isCharSelected(line: Int, charIdx: Int): Boolean {
        if (line < startLineIndex || line > endLineIndex) return false
        if (line == startLineIndex && line == endLineIndex) {
            return charIdx in startCharIndex until endCharIndex
        }
        if (line == startLineIndex) {
            return charIdx >= startCharIndex
        }
        if (line == endLineIndex) {
            return charIdx < endCharIndex
        }
        return true
    }
}

/**
 * 诗词正文选词与分词工具类
 *
 * 专门针对古典诗词（五言、七言、宋词、成语）的音律节拍设计，
 * 自动识别单字、双字词或四字成语，彻底过滤标点符号，杜绝调用系统原生 ActionMode。
 * 配合正文左右拉手拖动增减字符，提供原汁原味的沉浸式选词体验。
 */
object PoemTextSelectionHelper {

    // 中英文全角半角标点符号集合
    private val PUNCTUATION_SET = setOf(
        '，', '。', '！', '？', '；', '：', '、', '“', '”', '‘', '’',
        '（', '）', '《', '》', '〈', '〉', '…', '—', '·',
        ',', '.', '!', '?', ';', ':', '"', '\'', '(', ')', '[', ']',
        ' ', '\t', '\n', '　',
    )

    /**
     * 判断字符是否为标点或空白
     */
    fun isPunctuation(c: Char): Boolean = c in PUNCTUATION_SET

    /**
     * 过滤文本中的全部标点与空白，获得纯净字词
     */
    fun cleanPunctuation(text: String): String {
        return text.filterNot { isPunctuation(it) }.trim()
    }

    /**
     * 根据点击/触摸的字符位置，智能定位初始选区（单字/双字词/成语）
     *
     * @param line 所在行文本
     * @param lineIndex 所在行号
     * @param rawCharIndex 点击到的字符索引
     * @param boundsProvider 选区像素范围计算器 (startIndex, endIndex) -> Rect
     * @param isLongPressWithHandles 是否携带选择手柄（长按为 true，点按为 false）
     * @param handleRectProvider 可选的手柄坐标计算器 (startIndex, endIndex) -> Pair<StartHandleRect, EndHandleRect>
     */
    fun findInitialSelection(
        line: String,
        lineIndex: Int,
        rawCharIndex: Int,
        boundsProvider: (Int, Int) -> Rect = { _, _ -> Rect.Zero },
        isLongPressWithHandles: Boolean = false,
        handleRectProvider: ((Int, Int) -> Pair<Rect, Rect>)? = null,
    ): PoemSelectedText? {
        if (line.isEmpty() || rawCharIndex < 0 || rawCharIndex >= line.length) return null

        var charIndex = rawCharIndex

        // 若直接点在标点上，向左或向右就近吸附到最近的汉字
        if (isPunctuation(line[charIndex])) {
            if (charIndex > 0 && !isPunctuation(line[charIndex - 1])) {
                charIndex -= 1
            } else if (charIndex + 1 < line.length && !isPunctuation(line[charIndex + 1])) {
                charIndex += 1
            } else {
                return null
            }
        }

        // 1. 寻找当前分句的起止范围（以标点为界）
        var clauseStart = charIndex
        while (clauseStart > 0 && !isPunctuation(line[clauseStart - 1])) {
            clauseStart--
        }

        var clauseEnd = charIndex
        while (clauseEnd < line.length && !isPunctuation(line[clauseEnd])) {
            clauseEnd++
        }

        val clauseLen = clauseEnd - clauseStart
        if (clauseLen <= 0) return null

        // 2. 成语或四字句优先保持完整（如 "海阔天空"）
        if (clauseLen == 4) {
            val selected = line.substring(clauseStart, clauseEnd)
            val handles = handleRectProvider?.invoke(clauseStart, clauseEnd)
            return PoemSelectedText(
                startLineIndex = lineIndex,
                startCharIndex = clauseStart,
                endLineIndex = lineIndex,
                endCharIndex = clauseEnd,
                fullLine = line,
                selectedText = selected,
                cleanKeyword = cleanPunctuation(selected),
                selectionBoundsInWindow = boundsProvider(clauseStart, clauseEnd),
                boundsCalculator = boundsProvider,
                isLongPressWithHandles = isLongPressWithHandles,
                startHandleRect = handles?.first ?: Rect.Zero,
                endHandleRect = handles?.second ?: Rect.Zero,
            )
        }

        // 3. 诗词经典双字音步智能划分（五言 2-2-1，七言 2-2-2-1）
        val offsetInClause = charIndex - clauseStart
        var tokenStart = clauseStart + (offsetInClause / 2) * 2
        var tokenEnd = minOf(clauseEnd, tokenStart + 2)

        // 若分句末尾为单个汉字（如 "床前明月光" 末尾的 "光"），则单选该字
        if (tokenStart >= clauseEnd) {
            tokenStart = clauseEnd - 1
            tokenEnd = clauseEnd
        }

        val selected = line.substring(tokenStart, tokenEnd)
        val handles = handleRectProvider?.invoke(tokenStart, tokenEnd)
        return PoemSelectedText(
            startLineIndex = lineIndex,
            startCharIndex = tokenStart,
            endLineIndex = lineIndex,
            endCharIndex = tokenEnd,
            fullLine = line,
            selectedText = selected,
            cleanKeyword = cleanPunctuation(selected),
            selectionBoundsInWindow = boundsProvider(tokenStart, tokenEnd),
            boundsCalculator = boundsProvider,
            isLongPressWithHandles = isLongPressWithHandles,
            startHandleRect = handles?.first ?: Rect.Zero,
            endHandleRect = handles?.second ?: Rect.Zero,
        )
    }

    /**
     * 跨行提取从 startPos 到 endPos 之间的纯文本内容
     */
    fun extractTextBetween(
        startPos: PoemTextPosition,
        endPos: PoemTextPosition,
        getLineText: (Int) -> String?,
    ): String {
        if (startPos >= endPos) return ""
        return if (startPos.lineIndex == endPos.lineIndex) {
            val line = getLineText(startPos.lineIndex) ?: return ""
            val s = startPos.charIndex.coerceIn(0, line.length)
            val e = endPos.charIndex.coerceIn(s, line.length)
            line.substring(s, e)
        } else {
            buildString {
                for (lineIdx in startPos.lineIndex..endPos.lineIndex) {
                    val line = getLineText(lineIdx) ?: continue
                    when (lineIdx) {
                        startPos.lineIndex -> {
                            val s = startPos.charIndex.coerceIn(0, line.length)
                            append(line.substring(s))
                        }
                        endPos.lineIndex -> {
                            val e = endPos.charIndex.coerceIn(0, line.length)
                            append(line.substring(0, e))
                        }
                        else -> {
                            append(line)
                        }
                    }
                }
            }
        }
    }

    /**
     * 手动调整指定起止范围（自动剥离首尾标点）
     */
    fun adjustRange(
        line: String,
        lineIndex: Int,
        newStart: Int,
        newEnd: Int,
        boundsProvider: (Int, Int) -> Rect = { _, _ -> Rect.Zero },
    ): PoemSelectedText {
        if (line.isEmpty()) {
            return PoemSelectedText(
                lineIndex = lineIndex,
                startIndex = 0,
                endIndex = 0,
                fullLine = line,
                selectedText = "",
                cleanKeyword = "",
                selectionBoundsInWindow = Rect.Zero,
                boundsCalculator = boundsProvider,
            )
        }
        var s = newStart.coerceIn(0, line.length - 1)
        var e = newEnd.coerceIn(s + 1, line.length)
        while (s < e && isPunctuation(line[s])) {
            s++
        }
        while (e > s && isPunctuation(line[e - 1])) {
            e--
        }
        if (s >= e) {
            s = newStart.coerceIn(0, line.length - 1)
            e = minOf(line.length, s + 1)
        }
        val selected = line.substring(s, e)
        return PoemSelectedText(
            lineIndex = lineIndex,
            startIndex = s,
            endIndex = e,
            fullLine = line,
            selectedText = selected,
            cleanKeyword = cleanPunctuation(selected),
            selectionBoundsInWindow = boundsProvider(s, e),
            boundsCalculator = boundsProvider,
        )
    }

    /**
     * 向左扩展选区一个汉字（跳过标点）
     */
    fun expandLeft(
        current: PoemSelectedText,
        boundsProvider: ((Int, Int) -> Rect)? = null,
    ): PoemSelectedText {
        val line = current.fullLine
        var newStart = current.startIndex - 1
        while (newStart >= 0 && isPunctuation(line[newStart])) {
            newStart--
        }
        if (newStart < 0) return current
        val selected = line.substring(newStart, current.endIndex)
        val calc = boundsProvider ?: current.boundsCalculator
        val bounds = calc?.invoke(newStart, current.endIndex) ?: current.selectionBoundsInWindow
        return current.copy(
            startCharIndex = newStart,
            selectedText = selected,
            cleanKeyword = cleanPunctuation(selected),
            selectionBoundsInWindow = bounds,
            boundsCalculator = calc,
        )
    }

    /**
     * 从左侧收缩选区一个汉字（至少保留一个汉字）
     */
    fun shrinkLeft(
        current: PoemSelectedText,
        boundsProvider: ((Int, Int) -> Rect)? = null,
    ): PoemSelectedText {
        val line = current.fullLine
        var newStart = current.startIndex + 1
        while (newStart < current.endIndex && isPunctuation(line[newStart])) {
            newStart++
        }
        if (newStart >= current.endIndex) return current
        val selected = line.substring(newStart, current.endIndex)
        val calc = boundsProvider ?: current.boundsCalculator
        val bounds = calc?.invoke(newStart, current.endIndex) ?: current.selectionBoundsInWindow
        return current.copy(
            startCharIndex = newStart,
            selectedText = selected,
            cleanKeyword = cleanPunctuation(selected),
            selectionBoundsInWindow = bounds,
            boundsCalculator = calc,
        )
    }

    /**
     * 向右扩展选区一个汉字（跳过标点）
     */
    fun expandRight(
        current: PoemSelectedText,
        boundsProvider: ((Int, Int) -> Rect)? = null,
    ): PoemSelectedText {
        val line = current.fullLine
        var newEnd = current.endIndex + 1
        while (newEnd <= line.length && isPunctuation(line[newEnd - 1])) {
            newEnd++
        }
        if (newEnd > line.length) return current
        val selected = line.substring(current.startIndex, newEnd)
        val calc = boundsProvider ?: current.boundsCalculator
        val bounds = calc?.invoke(current.startIndex, newEnd) ?: current.selectionBoundsInWindow
        return current.copy(
            endCharIndex = newEnd,
            selectedText = selected,
            cleanKeyword = cleanPunctuation(selected),
            selectionBoundsInWindow = bounds,
            boundsCalculator = calc,
        )
    }

    /**
     * 从右侧收缩选区一个汉字（至少保留一个汉字）
     */
    fun shrinkRight(
        current: PoemSelectedText,
        boundsProvider: ((Int, Int) -> Rect)? = null,
    ): PoemSelectedText {
        val line = current.fullLine
        var newEnd = current.endIndex - 1
        while (newEnd > current.startIndex && isPunctuation(line[newEnd - 1])) {
            newEnd--
        }
        if (newEnd <= current.startIndex) return current
        val selected = line.substring(current.startIndex, newEnd)
        val calc = boundsProvider ?: current.boundsCalculator
        val bounds = calc?.invoke(current.startIndex, newEnd) ?: current.selectionBoundsInWindow
        return current.copy(
            endCharIndex = newEnd,
            selectedText = selected,
            cleanKeyword = cleanPunctuation(selected),
            selectionBoundsInWindow = bounds,
            boundsCalculator = calc,
        )
    }

    /**
     * 选中当前整句（适合诗句分享卡片制作）
     */
    fun selectWholeClause(
        current: PoemSelectedText,
        boundsProvider: ((Int, Int) -> Rect)? = null,
    ): PoemSelectedText {
        val line = current.fullLine
        var start = current.startIndex.coerceIn(0, line.length)
        while (start > 0 && !isPunctuation(line[start - 1])) {
            start--
        }
        var end = if (current.startLineIndex != current.endLineIndex) {
            minOf(line.length, current.startIndex + 1)
        } else {
            current.endIndex.coerceIn(start, line.length)
        }
        while (end < line.length && !isPunctuation(line[end])) {
            end++
        }
        while (end > start && isPunctuation(line[end - 1])) {
            end--
        }
        val selected = line.substring(start, end)
        val calc = boundsProvider ?: current.boundsCalculator
        val bounds = calc?.invoke(start, end) ?: current.selectionBoundsInWindow
        return current.copy(
            endLineIndex = current.startLineIndex,
            startCharIndex = start,
            endCharIndex = end,
            selectedText = selected,
            cleanKeyword = cleanPunctuation(selected),
            selectionBoundsInWindow = bounds,
            boundsCalculator = calc,
        )
    }

    /**
     * 缩减为单个汉字（精准单字字典查考）
     */
    fun shrinkToSingleChar(
        current: PoemSelectedText,
        boundsProvider: ((Int, Int) -> Rect)? = null,
    ): PoemSelectedText {
        val start = current.startIndex
        val end = minOf(current.fullLine.length, start + 1)
        val selected = current.fullLine.substring(start, end)
        val calc = boundsProvider ?: current.boundsCalculator
        val bounds = calc?.invoke(start, end) ?: current.selectionBoundsInWindow
        return current.copy(
            endLineIndex = current.startLineIndex,
            startCharIndex = start,
            endCharIndex = end,
            selectedText = selected,
            cleanKeyword = cleanPunctuation(selected),
            selectionBoundsInWindow = bounds,
            boundsCalculator = calc,
        )
    }
}

/**
 * 诗云专属选词手柄悬浮层（Overlay）
 *
 * 绝对悬浮于正文顶层，不参与正文测量与布局计算，杜绝正文下移与排版抖动。
 * 包含左手柄（起点）与右手柄（终点），支持流畅拖拽加字/减字，配备 44dp 宽舒适触摸热区。
 */
@Composable
fun PoemSelectionHandlesOverlay(
    selection: PoemSelectedText,
    rootCoordinates: LayoutCoordinates,
    isVertical: Boolean,
    onDragStartHandle: (pointerInWindow: Offset) -> Unit,
    onDragEndHandle: (pointerInWindow: Offset) -> Unit,
    onDragStarted: () -> Unit = {},
    onDragFinished: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (!selection.isLongPressWithHandles || !rootCoordinates.isAttached) return
    if (selection.startHandleRect == Rect.Zero && selection.endHandleRect == Rect.Zero) return

    val handleColor = MaterialTheme.colorScheme.tertiary

    if (isVertical) {
        VerticalSelectionHandles(
            selection = selection,
            rootCoordinates = rootCoordinates,
            handleColor = handleColor,
            onDragStartHandle = onDragStartHandle,
            onDragEndHandle = onDragEndHandle,
            onDragStarted = onDragStarted,
            onDragFinished = onDragFinished,
            modifier = modifier,
        )
    } else {
        HorizontalSelectionHandles(
            selection = selection,
            rootCoordinates = rootCoordinates,
            handleColor = handleColor,
            onDragStartHandle = onDragStartHandle,
            onDragEndHandle = onDragEndHandle,
            onDragStarted = onDragStarted,
            onDragFinished = onDragFinished,
            modifier = modifier,
        )
    }
}

@Composable
private fun HandleTouchTarget(
    offsetProvider: () -> IntOffset,
    anchorWindowPos: Offset,
    onDragStarted: () -> Unit,
    onDragHandle: (Offset) -> Unit,
    onDragFinished: () -> Unit,
    widthDp: Int = 42,
    heightDp: Int = 48,
) {
    var handleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val currentAnchor by rememberUpdatedState(anchorWindowPos)
    val currentOnDragStarted by rememberUpdatedState(onDragStarted)
    val currentOnDragHandle by rememberUpdatedState(onDragHandle)
    val currentOnDragFinished by rememberUpdatedState(onDragFinished)

    Box(
        modifier = Modifier
            .offset { offsetProvider() }
            .size(widthDp.dp, heightDp.dp)
            .onGloballyPositioned { handleCoords = it }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    // 立即消费触摸按下事件，确保点击手柄绝不会透传到正文空白区域取消选区或触发双击
                    down.consume()
                    val startCoords = handleCoords ?: return@awaitEachGesture
                    if (!startCoords.isAttached) return@awaitEachGesture

                    val downWindowPos = startCoords.localToWindow(down.position)
                    val initialAnchor = currentAnchor

                    val drag = awaitTouchSlopOrCancellation(down.id) { change, _ ->
                        change.consume()
                    }
                    if (drag != null) {
                        currentOnDragStarted()
                        val dragCoords = handleCoords
                        if (dragCoords != null && dragCoords.isAttached) {
                            val fingerWindow = dragCoords.localToWindow(drag.position)
                            currentOnDragHandle(initialAnchor + (fingerWindow - downWindowPos))
                        }
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                change.consume()
                                break
                            }
                            if (change.positionChanged()) {
                                change.consume()
                                val moveCoords = handleCoords
                                if (moveCoords != null && moveCoords.isAttached) {
                                    val fingerWindow = moveCoords.localToWindow(change.position)
                                    currentOnDragHandle(initialAnchor + (fingerWindow - downWindowPos))
                                }
                            }
                        }
                        currentOnDragFinished()
                    } else {
                        // 纯点按手柄未拖动：消费抬起事件，保持当前选区与手柄完整有效
                        val upEvent = currentEvent.changes.firstOrNull { it.id == down.id }
                        upEvent?.consume()
                    }
                }
            }
    )
}

@Composable
private fun HorizontalSelectionHandles(
    selection: PoemSelectedText,
    rootCoordinates: LayoutCoordinates,
    handleColor: Color,
    onDragStartHandle: (pointerInWindow: Offset) -> Unit,
    onDragEndHandle: (pointerInWindow: Offset) -> Unit,
    onDragStarted: () -> Unit,
    onDragFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val startRect = selection.startHandleRect
    val endRect = selection.endHandleRect
    if (startRect == Rect.Zero && endRect == Rect.Zero) return

    val density = LocalDensity.current
    val startTopLeft = rootCoordinates.windowToLocal(startRect.topLeft)
    val startBottomLeft = rootCoordinates.windowToLocal(startRect.bottomLeft)

    val endTopRight = rootCoordinates.windowToLocal(endRect.topRight)
    val endBottomRight = rootCoordinates.windowToLocal(endRect.bottomRight)

    Box(modifier = modifier.fillMaxSize()) {
        // 1. 绘制左手柄（起点光标线 + 向左水滴圆珠）
        if (startRect != Rect.Zero) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 2.dp.toPx()
                drawLine(
                    color = handleColor,
                    start = startTopLeft,
                    end = startBottomLeft,
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round,
                )
                val r = 6.dp.toPx()
                val knobCenter = Offset(startBottomLeft.x - r, startBottomLeft.y + r)
                drawCircle(color = handleColor, radius = r, center = knobCenter)
                val path = Path().apply {
                    moveTo(startBottomLeft.x, startBottomLeft.y)
                    lineTo(startBottomLeft.x, startBottomLeft.y + r)
                    lineTo(startBottomLeft.x - r, startBottomLeft.y)
                    close()
                }
                drawPath(path, color = handleColor)
            }

            // 左手柄触摸热区（向外偏置，单字选中时左右手柄也绝不重叠）
            val startOffset = with(density) {
                IntOffset(
                    (startBottomLeft.x - 32.dp.toPx()).roundToInt(),
                    (startBottomLeft.y - 6.dp.toPx()).roundToInt(),
                )
            }
            HandleTouchTarget(
                offsetProvider = { startOffset },
                anchorWindowPos = Offset(startRect.left + 2f, startRect.center.y),
                onDragStarted = onDragStarted,
                onDragHandle = onDragStartHandle,
                onDragFinished = onDragFinished,
            )
        }

        // 2. 绘制右手柄（终点光标线 + 向右水滴圆珠）
        if (endRect != Rect.Zero) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 2.dp.toPx()
                drawLine(
                    color = handleColor,
                    start = endTopRight,
                    end = endBottomRight,
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round,
                )
                val r = 6.dp.toPx()
                val knobCenter = Offset(endBottomRight.x + r, endBottomRight.y + r)
                drawCircle(color = handleColor, radius = r, center = knobCenter)
                val path = Path().apply {
                    moveTo(endBottomRight.x, endBottomRight.y)
                    lineTo(endBottomRight.x, endBottomRight.y + r)
                    lineTo(endBottomRight.x + r, endBottomRight.y)
                    close()
                }
                drawPath(path, color = handleColor)
            }

            // 右手柄触摸热区（向外偏置，单字选中时左右手柄也绝不重叠）
            val endOffset = with(density) {
                IntOffset(
                    (endBottomRight.x - 10.dp.toPx()).roundToInt(),
                    (endBottomRight.y - 6.dp.toPx()).roundToInt(),
                )
            }
            HandleTouchTarget(
                offsetProvider = { endOffset },
                anchorWindowPos = Offset(endRect.right - 2f, endRect.center.y),
                onDragStarted = onDragStarted,
                onDragHandle = onDragEndHandle,
                onDragFinished = onDragFinished,
            )
        }
    }
}

@Composable
private fun VerticalSelectionHandles(
    selection: PoemSelectedText,
    rootCoordinates: LayoutCoordinates,
    handleColor: Color,
    onDragStartHandle: (pointerInWindow: Offset) -> Unit,
    onDragEndHandle: (pointerInWindow: Offset) -> Unit,
    onDragStarted: () -> Unit,
    onDragFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val startRect = selection.startHandleRect
    val endRect = selection.endHandleRect
    if (startRect == Rect.Zero && endRect == Rect.Zero) return

    val density = LocalDensity.current
    val startTopLeft = rootCoordinates.windowToLocal(startRect.topLeft)
    val startTopRight = rootCoordinates.windowToLocal(startRect.topRight)

    val endBottomLeft = rootCoordinates.windowToLocal(endRect.bottomLeft)
    val endBottomRight = rootCoordinates.windowToLocal(endRect.bottomRight)

    Box(modifier = modifier.fillMaxSize()) {
        // 1. 竖排起点手柄（顶边水平光标线 + 朝右上圆珠）
        if (startRect != Rect.Zero) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 2.dp.toPx()
                drawLine(
                    color = handleColor,
                    start = startTopLeft,
                    end = startTopRight,
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round,
                )
                val r = 6.dp.toPx()
                val knobCenter = Offset(startTopRight.x + r, startTopRight.y - r)
                drawCircle(color = handleColor, radius = r, center = knobCenter)
            }

            val startOffset = with(density) {
                IntOffset(
                    (startTopRight.x - 12.dp.toPx()).roundToInt(),
                    (startTopRight.y - 32.dp.toPx()).roundToInt(),
                )
            }
            val startAnchorYOffset = with(density) { 8.dp.toPx() }
            HandleTouchTarget(
                offsetProvider = { startOffset },
                anchorWindowPos = Offset(startRect.center.x, startRect.top + startAnchorYOffset),
                onDragStarted = onDragStarted,
                onDragHandle = onDragStartHandle,
                onDragFinished = onDragFinished,
                widthDp = 44,
                heightDp = 44,
            )
        }

        // 2. 竖排终点手柄（底边水平光标线 + 朝左下圆珠）
        if (endRect != Rect.Zero) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 2.dp.toPx()
                drawLine(
                    color = handleColor,
                    start = endBottomLeft,
                    end = endBottomRight,
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round,
                )
                val r = 6.dp.toPx()
                val knobCenter = Offset(endBottomLeft.x - r, endBottomLeft.y + r)
                drawCircle(color = handleColor, radius = r, center = knobCenter)
            }

            val endOffset = with(density) {
                IntOffset(
                    (endBottomLeft.x - 32.dp.toPx()).roundToInt(),
                    (endBottomLeft.y - 12.dp.toPx()).roundToInt(),
                )
            }
            val endAnchorYOffset = with(density) { 8.dp.toPx() }
            HandleTouchTarget(
                offsetProvider = { endOffset },
                anchorWindowPos = Offset(endRect.center.x, endRect.bottom - endAnchorYOffset),
                onDragStarted = onDragStarted,
                onDragHandle = onDragEndHandle,
                onDragFinished = onDragFinished,
                widthDp = 44,
                heightDp = 44,
            )
        }
    }
}

/**
 * 诗云专属选词浮动胶囊操作条 (Popup)
 *
 * 包含：【 查字典 】、【 复制 】、【 分享 】三大操作，及【 整句 / 单字 】快捷切换。
 * 彻底杜绝 Android 系统原生杂乱弹窗。
 * 禁用 dismissOnClickOutside，避免点按或拖动手柄时触发 ACTION_OUTSIDE 导致选区意外取消。
 */
@Composable
fun PoemSelectionActionCapsule(
    selected: PoemSelectedText,
    onQueryDictionary: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onSelectWholeClause: () -> Unit,
    onShrinkToSingle: () -> Unit,
    onExpandLeft: () -> Unit = {},
    onShrinkLeft: () -> Unit = {},
    onExpandRight: () -> Unit = {},
    onShrinkRight: () -> Unit = {},
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val appTheme = LocalAppTheme.current
    val isDark = appTheme.themeId.isDark
    val activeFont = LocalAppFontFamily.current
    val rect = selected.selectionBoundsInWindow
    val density = LocalDensity.current
    val topGapPx = with(density) { 12.dp.toPx() }
    val bottomGapPx = with(density) { 26.dp.toPx() }

    Popup(
        popupPositionProvider = object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize,
            ): IntOffset {
                val minX = 16f
                val maxX = (windowSize.width - popupContentSize.width - 16).toFloat()
                val rawX = if (rect.width > 0) {
                    rect.left + (rect.width - popupContentSize.width) / 2f
                } else {
                    (windowSize.width - popupContentSize.width) / 2f
                }
                val targetX = if (maxX >= minX) {
                    rawX.coerceIn(minX, maxX)
                } else {
                    ((windowSize.width - popupContentSize.width) / 2f).coerceAtLeast(0f)
                }

                val minY = 16f
                val maxY = (windowSize.height - popupContentSize.height - 16).toFloat()
                val preferredY = rect.top - popupContentSize.height - topGapPx
                val rawY = if (preferredY >= minY) {
                    preferredY
                } else {
                    rect.bottom + bottomGapPx
                }
                val targetY = if (maxY >= minY) {
                    rawY.coerceIn(minY, maxY)
                } else {
                    rawY.coerceAtLeast(0f)
                }
                return IntOffset(targetX.roundToInt(), targetY.roundToInt())
            }
        },
        onDismissRequest = onDismiss,
        properties = PopupProperties(
            focusable = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
        ),
    ) {
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(20.dp),
            color = appTheme.customTokens.cardBackground.copy(alpha = if (isDark) 0.98f else 0.96f),
            border = BorderStroke(0.6.dp, appTheme.customTokens.cardBorder.copy(alpha = 0.55f)),
            shadowElevation = 8.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                // 1. 【 查字典 】核心动作（加粗高亮）
                TextButton(
                    onClick = onQueryDictionary,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "查字典",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = activeFont,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                VerticalCapsuleDivider()

                // 2. 【 复制 】动作
                TextButton(
                    onClick = onCopy,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "复制",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = activeFont),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                VerticalCapsuleDivider()

                // 3. 【 分享 】做成诗句卡片
                TextButton(
                    onClick = onShare,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "分享",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = activeFont),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                // 4. 快速范围调节（选整句 / 缩为单字）
                val isMultiChar = selected.selectedText.length > 1
                val isWholeClause = selected.selectedText == selected.cleanKeyword &&
                    selected.fullLine.contains(selected.selectedText) &&
                    (selected.endIndex - selected.startIndex >= 4)

                VerticalCapsuleDivider()

                if (!isWholeClause) {
                    TextButton(
                        onClick = onSelectWholeClause,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "整句",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = activeFont),
                            color = MaterialTheme.colorScheme.outline,
                        )
                    }
                } else if (isMultiChar) {
                    TextButton(
                        onClick = onShrinkToSingle,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "单字",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = activeFont),
                            color = MaterialTheme.colorScheme.outline,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VerticalCapsuleDivider() {
    Box(
        modifier = Modifier
            .height(14.dp)
            .width(0.6.dp)
            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
    )
}
