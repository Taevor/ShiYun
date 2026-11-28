package com.shi.yun.ui.classic

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shi.yun.common.log.AppLogger
import com.shi.yun.data.model.ClassicBookInfo
import com.shi.yun.data.model.ClassicNodeItem
import com.shi.yun.data.repository.WorkRepository
import com.shi.yun.ui.detail.BackArrowIcon
import com.shi.yun.ui.theme.LocalAppFontFamily
import com.shi.yun.ui.theme.LocalAppTheme
import com.shi.yun.ui.theme.ThemeVisualSpecs

private sealed interface TocRenderRow {
    val key: String

    data class GroupHeader(
        override val key: String,
        val node: ClassicNodeItem,
        val depth: Int,
        val leafCount: Int,
    ) : TocRenderRow

    data class LeafGridRow(
        override val key: String,
        val nodes: List<ClassicNodeItem>,
        val depth: Int,
    ) : TocRenderRow
}

/**
 * 典籍详情页（目录树页面）
 *
 * 采用“简介置顶 + 紧凑三列目录网格”的上下结构（无左右滑动 Tab），沿用全局水墨背景：
 * - 顶部栏：左上角返回按钮
 * - 头部信息区：大字居中显示典籍名、作者、完整简介文本
 * - 目录列表区：
 *   - 含多级分卷/分篇（parent_id 非空）时，大字展示父节点标题，子节点按一行三列网格排列，支持折叠/展开
 *   - 整本书只有一层时，直接按一行三列网格平铺全部篇目
 *   - 去掉“含注释/译文”等冗余角标，保持古典版面紧凑雅致
 */
@Composable
fun ClassicDetailScreen(
    classicId: String,
    repository: WorkRepository,
    onBack: () -> Unit,
    onWorkClick: (workId: String, sourceRect: Rect?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel = remember(classicId, repository) {
        ClassicViewModel(repository)
    }

    LaunchedEffect(viewModel, classicId) {
        viewModel.loadClassic(classicId)
    }

    DisposableEffect(viewModel) {
        onDispose {
            viewModel.dispose()
        }
    }

    val uiState by viewModel.uiState.collectAsState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // 顶部返回栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = {
                    AppLogger.interaction("ClassicDetailScreen", "BackButton", "Click", "SUCCESS", "返回上一级")
                    onBack()
                },
                modifier = Modifier.size(48.dp),
            ) {
                BackArrowIcon(tint = MaterialTheme.colorScheme.onSurface)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            when (val state = uiState) {
                is ClassicUiState.Loading -> {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }

                is ClassicUiState.NotFound -> {
                    Text(
                        text = "未找到该典籍信息",
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.outline,
                    )
                }

                is ClassicUiState.Error -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(24.dp),
                    ) {
                        Text(
                            text = state.message,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.error,
                        )
                        Button(onClick = { viewModel.loadClassic(classicId, forceRefresh = true) }) {
                            Text(text = "重试")
                        }
                    }
                }

                is ClassicUiState.Success -> {
                    ClassicDetailContent(
                        book = state.book,
                        nodes = state.nodes,
                        onWorkClick = onWorkClick,
                    )
                }
            }
        }
    }
}

@Composable
private fun ClassicDetailContent(
    book: ClassicBookInfo,
    nodes: List<ClassicNodeItem>,
    onWorkClick: (workId: String, sourceRect: Rect?) -> Unit,
) {
    // 默认展开第一级全部父节点（如《论语》学而篇、《道德经》道经/德经），方便直接浏览与点选
    var expandedIds by remember(book.id, nodes) {
        mutableStateOf(
            nodes.asSequence()
                .filter { it.isGroup && it.children.isNotEmpty() }
                .map { it.id }
                .toSet(),
        )
    }

    val allGroupIds = remember(nodes) { collectAllGroupIds(nodes) }
    val totalWorkCount = remember(nodes) { countLeafWorks(nodes) }
    val renderRows = remember(nodes, expandedIds) { flattenToGridRows(nodes, expandedIds) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        // 1. 头部信息区（书名、作者、完整简介置顶）
        item(key = "classic_header") {
            ClassicHeaderSection(book = book)
        }

        // 2. 目录区标题栏（含全部展开/收起快捷切换）
        item(key = "classic_toc_header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val countText = if (totalWorkCount > 0) "目录 · 共 $totalWorkCount 篇" else "目录"
                    Text(
                        text = countText,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (allGroupIds.isNotEmpty()) {
                        val allExpanded = allGroupIds.all { expandedIds.contains(it) }
                        Text(
                            text = if (allExpanded) "全部收起" else "全部展开",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    expandedIds = if (allExpanded) emptySet() else allGroupIds
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }

        if (renderRows.isEmpty()) {
            item(key = "classic_toc_empty") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "暂无目录章节",
                        fontSize = 14.5.sp,
                        color = MaterialTheme.colorScheme.outline,
                    )
                }
            }
        } else {
            items(
                items = renderRows,
                key = { it.key },
            ) { row ->
                when (row) {
                    is TocRenderRow.GroupHeader -> {
                        val isExpanded = expandedIds.contains(row.node.id)
                        ClassicGroupHeaderRow(
                            node = row.node,
                            depth = row.depth,
                            leafCount = row.leafCount,
                            isExpanded = isExpanded,
                            onToggle = {
                                expandedIds = if (isExpanded) {
                                    expandedIds - row.node.id
                                } else {
                                    expandedIds + row.node.id
                                }
                            },
                        )
                    }

                    is TocRenderRow.LeafGridRow -> {
                        ClassicLeafGridRow(
                            nodes = row.nodes,
                            depth = row.depth,
                            onNodeClick = { clickedNode, rect ->
                                val targetWorkId = clickedNode.workId
                                if (!targetWorkId.isNullOrBlank()) {
                                    AppLogger.interaction(
                                        "ClassicDetailScreen",
                                        "ClassicTocItem",
                                        "Click",
                                        "SUCCESS",
                                        "点击典籍篇目: ${book.name} - ${clickedNode.title} (workId=$targetWorkId)",
                                    )
                                    onWorkClick(targetWorkId, rect)
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ClassicHeaderSection(
    book: ClassicBookInfo,
) {
    val activeFont = LocalAppFontFamily.current
    val appTheme = LocalAppTheme.current
    val isDark = appTheme.themeId.isDark
    val cardBg = appTheme.customTokens.resolvedCardBackground(isDark)
    val cardBorder = appTheme.customTokens.resolvedCardBorder(isDark)

    val displayTitle = if (book.name.startsWith("《")) book.name else "《${book.name}》"
    val introParagraphs = remember(book.intro) {
        book.intro
            ?.replace("\r\n", "\n")
            ?.split("\n")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?: emptyList()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = displayTitle,
            fontFamily = activeFont,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp),
        )

        val authorLine = book.authorName?.trim()?.takeIf { it.isNotEmpty() }
        if (authorLine != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = authorLine,
                fontFamily = activeFont,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.outline,
                textAlign = TextAlign.Center,
            )
        }

        if (introParagraphs.isNotEmpty()) {
            Spacer(modifier = Modifier.height(14.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(ThemeVisualSpecs.CORNER_RADIUS_LIST_CARD))
                    .background(cardBg)
                    .border(
                        ThemeVisualSpecs.BORDER_WIDTH_CARD,
                        cardBorder,
                        RoundedCornerShape(ThemeVisualSpecs.CORNER_RADIUS_LIST_CARD),
                    )
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                introParagraphs.forEach { para ->
                    Text(
                        text = para,
                        fontFamily = activeFont,
                        fontSize = 14.5.sp,
                        lineHeight = 24.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun ClassicGroupHeaderRow(
    node: ClassicNodeItem,
    depth: Int,
    leafCount: Int,
    isExpanded: Boolean,
    onToggle: () -> Unit,
) {
    val activeFont = LocalAppFontFamily.current
    val startIndent = (16 + depth * 12).dp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = startIndent, end = 16.dp, top = 12.dp, bottom = 4.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (isExpanded) "▾" else "▸",
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(end = 8.dp),
        )
        Text(
            text = node.title,
            fontFamily = activeFont,
            fontSize = if (depth == 0) 18.sp else 16.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (leafCount > 0) {
            Text(
                text = "$leafCount 篇",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}

@Composable
private fun ClassicLeafGridRow(
    nodes: List<ClassicNodeItem>,
    depth: Int,
    onNodeClick: (ClassicNodeItem, Rect?) -> Unit,
) {
    val startPadding = (16 + depth * 8).dp
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = startPadding, end = 16.dp, top = 4.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        nodes.forEach { node ->
            ClassicLeafGridCell(
                node = node,
                onClick = { rect -> onNodeClick(node, rect) },
                modifier = Modifier.weight(1f),
            )
        }
        val missingSlots = 3 - nodes.size
        repeat(missingSlots.coerceAtLeast(0)) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun ClassicLeafGridCell(
    node: ClassicNodeItem,
    onClick: (Rect?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val appTheme = LocalAppTheme.current
    val isDark = appTheme.themeId.isDark
    val itemCardBg = appTheme.customTokens.resolvedCardBackground(isDark)
    val itemBorder = appTheme.customTokens.resolvedCardBorder(isDark)

    val hasWork = !node.workId.isNullOrBlank()
    var itemBounds by remember { mutableStateOf<Rect?>(null) }

    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(ThemeVisualSpecs.CORNER_RADIUS_ANTHOLOGY_CARD))
            .background(itemCardBg)
            .border(
                ThemeVisualSpecs.BORDER_WIDTH_CARD,
                itemBorder,
                RoundedCornerShape(ThemeVisualSpecs.CORNER_RADIUS_ANTHOLOGY_CARD),
            )
            .onGloballyPositioned { coordinates ->
                itemBounds = coordinates.boundsInRoot()
            }
            .then(if (hasWork) Modifier.clickable { onClick(itemBounds) } else Modifier)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = node.title,
            fontSize = 13.5.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.Medium,
            color = if (hasWork) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun flattenToGridRows(
    nodes: List<ClassicNodeItem>,
    expandedIds: Set<String>,
    depth: Int = 0,
): List<TocRenderRow> {
    if (nodes.isEmpty()) return emptyList()
    val result = mutableListOf<TocRenderRow>()
    val leafBuffer = mutableListOf<ClassicNodeItem>()
    var batchIndex = 0

    fun flushLeaves() {
        if (leafBuffer.isEmpty()) return
        leafBuffer.chunked(3).forEach { chunk ->
            val key = "grid_${depth}_${batchIndex++}_${chunk.first().id}"
            result.add(
                TocRenderRow.LeafGridRow(
                    key = key,
                    nodes = chunk,
                    depth = depth,
                ),
            )
        }
        leafBuffer.clear()
    }

    for (node in nodes) {
        if (node.isGroup && node.children.isNotEmpty()) {
            flushLeaves()
            result.add(
                TocRenderRow.GroupHeader(
                    key = "group_${node.id}",
                    node = node,
                    depth = depth,
                    leafCount = countLeafWorks(node.children),
                ),
            )
            if (expandedIds.contains(node.id)) {
                result.addAll(flattenToGridRows(node.children, expandedIds, depth + 1))
            }
        } else {
            leafBuffer.add(node)
        }
    }
    flushLeaves()
    return result
}

private fun collectAllGroupIds(nodes: List<ClassicNodeItem>): Set<String> {
    val result = mutableSetOf<String>()
    for (node in nodes) {
        if (node.isGroup && node.children.isNotEmpty()) {
            result.add(node.id)
            result.addAll(collectAllGroupIds(node.children))
        }
    }
    return result
}

private fun countLeafWorks(nodes: List<ClassicNodeItem>): Int {
    var count = 0
    for (node in nodes) {
        if (!node.workId.isNullOrBlank()) count++
        if (node.children.isNotEmpty()) {
            count += countLeafWorks(node.children)
        }
    }
    return count
}
