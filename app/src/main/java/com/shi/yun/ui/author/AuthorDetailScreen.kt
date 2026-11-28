package com.shi.yun.ui.author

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shi.yun.common.log.AppLogger
import com.shi.yun.data.model.AuthorProfile
import com.shi.yun.data.model.Work
import com.shi.yun.data.model.formatAuthorDynastyGenre
import com.shi.yun.data.repository.WorkRepository
import com.shi.yun.ui.detail.BackArrowIcon
import com.shi.yun.ui.theme.LocalAppFontFamily
import com.shi.yun.ui.theme.LocalAppTheme
import com.shi.yun.ui.theme.ThemeVisualSpecs
import kotlinx.coroutines.launch

/**
 * 作者详情页面 (AuthorDetailScreen)
 *
 * 沿用全局水墨纸张背景，结构如下：
 * - 顶部栏：左上角极简返回按钮
 * - 头部信息：作者名（大字）、朝代/生卒年/字号（小字，有则显示无则隐藏）
 * - Tab 切换：【简介】、【作品】
 * - 【简介】Tab：展示 biography（若空则展示 intro）
 * - 【作品】Tab：展示该作者的所有作品卡片，点击跳转至作品详情页
 */
@Composable
fun AuthorDetailScreen(
    authorId: String,
    repository: WorkRepository,
    onBack: () -> Unit,
    onWorkClick: (Work, List<Work>?, Rect?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel = remember(authorId, repository) {
        AuthorViewModel(repository)
    }

    LaunchedEffect(viewModel, authorId) {
        viewModel.loadAuthor(authorId)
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
        // 左上角返回按钮
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = {
                    AppLogger.interaction("AuthorDetailScreen", "BackButton", "Click", "SUCCESS", "返回上一级")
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
                is AuthorUiState.Loading -> {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }

                is AuthorUiState.NotFound -> {
                    Text(
                        text = "未找到该作者信息",
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.outline,
                    )
                }

                is AuthorUiState.Error -> {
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
                        Button(onClick = { viewModel.loadAuthor(authorId, forceRefresh = true) }) {
                            Text(text = "重试")
                        }
                    }
                }

                is AuthorUiState.Success -> {
                    AuthorSuccessContent(
                        author = state.author,
                        works = state.works,
                        onWorkClick = onWorkClick,
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthorSuccessContent(
    author: AuthorProfile,
    works: List<Work>,
    onWorkClick: (Work, List<Work>?, Rect?) -> Unit,
) {
    val activeFont = LocalAppFontFamily.current
    val tabs = remember { listOf("简介", "作品") }
    val pagerState = rememberPagerState(initialPage = 0) { tabs.size }
    val scope = rememberCoroutineScope()

    val subtitleItems = remember(author) { author.formatSubtitleItems() }

    Column(modifier = Modifier.fillMaxSize()) {
        // 顶部作者基本信息
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = author.name,
                fontFamily = activeFont,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )

            if (subtitleItems.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = subtitleItems.joinToString(" · "),
                    fontFamily = activeFont,
                    fontSize = 13.5.sp,
                    color = MaterialTheme.colorScheme.outline,
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp,
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // “简介 / 作品”双 Tab 切换
        PrimaryTabRow(
            selectedTabIndex = pagerState.currentPage,
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.primary,
            divider = {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                )
            },
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = pagerState.currentPage == index,
                    onClick = {
                        AppLogger.interaction("AuthorDetailScreen", "AuthorTab", "Click", "SUCCESS", "切换作者页 Tab: $title")
                        scope.launch {
                            pagerState.animateScrollToPage(index)
                        }
                    },
                    text = {
                        Text(
                            text = title,
                            fontSize = 15.sp,
                            fontWeight = if (pagerState.currentPage == index) FontWeight.Bold else FontWeight.Normal,
                        )
                    },
                )
            }
        }

        // 双 Tab 内容页
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) { page ->
            when (page) {
                0 -> AuthorBiographyTab(author = author)
                1 -> AuthorWorksTab(
                    works = works,
                    onWorkClick = onWorkClick,
                )
            }
        }
    }
}

@Composable
private fun AuthorBiographyTab(
    author: AuthorProfile,
) {
    val activeFont = LocalAppFontFamily.current
    val appTheme = LocalAppTheme.current
    val isDark = appTheme.themeId.isDark
    val cardBg = appTheme.customTokens.resolvedCardBackground(isDark)
    val cardBorder = appTheme.customTokens.resolvedCardBorder(isDark)

    val bioText = remember(author) { author.resolveDisplayBiography() }

    if (bioText == null) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "暂无作者简介",
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.outline,
            )
        }
        return
    }

    val paragraphs = remember(bioText) {
        bioText.split("\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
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
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            paragraphs.forEach { para ->
                Text(
                    text = para,
                    fontFamily = activeFont,
                    fontSize = 15.5.sp,
                    lineHeight = 26.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun AuthorWorksTab(
    works: List<Work>,
    onWorkClick: (Work, List<Work>?, Rect?) -> Unit,
) {
    if (works.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "暂无收录作品",
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.outline,
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 8.dp, bottom = 16.dp),
    ) {
        item(key = "author_works_count") {
            Text(
                text = "共收录 ${works.size} 篇作品",
                fontSize = 12.5.sp,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
            )
        }

        items(
            items = works,
            key = { it.id },
        ) { work ->
            var itemBounds by remember { mutableStateOf<Rect?>(null) }
            AuthorWorkItem(
                work = work,
                onClick = {
                    AppLogger.interaction(
                        "AuthorDetailScreen",
                        "AuthorWorkItem",
                        "Click",
                        "SUCCESS",
                        "点击作者作品: ${work.title} (${work.id})",
                    )
                    onWorkClick(work, works, itemBounds)
                },
                modifier = Modifier.onGloballyPositioned { coordinates ->
                    itemBounds = coordinates.boundsInRoot()
                },
            )
        }
    }
}

@Composable
private fun AuthorWorkItem(
    work: Work,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val appTheme = LocalAppTheme.current
    val isDark = appTheme.themeId.isDark
    val itemCardBg = appTheme.customTokens.resolvedCardBackground(isDark)
    val itemBorder = appTheme.customTokens.resolvedCardBorder(isDark)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(ThemeVisualSpecs.CORNER_RADIUS_LIST_CARD))
            .background(itemCardBg)
            .border(
                ThemeVisualSpecs.BORDER_WIDTH_CARD,
                itemBorder,
                RoundedCornerShape(ThemeVisualSpecs.CORNER_RADIUS_LIST_CARD),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = work.title,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Text(
                text = work.formatAuthorDynastyGenre(),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.padding(start = 12.dp),
            )
        }

        if (work.excerpt.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = work.excerpt,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 20.sp,
            )
        }
    }
}
