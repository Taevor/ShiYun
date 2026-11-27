package com.shi.yun.ui.detail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shi.yun.data.model.DictionaryEntry
import com.shi.yun.data.model.DictionaryUiState
import com.shi.yun.ui.theme.LocalAppFontFamily
import com.shi.yun.ui.theme.LocalAppTheme

/**
 * 诗云在线字典浮层面板
 *
 * 严格契合《诗云》东方美学与现有阅读辅助面板视觉规范（Material 3 宣纸底色、圆角、阴影与边框），
 * 展示所查询字词的拼音、释义段落，提供加载状态、异常重试、关闭与快速手动输入功能。
 */
@Composable
fun DictionaryPanel(
    state: DictionaryUiState,
    onQuery: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 15.sp,
    lineHeight: TextUnit = 24.sp,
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
    val panelHeight = (configuration.screenHeightDp.dp * 0.52f).coerceIn(380.dp, 560.dp)

    var isSearchExpanded by remember { mutableStateOf(false) }
    var inputQuery by remember { mutableStateOf("") }

    Surface(
        modifier = modifier
            .height(panelHeight)
            .shadow(
                elevation = 12.dp,
                shape = RoundedCornerShape(16.dp),
                spotColor = Color.Black.copy(alpha = if (isDark) 0.38f else 0.14f),
                ambientColor = Color.Black.copy(alpha = if (isDark) 0.22f else 0.08f),
            ),
        shape = RoundedCornerShape(16.dp),
        color = panelBg,
        border = BorderStroke(0.6.dp, panelBorder),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 1. 顶部标题栏：词目、拼音、搜索快捷入口与关闭按钮
            DictionaryPanelHeader(
                state = state,
                isSearchExpanded = isSearchExpanded,
                inputQuery = inputQuery,
                onInputChange = { inputQuery = it },
                onToggleSearch = { isSearchExpanded = !isSearchExpanded },
                onSubmitSearch = {
                    val kw = inputQuery.trim()
                    if (kw.isNotEmpty()) {
                        isSearchExpanded = false
                        onQuery(kw)
                    }
                },
                onClose = onClose,
                fontFamily = activeFont,
            )

            HorizontalDivider(
                color = panelBorder.copy(alpha = 0.40f),
                thickness = 0.6.dp,
            )

            // 2. 核心正文区域：加载、错误与释义结果
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                when (state) {
                    is DictionaryUiState.Idle -> {
                        DictionaryEmptyView(
                            message = "请在正文中长按选择字词，点击「查字典」",
                            fontFamily = activeFont,
                        )
                    }
                    is DictionaryUiState.Loading -> {
                        DictionaryLoadingView(
                            keyword = state.keyword,
                            fontFamily = activeFont,
                        )
                    }
                    is DictionaryUiState.Error -> {
                        DictionaryErrorView(
                            errorMessage = state.message,
                            canRetry = state.canRetry,
                            onRetry = { onQuery(state.keyword) },
                            fontFamily = activeFont,
                        )
                    }
                    is DictionaryUiState.Success -> {
                        DictionaryContentList(
                            entry = state.entry,
                            fontSize = fontSize,
                            lineHeight = lineHeight,
                            fontFamily = activeFont,
                        )
                    }
                }
            }

            HorizontalDivider(
                color = panelBorder.copy(alpha = 0.25f),
                thickness = 0.5.dp,
            )

            // 3. 底部来源与版权标注
            DictionaryFooter(
                sourceAttribution = if (state is DictionaryUiState.Success) state.entry.sourceAttribution else "百度汉语",
                fontFamily = activeFont,
            )
        }
    }
}

/**
 * 顶部标题与信息栏
 */
@Composable
private fun DictionaryPanelHeader(
    state: DictionaryUiState,
    isSearchExpanded: Boolean,
    inputQuery: String,
    onInputChange: (String) -> Unit,
    onToggleSearch: () -> Unit,
    onSubmitSearch: () -> Unit,
    onClose: () -> Unit,
    fontFamily: FontFamily?,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 左侧：当前字词与拼音
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
            ) {
                val currentWord = when (state) {
                    is DictionaryUiState.Success -> state.entry.keyword
                    is DictionaryUiState.Loading -> state.keyword
                    is DictionaryUiState.Error -> state.keyword
                    DictionaryUiState.Idle -> "在线字典"
                }

                Text(
                    text = currentWord,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                // 拼音胶囊
                val pinyin = if (state is DictionaryUiState.Success) state.entry.pinyin else null
                if (!pinyin.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = "[ $pinyin ]",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = fontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.sp,
                            ),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            // 右侧：快捷搜索与关闭按钮
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                IconButton(
                    onClick = onToggleSearch,
                    modifier = Modifier.size(36.dp),
                ) {
                    CanvasSearchIcon(
                        tint = if (isSearchExpanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    )
                }

                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(36.dp),
                ) {
                    CanvasCloseIcon(
                        tint = MaterialTheme.colorScheme.outline,
                    )
                }
            }
        }

        // 手动搜索展开输入栏
        if (isSearchExpanded) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = inputQuery,
                    onValueChange = onInputChange,
                    placeholder = {
                        Text(
                            text = "输入汉字、词语或成语…",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = fontFamily),
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(8.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                    ),
                )
                TextButton(
                    onClick = onSubmitSearch,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(
                        text = "查询",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = fontFamily,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
            }
        }
    }
}

/**
 * 释义正文列表
 */
@Composable
private fun DictionaryContentList(
    entry: DictionaryEntry,
    fontSize: TextUnit,
    lineHeight: TextUnit,
    fontFamily: FontFamily?,
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        itemsIndexed(entry.definitions) { index, definition ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                // 若有多项释义，显示优雅的序号标记
                if (entry.definitions.size > 1) {
                    Box(
                        modifier = Modifier
                            .padding(top = 3.dp)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "${index + 1}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                Text(
                    text = definition,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = fontFamily,
                        fontSize = fontSize,
                        lineHeight = lineHeight,
                        letterSpacing = 0.4.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.90f),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/**
 * 加载中状态占位
 */
@Composable
private fun DictionaryLoadingView(
    keyword: String,
    fontFamily: FontFamily?,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(36.dp),
            color = MaterialTheme.colorScheme.primary,
            strokeWidth = 2.5.dp,
        )
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = "正在查阅「$keyword」…",
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = fontFamily,
                letterSpacing = 0.5.sp,
            ),
            color = MaterialTheme.colorScheme.outline,
        )
    }
}

/**
 * 错误状态展示与重试按钮
 */
@Composable
private fun DictionaryErrorView(
    errorMessage: String,
    canRetry: Boolean,
    onRetry: () -> Unit,
    fontFamily: FontFamily?,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = errorMessage,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = fontFamily,
                letterSpacing = 0.4.sp,
            ),
            color = MaterialTheme.colorScheme.outline,
            textAlign = TextAlign.Center,
        )

        if (canRetry) {
            Spacer(modifier = Modifier.height(16.dp))
            Surface(
                onClick = onRetry,
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    CanvasRefreshIcon(
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "重新查询",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = fontFamily,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

/**
 * 空状态提示
 */
@Composable
private fun DictionaryEmptyView(
    message: String,
    fontFamily: FontFamily?,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = fontFamily,
                letterSpacing = 0.5.sp,
            ),
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.70f),
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * 底部数据来源标注
 */
@Composable
private fun DictionaryFooter(
    sourceAttribution: String,
    fontFamily: FontFamily?,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "数据来源 · $sourceAttribution",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = fontFamily,
                fontSize = 11.sp,
                letterSpacing = 0.5.sp,
            ),
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
        )
    }
}

/**
 * 极简 Canvas 关闭图标
 */
@Composable
private fun CanvasCloseIcon(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(18.dp)) {
        val stroke = 1.6.dp.toPx()
        val w = size.width
        val h = size.height
        drawLine(
            color = tint,
            start = Offset(w * 0.22f, h * 0.22f),
            end = Offset(w * 0.78f, h * 0.78f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.78f, h * 0.22f),
            end = Offset(w * 0.22f, h * 0.78f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

/**
 * 极简 Canvas 搜索放大镜图标
 */
@Composable
private fun CanvasSearchIcon(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(18.dp)) {
        val stroke = 1.6.dp.toPx()
        val w = size.width
        val h = size.height
        val center = Offset(w * 0.42f, h * 0.42f)
        val radius = w * 0.28f
        drawCircle(
            color = tint,
            radius = radius,
            center = center,
            style = Stroke(width = stroke),
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.62f, h * 0.62f),
            end = Offset(w * 0.82f, h * 0.82f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

/**
 * 极简 Canvas 刷新重试图标
 */
@Composable
private fun CanvasRefreshIcon(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(16.dp)) {
        val stroke = 1.6.dp.toPx()
        val w = size.width
        val h = size.height
        val center = Offset(w * 0.5f, h * 0.5f)
        val radius = w * 0.35f
        drawArc(
            color = tint,
            startAngle = 45f,
            sweepAngle = 270f,
            useCenter = false,
            topLeft = Offset(center.x - radius, center.y - radius),
            size = androidx.compose.ui.geometry.Size(radius * 2, radius * 2),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
    }
}
