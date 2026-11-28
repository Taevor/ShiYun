package com.shi.yun.ui.detail

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalConfiguration
import com.shi.yun.data.model.AnnotationItem
import com.shi.yun.data.model.AuxiliaryContent
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.boundsInWindow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import com.shi.yun.data.dictionary.OnlineDictionaryService
import com.shi.yun.data.model.DictionaryUiState
import com.shi.yun.common.log.AppLogger
import com.shi.yun.data.model.Genre
import com.shi.yun.data.model.LayoutType
import com.shi.yun.data.model.ReadingPreferences
import com.shi.yun.data.model.Work
import com.shi.yun.data.model.WorkAuthorRef
import com.shi.yun.data.repository.CustomFontRepository
import com.shi.yun.ui.animation.LocalContainerContentAlpha
import com.shi.yun.ui.favorite.FavoriteEmptyQuoteManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.shi.yun.ui.theme.LocalAppFontFamily
import com.shi.yun.ui.theme.LocalAppTheme

/**
 * 诗词阅读排版参数配置（由 ReadingPreferences 动态生成并驱动 UI 渲染）
 *
 * @property bodyFontSize 正文字号
 * @property bodyLineHeight 正文行高
 * @property letterSpacing 文字字间距
 * @property fontFamily 字体类型（系统默认/系统衬线/系统等宽）
 * @property fontWeight 字体字重
 * @property horizontalPadding 左右阅读版心边距
 * @property lineSpacing 诗句句内/句间行距
 * @property coupletSpacing 绝句/律诗分联间距
 * @property stanzaSpacing 宋词分阕留白
 * @property paragraphSpacing 古文/长篇自然段落间距
 * @property firstLineIndentSpaces 古文段落首行缩进空格数
 * @property backgroundColor 阅读背景色
 * @property textColor 正文文字色
 */
data class PoemLayoutConfig(
    val bodyFontSize: TextUnit = 22.sp,
    val bodyLineHeight: TextUnit = 37.sp,
    val letterSpacing: TextUnit = 0.5.sp,
    val fontFamily: FontFamily? = null,
    val fontWeight: FontWeight = FontWeight.Medium,
    val horizontalPadding: Dp = 24.dp,
    val lineSpacing: Dp = 8.dp,
    val coupletSpacing: Dp = 16.dp,
    val stanzaSpacing: Dp = 18.dp,
    val paragraphSpacing: Dp = 20.dp,
    val firstLineIndentSpaces: Int = 2,
    val backgroundColor: Color? = null,
    val textColor: Color? = null,
    val isVertical: Boolean = false,
) {
    val titleFontSize: TextUnit get() = DetailTypographyScale.titleFontSize(bodyFontSize)
    val authorFontSize: TextUnit get() = DetailTypographyScale.authorDynastyGenreFontSize(bodyFontSize)
    val auxiliaryFontSize: TextUnit get() = DetailTypographyScale.auxiliaryContentFontSize(bodyFontSize)
    val auxiliaryLineHeight: TextUnit get() = DetailTypographyScale.auxiliaryLineHeight(bodyFontSize)

    companion object {
        val Default = PoemLayoutConfig()
    }
}

/**
 * 详情页正文加载状态
 */
enum class DetailContentStatus {
    LOADING,    // 正在加载中
    SUCCESS,    // 加载成功并已呈现正文
    NOT_FOUND,  // 作品不存在或已被废弃
    ERROR;      // 加载异常失败
}

/**
 * 完全屏蔽系统文本工具栏（Floating ActionMode），确保只有诗云专属浮层胶囊展示
 */
private object NoOpTextToolbar : TextToolbar {
    override val status: TextToolbarStatus = TextToolbarStatus.Hidden
    override fun hide() {}
    override fun showMenu(
        rect: Rect,
        onCopyRequested: (() -> Unit)?,
        onPasteRequested: (() -> Unit)?,
        onCutRequested: (() -> Unit)?,
        onSelectAllRequested: (() -> Unit)?
    ) {}
}

private class PoemLineLayoutData(
    val lineIndex: Int,
    val lineText: String,
    val layoutResult: TextLayoutResult,
    val coordinates: LayoutCoordinates,
)

private class PoemTextLayoutRegistry {
    val lines = mutableMapOf<Int, PoemLineLayoutData>()

    fun register(lineIndex: Int, text: String, layoutResult: TextLayoutResult, coordinates: LayoutCoordinates) {
        lines[lineIndex] = PoemLineLayoutData(lineIndex, text, layoutResult, coordinates)
    }

    fun unregister(lineIndex: Int) {
        lines.remove(lineIndex)
    }

    fun findPosition(windowPos: Offset): PoemTextPosition? {
        val attachedLines = lines.values.filter { it.coordinates.isAttached }.sortedBy { it.lineIndex }
        if (attachedLines.isEmpty()) return null

        var bestLine = attachedLines.first()
        var bestDistY = Float.MAX_VALUE

        for (item in attachedLines) {
            val local = item.coordinates.windowToLocal(windowPos)
            val lineTop = 0f
            val lineBottom = item.layoutResult.size.height.toFloat()
            val distY = if (local.y < lineTop) lineTop - local.y
            else if (local.y > lineBottom) local.y - lineBottom
            else 0f

            if (distY < bestDistY) {
                bestDistY = distY
                bestLine = item
            }
        }

        val local = bestLine.coordinates.windowToLocal(windowPos)
        val offset = bestLine.layoutResult.getOffsetForPosition(local)
        val clampedOffset = offset.coerceIn(0, bestLine.lineText.length)
        return PoemTextPosition(bestLine.lineIndex, clampedOffset)
    }

    fun findStartPosition(windowPos: Offset): PoemTextPosition? {
        val raw = findPosition(windowPos) ?: return null
        val lineText = lines[raw.lineIndex]?.lineText ?: return null
        if (lineText.isEmpty()) return null
        return if (raw.charIndex >= lineText.length) {
            val nextLine = lines.values
                .filter { it.coordinates.isAttached && it.lineIndex > raw.lineIndex && it.lineText.isNotEmpty() }
                .minByOrNull { it.lineIndex }
            if (nextLine != null) {
                PoemTextPosition(nextLine.lineIndex, 0)
            } else {
                PoemTextPosition(raw.lineIndex, (lineText.length - 1).coerceAtLeast(0))
            }
        } else {
            PoemTextPosition(raw.lineIndex, raw.charIndex.coerceIn(0, lineText.length - 1))
        }
    }

    fun findEndPosition(windowPos: Offset): PoemTextPosition? {
        val raw = findPosition(windowPos) ?: return null
        val lineText = lines[raw.lineIndex]?.lineText ?: return null
        if (lineText.isEmpty()) return null
        return if (raw.charIndex <= 0) {
            val prevLine = lines.values
                .filter { it.coordinates.isAttached && it.lineIndex < raw.lineIndex && it.lineText.isNotEmpty() }
                .maxByOrNull { it.lineIndex }
            if (prevLine != null) {
                PoemTextPosition(prevLine.lineIndex, prevLine.lineText.length)
            } else {
                PoemTextPosition(raw.lineIndex, 1.coerceAtMost(lineText.length))
            }
        } else {
            PoemTextPosition(raw.lineIndex, raw.charIndex.coerceIn(1, lineText.length))
        }
    }
}

private fun combineHandleBounds(startRect: Rect, endRect: Rect): Rect {
    return when {
        startRect != Rect.Zero && endRect != Rect.Zero -> Rect(
            left = minOf(startRect.left, endRect.left),
            top = minOf(startRect.top, endRect.top),
            right = maxOf(startRect.right, endRect.right),
            bottom = maxOf(startRect.bottom, endRect.bottom),
        )
        startRect != Rect.Zero -> startRect
        endRect != Rect.Zero -> endRect
        else -> Rect.Zero
    }
}

private fun calculateSelectionHandleRects(
    layout: TextLayoutResult,
    coordinates: LayoutCoordinates,
    start: Int,
    end: Int,
): Pair<Rect, Rect> {
    if (!coordinates.isAttached || layout.layoutInput.text.isEmpty()) return Pair(Rect.Zero, Rect.Zero)
    val textLen = layout.layoutInput.text.length
    val s = start.coerceIn(0, textLen - 1)
    val e = (end - 1).coerceIn(s, textLen - 1)

    val startBox = layout.getBoundingBox(s)
    val endBox = layout.getBoundingBox(e)

    val startLocalRect = Rect(startBox.left, startBox.top, startBox.left, startBox.bottom)
    val endLocalRect = Rect(endBox.right, endBox.top, endBox.right, endBox.bottom)

    val startWindowRect = Rect(
        topLeft = coordinates.localToWindow(startLocalRect.topLeft),
        bottomRight = coordinates.localToWindow(startLocalRect.bottomRight),
    )
    val endWindowRect = Rect(
        topLeft = coordinates.localToWindow(endLocalRect.topLeft),
        bottomRight = coordinates.localToWindow(endLocalRect.bottomRight),
    )
    return Pair(startWindowRect, endWindowRect)
}

private fun calculateRegistryHandlePair(
    registry: PoemTextLayoutRegistry,
    startPos: PoemTextPosition,
    endPos: PoemTextPosition,
): Pair<Rect, Rect> {
    val startLine = registry.lines[startPos.lineIndex]
    val endLine = registry.lines[endPos.lineIndex]

    val startHandle = if (startLine != null && startLine.coordinates.isAttached && startLine.lineText.isNotEmpty()) {
        val s = startPos.charIndex.coerceIn(0, startLine.lineText.length - 1)
        val box = startLine.layoutResult.getBoundingBox(s)
        val localRect = Rect(box.left, box.top, box.left, box.bottom)
        Rect(
            topLeft = startLine.coordinates.localToWindow(localRect.topLeft),
            bottomRight = startLine.coordinates.localToWindow(localRect.bottomRight),
        )
    } else Rect.Zero

    val endHandle = if (endLine != null && endLine.coordinates.isAttached && endLine.lineText.isNotEmpty()) {
        val e = (endPos.charIndex - 1).coerceIn(0, endLine.lineText.length - 1)
        val box = endLine.layoutResult.getBoundingBox(e)
        val localRect = Rect(box.right, box.top, box.right, box.bottom)
        Rect(
            topLeft = endLine.coordinates.localToWindow(localRect.topLeft),
            bottomRight = endLine.coordinates.localToWindow(localRect.bottomRight),
        )
    } else Rect.Zero

    return Pair(startHandle, endHandle)
}

private fun findVerticalPosition(
    windowPos: Offset,
    charCoordinatesMap: Map<Pair<Int, Int>, LayoutCoordinates>,
    rawLines: List<String>,
): PoemTextPosition? {
    val attached = charCoordinatesMap.entries.filter { it.value.isAttached }
    if (attached.isEmpty()) return null

    var bestEntry = attached.first()
    var bestDistSq = Float.MAX_VALUE

    for (entry in attached) {
        val bounds = entry.value.boundsInWindow()
        val centerX = bounds.center.x
        val centerY = bounds.center.y
        val dx = windowPos.x - centerX
        val dy = windowPos.y - centerY
        val distSq = dx * dx + dy * dy
        if (distSq < bestDistSq) {
            bestDistSq = distSq
            bestEntry = entry
        }
    }

    val (lineIdx, charIdx) = bestEntry.key
    val lineText = rawLines.getOrNull(lineIdx) ?: ""
    val bounds = bestEntry.value.boundsInWindow()
    val isAfter = windowPos.y > bounds.center.y
    val adjustedCharIdx = if (isAfter) minOf(lineText.length, charIdx + 1) else charIdx
    return PoemTextPosition(lineIdx, adjustedCharIdx)
}

private fun findVerticalStartPosition(
    windowPos: Offset,
    charCoordinatesMap: Map<Pair<Int, Int>, LayoutCoordinates>,
    rawLines: List<String>,
): PoemTextPosition? {
    val raw = findVerticalPosition(windowPos, charCoordinatesMap, rawLines) ?: return null
    val lineText = rawLines.getOrNull(raw.lineIndex) ?: return null
    if (lineText.isEmpty()) return null
    return if (raw.charIndex >= lineText.length) {
        if (raw.lineIndex + 1 < rawLines.size && rawLines[raw.lineIndex + 1].isNotEmpty()) {
            PoemTextPosition(raw.lineIndex + 1, 0)
        } else {
            PoemTextPosition(raw.lineIndex, (lineText.length - 1).coerceAtLeast(0))
        }
    } else {
        PoemTextPosition(raw.lineIndex, raw.charIndex.coerceIn(0, lineText.length - 1))
    }
}

private fun findVerticalEndPosition(
    windowPos: Offset,
    charCoordinatesMap: Map<Pair<Int, Int>, LayoutCoordinates>,
    rawLines: List<String>,
): PoemTextPosition? {
    val raw = findVerticalPosition(windowPos, charCoordinatesMap, rawLines) ?: return null
    val lineText = rawLines.getOrNull(raw.lineIndex) ?: return null
    if (lineText.isEmpty()) return null
    return if (raw.charIndex <= 0) {
        if (raw.lineIndex - 1 >= 0 && rawLines[raw.lineIndex - 1].isNotEmpty()) {
            PoemTextPosition(raw.lineIndex - 1, rawLines[raw.lineIndex - 1].length)
        } else {
            PoemTextPosition(raw.lineIndex, 1.coerceAtMost(lineText.length))
        }
    } else {
        PoemTextPosition(raw.lineIndex, raw.charIndex.coerceIn(1, lineText.length))
    }
}

private fun calculateVerticalHandlePair(
    charCoordinatesMap: Map<Pair<Int, Int>, LayoutCoordinates>,
    rawLines: List<String>,
    startPos: PoemTextPosition,
    endPos: PoemTextPosition,
): Pair<Rect, Rect> {
    val startLine = rawLines.getOrNull(startPos.lineIndex) ?: ""
    val s = startPos.charIndex.coerceIn(0, (startLine.length - 1).coerceAtLeast(0))
    val startCoords = charCoordinatesMap[Pair(startPos.lineIndex, s)]

    val startRect = if (startCoords != null && startCoords.isAttached) {
        val b = startCoords.boundsInWindow()
        Rect(left = b.left, top = b.top, right = b.right, bottom = b.top)
    } else Rect.Zero

    val endLine = rawLines.getOrNull(endPos.lineIndex) ?: ""
    val e = (endPos.charIndex - 1).coerceIn(0, (endLine.length - 1).coerceAtLeast(0))
    val endCoords = charCoordinatesMap[Pair(endPos.lineIndex, e)]

    val endRect = if (endCoords != null && endCoords.isAttached) {
        val b = endCoords.boundsInWindow()
        Rect(left = b.left, top = b.bottom, right = b.right, bottom = b.bottom)
    } else Rect.Zero

    return Pair(startRect, endRect)
}

/**
 * 诗词作品详情页
 *
 * 阶段五 B 全面升级：
 * 1. 词牌、词题与标题主副层级分明，避免重复；
 * 2. 小序题记独立雅致区块展示，空值不占位；
 * 3. 遵照格律验证行数后进行绝句、律诗分联分组；其他退回安全自然分行；
 * 4. 古文散文支持自然段首行缩进（TextIndent）与段落留白；
 * 5. 顶栏右侧新增「阅读版式」设置按钮，调出半屏设置面板，正文即时预览；
 * 6. 选本上一首/下一首平滑切篇与首尾禁用控制。
 */
@Composable
fun DetailScreen(
    work: Work,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onBack: () -> Unit,
    onPreviousWork: (() -> Unit)? = null,
    onNextWork: (() -> Unit)? = null,
    hasPrevious: Boolean = false,
    hasNext: Boolean = false,
    preferences: ReadingPreferences = ReadingPreferences.Default,
    onPreferencesChange: ((ReadingPreferences) -> Unit)? = null,
    onResetPreferences: (() -> Unit)? = null,
    customFontRepository: CustomFontRepository? = null,
    auxiliaryContent: AuxiliaryContent? = null,
    isAuxiliaryLoading: Boolean = false,
    contentStatus: DetailContentStatus = if (work.content.isNotBlank()) DetailContentStatus.SUCCESS else DetailContentStatus.LOADING,
    onRetryLoad: (() -> Unit)? = null,
    dictionaryQueryChannel: Channel<String>? = null,
    onAuthorClick: ((String) -> Unit)? = null,
    onDynastyClick: ((eraId: String?, dynastyName: String) -> Unit)? = null,
    onCipaiClick: ((cipaiId: String?, cipaiName: String) -> Unit)? = null,
    onClassicClick: (() -> Unit)? = null,
    classicName: String? = null,
    classicNames: Set<String> = emptySet(),
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    var showSettingsSheet by rememberSaveable { mutableStateOf(false) }
    var showShareDialog by rememberSaveable { mutableStateOf(false) }
    var showAuxiliaryPanel by rememberSaveable { mutableStateOf(false) }
    var selectedAuxiliaryTab by rememberSaveable { mutableStateOf(AuxiliaryTab.ANNOTATION) }

    // 在线字典状态
    var showDictionaryPanel by rememberSaveable { mutableStateOf(false) }
    var dictionaryUiState by remember { mutableStateOf<DictionaryUiState>(DictionaryUiState.Idle) }
    val coroutineScope = rememberCoroutineScope()
    var customShareContent by remember { mutableStateOf<String?>(null) }

    // 诗词正文选词与文字选择状态（纯诗云自定义菜单，零系统原生浮动菜单）
    var activePoemSelection by remember { mutableStateOf<PoemSelectedText?>(null) }
    var isDraggingHandle by remember { mutableStateOf(false) }
    val layoutRegistry = remember { PoemTextLayoutRegistry() }
    val charCoordinatesMap = remember { mutableMapOf<Pair<Int, Int>, LayoutCoordinates>() }
    var poemAreaCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val clipboardManager = LocalClipboardManager.current

    fun performDictionaryQuery(rawKw: String) {
        val clean = PoemTextSelectionHelper.cleanPunctuation(rawKw)
        if (clean.isBlank()) return
        activePoemSelection = null
        showDictionaryPanel = true
        showAuxiliaryPanel = false
        dictionaryUiState = DictionaryUiState.Loading(clean)
        coroutineScope.launch {
            val result = OnlineDictionaryService.instance.query(clean)
            dictionaryUiState = result.fold(
                onSuccess = { entry -> DictionaryUiState.Success(entry) },
                onFailure = { err -> DictionaryUiState.Error(clean, err.message ?: "查询失败，请稍后重试") },
            )
        }
    }

    // 监听系统文本工具栏 [查字典] Intent 触发事件
    LaunchedEffect(dictionaryQueryChannel) {
        dictionaryQueryChannel?.receiveAsFlow()?.collect { kw ->
            if (kw.isNotBlank()) {
                performDictionaryQuery(kw)
            }
        }
    }

    // 当作品 ID 变更时（如通过小组件热唤醒换篇或选本切篇），重置正文滚动条与面板状态
    LaunchedEffect(work.id) {
        scrollState.scrollTo(0)
        showAuxiliaryPanel = false
        showSettingsSheet = false
        showShareDialog = false
        showDictionaryPanel = false
        customShareContent = null
        activePoemSelection = null
        isDraggingHandle = false
        layoutRegistry.lines.clear()
        charCoordinatesMap.clear()
    }

    // 当存在文本选区、辅助内容面板或字典面板展开时，系统返回键优先收起
    BackHandler(enabled = activePoemSelection != null || showAuxiliaryPanel || showDictionaryPanel) {
        if (activePoemSelection != null) {
            activePoemSelection = null
        } else if (showDictionaryPanel) {
            AppLogger.interaction("DetailScreen", "SystemBack", "CloseDictionaryPanel", "SUCCESS", "系统返回键收起字典面板")
            showDictionaryPanel = false
        } else if (showAuxiliaryPanel) {
            AppLogger.interaction("DetailScreen", "SystemBack", "CloseAuxiliaryPanel", "SUCCESS", "系统返回键收起辅助面板")
            showAuxiliaryPanel = false
        }
    }

    // 双击收藏轻量反馈状态
    var feedbackTrigger by remember { mutableIntStateOf(0) }
    var feedbackIsFavorite by remember { mutableStateOf(false) }
    val feedbackAlpha = remember { Animatable(0f) }
    val feedbackScale = remember { Animatable(0.7f) }

    LaunchedEffect(feedbackTrigger) {
        if (feedbackTrigger > 0) {
            feedbackAlpha.snapTo(0f)
            feedbackScale.snapTo(0.7f)
            launch {
                feedbackScale.animateTo(
                    targetValue = 1.0f,
                    animationSpec = spring(dampingRatio = 0.65f, stiffness = 450f),
                )
            }
            feedbackAlpha.animateTo(1f, animationSpec = tween(150))
            delay(500)
            feedbackAlpha.animateTo(0f, animationSpec = tween(250))
        }
    }

    val surfaceColor = MaterialTheme.colorScheme.surface
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val activeFont = LocalAppFontFamily.current

    // 将全局阅读偏好动态解析为当前排版契约配置
    val layoutConfig = remember(preferences, surfaceColor, onSurfaceColor, activeFont) {
        preferences.toPoemLayoutConfig(
            themeSurface = surfaceColor,
            themeOnSurface = onSurfaceColor,
            activeFontFamily = activeFont,
        )
    }

    // ========== 状态变动响应式监听（仅在值实质变化时记录日志） ==========
    LaunchedEffect(isFavorite) {
        AppLogger.stateChange("DetailScreen", "FavoriteStatus", if (isFavorite) "已收藏" else "未收藏", "作品ID=${work.id}, 标题=${work.title}")
    }

    LaunchedEffect(showAuxiliaryPanel) {
        AppLogger.stateChange("DetailScreen", "AuxiliaryPanelVisible", showAuxiliaryPanel, "当前标签=${selectedAuxiliaryTab.displayName}")
    }

    LaunchedEffect(selectedAuxiliaryTab) {
        if (showAuxiliaryPanel) {
            AppLogger.stateChange("DetailScreen", "SelectedAuxiliaryTab", selectedAuxiliaryTab.displayName, "作品ID=${work.id}")
        }
    }

    // 监听正文垂直滑动状态
    LaunchedEffect(scrollState.isScrollInProgress) {
        if (scrollState.isScrollInProgress) {
            AppLogger.gesture(null, "DetailScreen", "PoemScrollView", "SCROLL_START", "开始垂直滑动, 当前位移=${scrollState.value}/${scrollState.maxValue}")
        } else {
            AppLogger.gesture(null, "DetailScreen", "PoemScrollView", "SCROLL_END", "停止垂直滑动, 最终位移=${scrollState.value}/${scrollState.maxValue}")
        }
    }

    val contentAlpha = LocalContainerContentAlpha.current

    CompositionLocalProvider(LocalTextToolbar provides NoOpTextToolbar) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
        // 1. 底层：主阅读界面（包含顶部返回/设置/收藏栏、正文独立滚动卡片、底部辅助入口与选本控制栏）
        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = contentAlpha
                },
        ) {
            // 顶部操作栏（左侧极简返回键，右侧排版设置与收藏红心按钮，不再放置辅助内容入口）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = {
                        AppLogger.interaction("DetailScreen", "TopBackButton", "Click", "SUCCESS", "返回上一级页面")
                        onBack()
                    },
                    modifier = Modifier.size(48.dp),
                ) {
                    BackArrowIcon(tint = MaterialTheme.colorScheme.onSurface)
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    // 阅读版式调节按钮
                    IconButton(
                        onClick = {
                            AppLogger.interaction("DetailScreen", "TopSettingsButton", "Click", "SUCCESS", "呼出阅读版式设置弹窗")
                            showSettingsSheet = true
                        },
                        modifier = Modifier.size(48.dp),
                    ) {
                        SettingsSlidersIcon(tint = MaterialTheme.colorScheme.onSurface)
                    }

                    // 作品分享画卷按钮（全区域 48dp 响应，中式极简节点连线图标）
                    IconButton(
                        onClick = {
                            AppLogger.interaction("DetailScreen", "TopShareButton", "Click", "SUCCESS", "呼出作品分享画卷预览")
                            showShareDialog = true
                        },
                        modifier = Modifier.size(48.dp),
                    ) {
                        com.shi.yun.ui.share.ShareIcon(tint = MaterialTheme.colorScheme.onSurface)
                    }

                    // 收藏红心按钮（全区域 48dp 响应，并与正文双击共用同一收藏状态及视觉反馈动效）
                    val heartTint = LocalAppTheme.current.customTokens.heartFavoriteTint
                    IconButton(
                        onClick = {
                            val next = !isFavorite
                            AppLogger.interaction(
                                page = "DetailScreen",
                                widget = "TopFavoriteButton",
                                event = "Click",
                                result = "SUCCESS",
                                detail = "触发收藏切换: ID=${work.id}, 变动前=${if (isFavorite) "已收藏" else "未收藏"} -> 变动后=${if (next) "已收藏" else "未收藏"}"
                            )
                            onToggleFavorite()
                            feedbackIsFavorite = next
                            feedbackTrigger++
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .semantics {
                                contentDescription = FavoriteEmptyQuoteManager.FIRST_TIME_FAVORITE_HINT
                            },
                    ) {
                        FavoriteHeartIcon(
                            isFavorite = isFavorite,
                            tint = if (isFavorite) heartTint else MaterialTheme.colorScheme.outline,
                        )
                    }
                }
            }

            val density = LocalDensity.current
            val swipeThresholdPx = with(density) { 50.dp.toPx() }
            var horizontalDragAccumulator by remember { mutableFloatStateOf(0f) }
            var pageTurnDirection by remember { mutableStateOf<com.shi.yun.ui.home.SwipeDirection>(com.shi.yun.ui.home.SwipeDirection.NONE) }
            var isPageTurning by remember { mutableStateOf(false) }

            // 监听切篇完成，重置翻页锁定状态
            LaunchedEffect(work.id) {
                delay(330L)
                isPageTurning = false
            }

            val canSwipe = (hasPrevious || hasNext) && (onPreviousWork != null || onNextWork != null)
            val swipeModifier = if (canSwipe) {
                Modifier.pointerInput(hasPrevious, hasNext) {
                    detectHorizontalDragGestures(
                        onDragStart = {
                            horizontalDragAccumulator = 0f
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            horizontalDragAccumulator += dragAmount
                            if (abs(horizontalDragAccumulator) > swipeThresholdPx) {
                                change.consume()
                            }
                        },
                        onDragEnd = {
                            if (!isPageTurning) {
                                if (horizontalDragAccumulator < -swipeThresholdPx && hasNext) {
                                    pageTurnDirection = com.shi.yun.ui.home.SwipeDirection.NEXT
                                    isPageTurning = true
                                    AppLogger.interaction("DetailScreen", "PoemArea", "SwipeNext", "SUCCESS", "水平向左滑仿真翻页切换下一首")
                                    onNextWork?.invoke()
                                } else if (horizontalDragAccumulator > swipeThresholdPx && hasPrevious) {
                                    pageTurnDirection = com.shi.yun.ui.home.SwipeDirection.PREVIOUS
                                    isPageTurning = true
                                    AppLogger.interaction("DetailScreen", "PoemArea", "SwipePrev", "SUCCESS", "水平向右滑仿真翻页切换上一首")
                                    onPreviousWork?.invoke()
                                }
                            }
                            horizontalDragAccumulator = 0f
                        },
                        onDragCancel = {
                            horizontalDragAccumulator = 0f
                        }
                    )
                }
            } else Modifier

            // 详情内容可滚动区域（支持双击收藏 + 仿真翻页水平滑动切篇：左滑下一篇自然翻出，右滑上一篇自然翻出）
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .then(swipeModifier)
                    .pointerInput(work.id, isFavorite, activePoemSelection != null) {
                        if (activePoemSelection != null) {
                            detectTapGestures(
                                onTap = {
                                    activePoemSelection = null
                                },
                            )
                        } else {
                            detectTapGestures(
                                onDoubleTap = {
                                    val next = !isFavorite
                                    onToggleFavorite()
                                    feedbackIsFavorite = next
                                    feedbackTrigger++
                                },
                            )
                        }
                    },
                contentAlignment = Alignment.TopCenter,
            ) {
                // 仿真纸张书卷翻页切换动效
                AnimatedContent(
                    targetState = work,
                    transitionSpec = {
                        val isNext = pageTurnDirection == com.shi.yun.ui.home.SwipeDirection.NEXT
                        if (pageTurnDirection != com.shi.yun.ui.home.SwipeDirection.NONE) {
                            (slideInHorizontally(
                                initialOffsetX = { fullWidth -> if (isNext) fullWidth else -fullWidth },
                                animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing)
                            ) + fadeIn(animationSpec = tween(260))).togetherWith(
                                slideOutHorizontally(
                                    targetOffsetX = { fullWidth -> if (isNext) -fullWidth / 3 else fullWidth / 3 },
                                    animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing)
                                ) + fadeOut(animationSpec = tween(220)) + scaleOut(
                                    targetScale = 0.94f,
                                    transformOrigin = if (isNext) TransformOrigin(0f, 0.5f) else TransformOrigin(1f, 0.5f)
                                )
                            )
                        } else {
                            fadeIn(animationSpec = tween(180)).togetherWith(fadeOut(animationSpec = tween(180)))
                        }
                    },
                    label = "PoemPageTurn",
                    modifier = Modifier.fillMaxSize(),
                ) { currentWork ->
                    val pageScrollState = rememberScrollState()

                    val isVerticalMode = layoutConfig.isVertical && currentWork.genre != Genre.WEN && currentWork.layout != LayoutType.PROSE

                    // 竖排/横排切换或垂直滚动时同步刷新手柄与胶囊窗口坐标，保持手柄紧贴文字边界
                    LaunchedEffect(pageScrollState.value) {
                        val sel = activePoemSelection
                        if (sel != null && !isVerticalMode && !isDraggingHandle) {
                            val handlePair = calculateRegistryHandlePair(layoutRegistry, sel.startPos, sel.endPos)
                            val bounds = combineHandleBounds(handlePair.first, handlePair.second)
                            if (bounds != Rect.Zero) {
                                activePoemSelection = sel.copy(
                                    selectionBoundsInWindow = bounds,
                                    startHandleRect = handlePair.first,
                                    endHandleRect = handlePair.second,
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .onGloballyPositioned { poemAreaCoordinates = it }
                    ) {
                        // 正文阅读区域：屏蔽系统原生菜单，纯净中式字词识别与浮动操作胶囊，排版零位移
                        Column(
                            modifier = Modifier
                                .widthIn(max = 600.dp)
                                .fillMaxWidth()
                                .align(Alignment.TopCenter)
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                .verticalScroll(pageScrollState)
                                .padding(horizontal = layoutConfig.horizontalPadding, vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            // 1. 标题与作者信息层级
                            PoemTitleSection(
                                work = currentWork,
                                config = layoutConfig,
                                onAuthorClick = onAuthorClick,
                                onDynastyClick = onDynastyClick,
                                onCipaiClick = onCipaiClick,
                                onClassicClick = onClassicClick,
                                classicName = classicName,
                                classicNames = classicNames,
                            )

                            // 2. 小序 / 题记区块（若存在且不为空白，且过滤脏数据 "null"）
                            val preface = currentWork.preface?.trim()?.takeIf { it.isNotEmpty() && it != "null" }
                            if (preface != null) {
                                Spacer(modifier = Modifier.height(20.dp))
                                PoemPrefaceSection(preface = preface)
                            }

                            Spacer(modifier = Modifier.height(28.dp))

                            // 3. 完整正文排版（根据体裁与排版契约动态渲染，受全屏统一透明度驱动，绝不修改原始数据）
                            PoemContentLayout(
                                work = currentWork,
                                config = layoutConfig,
                                contentStatus = contentStatus,
                                onRetryLoad = onRetryLoad,
                                activeSelection = activePoemSelection,
                                onSelectText = { activePoemSelection = it },
                                onClearSelection = { activePoemSelection = null },
                                layoutRegistry = layoutRegistry,
                                charCoordinatesMap = charCoordinatesMap,
                            )

                            // 底部留白，保障视觉呼吸感
                            Spacer(modifier = Modifier.height(32.dp))
                        }

                        // 独立悬浮手柄层（Overlay），完全独立于 Column 与正文排版树，排版零位移
                        val currentCoords = poemAreaCoordinates
                        val currentSel = activePoemSelection
                        if (currentSel != null && currentSel.isLongPressWithHandles && currentCoords != null && currentCoords.isAttached) {
                            PoemSelectionHandlesOverlay(
                                selection = currentSel,
                                rootCoordinates = currentCoords,
                                isVertical = isVerticalMode,
                                onDragStarted = { isDraggingHandle = true },
                                onDragFinished = {
                                    isDraggingHandle = false
                                    val sel = activePoemSelection ?: return@PoemSelectionHandlesOverlay
                                    if (isVerticalMode) {
                                        val rawLines = currentWork.content.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
                                        val handlePair = calculateVerticalHandlePair(charCoordinatesMap, rawLines, sel.startPos, sel.endPos)
                                        val bounds = combineHandleBounds(handlePair.first, handlePair.second)
                                        activePoemSelection = sel.copy(
                                            selectionBoundsInWindow = if (bounds != Rect.Zero) bounds else sel.selectionBoundsInWindow,
                                            startHandleRect = handlePair.first,
                                            endHandleRect = handlePair.second,
                                        )
                                    } else {
                                        val handlePair = calculateRegistryHandlePair(layoutRegistry, sel.startPos, sel.endPos)
                                        val bounds = combineHandleBounds(handlePair.first, handlePair.second)
                                        activePoemSelection = sel.copy(
                                            selectionBoundsInWindow = if (bounds != Rect.Zero) bounds else sel.selectionBoundsInWindow,
                                            startHandleRect = handlePair.first,
                                            endHandleRect = handlePair.second,
                                        )
                                    }
                                },
                                onDragStartHandle = { pointerInWindow ->
                                    val sel = activePoemSelection ?: return@PoemSelectionHandlesOverlay
                                    if (isVerticalMode) {
                                        val rawLines = currentWork.content.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
                                        val newStartPos = findVerticalStartPosition(pointerInWindow, charCoordinatesMap, rawLines)
                                        if (newStartPos != null && newStartPos < sel.endPos) {
                                            val text = PoemTextSelectionHelper.extractTextBetween(newStartPos, sel.endPos) { lineIdx ->
                                                rawLines.getOrNull(lineIdx)
                                            }
                                            if (text.isNotEmpty()) {
                                                val handlePair = calculateVerticalHandlePair(charCoordinatesMap, rawLines, newStartPos, sel.endPos)
                                                activePoemSelection = sel.copy(
                                                    startLineIndex = newStartPos.lineIndex,
                                                    startCharIndex = newStartPos.charIndex,
                                                    fullLine = rawLines.getOrNull(newStartPos.lineIndex) ?: sel.fullLine,
                                                    selectedText = text,
                                                    cleanKeyword = PoemTextSelectionHelper.cleanPunctuation(text),
                                                    startHandleRect = handlePair.first,
                                                    endHandleRect = handlePair.second,
                                                )
                                            }
                                        }
                                    } else {
                                        val newStartPos = layoutRegistry.findStartPosition(pointerInWindow)
                                        if (newStartPos != null && newStartPos < sel.endPos) {
                                            val text = PoemTextSelectionHelper.extractTextBetween(newStartPos, sel.endPos) { lineIdx ->
                                                layoutRegistry.lines[lineIdx]?.lineText
                                            }
                                            if (text.isNotEmpty()) {
                                                val handlePair = calculateRegistryHandlePair(layoutRegistry, newStartPos, sel.endPos)
                                                activePoemSelection = sel.copy(
                                                    startLineIndex = newStartPos.lineIndex,
                                                    startCharIndex = newStartPos.charIndex,
                                                    fullLine = layoutRegistry.lines[newStartPos.lineIndex]?.lineText ?: sel.fullLine,
                                                    selectedText = text,
                                                    cleanKeyword = PoemTextSelectionHelper.cleanPunctuation(text),
                                                    startHandleRect = handlePair.first,
                                                    endHandleRect = handlePair.second,
                                                )
                                            }
                                        }
                                    }
                                },
                                onDragEndHandle = { pointerInWindow ->
                                    val sel = activePoemSelection ?: return@PoemSelectionHandlesOverlay
                                    if (isVerticalMode) {
                                        val rawLines = currentWork.content.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
                                        val newEndPos = findVerticalEndPosition(pointerInWindow, charCoordinatesMap, rawLines)
                                        if (newEndPos != null && newEndPos > sel.startPos) {
                                            val text = PoemTextSelectionHelper.extractTextBetween(sel.startPos, newEndPos) { lineIdx ->
                                                rawLines.getOrNull(lineIdx)
                                            }
                                            if (text.isNotEmpty()) {
                                                val handlePair = calculateVerticalHandlePair(charCoordinatesMap, rawLines, sel.startPos, newEndPos)
                                                activePoemSelection = sel.copy(
                                                    endLineIndex = newEndPos.lineIndex,
                                                    endCharIndex = newEndPos.charIndex,
                                                    selectedText = text,
                                                    cleanKeyword = PoemTextSelectionHelper.cleanPunctuation(text),
                                                    startHandleRect = handlePair.first,
                                                    endHandleRect = handlePair.second,
                                                )
                                            }
                                        }
                                    } else {
                                        val newEndPos = layoutRegistry.findEndPosition(pointerInWindow)
                                        if (newEndPos != null && newEndPos > sel.startPos) {
                                            val text = PoemTextSelectionHelper.extractTextBetween(sel.startPos, newEndPos) { lineIdx ->
                                                layoutRegistry.lines[lineIdx]?.lineText
                                            }
                                            if (text.isNotEmpty()) {
                                                val handlePair = calculateRegistryHandlePair(layoutRegistry, sel.startPos, newEndPos)
                                                activePoemSelection = sel.copy(
                                                    endLineIndex = newEndPos.lineIndex,
                                                    endCharIndex = newEndPos.charIndex,
                                                    selectedText = text,
                                                    cleanKeyword = PoemTextSelectionHelper.cleanPunctuation(text),
                                                    startHandleRect = handlePair.first,
                                                    endHandleRect = handlePair.second,
                                                )
                                            }
                                        }
                                    }
                                }
                            )
                        }
                    }
                }

                // 浮层遮罩拦截层：当辅助面板或字典面板展开时，正文区域覆盖遮罩
                // 点击正文区域收起面板，同时阻断点击事件下透，防止误触发双击收藏或滑动
                // 仅覆盖正文区域，不覆盖底部栏，避免拦截底部三个入口或在展开动画期间误触关闭
                if (showAuxiliaryPanel || showDictionaryPanel) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onTap = {
                                        activePoemSelection = null
                                        if (showDictionaryPanel) {
                                            AppLogger.interaction("DetailScreen", "ScrimLayer", "Click", "SUCCESS", "点击正文遮罩区域收起字典面板")
                                            showDictionaryPanel = false
                                        }
                                        if (showAuxiliaryPanel) {
                                            AppLogger.interaction("DetailScreen", "ScrimLayer", "Click", "SUCCESS", "点击正文遮罩区域收起辅助面板")
                                            showAuxiliaryPanel = false
                                        }
                                    }
                                )
                            }
                    )
                }
            }

            // 底部操作栏：辅助内容三大入口 [注释] [译文] [赏析]，居中纯净
            DetailBottomBar(
                onToggleAuxiliary = { tab ->
                    if (showDictionaryPanel) {
                        showDictionaryPanel = false
                    }
                    val isClosing = showAuxiliaryPanel && selectedAuxiliaryTab == tab
                    AppLogger.interaction(
                        page = "DetailScreen",
                        widget = "DetailBottomBar",
                        event = "ToggleAuxiliaryTab",
                        result = "SUCCESS",
                        detail = "点击入口 [${tab.displayName}], 操作=${if (isClosing) "收起面板" else "展开/切换面板"}"
                    )
                    if (isClosing) {
                        showAuxiliaryPanel = false
                    } else {
                        selectedAuxiliaryTab = tab
                        showAuxiliaryPanel = true
                    }
                },
                currentTab = if (showAuxiliaryPanel) selectedAuxiliaryTab else null,
            )
        }

        // 2. 独立固定高度底部浮层面板（Overlay！绝对悬浮在正文下方，不挤压正文、不改变正文布局与滚动位置）
        androidx.compose.animation.AnimatedVisibility(
            visible = showAuxiliaryPanel,
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = tween(durationMillis = 240),
            ) + fadeIn(animationSpec = tween(180)),
            exit = slideOutVertically(
                targetOffsetY = { it },
                animationSpec = tween(durationMillis = 200),
            ) + fadeOut(animationSpec = tween(150)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            AuxiliaryContentPanel(
                auxiliary = auxiliaryContent,
                selectedTab = selectedAuxiliaryTab,
                onTabSelected = { selectedAuxiliaryTab = it },
                isLoading = isAuxiliaryLoading,
                fontSize = layoutConfig.auxiliaryFontSize,
                lineHeight = layoutConfig.auxiliaryLineHeight,
            )
        }

        // 2.5 独立固定高度在线字典浮层面板（Overlay！绝对悬浮在正文下方，不挤压正文、不改变底层滚动位置）
        androidx.compose.animation.AnimatedVisibility(
            visible = showDictionaryPanel,
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = tween(durationMillis = 240),
            ) + fadeIn(animationSpec = tween(180)),
            exit = slideOutVertically(
                targetOffsetY = { it },
                animationSpec = tween(durationMillis = 200),
            ) + fadeOut(animationSpec = tween(150)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            DictionaryPanel(
                state = dictionaryUiState,
                onQuery = { kw -> performDictionaryQuery(kw) },
                onClose = { showDictionaryPanel = false },
                fontSize = layoutConfig.auxiliaryFontSize,
                lineHeight = layoutConfig.auxiliaryLineHeight,
            )
        }

        // 3. 收藏轻量浮层反馈（居中展示心形与提示，温润宣纸卡片质感，自动柔和淡出）
        if (feedbackAlpha.value > 0f) {
            val appTheme = LocalAppTheme.current
            val isDark = appTheme.themeId.isDark
            val cardBg = appTheme.customTokens.cardBackground.copy(alpha = if (isDark) 0.96f else 0.95f)
            val borderColor = appTheme.customTokens.cardBorder
            val textColor = MaterialTheme.colorScheme.onSurface

            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .graphicsLayer {
                        alpha = feedbackAlpha.value
                        scaleX = feedbackScale.value
                        scaleY = feedbackScale.value
                    }
                    .shadow(
                        elevation = 6.dp,
                        shape = RoundedCornerShape(16.dp),
                        spotColor = Color.Black.copy(alpha = 0.08f),
                        ambientColor = Color.Black.copy(alpha = 0.04f),
                    )
                    .clip(RoundedCornerShape(16.dp))
                    .background(cardBg)
                    .border(
                        width = 0.6.dp,
                        color = borderColor,
                        shape = RoundedCornerShape(16.dp),
                    )
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FavoriteHeartIcon(
                        isFavorite = feedbackIsFavorite,
                        tint = if (feedbackIsFavorite) appTheme.customTokens.heartFavoriteTint else MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(36.dp),
                    )
                    Text(
                        text = if (feedbackIsFavorite) "已收藏" else "已取消收藏",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = textColor,
                    )
                }
            }
        }
    }

    // 诗云选词专属浮动胶囊操作条（纯中式视觉风格，零系统原生菜单，拖动手柄期间隐蔽胶囊）
    if (!isDraggingHandle) {
        val isVerticalCapsuleMode = layoutConfig.isVertical && work.genre != Genre.WEN && work.layout != LayoutType.PROSE
        fun resolveUpdatedHandles(updated: PoemSelectedText): Pair<Rect, Rect>? {
            if (!updated.isLongPressWithHandles) return null
            return if (isVerticalCapsuleMode) {
                val rawLines = work.content.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
                calculateVerticalHandlePair(charCoordinatesMap, rawLines, updated.startPos, updated.endPos)
            } else {
                calculateRegistryHandlePair(layoutRegistry, updated.startPos, updated.endPos)
            }
        }

        activePoemSelection?.let { selection ->
            PoemSelectionActionCapsule(
                selected = selection,
                onQueryDictionary = {
                    val kw = selection.cleanKeyword
                    activePoemSelection = null
                    performDictionaryQuery(kw)
                },
                onCopy = {
                    clipboardManager.setText(AnnotatedString(selection.selectedText))
                    activePoemSelection = null
                },
                onShare = {
                    customShareContent = selection.selectedText
                    activePoemSelection = null
                    showShareDialog = true
                },
                onSelectWholeClause = {
                    val whole = PoemTextSelectionHelper.selectWholeClause(selection)
                    val handles = resolveUpdatedHandles(whole)
                    val updatedBounds = handles?.let { combineHandleBounds(it.first, it.second) }?.takeIf { it != Rect.Zero }
                    activePoemSelection = whole.copy(
                        isLongPressWithHandles = selection.isLongPressWithHandles,
                        selectionBoundsInWindow = updatedBounds ?: whole.selectionBoundsInWindow,
                        startHandleRect = handles?.first ?: selection.startHandleRect,
                        endHandleRect = handles?.second ?: selection.endHandleRect,
                    )
                },
                onShrinkToSingle = {
                    val single = PoemTextSelectionHelper.shrinkToSingleChar(selection)
                    val handles = resolveUpdatedHandles(single)
                    val updatedBounds = handles?.let { combineHandleBounds(it.first, it.second) }?.takeIf { it != Rect.Zero }
                    activePoemSelection = single.copy(
                        isLongPressWithHandles = selection.isLongPressWithHandles,
                        selectionBoundsInWindow = updatedBounds ?: single.selectionBoundsInWindow,
                        startHandleRect = handles?.first ?: selection.startHandleRect,
                        endHandleRect = handles?.second ?: selection.endHandleRect,
                    )
                },
                onExpandLeft = {
                    val expanded = PoemTextSelectionHelper.expandLeft(selection)
                    val handles = resolveUpdatedHandles(expanded)
                    activePoemSelection = expanded.copy(
                        startHandleRect = handles?.first ?: expanded.startHandleRect,
                        endHandleRect = handles?.second ?: expanded.endHandleRect,
                    )
                },
                onShrinkLeft = {
                    val shrunk = PoemTextSelectionHelper.shrinkLeft(selection)
                    val handles = resolveUpdatedHandles(shrunk)
                    activePoemSelection = shrunk.copy(
                        startHandleRect = handles?.first ?: shrunk.startHandleRect,
                        endHandleRect = handles?.second ?: shrunk.endHandleRect,
                    )
                },
                onExpandRight = {
                    val expanded = PoemTextSelectionHelper.expandRight(selection)
                    val handles = resolveUpdatedHandles(expanded)
                    activePoemSelection = expanded.copy(
                        startHandleRect = handles?.first ?: expanded.startHandleRect,
                        endHandleRect = handles?.second ?: expanded.endHandleRect,
                    )
                },
                onShrinkRight = {
                    val shrunk = PoemTextSelectionHelper.shrinkRight(selection)
                    val handles = resolveUpdatedHandles(shrunk)
                    activePoemSelection = shrunk.copy(
                        startHandleRect = handles?.first ?: shrunk.startHandleRect,
                        endHandleRect = handles?.second ?: shrunk.endHandleRect,
                    )
                },
                onDismiss = {
                    activePoemSelection = null
                },
            )
        }
    }

    // 呼出个性化阅读版式调节半屏弹窗
    if (showSettingsSheet && onPreferencesChange != null) {
        ReadingSettingsSheet(
            preferences = preferences,
            onPreferencesChange = onPreferencesChange,
            onResetToDefault = { onResetPreferences?.invoke() },
            onDismissRequest = { showSettingsSheet = false },
            customFontRepository = customFontRepository,
        )
    }

    // 呼出作品分享画卷全屏预览弹窗
    if (showShareDialog) {
        val shareWork = if (!customShareContent.isNullOrBlank()) {
            work.copy(content = customShareContent!!)
        } else {
            work
        }
        com.shi.yun.ui.share.PoemSharePreviewDialog(
            work = shareWork,
            preferences = preferences,
            onDismiss = {
                showShareDialog = false
                customShareContent = null
            },
            customFontRepository = customFontRepository,
            isVertical = layoutConfig.isVertical,
        )
    }
    }
}

/**
 * 底部操作栏：辅助内容四大入口 [注] [译] [赏] [背景]，严格居中，直接响应，即触即开
 */
@Composable
private fun DetailBottomBar(
    onToggleAuxiliary: (AuxiliaryTab) -> Unit,
    currentTab: AuxiliaryTab?,
    modifier: Modifier = Modifier,
) {
    val activeFont = LocalAppFontFamily.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AuxiliaryTab.entries.forEach { tab ->
                val isSelected = currentTab == tab
                Surface(
                    onClick = { onToggleAuxiliary(tab) },
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.30f)
                    },
                    border = BorderStroke(
                        0.6.dp,
                        if (isSelected) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)
                        },
                    ),
                    modifier = Modifier.defaultMinSize(minWidth = 56.dp, minHeight = 36.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = tab.shortName,
                            fontSize = 14.sp,
                            fontFamily = activeFont,
                            fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                            },
                        )
                    }
                }
            }
        }
    }
}

/**
 * 诗词标题与元信息分层排版（支持点击作者进作者页、点击朝代进时代筛选、点击词牌进词牌筛选）
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PoemTitleSection(
    work: Work,
    config: PoemLayoutConfig = PoemLayoutConfig.Default,
    onAuthorClick: ((String) -> Unit)? = null,
    onDynastyClick: ((eraId: String?, dynastyName: String) -> Unit)? = null,
    onCipaiClick: ((cipaiId: String?, cipaiName: String) -> Unit)? = null,
    onClassicClick: (() -> Unit)? = null,
    classicName: String? = null,
    classicNames: Set<String> = emptySet(),
) {
    val isClassicWork = !classicName.isNullOrBlank()
    val (primaryTitle, subtitle) = remember(work, isClassicWork) {
        if (isClassicWork) {
            Pair(work.title, work.subtitle?.trim()?.takeIf { it.isNotEmpty() && it != "null" })
        } else {
            resolveTitleAndSubtitle(work)
        }
    }
    val activeFont = LocalAppFontFamily.current
    val rawCipai = if (isClassicWork) null else work.cipai?.trim()?.takeIf { it.isNotEmpty() && it != "null" }
    val isCipaiClickable = !isClassicWork && onCipaiClick != null && rawCipai != null && (work.cipaiId != null || work.genre == Genre.CI)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth(),
    ) {
        // 主标题 / 词牌 (120% 正文字号联动，词作可点击词牌跳转分类页)
        Text(
            text = primaryTitle,
            style = MaterialTheme.typography.headlineMedium.copy(
                fontFamily = activeFont,
                fontSize = config.titleFontSize,
                lineHeight = (config.titleFontSize.value * 1.30f).sp,
            ),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = if (isCipaiClickable) {
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        AppLogger.interaction("DetailScreen", "TitleCipai", "Click", "SUCCESS", "点击词牌跳转: $rawCipai (${work.cipaiId})")
                        onCipaiClick.invoke(work.cipaiId, rawCipai)
                    }
                    .semantics { contentDescription = "词牌：$rawCipai" }
                    .padding(horizontal = 10.dp, vertical = 2.dp)
            } else {
                Modifier
            },
        )

        // 词题 / 副标题（避免与主标题重复）
        if (!subtitle.isNullOrBlank() && subtitle != primaryTitle) {
            Spacer(modifier = Modifier.height(6.dp))
            val subFontSize = (config.bodyFontSize.value * DetailTypographyScale.SUBTITLE_RATIO).sp
            Text(
                text = subtitle,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = activeFont,
                    fontSize = subFontSize,
                    lineHeight = (subFontSize.value * 1.35f).sp,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 元信息层级：典籍单篇展示“收录于：{典籍名}”，普通诗词展示“〔朝代〕作者 · 体裁”
        val metaStyle = MaterialTheme.typography.bodySmall.copy(
            fontFamily = activeFont,
            fontSize = config.authorFontSize,
            lineHeight = (config.authorFontSize.value * 1.35f).sp,
        )
        if (isClassicWork) {
            val displayClassicName = classicName.trim()
            val isClassicClickable = onClassicClick != null
            Text(
                text = "收录于：$displayClassicName",
                style = metaStyle,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .then(
                        if (isClassicClickable) {
                            Modifier.clickable {
                                AppLogger.interaction(
                                    "DetailScreen",
                                    "HeaderClassicSource",
                                    "Click",
                                    "SUCCESS",
                                    "点击典籍收录跳转: $displayClassicName",
                                )
                                onClassicClick.invoke()
                            }
                        } else {
                            Modifier
                        },
                    )
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            )
        } else {
            val dynastyText = work.dynasty.trim()
            val displayAuthors = remember(work.authorRefs, work.author) {
                if (work.authorRefs.isNotEmpty()) {
                    work.authorRefs
                } else {
                    val raw = work.author.trim()
                    if (raw.isNotEmpty()) listOf(WorkAuthorRef(id = "", name = raw)) else emptyList()
                }
            }
            val isDynastyClickable = onDynastyClick != null && dynastyText.isNotEmpty()

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalArrangement = Arrangement.Center,
            ) {
                if (dynastyText.isNotEmpty()) {
                    Text(
                        text = "〔",
                        style = metaStyle,
                        color = MaterialTheme.colorScheme.outline,
                    )
                    Text(
                        text = dynastyText,
                        style = metaStyle,
                        fontWeight = if (isDynastyClickable) FontWeight.Medium else FontWeight.Normal,
                        color = if (isDynastyClickable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        modifier = if (isDynastyClickable) {
                            Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable {
                                    AppLogger.interaction("DetailScreen", "HeaderDynasty", "Click", "SUCCESS", "点击朝代跳转: $dynastyText (${work.eraId})")
                                    onDynastyClick?.invoke(work.eraId, dynastyText)
                                }
                                .padding(horizontal = 2.dp, vertical = 2.dp)
                        } else {
                            Modifier
                        },
                    )
                    Text(
                        text = "〕",
                        style = metaStyle,
                        color = MaterialTheme.colorScheme.outline,
                    )
                }

                displayAuthors.forEachIndexed { index, authorRef ->
                    if (index > 0) {
                        Text(
                            text = "、",
                            style = metaStyle,
                            color = MaterialTheme.colorScheme.outline,
                        )
                    }
                    val isPseudoAuthor = isPseudoClassicAuthor(authorRef.name, classicNames)
                    val isAuthorClickable = onAuthorClick != null &&
                        authorRef.id.isNotBlank() &&
                        authorRef.name != "佚名" &&
                        authorRef.name != "无名氏" &&
                        !isPseudoAuthor
                    Text(
                        text = authorRef.name,
                        style = metaStyle,
                        fontWeight = if (isAuthorClickable) FontWeight.Medium else FontWeight.Normal,
                        color = if (isAuthorClickable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        modifier = if (isAuthorClickable) {
                            Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable {
                                    AppLogger.interaction("DetailScreen", "HeaderAuthor", "Click", "SUCCESS", "点击作者跳转: ${authorRef.name} (${authorRef.id})")
                                    onAuthorClick.invoke(authorRef.id)
                                }
                                .padding(horizontal = 2.dp, vertical = 2.dp)
                        } else {
                            Modifier
                        },
                    )
                }

                val prefix = if (dynastyText.isNotEmpty() || displayAuthors.isNotEmpty()) " · " else ""
                Text(
                    text = "$prefix${work.genre.displayName}",
                    style = metaStyle,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
        }
    }
}

private fun isPseudoClassicAuthor(authorName: String, classicNames: Set<String>): Boolean {
    if (classicNames.isEmpty()) return false
    val normalized = authorName.trim().removePrefix("《").removeSuffix("》").trim()
    if (normalized.isEmpty()) return false
    return classicNames.any { it.trim().removePrefix("《").removeSuffix("》").trim() == normalized }
}

/**
 * 解析并拆分主标题与副标题，优先使用结构化 cipai 与 subtitle，并兼容含 · 的复合标题
 */
private fun resolveTitleAndSubtitle(work: Work): Pair<String, String?> {
    val rawCipai = work.cipai?.trim()?.takeIf { it.isNotEmpty() && it != "null" }
    val rawSubtitle = work.subtitle?.trim()?.takeIf { it.isNotEmpty() && it != "null" }

    if (!rawCipai.isNullOrEmpty()) {
        val sub = if (!rawSubtitle.isNullOrEmpty()) {
            rawSubtitle
        } else if (work.title.contains("·")) {
            val parts = work.title.split("·")
            if (parts.size >= 2 && parts[0].trim() == rawCipai) {
                parts.subList(1, parts.size).joinToString("·").trim()
            } else null
        } else null
        return Pair(rawCipai, sub)
    }

    if (work.title.contains("·")) {
        val parts = work.title.split("·")
        if (parts.size >= 2 && parts[0].isNotBlank()) {
            val main = parts[0].trim()
            val sub = parts.subList(1, parts.size).joinToString("·").trim()
            return Pair(main, sub.ifEmpty { null })
        }
    }

    return Pair(work.title, rawSubtitle.takeIf { !it.isNullOrBlank() })
}

/**
 * 小序 / 题记展示区块
 */
@Composable
private fun PoemPrefaceSection(
    preface: String,
    modifier: Modifier = Modifier,
) {
    val activeFont = LocalAppFontFamily.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(
                width = 0.8.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(8.dp),
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Column {
            Text(
                text = "【小序】",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = activeFont),
                color = MaterialTheme.colorScheme.secondary,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = preface,
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = activeFont),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * 诗词正文精细化排版组件
 *
 * 遵循严格原则：
 * 1. 绝不修改或截断原始正文文字与标点；
 * 2. 古文散文支持自然段落首行缩进（TextIndent）与段间距；
 * 3. 绝句验证 4 行后分两联；
 * 4. 律诗验证 8 行后分四联（首联、颔联、颈联、尾联）；
 * 5. 宋词若有明确 \n\n 则按分阕留白，否则安全保留原本行序与行距，绝不猜测切阕；
 * 6. 全面接入 PoemLayoutConfig 参数，支持字号、行距、字距、字重与边距；
 * 7. 纯诗云自定义点按/长按选词，完全屏蔽系统原生菜单，排版零位移。
 */
@Composable
private fun PoemContentLayout(
    work: Work,
    config: PoemLayoutConfig = PoemLayoutConfig.Default,
    contentStatus: DetailContentStatus = DetailContentStatus.SUCCESS,
    onRetryLoad: (() -> Unit)? = null,
    activeSelection: PoemSelectedText? = null,
    onSelectText: (PoemSelectedText) -> Unit = {},
    onClearSelection: () -> Unit = {},
    layoutRegistry: PoemTextLayoutRegistry? = null,
    charCoordinatesMap: MutableMap<Pair<Int, Int>, LayoutCoordinates>? = null,
    modifier: Modifier = Modifier,
) {
    val activeFont = config.fontFamily ?: LocalAppFontFamily.current

    when (contentStatus) {
        DetailContentStatus.LOADING -> {
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(vertical = 48.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "正文载入中…",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = activeFont,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
                        letterSpacing = 0.5.sp,
                    ),
                )
            }
            return
        }
        DetailContentStatus.NOT_FOUND -> {
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(vertical = 48.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "未找到该作品正文",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = activeFont,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
                        letterSpacing = 0.5.sp,
                    ),
                )
            }
            return
        }
        DetailContentStatus.ERROR -> {
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(vertical = 48.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = "正文载入失败",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = activeFont,
                        color = MaterialTheme.colorScheme.error,
                        letterSpacing = 0.5.sp,
                    ),
                )
                if (onRetryLoad != null) {
                    Button(
                        onClick = onRetryLoad,
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text(
                            text = "重新载入",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = activeFont),
                        )
                    }
                }
            }
            return
        }
        DetailContentStatus.SUCCESS -> {
            val rawContent = work.content
            if (rawContent.isBlank()) {
                Box(
                    modifier = modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "暂无正文内容",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = activeFont,
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
                            letterSpacing = 0.5.sp,
                        ),
                    )
                }
                return
            }
        }
    }

    val rawContent = work.content

    // 0. 竖排阅读分支：文字自右向左逐列排布，支持水平平滑滑动与字词智能识别
    if (config.isVertical) {
        VerticalPoemReadingLayout(
            work = work,
            config = config,
            activeSelection = activeSelection,
            onSelectText = onSelectText,
            onClearSelection = onClearSelection,
            charCoordinatesMap = charCoordinatesMap ?: remember { mutableMapOf() },
            modifier = modifier,
        )
        return
    }

    val isProse = work.genre == Genre.WEN || work.layout == LayoutType.PROSE

    // 1. 古文散文排版分支：自然段首行缩进两字符，左右两端对齐，末行自然左对齐，段落间应用 paragraphSpacing
    if (isProse) {
        val paragraphs = if (rawContent.contains("\n\n")) {
            rawContent.split("\n\n").map { it.trim() }.filter { it.isNotEmpty() }
        } else {
            rawContent.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
        }

        val baseStyle = MaterialTheme.typography.bodyLarge
        val textStyle = baseStyle.copy(
            fontSize = config.bodyFontSize,
            lineHeight = config.bodyLineHeight,
            letterSpacing = config.letterSpacing,
            fontFamily = config.fontFamily ?: baseStyle.fontFamily,
            fontWeight = config.fontWeight,
            textIndent = if (config.firstLineIndentSpaces > 0) {
                TextIndent(firstLine = config.bodyFontSize * config.firstLineIndentSpaces)
            } else TextIndent.None,
        )
        val textColor = config.textColor ?: MaterialTheme.colorScheme.onSurface

        Column(
            modifier = modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(config.paragraphSpacing),
        ) {
            paragraphs.forEachIndexed { pIdx, rawParagraph ->
                val cleanParagraph = rawParagraph.trim()
                    .removePrefix("　　")
                    .removePrefix("  ")
                SelectablePoemLineText(
                    text = cleanParagraph,
                    lineIndex = pIdx,
                    textStyle = textStyle,
                    textColor = textColor,
                    textAlign = TextAlign.Justify,
                    activeSelection = activeSelection,
                    onSelectText = onSelectText,
                    onClearSelection = onClearSelection,
                    layoutRegistry = layoutRegistry,
                    softWrap = true,
                    maxLines = Int.MAX_VALUE,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        return
    }

    // 2. 诗词类排版分支：以完整句子为基本换行单位，对仗两句优先同行，行宽受限时整句换行
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val textMeasurer = rememberTextMeasurer()
        val maxWidthPx = with(density) { maxWidth.toPx() }

        // 宋词排版分支：若原始文本有明确 \n\n，则按阕应用 stanzaSpacing；否则按原始换行应用 lineSpacing
        if (work.genre == Genre.CI) {
            if (rawContent.contains("\n\n")) {
                val stanzas = rawContent.split("\n\n").map { it.trim() }.filter { it.isNotEmpty() }
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(config.stanzaSpacing),
                ) {
                    stanzas.forEachIndexed { sIdx, stanza ->
                        val lines = stanza.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
                        PoemLineGroup(
                            lines = lines,
                            baseLineIndex = sIdx * 100,
                            config = config,
                            textMeasurer = textMeasurer,
                            maxWidthPx = maxWidthPx,
                            activeSelection = activeSelection,
                            onSelectText = onSelectText,
                            onClearSelection = onClearSelection,
                            layoutRegistry = layoutRegistry,
                        )
                    }
                }
                return@BoxWithConstraints
            }

            val lines = rawContent.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(config.lineSpacing),
            ) {
                PoemLineGroup(
                    lines = lines,
                    baseLineIndex = 0,
                    config = config,
                    textMeasurer = textMeasurer,
                    maxWidthPx = maxWidthPx,
                    activeSelection = activeSelection,
                    onSelectText = onSelectText,
                    onClearSelection = onClearSelection,
                    layoutRegistry = layoutRegistry,
                )
            }
            return@BoxWithConstraints
        }

        val lines = rawContent.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
        val layout = work.layout

        // 绝句：必须严格验证行数为 4 句才分两联
        if ((layout == LayoutType.FIVE_JUEJU || layout == LayoutType.SEVEN_JUEJU) && lines.size == 4) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(config.coupletSpacing),
            ) {
                PoemLineGroup(
                    lines = lines.subList(0, 2),
                    baseLineIndex = 0,
                    config = config,
                    textMeasurer = textMeasurer,
                    maxWidthPx = maxWidthPx,
                    activeSelection = activeSelection,
                    onSelectText = onSelectText,
                    onClearSelection = onClearSelection,
                    layoutRegistry = layoutRegistry,
                )
                PoemLineGroup(
                    lines = lines.subList(2, 4),
                    baseLineIndex = 10,
                    config = config,
                    textMeasurer = textMeasurer,
                    maxWidthPx = maxWidthPx,
                    activeSelection = activeSelection,
                    onSelectText = onSelectText,
                    onClearSelection = onClearSelection,
                    layoutRegistry = layoutRegistry,
                )
            }
            return@BoxWithConstraints
        }

        // 律诗：必须严格验证行数为 8 句才分四联
        if ((layout == LayoutType.FIVE_LVSHI || layout == LayoutType.SEVEN_LVSHI) && lines.size == 8) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(config.coupletSpacing),
            ) {
                PoemLineGroup(lines = lines.subList(0, 2), baseLineIndex = 0, config = config, textMeasurer = textMeasurer, maxWidthPx = maxWidthPx, activeSelection = activeSelection, onSelectText = onSelectText, onClearSelection = onClearSelection, layoutRegistry = layoutRegistry) // 首联
                PoemLineGroup(lines = lines.subList(2, 4), baseLineIndex = 10, config = config, textMeasurer = textMeasurer, maxWidthPx = maxWidthPx, activeSelection = activeSelection, onSelectText = onSelectText, onClearSelection = onClearSelection, layoutRegistry = layoutRegistry) // 颔联
                PoemLineGroup(lines = lines.subList(4, 6), baseLineIndex = 20, config = config, textMeasurer = textMeasurer, maxWidthPx = maxWidthPx, activeSelection = activeSelection, onSelectText = onSelectText, onClearSelection = onClearSelection, layoutRegistry = layoutRegistry) // 颈联
                PoemLineGroup(lines = lines.subList(6, 8), baseLineIndex = 30, config = config, textMeasurer = textMeasurer, maxWidthPx = maxWidthPx, activeSelection = activeSelection, onSelectText = onSelectText, onClearSelection = onClearSelection, layoutRegistry = layoutRegistry) // 尾联
            }
            return@BoxWithConstraints
        }

        // 长篇古体诗或行数非标准的诗作：
        if (rawContent.contains("\n\n")) {
            val sections = rawContent.split("\n\n").map { it.trim() }.filter { it.isNotEmpty() }
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(config.paragraphSpacing),
            ) {
                sections.forEachIndexed { sIdx, section ->
                    val sectionLines = section.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
                    PoemLineGroup(
                        lines = sectionLines,
                        baseLineIndex = sIdx * 100,
                        config = config,
                        textMeasurer = textMeasurer,
                        maxWidthPx = maxWidthPx,
                        activeSelection = activeSelection,
                        onSelectText = onSelectText,
                        onClearSelection = onClearSelection,
                        layoutRegistry = layoutRegistry,
                    )
                }
            }
            return@BoxWithConstraints
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(config.lineSpacing),
        ) {
            PoemLineGroup(
                lines = lines,
                baseLineIndex = 0,
                config = config,
                textMeasurer = textMeasurer,
                maxWidthPx = maxWidthPx,
                activeSelection = activeSelection,
                onSelectText = onSelectText,
                onClearSelection = onClearSelection,
                layoutRegistry = layoutRegistry,
            )
        }
    }
}

/**
 * 单个诗联或自然段落内的诗句渲染（整句换行，对仗两句优先同行，绝不随意拆断单句）
 */
@Composable
private fun PoemLineGroup(
    lines: List<String>,
    baseLineIndex: Int = 0,
    config: PoemLayoutConfig = PoemLayoutConfig.Default,
    textMeasurer: TextMeasurer,
    maxWidthPx: Float,
    activeSelection: PoemSelectedText? = null,
    onSelectText: (PoemSelectedText) -> Unit = {},
    onClearSelection: () -> Unit = {},
    layoutRegistry: PoemTextLayoutRegistry? = null,
    modifier: Modifier = Modifier,
) {
    val baseStyle = MaterialTheme.typography.bodyLarge
    val textStyle = baseStyle.copy(
        fontSize = config.bodyFontSize,
        lineHeight = config.bodyLineHeight,
        letterSpacing = config.letterSpacing,
        fontFamily = config.fontFamily ?: baseStyle.fontFamily,
        fontWeight = config.fontWeight,
    )
    val textColor = config.textColor ?: MaterialTheme.colorScheme.onSurface

    val formattedLines = remember(lines, textStyle, maxWidthPx) {
        val packed = mutableListOf<String>()
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            val clauses = PoemTypography.splitIntoClauses(line)

            if (clauses.size > 1) {
                // 单行中已经包含多个分句（如：白日依山尽，黄河入海流。）
                val linePacked = PoemTypography.packClausesIntoLines(clauses, textMeasurer, textStyle, maxWidthPx)
                packed.addAll(linePacked)
                i++
            } else if (i + 1 < lines.size && lines[i].length <= 10 && lines[i + 1].length <= 10) {
                // 两个独立行构成的一联（如 line[i] = "白日依山尽，", line[i+1] = "黄河入海流。"）
                // 优先作为对仗排版组：同一行能容纳则排在同一行，否则各占一行
                val pairClauses = clauses + PoemTypography.splitIntoClauses(lines[i + 1])
                val pairPacked = PoemTypography.packClausesIntoLines(pairClauses, textMeasurer, textStyle, maxWidthPx)
                packed.addAll(pairPacked)
                i += 2
            } else {
                val linePacked = PoemTypography.packClausesIntoLines(clauses, textMeasurer, textStyle, maxWidthPx)
                packed.addAll(linePacked)
                i++
            }
        }
        packed
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(config.lineSpacing),
    ) {
        formattedLines.forEachIndexed { idx, line ->
            SelectablePoemLineText(
                text = line,
                lineIndex = baseLineIndex + idx,
                textStyle = textStyle,
                textColor = textColor,
                textAlign = TextAlign.Center,
                activeSelection = activeSelection,
                onSelectText = onSelectText,
                onClearSelection = onClearSelection,
                layoutRegistry = layoutRegistry,
                softWrap = false,
                maxLines = 1,
            )
        }
    }
}

/**
 * 支持长按智能分词选取与正常点按阅读的诗词单行/段落文本组件
 *
 * 核心特性：
 * 1. 杜绝 Android 系统原生 ActionMode 文本菜单混入；
 * 2. 普通点按（Tap）仅用于正常阅读及清除既有选区，绝不建立文字选区或弹出操作菜单；
 * 3. 长按（Long Press）由触点坐标精准映射至对应字词（通过 PoemTextSelectionHelper.findInitialSelection）并呼出选择手柄与操作胶囊；
 * 4. 选中时使用 SpanStyle 仅替换背景，完全不修改文字、字符宽度或字重，实现绝对【排版零位移】。
 */
@Composable
private fun SelectablePoemLineText(
    text: String,
    lineIndex: Int,
    textStyle: TextStyle,
    textColor: Color,
    textAlign: TextAlign,
    activeSelection: PoemSelectedText?,
    onSelectText: (PoemSelectedText) -> Unit,
    onClearSelection: () -> Unit,
    layoutRegistry: PoemTextLayoutRegistry? = null,
    modifier: Modifier = Modifier,
    softWrap: Boolean = false,
    maxLines: Int = 1,
) {
    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
    var textCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }

    DisposableEffect(lineIndex) {
        onDispose {
            layoutRegistry?.unregister(lineIndex)
        }
    }

    val highlightColor = MaterialTheme.colorScheme.tertiary

    val annotatedString = remember(text, activeSelection, highlightColor) {
        if (activeSelection == null || text.isEmpty()) {
            AnnotatedString(text)
        } else {
            if (lineIndex < activeSelection.startLineIndex || lineIndex > activeSelection.endLineIndex) {
                AnnotatedString(text)
            } else {
                val s = if (lineIndex == activeSelection.startLineIndex) {
                    activeSelection.startCharIndex.coerceIn(0, text.length)
                } else {
                    0
                }
                val e = if (lineIndex == activeSelection.endLineIndex) {
                    activeSelection.endCharIndex.coerceIn(s, text.length)
                } else {
                    text.length
                }
                buildAnnotatedString {
                    if (s > 0) {
                        append(text.substring(0, s))
                    }
                    if (s < e) {
                        withStyle(
                            SpanStyle(
                                background = highlightColor.copy(alpha = 0.24f),
                            )
                        ) {
                            append(text.substring(s, e))
                        }
                    }
                    if (e < text.length) {
                        append(text.substring(e))
                    }
                }
            }
        }
    }

    Text(
        text = annotatedString,
        style = textStyle,
        color = textColor,
        textAlign = textAlign,
        softWrap = softWrap,
        maxLines = maxLines,
        onTextLayout = {
            textLayoutResult = it
            val coords = textCoordinates
            if (coords != null && coords.isAttached) {
                layoutRegistry?.register(lineIndex, text, it, coords)
            }
        },
        modifier = modifier
            .onGloballyPositioned {
                textCoordinates = it
                val layout = textLayoutResult
                if (layout != null && it.isAttached) {
                    layoutRegistry?.register(lineIndex, text, layout, it)
                }
            }
            .pointerInput(text, lineIndex) {
                detectPoemLongPressOnly(
                    onLongPress = { touchOffset ->
                        val layout = textLayoutResult ?: return@detectPoemLongPressOnly
                        val coords = textCoordinates ?: return@detectPoemLongPressOnly
                        if (!coords.isAttached || text.isEmpty()) return@detectPoemLongPressOnly

                        val charOffset = layout.getOffsetForPosition(touchOffset)
                        val clampedOffset = charOffset.coerceIn(0, text.length - 1)
                        val charBox = layout.getBoundingBox(clampedOffset)
                        val hitTolerance = 10.dp.toPx()
                        if (touchOffset.x < charBox.left - hitTolerance ||
                            touchOffset.x > charBox.right + hitTolerance ||
                            touchOffset.y < charBox.top - hitTolerance ||
                            touchOffset.y > charBox.bottom + hitTolerance
                        ) {
                            return@detectPoemLongPressOnly
                        }

                        val boundsCalc: (Int, Int) -> Rect = { s, e ->
                            calculateSelectionWindowBounds(layout, coords, s, e)
                        }
                        val handleCalc: (Int, Int) -> Pair<Rect, Rect> = { s, e ->
                            calculateSelectionHandleRects(layout, coords, s, e)
                        }
                        // 长按：isLongPressWithHandles = true，弹出选择拉手与操作菜单
                        val sel = PoemTextSelectionHelper.findInitialSelection(
                            line = text,
                            lineIndex = lineIndex,
                            rawCharIndex = clampedOffset,
                            boundsProvider = boundsCalc,
                            isLongPressWithHandles = true,
                            handleRectProvider = handleCalc,
                        )
                        if (sel != null) {
                            onSelectText(sel)
                        } else {
                            onClearSelection()
                        }
                    }
                )
            }
    )
}

/**
 * 仅监听长按手势，绝不消费普通点击的按下/抬起事件，
 * 确保外层容器的双击收藏（onDoubleTap）、轻触取消选区（onTap）及滚动手势在任意位置均可正常响应；
 * 仅当长按真正触发时消费后续抬起事件，防止松手时误取消刚创建的选区。
 */
private suspend fun PointerInputScope.detectPoemLongPressOnly(
    onLongPress: (Offset) -> Unit,
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = true)
        val longPressTimeout = viewConfiguration.longPressTimeoutMillis
        val earlyExit = withTimeoutOrNull(longPressTimeout) {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Main)
                val change = event.changes.firstOrNull { it.id == down.id }
                if (change == null || !change.pressed || change.isConsumed) {
                    return@withTimeoutOrNull true
                }
                if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                    return@withTimeoutOrNull true
                }
            }
            @Suppress("UNREACHABLE_CODE")
            true
        }
        if (earlyExit == null) {
            onLongPress(down.position)
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Main)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                change.consume()
                if (!change.pressed) break
            }
        }
    }
}

/**
 * 根据 TextLayoutResult 与全局坐标系，计算选中文本在全局窗口中的精确像素外接矩形
 */
private fun calculateSelectionWindowBounds(
    layout: TextLayoutResult,
    coordinates: LayoutCoordinates,
    start: Int,
    end: Int,
): Rect {
    if (!coordinates.isAttached || layout.layoutInput.text.isEmpty()) return Rect.Zero
    val s = start.coerceIn(0, layout.layoutInput.text.length - 1)
    val e = (end - 1).coerceIn(s, layout.layoutInput.text.length - 1)
    val startBox = layout.getBoundingBox(s)
    val endBox = layout.getBoundingBox(e)
    val localRect = Rect(
        left = minOf(startBox.left, endBox.left),
        top = minOf(startBox.top, endBox.top),
        right = maxOf(startBox.right, endBox.right),
        bottom = maxOf(startBox.bottom, endBox.bottom),
    )
    val topLeftInWindow = coordinates.localToWindow(localRect.topLeft)
    val bottomRightInWindow = coordinates.localToWindow(localRect.bottomRight)
    return Rect(topLeft = topLeftInWindow, bottomRight = bottomRightInWindow)
}

/**
 * 竖排阅读排版组件：古典从右向左逐列排布，字自上而下，支持水平滑动与长按字词识别（普通点按不触发选词菜单）
 */
@Composable
private fun VerticalPoemReadingLayout(
    work: Work,
    config: PoemLayoutConfig,
    activeSelection: PoemSelectedText? = null,
    onSelectText: (PoemSelectedText) -> Unit = {},
    onClearSelection: () -> Unit = {},
    charCoordinatesMap: MutableMap<Pair<Int, Int>, LayoutCoordinates> = remember { mutableMapOf() },
    modifier: Modifier = Modifier,
) {
    val activeFont = config.fontFamily ?: LocalAppFontFamily.current
    val rawLines = work.content.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
    val textColor = config.textColor ?: MaterialTheme.colorScheme.onSurface
    val scrollState = rememberScrollState()
    val highlightColor = MaterialTheme.colorScheme.tertiary

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(scrollState, reverseScrolling = true)
                .padding(vertical = 12.dp, horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(config.coupletSpacing),
            verticalAlignment = Alignment.Top,
        ) {
            // 从右向左排布：反转行序后放入 Row，出句位于最右侧
            rawLines.reversed().forEachIndexed { reversedIdx, line ->
                val lineIndex = rawLines.size - 1 - reversedIdx
                val boundsCalc: (Int, Int) -> Rect = { start, end ->
                    val s = start.coerceIn(0, line.length - 1)
                    val e = (end - 1).coerceIn(s, line.length - 1)
                    val firstCoords = charCoordinatesMap[Pair(lineIndex, s)]
                    val lastCoords = charCoordinatesMap[Pair(lineIndex, e)]
                    if (firstCoords != null && lastCoords != null && firstCoords.isAttached && lastCoords.isAttached) {
                        val b1 = firstCoords.boundsInWindow()
                        val b2 = lastCoords.boundsInWindow()
                        Rect(
                            left = minOf(b1.left, b2.left),
                            top = minOf(b1.top, b2.top),
                            right = maxOf(b1.right, b2.right),
                            bottom = maxOf(b1.bottom, b2.bottom),
                        )
                    } else {
                        Rect.Zero
                    }
                }
                val handleCalc: (Int, Int) -> Pair<Rect, Rect> = { start, end ->
                    val s = start.coerceIn(0, line.length - 1)
                    val e = (end - 1).coerceIn(s, line.length - 1)
                    val firstCoords = charCoordinatesMap[Pair(lineIndex, s)]
                    val lastCoords = charCoordinatesMap[Pair(lineIndex, e)]
                    val startRect = if (firstCoords != null && firstCoords.isAttached) {
                        val b = firstCoords.boundsInWindow()
                        Rect(left = b.left, top = b.top, right = b.right, bottom = b.top)
                    } else Rect.Zero
                    val endRect = if (lastCoords != null && lastCoords.isAttached) {
                        val b = lastCoords.boundsInWindow()
                        Rect(left = b.left, top = b.bottom, right = b.right, bottom = b.bottom)
                    } else Rect.Zero
                    Pair(startRect, endRect)
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(config.lineSpacing / 3),
                ) {
                    line.forEachIndexed { charIdx, char ->
                        val isCharSelected = activeSelection?.isCharSelected(lineIndex, charIdx) == true

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(3.dp))
                                .drawBehind {
                                    if (isCharSelected) {
                                        drawRect(color = highlightColor.copy(alpha = 0.24f))
                                    }
                                }
                                .onGloballyPositioned { coords ->
                                    charCoordinatesMap[Pair(lineIndex, charIdx)] = coords
                                }
                                .pointerInput(line, lineIndex, charIdx) {
                                    detectPoemLongPressOnly(
                                        onLongPress = {
                                            // 长按：isLongPressWithHandles = true
                                            val sel = PoemTextSelectionHelper.findInitialSelection(
                                                line = line,
                                                lineIndex = lineIndex,
                                                rawCharIndex = charIdx,
                                                boundsProvider = boundsCalc,
                                                isLongPressWithHandles = true,
                                                handleRectProvider = handleCalc,
                                            )
                                            if (sel != null) {
                                                onSelectText(sel)
                                            } else {
                                                onClearSelection()
                                            }
                                        }
                                    )
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = char.toString(),
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = config.bodyFontSize,
                                    fontFamily = activeFont,
                                    fontWeight = config.fontWeight,
                                ),
                                color = textColor,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 极简中式返回箭头图标（原生 Canvas 绘制，零外部依赖）
 */
@Composable
internal fun BackArrowIcon(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = Modifier.size(20.dp).then(modifier)) {
        val stroke = 2.dp.toPx()
        val w = size.width
        val h = size.height

        drawLine(
            color = tint,
            start = Offset(w * 0.15f, h * 0.5f),
            end = Offset(w * 0.85f, h * 0.5f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.15f, h * 0.5f),
            end = Offset(w * 0.45f, h * 0.2f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.15f, h * 0.5f),
            end = Offset(w * 0.45f, h * 0.8f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

/**
 * 极简中式排版调节图标（原生 Canvas 绘制，三条滑道与滑钮）
 */
@Composable
private fun SettingsSlidersIcon(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = Modifier.size(20.dp).then(modifier)) {
        val stroke = 1.8.dp.toPx()
        val w = size.width
        val h = size.height

        // 顶层滑轨与滑块
        drawLine(
            color = tint,
            start = Offset(w * 0.12f, h * 0.25f),
            end = Offset(w * 0.88f, h * 0.25f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawCircle(
            color = tint,
            radius = 2.5.dp.toPx(),
            center = Offset(w * 0.35f, h * 0.25f),
        )

        // 中层滑轨与滑块
        drawLine(
            color = tint,
            start = Offset(w * 0.12f, h * 0.5f),
            end = Offset(w * 0.88f, h * 0.5f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawCircle(
            color = tint,
            radius = 2.5.dp.toPx(),
            center = Offset(w * 0.68f, h * 0.5f),
        )

        // 底层滑轨与滑块
        drawLine(
            color = tint,
            start = Offset(w * 0.12f, h * 0.75f),
            end = Offset(w * 0.88f, h * 0.75f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawCircle(
            color = tint,
            radius = 2.5.dp.toPx(),
            center = Offset(w * 0.42f, h * 0.75f),
        )
    }
}

/**
 * 极简心形收藏图标（原生 Canvas 绘制，黄金比例对称典雅心形，零外部依赖）
 */
@Composable
private fun FavoriteHeartIcon(
    isFavorite: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = Modifier.size(22.dp).then(modifier)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.5f, h * 0.25f)
            // 左上圆弧段：从中央凹陷向左上方优雅隆起
            cubicTo(
                w * 0.44f, h * 0.14f,
                w * 0.30f, h * 0.10f,
                w * 0.20f, h * 0.16f,
            )
            // 左侧肩部向左下过渡段
            cubicTo(
                w * 0.07f, h * 0.24f,
                w * 0.05f, h * 0.44f,
                w * 0.16f, h * 0.58f,
            )
            // 左侧下弧向底部心尖收束
            cubicTo(
                w * 0.25f, h * 0.70f,
                w * 0.42f, h * 0.80f,
                w * 0.50f, h * 0.88f,
            )
            // 右侧从心尖向右上方展开
            cubicTo(
                w * 0.58f, h * 0.80f,
                w * 0.75f, h * 0.70f,
                w * 0.84f, h * 0.58f,
            )
            // 右侧肩部向上隆起
            cubicTo(
                w * 0.95f, h * 0.44f,
                w * 0.93f, h * 0.24f,
                w * 0.80f, h * 0.16f,
            )
            // 右上圆弧向中央凹陷平滑闭合
            cubicTo(
                w * 0.70f, h * 0.10f,
                w * 0.56f, h * 0.14f,
                w * 0.50f, h * 0.25f,
            )
            close()
        }

        if (isFavorite) {
            drawPath(path = path, color = tint)
        } else {
            drawPath(
                path = path,
                color = tint,
                style = Stroke(
                    width = 1.8.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )
        }
    }
}

/**
 * 辅助内容展示标签枚举
 */
enum class AuxiliaryTab(val displayName: String, val shortName: String) {
    ANNOTATION("注释", "注"),
    TRANSLATION("译文", "译"),
    APPRECIATION("赏析", "赏"),
    BACKGROUND("背景", "背景");
}

/**
 * 诗词辅助内容浮层面板 (注释、译文、赏析、创作背景)
 *
 * 规范约束：
 * 1. 底部固定高度独立浮层，覆盖正文底部区域，不挤压正文，不重新计算正文分页与排版；
 * 2. 顶部始终常驻「注释」「译文」「赏析」「背景」四个标签，水平严格居中对齐；
 * 3. 标签切换时平滑更新，内容为空时雅致展示「暂无相关内容」；
 * 4. 内部采用 LazyColumn 独立滚动，彻底解决垂直长内容（如《岳阳楼记》46条注释与长篇赏析）的完整流畅上下滑动；
 * 5. 手势与飞掠阻断下透，到达边界时不带动底层正文滚动。
 */
@Composable
fun AuxiliaryContentPanel(
    auxiliary: AuxiliaryContent?,
    selectedTab: AuxiliaryTab,
    onTabSelected: (AuxiliaryTab) -> Unit,
    isLoading: Boolean = false,
    fontSize: TextUnit = 14.sp,
    lineHeight: TextUnit = 22.sp,
    onClose: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val appTheme = LocalAppTheme.current
    val isDark = appTheme.themeId.isDark
    val panelBg = if (isDark) {
        appTheme.customTokens.cardBackground.copy(alpha = 0.98f)
    } else {
        appTheme.customTokens.cardBackground.copy(alpha = 0.96f)
    }
    val panelBorder = appTheme.customTokens.cardBorder.copy(alpha = if (isDark) 0.50f else 0.35f)
    val activeFont = LocalAppFontFamily.current
    val configuration = LocalConfiguration.current
    val panelHeight = (configuration.screenHeightDp.dp * 0.48f).coerceIn(360.dp, 500.dp)
    val coroutineScope = rememberCoroutineScope()

    val pagerState = rememberPagerState(initialPage = selectedTab.ordinal) {
        AuxiliaryTab.entries.size
    }

    // 仅在非手势滑动期间（如底部按钮切换时）平滑同步 pager 页面，绝不与用户手指拖拽竞争
    LaunchedEffect(selectedTab) {
        if (!pagerState.isScrollInProgress && pagerState.currentPage != selectedTab.ordinal) {
            pagerState.animateScrollToPage(selectedTab.ordinal)
        }
    }

    // pager 横向滑动停驻后，实时同步更新外部 selectedTab
    LaunchedEffect(pagerState.currentPage) {
        val tab = AuxiliaryTab.entries.getOrNull(pagerState.currentPage)
        if (tab != null && tab != selectedTab) {
            onTabSelected(tab)
        }
    }

    Surface(
        modifier = modifier
            .height(panelHeight)
            .shadow(
                elevation = 10.dp,
                shape = RoundedCornerShape(16.dp),
                spotColor = Color.Black.copy(alpha = if (isDark) 0.35f else 0.12f),
                ambientColor = Color.Black.copy(alpha = if (isDark) 0.20f else 0.06f),
            ),
        shape = RoundedCornerShape(16.dp),
        color = panelBg,
        border = BorderStroke(0.6.dp, panelBorder),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 顶部控制条：居中固定四标签（注释 · 译文 · 赏析 · 背景），点击与左右滑动手势双向联动
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AuxiliaryTab.entries.forEach { tab ->
                        val isSelected = tab.ordinal == pagerState.currentPage
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = ripple(bounded = true, radius = 28.dp),
                                    onClick = {
                                        AppLogger.interaction("AuxiliaryPanel", "Tab_${tab.name}", "Click", "SUCCESS", "点击选项卡 [${tab.displayName}]")
                                        onTabSelected(tab)
                                        coroutineScope.launch {
                                            pagerState.animateScrollToPage(tab.ordinal)
                                        }
                                    },
                                )
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = tab.displayName,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = activeFont,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 15.sp,
                                ),
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            // 底部指示条
                            Box(
                                modifier = Modifier
                                    .height(2.5.dp)
                                    .width(22.dp)
                                    .background(
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                        shape = RoundedCornerShape(1.5.dp),
                                    ),
                            )
                        }
                    }
                }
            }

            HorizontalDivider(
                color = panelBorder.copy(alpha = 0.40f),
                thickness = 0.6.dp,
            )

            // 内部横向滑动与纵向滚动协调容器：HorizontalPager 支持手势左右滑动切换标签；
            // 内部每个页面独立 LazyColumn 支持自然顶部/底部 Stretch Overscroll 回弹
            if (isLoading && auxiliary == null) {
                EmptyAuxiliaryContent(message = "解析辅助内容中…", fontFamily = activeFont, fontSize = fontSize)
            } else {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) { pageIndex ->
                    val pageTab = AuxiliaryTab.entries[pageIndex]
                    val listState = rememberLazyListState()

                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        when (pageTab) {
                            AuxiliaryTab.ANNOTATION -> {
                                val annotations = auxiliary?.annotations
                                if (annotations.isNullOrEmpty()) {
                                    item {
                                        EmptyAuxiliaryContent(message = "暂无相关内容", fontFamily = activeFont, fontSize = fontSize)
                                    }
                                } else {
                                    items(
                                        items = annotations,
                                        key = { it.index },
                                    ) { item ->
                                        AnnotationItemRow(
                                            item = item,
                                            fontFamily = activeFont,
                                            fontSize = fontSize,
                                            lineHeight = lineHeight,
                                        )
                                    }
                                }
                            }
                            AuxiliaryTab.TRANSLATION -> {
                                val translation = auxiliary?.translation?.trim()?.takeIf { it.isNotEmpty() }
                                if (translation == null) {
                                    item {
                                        EmptyAuxiliaryContent(message = "暂无相关内容", fontFamily = activeFont, fontSize = fontSize)
                                    }
                                } else {
                                    val paragraphs = translation.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
                                    items(paragraphs) { paragraph ->
                                        Text(
                                            text = paragraph,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontFamily = activeFont,
                                                fontSize = fontSize,
                                                lineHeight = lineHeight,
                                                letterSpacing = 0.3.sp,
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            textAlign = TextAlign.Start,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                            AuxiliaryTab.APPRECIATION -> {
                                val appreciation = auxiliary?.appreciation?.trim()?.takeIf { it.isNotEmpty() }
                                if (appreciation == null) {
                                    item {
                                        EmptyAuxiliaryContent(message = "暂无相关内容", fontFamily = activeFont, fontSize = fontSize)
                                    }
                                } else {
                                    val paragraphs = appreciation.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
                                    items(paragraphs) { paragraph ->
                                        Text(
                                            text = paragraph,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontFamily = activeFont,
                                                fontSize = fontSize,
                                                lineHeight = lineHeight,
                                                letterSpacing = 0.3.sp,
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            textAlign = TextAlign.Start,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                            AuxiliaryTab.BACKGROUND -> {
                                val background = auxiliary?.background?.trim()?.takeIf { it.isNotEmpty() }
                                if (background == null) {
                                    item {
                                        EmptyAuxiliaryContent(message = "暂无相关内容", fontFamily = activeFont, fontSize = fontSize)
                                    }
                                } else {
                                    val paragraphs = background.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
                                    items(paragraphs) { paragraph ->
                                        Text(
                                            text = paragraph,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontFamily = activeFont,
                                                fontSize = fontSize,
                                                lineHeight = lineHeight,
                                                letterSpacing = 0.3.sp,
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            textAlign = TextAlign.Start,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 单条注释排版渲染（移除所有来源与底本文字展示，正文70%联动）
 */
@Composable
private fun AnnotationItemRow(
    item: AnnotationItem,
    fontFamily: FontFamily?,
    fontSize: TextUnit = 14.sp,
    lineHeight: TextUnit = 22.sp,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = "${item.index}. ",
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = fontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = fontSize,
                lineHeight = lineHeight,
            ),
            color = MaterialTheme.colorScheme.primary,
        )
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "【${item.quote}】",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = fontSize,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (!item.phonetic.isNullOrBlank()) {
                    Text(
                        text = "(${item.phonetic})",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = fontFamily,
                            fontSize = (fontSize.value * 0.9f).sp,
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = item.note,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = fontFamily,
                    fontSize = fontSize,
                    lineHeight = lineHeight,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * 空状态优雅提示
 */
@Composable
private fun EmptyAuxiliaryContent(
    message: String = "暂无相关内容",
    fontFamily: FontFamily? = null,
    fontSize: TextUnit = 14.sp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = fontFamily,
                fontSize = fontSize,
                letterSpacing = 0.5.sp,
            ),
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
        )
    }
}

/**
 * 极简中式笺注书卷图标（原生 Canvas 绘制，线装书卷与笺注横线）
 */
@Composable
private fun AuxiliaryBookIcon(
    isActive: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = Modifier.size(20.dp).then(modifier)) {
        val stroke = 1.8.dp.toPx()
        val w = size.width
        val h = size.height

        val left = w * 0.18f
        val top = h * 0.12f
        val right = w * 0.82f
        val bottom = h * 0.88f
        val cornerRadius = 2.dp.toPx()

        drawRoundRect(
            color = tint,
            topLeft = Offset(left, top),
            size = androidx.compose.ui.geometry.Size(right - left, bottom - top),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(cornerRadius, cornerRadius),
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        // 激活状态下绘制雅致半透明内衬底色
        if (isActive) {
            drawRoundRect(
                color = tint.copy(alpha = 0.15f),
                topLeft = Offset(left, top),
                size = androidx.compose.ui.geometry.Size(right - left, bottom - top),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(cornerRadius, cornerRadius),
            )
        }

        // 线装书脊细线
        drawLine(
            color = tint,
            start = Offset(w * 0.35f, top),
            end = Offset(w * 0.35f, bottom),
            strokeWidth = stroke * 0.8f,
            cap = StrokeCap.Round,
        )

        // 笺注文条（右侧两条书页横线）
        drawLine(
            color = tint,
            start = Offset(w * 0.46f, h * 0.36f),
            end = Offset(w * 0.72f, h * 0.36f),
            strokeWidth = stroke * 0.9f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.46f, h * 0.58f),
            end = Offset(w * 0.68f, h * 0.58f),
            strokeWidth = stroke * 0.9f,
            cap = StrokeCap.Round,
        )
    }
}
