package com.shi.yun.ui.category

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import com.shi.yun.ui.theme.AppThemeId
import com.shi.yun.ui.theme.LocalAppTheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shi.yun.common.log.AppLogger
import com.shi.yun.data.model.Anthology
import com.shi.yun.data.model.AnthologyWorkItem
import com.shi.yun.data.model.AuthorProfile
import com.shi.yun.data.model.CipaiInfo
import com.shi.yun.data.model.ClassicBookInfo
import com.shi.yun.data.model.Work
import com.shi.yun.data.model.formatAuthorDynasty
import com.shi.yun.data.model.formatAuthorDynastyGenre
import com.shi.yun.data.model.toWork
import com.shi.yun.data.repository.WorkRepository
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.launch

/**
 * 分类维度枚举（顶部一级分类：朝代 / 体裁 / 书阁 / 作者）
 */
enum class CategoryDimension(val label: String) {
    DYNASTY("朝代"),
    GENRE("体裁"),
    SHUGE("书阁"),
    AUTHOR("作者")
}

/**
 * 书阁内部二级子标签（选集 / 典籍）
 */
enum class ShugeSubTab(val label: String) {
    ANTHOLOGY("选集"),
    CLASSIC("典籍")
}

/**
 * 时代筛选项数据类（对应 v0.4.0 eras 表）
 */
data class EraOption(val id: String, val label: String)

/**
 * 体裁配置数据类
 */
data class GenreOption(val code: String, val label: String)

/**
 * 分类列表 UI 状态定义
 */
sealed interface CategoryUiState {
    data object Loading : CategoryUiState
    data class Success(val works: List<Work>) : CategoryUiState
    data class AnthologySuccess(val items: List<AnthologyWorkItem>, val anthology: Anthology?) : CategoryUiState
    data object Empty : CategoryUiState
    data class Error(val message: String) : CategoryUiState
}

/**
 * 作者列表 Tab UI 状态定义
 */
sealed interface AuthorCategoryUiState {
    data object Loading : AuthorCategoryUiState
    data class Success(val authors: List<AuthorProfile>) : AuthorCategoryUiState
    data object Empty : AuthorCategoryUiState
    data class Error(val message: String) : AuthorCategoryUiState
}

/**
 * 分类页面主组件（受控组件，状态由外层统一提升管理，支持朝代/体裁/书阁/作者横向滑动切换）
 */
@Composable
fun CategoryScreen(
    repository: WorkRepository,
    works: List<Work>,
    dynastyListState: LazyListState = rememberLazyListState(),
    genreListState: LazyListState = rememberLazyListState(),
    anthologyListState: LazyListState = rememberLazyListState(),
    authorListState: LazyListState = rememberLazyListState(),
    selectedDimension: CategoryDimension = CategoryDimension.DYNASTY,
    selectedDynasty: String = "全部",
    selectedGenre: String = "ALL",
    selectedSubGenre: String = "ALL",
    selectedCipai: String = "ALL",
    selectedAnthologyId: String = "",
    selectedShugeSubTab: ShugeSubTab = ShugeSubTab.ANTHOLOGY,
    selectedAuthorEra: String = "ALL",
    requestVersion: Long = 0L,
    onDimensionChange: (CategoryDimension) -> Unit = {},
    onDynastyChange: (String) -> Unit = {},
    onGenreChange: (String) -> Unit = {},
    onSubGenreChange: ((String) -> Unit)? = null,
    onCipaiChange: ((String) -> Unit)? = null,
    onMoreCipaiClick: () -> Unit = {},
    onAnthologyChange: (String) -> Unit = {},
    onShugeSubTabChange: ((ShugeSubTab) -> Unit)? = null,
    onAuthorEraChange: ((String) -> Unit)? = null,
    onAuthorClick: (String) -> Unit = {},
    onClassicClick: (String) -> Unit = {},
    classicNames: Set<String> = emptySet(),
    onRetry: () -> Unit = {},
    onWorkClick: (Work, List<Work>?, Rect?) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier,
    isWorkDetailOpen: Boolean = false,
) {
    var anthologiesList by remember { mutableStateOf<List<Anthology>>(emptyList()) }
    var classicsList by remember { mutableStateOf<List<ClassicBookInfo>>(emptyList()) }
    var isClassicsLoading by remember { mutableStateOf(true) }
    var loadedClassicNames by remember { mutableStateOf<Set<String>>(classicNames) }
    var dynastyUiState by remember { mutableStateOf<CategoryUiState>(CategoryUiState.Loading) }
    var genreUiState by remember { mutableStateOf<CategoryUiState>(CategoryUiState.Loading) }
    var anthologyUiState by remember { mutableStateOf<CategoryUiState>(CategoryUiState.Loading) }
    var authorUiState by remember { mutableStateOf<AuthorCategoryUiState>(AuthorCategoryUiState.Loading) }
    var authorRetryCount by remember { mutableStateOf(0) }

    val visibleDimensions = remember {
        listOf(
            CategoryDimension.DYNASTY,
            CategoryDimension.GENRE,
            CategoryDimension.SHUGE,
            CategoryDimension.AUTHOR,
        )
    }
    val coroutineScope = rememberCoroutineScope()
    val initialPageIndex = remember(selectedDimension) {
        visibleDimensions.indexOf(selectedDimension).coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(initialPage = initialPageIndex) { visibleDimensions.size }

    // 体裁二级分类、词牌、书阁子标签与作者时代筛选状态（优先受控，未传回调时使用本地状态兜底）
    var localSubGenre by rememberSaveable { mutableStateOf(selectedSubGenre) }
    var localCipai by rememberSaveable { mutableStateOf(selectedCipai) }
    var localShugeSubTab by rememberSaveable { mutableStateOf(selectedShugeSubTab) }
    var localAuthorEra by rememberSaveable { mutableStateOf(selectedAuthorEra) }

    val activeSubGenre = if (onSubGenreChange != null) selectedSubGenre else localSubGenre
    val activeCipai = if (onCipaiChange != null) selectedCipai else localCipai
    val activeShugeSubTab = if (onShugeSubTabChange != null) selectedShugeSubTab else localShugeSubTab
    val activeAuthorEra = if (onAuthorEraChange != null) selectedAuthorEra else localAuthorEra

    val updateSubGenre: (String) -> Unit = { newVal ->
        if (onSubGenreChange != null) onSubGenreChange(newVal) else localSubGenre = newVal
    }
    val updateCipai: (String) -> Unit = { newVal ->
        if (onCipaiChange != null) onCipaiChange(newVal) else localCipai = newVal
    }
    val updateShugeSubTab: (ShugeSubTab) -> Unit = { newTab ->
        if (onShugeSubTabChange != null) onShugeSubTabChange(newTab) else localShugeSubTab = newTab
    }
    val updateAuthorEra: (String) -> Unit = { newEra ->
        if (onAuthorEraChange != null) onAuthorEraChange(newEra) else localAuthorEra = newEra
    }

    // 书阁-选集内按返回键返回选集目录列表，当作品详情页打开时禁用此拦截，保障详情返回优先退出详情页
    BackHandler(
        enabled = !isWorkDetailOpen &&
            selectedDimension == CategoryDimension.SHUGE &&
            activeShugeSubTab == ShugeSubTab.ANTHOLOGY &&
            selectedAnthologyId.isNotBlank(),
    ) {
        onAnthologyChange("")
    }

    var eraOptions by remember { mutableStateOf<List<EraOption>>(listOf(EraOption("ALL", "全部"))) }
    var genreOptions by remember { mutableStateOf<List<GenreOption>>(listOf(GenreOption("ALL", "全部"))) }
    var subGenreOptions by remember { mutableStateOf<List<GenreOption>>(emptyList()) }
    var allCipais by remember { mutableStateOf<List<CipaiInfo>>(emptyList()) }

    // 初始异步加载 12 时代、5 大一级体裁（文在赋前）、词牌字典、选本与典籍列表
    LaunchedEffect(repository) {
        try {
            val eras = repository.getEras()
            if (eras.isNotEmpty()) {
                eraOptions = listOf(EraOption("ALL", "全部")) + eras.map { EraOption(it.id, it.name) }
            }
        } catch (e: Exception) {
            AppLogger.e("CategoryScreen", "加载时代列表失败: ${e.message}", e)
        }
        try {
            val primaryGenres = repository.getGenres(level = 1)
            if (primaryGenres.isNotEmpty()) {
                val sorted = sortPrimaryGenreOptions(primaryGenres.map { GenreOption(it.id, it.name) })
                genreOptions = listOf(GenreOption("ALL", "全部")) + sorted
            }
        } catch (e: Exception) {
            AppLogger.e("CategoryScreen", "加载一级体裁失败: ${e.message}", e)
        }
        try {
            allCipais = repository.getAllCipais()
        } catch (e: Exception) {
            AppLogger.e("CategoryScreen", "加载词牌字典失败: ${e.message}", e)
        }
        try {
            anthologiesList = repository.getAnthologies()
        } catch (e: Exception) {
            AppLogger.e("CategoryScreen", "加载选本列表定义失败: ${e.message}", e)
        }
        try {
            isClassicsLoading = true
            classicsList = repository.getAllClassics()
        } catch (e: Exception) {
            AppLogger.e("CategoryScreen", "加载典籍列表失败: ${e.message}", e)
        } finally {
            isClassicsLoading = false
        }
        if (classicNames.isEmpty()) {
            try {
                loadedClassicNames = repository.getAllClassicNames()
            } catch (_: Exception) {
                // 保持空集合兜底
            }
        } else {
            loadedClassicNames = classicNames
        }
    }

    // 4. 作者 Tab 列表加载（支持按 12 时代筛选）
    LaunchedEffect(repository, activeAuthorEra, authorRetryCount) {
        authorUiState = AuthorCategoryUiState.Loading
        try {
            val targetEra = activeAuthorEra.takeUnless { it == "ALL" || it == "全部" || it.isBlank() }
            val authors = repository.getAuthorsWithWorkCount(eraId = targetEra)
            authorUiState = if (authors.isEmpty()) {
                AuthorCategoryUiState.Empty
            } else {
                AuthorCategoryUiState.Success(authors)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLogger.e("CategoryScreen", "加载作者列表失败: ${e.message}", e)
            authorUiState = AuthorCategoryUiState.Error(e.message ?: "加载作者列表失败")
        }
    }

    // 兜底：若仓储未提供时代/体裁字典，则从 works 提取去重朝代与体裁
    val resolvedEraOptions = remember(eraOptions, works) {
        if (eraOptions.size > 1) {
            eraOptions
        } else {
            val fallback = works.map { it.dynasty.trim() }.filter { it.isNotEmpty() }.distinct()
            listOf(EraOption("ALL", "全部")) + fallback.map { EraOption(it, it) }
        }
    }

    val resolvedGenreOptions = remember(genreOptions, works) {
        if (genreOptions.size > 1) {
            genreOptions
        } else {
            val fallback = sortPrimaryGenreOptions(
                works.map { it.genre }.distinct().map { GenreOption(it.code, it.displayName) }
            )
            listOf(GenreOption("ALL", "全部")) + fallback
        }
    }

    val popularCipaiOptions = remember(allCipais) {
        val byName = allCipais.associateBy { it.name }
        listOf(GenreOption("ALL", "全部")) +
            POPULAR_CIPAI_NAMES.map { name ->
                GenreOption(code = byName[name]?.id ?: name, label = name)
            } +
            listOf(GenreOption(MORE_CIPAI_CODE, "更多"))
    }

    val activeCipaiDisplayName = remember(activeCipai, allCipais, popularCipaiOptions) {
        if (activeCipai == "ALL" || activeCipai.isBlank()) {
            null
        } else {
            popularCipaiOptions.firstOrNull { it.code == activeCipai || it.label == activeCipai }?.label
                ?: allCipais.firstOrNull { it.id == activeCipai || it.name == activeCipai }?.name
                ?: activeCipai
        }
    }

    // 根据选中的一级体裁 ID 从仓储加载二级体裁（选中“词”时不展示小令/中调/长调，改用常用词牌）
    LaunchedEffect(repository, selectedGenre) {
        val isAllPrimary = selectedGenre == "ALL" || selectedGenre == "全部" || selectedGenre.isBlank()
        if (isAllPrimary || isCiGenreCode(selectedGenre)) {
            subGenreOptions = emptyList()
        } else {
            try {
                val secondaries = repository.getGenres(parentId = selectedGenre)
                subGenreOptions = if (secondaries.isEmpty()) {
                    emptyList()
                } else {
                    listOf(GenreOption("ALL", "全部")) + secondaries.map { GenreOption(it.id, it.name) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLogger.e("CategoryScreen", "加载二级体裁失败: ${e.message}", e)
                subGenreOptions = emptyList()
            }
        }
    }

    // 1. 时代作品加载：全部展示外层已装载集合，选中具体时代时直接调用 getWorksByEraId（非时代字典仓储回退按朝代筛选）
    LaunchedEffect(requestVersion, selectedDynasty, works) {
        val isAll = selectedDynasty == "全部" || selectedDynasty == "ALL" || selectedDynasty.isBlank()
        if (isAll) {
            if (works.isNotEmpty()) {
                dynastyUiState = CategoryUiState.Success(works)
            } else {
                dynastyUiState = CategoryUiState.Loading
                try {
                    val results = repository.getWorkList().map { it.toWork() }
                    dynastyUiState = if (results.isEmpty()) CategoryUiState.Empty else CategoryUiState.Success(results)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    AppLogger.e("CategoryScreen", "加载全部作品失败: ${e.message}", e)
                    dynastyUiState = CategoryUiState.Error(e.message ?: "加载作品失败")
                }
            }
        } else {
            dynastyUiState = CategoryUiState.Loading
            try {
                val results = if (eraOptions.size > 1 || selectedDynasty.startsWith("era_")) {
                    repository.getWorksByEraId(selectedDynasty)
                } else {
                    repository.getWorksByDynasty(selectedDynasty)
                }
                dynastyUiState = if (results.isEmpty()) CategoryUiState.Empty else CategoryUiState.Success(results)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLogger.e("CategoryScreen", "加载时代分类失败: ${e.message}", e)
                dynastyUiState = CategoryUiState.Error(e.message ?: "加载时代作品失败")
            }
        }
    }

    // 2. 体裁作品加载：选中“词”且选中具体词牌时按词牌筛选，其余按体裁/二级体裁筛选
    LaunchedEffect(requestVersion, selectedGenre, activeSubGenre, activeCipai, works) {
        val isAllPrimary = selectedGenre == "ALL" || selectedGenre == "全部" || selectedGenre.isBlank()
        val isAllSub = activeSubGenre == "ALL" || activeSubGenre == "全部" || activeSubGenre.isBlank()
        val isAllCipai = activeCipai == "ALL" || activeCipai == "全部" || activeCipai.isBlank()

        if (isAllPrimary) {
            if (works.isNotEmpty()) {
                genreUiState = CategoryUiState.Success(works)
            } else {
                genreUiState = CategoryUiState.Loading
                try {
                    val results = repository.getWorkList().map { it.toWork() }
                    genreUiState = if (results.isEmpty()) CategoryUiState.Empty else CategoryUiState.Success(results)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    AppLogger.e("CategoryScreen", "加载全部体裁作品失败: ${e.message}", e)
                    genreUiState = CategoryUiState.Error(e.message ?: "加载体裁作品失败")
                }
            }
        } else if (isCiGenreCode(selectedGenre) && !isAllCipai) {
            genreUiState = CategoryUiState.Loading
            try {
                val results = repository.getWorksByCipai(activeCipai)
                genreUiState = if (results.isEmpty()) CategoryUiState.Empty else CategoryUiState.Success(results)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLogger.e("CategoryScreen", "加载词牌作品失败: ${e.message}", e)
                genreUiState = CategoryUiState.Error(e.message ?: "加载词牌作品失败")
            }
        } else {
            val targetGenreId = if (isAllSub) selectedGenre else activeSubGenre
            genreUiState = CategoryUiState.Loading
            try {
                val results = repository.getWorksByGenre(targetGenreId)
                genreUiState = if (results.isEmpty()) CategoryUiState.Empty else CategoryUiState.Success(results)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLogger.e("CategoryScreen", "加载体裁分类失败: ${e.message}", e)
                genreUiState = CategoryUiState.Error(e.message ?: "加载体裁作品失败")
            }
        }
    }

    // 3. 选本作品独立加载
    LaunchedEffect(requestVersion, selectedAnthologyId) {
        if (selectedAnthologyId.isBlank()) {
            anthologyUiState = CategoryUiState.Empty
            return@LaunchedEffect
        }
        anthologyUiState = CategoryUiState.Loading
        try {
            val currentAnthology = repository.getAnthologyById(selectedAnthologyId)
                ?: anthologiesList.firstOrNull { it.id == selectedAnthologyId }
            val anthologyItems = repository.getWorksByAnthology(selectedAnthologyId)
            anthologyUiState = if (anthologyItems.isEmpty()) {
                CategoryUiState.Empty
            } else {
                CategoryUiState.AnthologySuccess(anthologyItems, currentAnthology)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLogger.e("CategoryScreen", "加载选本作品失败: ${e.message}", e)
            anthologyUiState = CategoryUiState.Error(e.message ?: "加载选本作品失败")
        }
    }

    // 页面滑动与顶部维度状态双向同步（仅在滑动稳定后回写，避免跨页动画经过中间页时反向拉回）
    LaunchedEffect(pagerState.settledPage, pagerState.isScrollInProgress) {
        if (!pagerState.isScrollInProgress) {
            val newDim = visibleDimensions.getOrNull(pagerState.settledPage) ?: CategoryDimension.DYNASTY
            if (selectedDimension != newDim) {
                onDimensionChange(newDim)
            }
        }
    }

    LaunchedEffect(selectedDimension) {
        val targetIndex = visibleDimensions.indexOf(selectedDimension)
        if (targetIndex >= 0 && pagerState.currentPage != targetIndex) {
            pagerState.animateScrollToPage(targetIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        // 1. 一级分类维度切换（朝代 / 体裁 / 书阁 / 作者）固定置顶
        PrimaryTabRow(
            selectedTabIndex = pagerState.currentPage,
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.primary,
            divider = { HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)) },
        ) {
            visibleDimensions.forEachIndexed { index, dimension ->
                Tab(
                    selected = pagerState.currentPage == index,
                    onClick = {
                        AppLogger.interaction("CategoryScreen", "DimensionTab", "Click", "SUCCESS", "切换分类维度: ${dimension.label}")
                        if (pagerState.currentPage != index) {
                            coroutineScope.launch {
                                pagerState.animateScrollToPage(index)
                            }
                        }
                        onDimensionChange(dimension)
                    },
                    text = {
                        Text(
                            text = dimension.label,
                            fontSize = 15.sp,
                            fontWeight = if (pagerState.currentPage == index) FontWeight.Bold else FontWeight.Normal,
                        )
                    },
                )
            }
        }

        // 2. 横向滑动分页区域（朝代 / 体裁 / 书阁 / 作者，每个页面独立筛选条件与滚动位置）
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) { page ->
            when (visibleDimensions[page]) {
                CategoryDimension.DYNASTY -> {
                    DynastyPage(
                        eraOptions = resolvedEraOptions,
                        selectedDynasty = selectedDynasty,
                        onDynastyChange = onDynastyChange,
                        uiState = dynastyUiState,
                        listState = dynastyListState,
                        onRetry = onRetry,
                        onWorkClick = onWorkClick,
                    )
                }
                CategoryDimension.GENRE -> {
                    GenrePage(
                        genreOptions = resolvedGenreOptions,
                        selectedGenre = selectedGenre,
                        onGenreChange = { newGenre ->
                            onGenreChange(newGenre)
                            updateSubGenre("ALL")
                            updateCipai("ALL")
                        },
                        subGenreOptions = subGenreOptions,
                        selectedSubGenre = activeSubGenre,
                        onSubGenreChange = updateSubGenre,
                        cipaiOptions = popularCipaiOptions,
                        selectedCipai = activeCipai,
                        selectedCipaiLabel = activeCipaiDisplayName,
                        onCipaiChange = updateCipai,
                        onMoreCipaiClick = onMoreCipaiClick,
                        uiState = genreUiState,
                        listState = genreListState,
                        onRetry = onRetry,
                        onWorkClick = onWorkClick,
                    )
                }
                CategoryDimension.SHUGE -> {
                    ShugePage(
                        selectedSubTab = activeShugeSubTab,
                        onSubTabChange = updateShugeSubTab,
                        anthologiesList = anthologiesList,
                        selectedAnthologyId = selectedAnthologyId,
                        onAnthologyChange = onAnthologyChange,
                        anthologyUiState = anthologyUiState,
                        classicsList = classicsList,
                        isClassicsLoading = isClassicsLoading,
                        onClassicClick = onClassicClick,
                        onRetry = onRetry,
                        onWorkClick = onWorkClick,
                    )
                }
                CategoryDimension.AUTHOR -> {
                    AuthorPage(
                        eraOptions = resolvedEraOptions,
                        selectedEraId = activeAuthorEra,
                        onEraChange = updateAuthorEra,
                        uiState = authorUiState,
                        listState = authorListState,
                        classicNames = loadedClassicNames,
                        onRetry = { authorRetryCount++ },
                        onAuthorClick = onAuthorClick,
                    )
                }
            }
        }
    }
}

/**
 * 兼容单 listState 的重载函数
 */
@Composable
fun CategoryScreen(
    repository: WorkRepository,
    works: List<Work>,
    listState: LazyListState,
    selectedDimension: CategoryDimension,
    selectedDynasty: String,
    selectedGenre: String,
    selectedAnthologyId: String,
    requestVersion: Long,
    onDimensionChange: (CategoryDimension) -> Unit,
    onDynastyChange: (String) -> Unit,
    onGenreChange: (String) -> Unit,
    onAnthologyChange: (String) -> Unit,
    onRetry: () -> Unit,
    onWorkClick: (Work, List<Work>?, Rect?) -> Unit,
    modifier: Modifier = Modifier,
    isWorkDetailOpen: Boolean = false,
) = CategoryScreen(
    repository = repository,
    works = works,
    isWorkDetailOpen = isWorkDetailOpen,
    dynastyListState = listState,
    genreListState = listState,
    anthologyListState = listState,
    authorListState = listState,
    selectedDimension = selectedDimension,
    selectedDynasty = selectedDynasty,
    selectedGenre = selectedGenre,
    selectedAnthologyId = selectedAnthologyId,
    requestVersion = requestVersion,
    onDimensionChange = onDimensionChange,
    onDynastyChange = onDynastyChange,
    onGenreChange = onGenreChange,
    onAnthologyChange = onAnthologyChange,
    onRetry = onRetry,
    onWorkClick = onWorkClick,
    modifier = modifier,
)

@Composable
private fun RenderDynastyChip(
    era: EraOption,
    selectedDynasty: String,
    width: Dp,
    logWidgetName: String = "EraChip",
    onDynastyChange: (String) -> Unit,
) {
    val isSelected = selectedDynasty == era.id ||
        (era.id == "ALL" && (selectedDynasty == "全部" || selectedDynasty.isBlank()))
    CategoryTabChip(
        label = era.label,
        isSelected = isSelected,
        width = width,
        height = 32.dp,
        fontSize = if (era.label.length >= 3) 11.sp else 12.5.sp,
        onClick = {
            AppLogger.interaction("CategoryScreen", logWidgetName, "Click", "SUCCESS", "选择时代: ${era.label} (${era.id})")
            onDynastyChange(era.id)
        },
    )
}

@Composable
private fun EraFilterGrid(
    eraOptions: List<EraOption>,
    selectedEraId: String,
    onEraChange: (String) -> Unit,
    logWidgetName: String = "EraChip",
) {
    // 自适应三行布局（每行 5 个居中等宽标签，显示“全部”+12历史时代）
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        val totalWidth = maxWidth
        val horizontalSpacing = 6.dp
        val verticalSpacing = 6.dp
        val columns = 5
        val itemWidth = (totalWidth - horizontalSpacing * (columns - 1)) / columns
        val rows = eraOptions.chunked(columns)

        Column(
            verticalArrangement = Arrangement.spacedBy(verticalSpacing),
            modifier = Modifier.fillMaxWidth(),
        ) {
            rows.forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(horizontalSpacing),
                ) {
                    rowItems.forEach { era ->
                        RenderDynastyChip(
                            era = era,
                            selectedDynasty = selectedEraId,
                            width = itemWidth,
                            logWidgetName = logWidgetName,
                            onDynastyChange = onEraChange,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DynastyPage(
    eraOptions: List<EraOption>,
    selectedDynasty: String,
    onDynastyChange: (String) -> Unit,
    uiState: CategoryUiState,
    listState: LazyListState,
    onRetry: () -> Unit,
    onWorkClick: (Work, List<Work>?, Rect?) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        EraFilterGrid(
            eraOptions = eraOptions,
            selectedEraId = selectedDynasty,
            onEraChange = onDynastyChange,
            logWidgetName = "EraChip",
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            when (uiState) {
                is CategoryUiState.Loading -> CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                is CategoryUiState.Empty -> Text(text = "暂无符合条件的作品", fontSize = 15.sp, color = MaterialTheme.colorScheme.outline)
                is CategoryUiState.Error -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(24.dp),
                    ) {
                        Text(text = uiState.message, fontSize = 14.sp, color = MaterialTheme.colorScheme.error)
                        Button(onClick = onRetry) { Text(text = "重试") }
                    }
                }
                is CategoryUiState.Success -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(items = uiState.works, key = { it.id }) { work ->
                            var itemBounds by remember { mutableStateOf<Rect?>(null) }
                            CategoryWorkItem(
                                work = work,
                                onClick = {
                                    AppLogger.interaction("CategoryScreen", "DynastyWorkItem", "Click", "SUCCESS", "点击作品: ${work.title} (${work.id})")
                                    onWorkClick(work, uiState.works, itemBounds)
                                },
                                modifier = Modifier.onGloballyPositioned { coordinates ->
                                    itemBounds = coordinates.boundsInRoot()
                                },
                            )
                        }
                        item { Spacer(modifier = Modifier.height(16.dp)) }
                    }
                }
                is CategoryUiState.AnthologySuccess -> Unit
            }
        }
    }
}

private const val MORE_CIPAI_CODE = "__MORE_CIPAI__"

private val POPULAR_CIPAI_NAMES = listOf(
    "水调歌头", "念奴娇", "蝶恋花", "浣溪沙",
    "菩萨蛮", "鹧鸪天", "临江仙", "虞美人",
    "清平乐", "如梦令", "满江红", "沁园春",
    "江城子", "西江月", "水龙吟", "贺新郎",
    "采桑子", "减字木兰花", "卜算子", "玉楼春",
    "渔家傲", "踏莎行", "满庭芳", "定风波",
    "浪淘沙", "青玉案", "诉衷情", "长相思",
    "齐天乐", "南乡子", "点绛唇", "南歌子",
    "生查子", "木兰花慢", "酒泉子", "更漏子",
    "好事近", "谒金门",
)

private fun isCiGenreCode(code: String): Boolean {
    val trimmed = code.trim().lowercase()
    return trimmed == "g_ci" || trimmed == "ci" || trimmed == "词"
}

private fun sortPrimaryGenreOptions(options: List<GenreOption>): List<GenreOption> {
    fun rank(option: GenreOption): Int {
        val code = option.code.trim().lowercase()
        return when {
            code == "g_shi" || code == "poem" || option.label == "诗" -> 1
            code == "g_ci" || code == "ci" || option.label == "词" -> 2
            code == "g_qu" || code == "qu" || option.label == "曲" -> 3
            code == "g_wen" || code == "wen" || option.label == "文" -> 4
            code == "g_fu" || option.label == "赋" -> 5
            else -> 99
        }
    }
    return options.sortedBy(::rank)
}

@Composable
private fun GenrePage(
    genreOptions: List<GenreOption>,
    selectedGenre: String,
    onGenreChange: (String) -> Unit,
    subGenreOptions: List<GenreOption>,
    selectedSubGenre: String,
    onSubGenreChange: (String) -> Unit,
    cipaiOptions: List<GenreOption>,
    selectedCipai: String,
    selectedCipaiLabel: String?,
    onCipaiChange: (String) -> Unit,
    onMoreCipaiClick: () -> Unit,
    uiState: CategoryUiState,
    listState: LazyListState,
    onRetry: () -> Unit,
    onWorkClick: (Work, List<Work>?, Rect?) -> Unit,
) {
    val isCiSelected = isCiGenreCode(selectedGenre)

    Column(modifier = Modifier.fillMaxSize()) {
        // 1. 一级体裁选择：两行三列（全部/诗/词，曲/文/赋，文在赋前）
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            val totalWidth = maxWidth
            val hSpacing = 6.dp
            val vSpacing = 5.dp
            val columns = 3
            val itemWidth = (totalWidth - hSpacing * (columns - 1)) / columns
            val rows = genreOptions.chunked(columns)

            Column(
                verticalArrangement = Arrangement.spacedBy(vSpacing),
                modifier = Modifier.fillMaxWidth(),
            ) {
                rows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(hSpacing),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        rowItems.forEach { option ->
                            val isSelected = selectedGenre == option.code ||
                                (option.code == "ALL" && (selectedGenre == "全部" || selectedGenre.isBlank()))
                            CategoryTabChip(
                                label = option.label,
                                isSelected = isSelected,
                                width = itemWidth,
                                height = 33.dp,
                                fontSize = 13.sp,
                                onClick = {
                                    AppLogger.interaction("CategoryScreen", "GenrePrimaryChip", "Click", "SUCCESS", "选择一级体裁: ${option.label} (${option.code})")
                                    onGenreChange(option.code)
                                    onSubGenreChange("ALL")
                                    onCipaiChange("ALL")
                                },
                            )
                        }
                    }
                }
            }
        }

        // 2. 二级标签区：选中“词”时展示 全部 + 38个常用词牌 + 更多（一行四个）；其余体裁展示数据库二级体裁
        if (isCiSelected) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 316.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
                val totalWidth = maxWidth
                val hSpacing = 6.dp
                val vSpacing = 5.dp
                val columns = 4
                val itemWidth = (totalWidth - hSpacing * (columns - 1)) / columns
                val rows = cipaiOptions.chunked(columns)

                Column(
                    verticalArrangement = Arrangement.spacedBy(vSpacing),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    rows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(hSpacing),
                        ) {
                            rowItems.forEach { cipai ->
                                val isCipaiSelected = when (cipai.code) {
                                    MORE_CIPAI_CODE -> false
                                    "ALL" -> selectedCipai == "ALL" || selectedCipai == "全部" || selectedCipai.isBlank()
                                    else -> selectedCipai == cipai.code || selectedCipai == cipai.label
                                }
                                CategoryTabChip(
                                    label = cipai.label,
                                    isSelected = isCipaiSelected,
                                    width = itemWidth,
                                    height = 28.dp,
                                    fontSize = if (cipai.label.length >= 5) 10.sp else 11.5.sp,
                                    onClick = {
                                        if (cipai.code == MORE_CIPAI_CODE) {
                                            AppLogger.interaction("CategoryScreen", "MoreCipaiChip", "Click", "SUCCESS", "点击更多词牌占位页")
                                            onMoreCipaiClick()
                                        } else {
                                            AppLogger.interaction("CategoryScreen", "CipaiChip", "Click", "SUCCESS", "选择词牌: ${cipai.label} (${cipai.code})")
                                            onCipaiChange(cipai.code)
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // 若从详情页跳转而来的词牌不在常用 38 词牌中，展示当前词牌提示条以便确认与清除
            val isInPopular = cipaiOptions.any {
                it.code != MORE_CIPAI_CODE && (it.code == selectedCipai || it.label == selectedCipai)
            }
            if (!isInPopular && !selectedCipaiLabel.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "当前词牌：$selectedCipaiLabel",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "清除筛选",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.outline,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onCipaiChange("ALL") }
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
        } else if (subGenreOptions.isNotEmpty()) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
                val totalWidth = maxWidth
                val hSpacing = 6.dp
                val vSpacing = 5.dp
                val columns = if (subGenreOptions.size <= 5) {
                    subGenreOptions.size
                } else {
                    maxOf(1, (subGenreOptions.size + 1) / 2)
                }
                val itemWidth = (totalWidth - hSpacing * (columns - 1)) / columns

                val rows = subGenreOptions.chunked(columns)

                Column(
                    verticalArrangement = Arrangement.spacedBy(vSpacing),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    rows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(hSpacing),
                        ) {
                            rowItems.forEach { sub ->
                                val isSubSelected = selectedSubGenre == sub.code ||
                                    (sub.code == "ALL" && (selectedSubGenre == "全部" || selectedSubGenre.isBlank()))
                                CategoryTabChip(
                                    label = sub.label,
                                    isSelected = isSubSelected,
                                    width = itemWidth,
                                    height = 30.dp,
                                    fontSize = if (sub.label.length >= 4) 10.sp else 11.5.sp,
                                    onClick = {
                                        AppLogger.interaction("CategoryScreen", "GenreSubChip", "Click", "SUCCESS", "选择二级体裁: ${sub.label} (${sub.code})")
                                        onSubGenreChange(sub.code)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            when (uiState) {
                is CategoryUiState.Loading -> CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                is CategoryUiState.Empty -> Text(text = "暂无符合条件的作品", fontSize = 15.sp, color = MaterialTheme.colorScheme.outline)
                is CategoryUiState.Error -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(24.dp),
                    ) {
                        Text(text = uiState.message, fontSize = 14.sp, color = MaterialTheme.colorScheme.error)
                        Button(onClick = onRetry) { Text(text = "重试") }
                    }
                }
                is CategoryUiState.Success -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(items = uiState.works, key = { it.id }) { work ->
                            var itemBounds by remember { mutableStateOf<Rect?>(null) }
                            CategoryWorkItem(
                                work = work,
                                onClick = {
                                    AppLogger.interaction("CategoryScreen", "GenreWorkItem", "Click", "SUCCESS", "点击作品: ${work.title} (${work.id})")
                                    onWorkClick(work, uiState.works, itemBounds)
                                },
                                modifier = Modifier.onGloballyPositioned { coordinates ->
                                    itemBounds = coordinates.boundsInRoot()
                                },
                            )
                        }
                        item { Spacer(modifier = Modifier.height(16.dp)) }
                    }
                }
                is CategoryUiState.AnthologySuccess -> Unit
            }
        }
    }
}

private val SOLAR_TERMS = listOf(
    "立春", "雨水", "惊蛰", "春分", "清明", "谷雨",
    "立夏", "小满", "芒种", "夏至", "小暑", "大暑",
    "立秋", "处暑", "白露", "秋分", "寒露", "霜降",
    "立冬", "小雪", "大雪", "冬至", "小寒", "大寒"
)

private val SEASONS = listOf("春", "夏", "秋", "冬")

private val FESTIVALS = listOf("除夕", "春节", "元宵", "寒食", "清明", "端午", "七夕", "中秋", "重阳")

private val FORMAL_KEYWORDS = listOf(
    "三百首", "诗经", "十九首", "乐府", "楚辞", "观止", "古诗词", "文言文", "千家诗",
    "白香词谱", "三十六计", "经", "启蒙", "词话", "对韵", "四时幽赏录", "史记", "世说新语",
    "红楼梦", "西游记", "三国演义", "水浒传", "论语", "随园食单", "中庸", "晏子春秋",
    "幽梦影", "孟子", "左传", "月令七十二候集解", "西厢记", "菜根谭", "给孩子的诗",
    "庄子", "鬼谷子", "孙子兵法"
)

private val TEXTBOOK_KEYWORDS = listOf(
    "册", "人教", "苏教", "北师", "沪教", "语文版", "长春", "鄂教", "鲁教", "河大", "五四", "北京", "粤教", "鲁人", "华师"
)

private fun isFormalBookTitle(title: String): Boolean {
    if (TEXTBOOK_KEYWORDS.any { title.contains(it) }) return true
    return FORMAL_KEYWORDS.any { title.contains(it) }
}

internal fun sortAnthologiesForCatalog(list: List<Anthology>): List<Anthology> {
    val group1 = mutableListOf<Anthology>()
    val group2 = mutableListOf<Anthology>()
    val group3 = mutableListOf<Anthology>()

    for (anth in list) {
        val title = anth.name
        if (title in FESTIVALS || title in SEASONS || title in SOLAR_TERMS) {
            group2.add(anth)
        } else if (isFormalBookTitle(title)) {
            group1.add(anth)
        } else {
            group3.add(anth)
        }
    }

    // Group 2 内部排序：
    // 1. 节日 (按农历时序)
    // 2. 四季 (春 -> 夏 -> 秋 -> 冬)
    // 3. 24 节气 (按天文公历历法真实时序: 立春 -> 雨水 ... -> 大寒)
    group2.sortWith(compareBy { anth ->
        val title = anth.name
        val num = anth.id.removePrefix("book_ht_").toIntOrNull() ?: 999999
        when {
            title in FESTIVALS && num < 40 -> 0 * 1000 + FESTIVALS.indexOf(title)
            title in SEASONS -> 1 * 1000 + SEASONS.indexOf(title)
            title in SOLAR_TERMS -> 2 * 1000 + SOLAR_TERMS.indexOf(title)
            title in FESTIVALS -> 0 * 1000 + FESTIVALS.indexOf(title)
            else -> 3 * 1000 + num
        }
    })

    return group1 + group2 + group3
}

@Composable
private fun ShugePage(
    selectedSubTab: ShugeSubTab,
    onSubTabChange: (ShugeSubTab) -> Unit,
    anthologiesList: List<Anthology>,
    selectedAnthologyId: String,
    onAnthologyChange: (String) -> Unit,
    anthologyUiState: CategoryUiState,
    classicsList: List<ClassicBookInfo>,
    isClassicsLoading: Boolean,
    onClassicClick: (String) -> Unit,
    onRetry: () -> Unit,
    onWorkClick: (Work, List<Work>?, Rect?) -> Unit,
) {
    val isInAnthologyDetail = selectedSubTab == ShugeSubTab.ANTHOLOGY && selectedAnthologyId.isNotBlank()

    Column(modifier = Modifier.fillMaxSize()) {
        // 进入具体选集详情时由顶部“← 全部选集”返回，目录层级展示【选集 / 典籍】双子 Tab
        if (!isInAnthologyDetail) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                val horizontalSpacing = 8.dp
                val itemWidth = (maxWidth - horizontalSpacing) / 2
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(horizontalSpacing),
                ) {
                    ShugeSubTab.entries.forEach { subTab ->
                        CategoryTabChip(
                            label = subTab.label,
                            isSelected = selectedSubTab == subTab,
                            width = itemWidth,
                            height = 33.dp,
                            fontSize = 13.sp,
                            onClick = {
                                AppLogger.interaction("CategoryScreen", "ShugeSubTab", "Click", "SUCCESS", "切换书阁子标签: ${subTab.label}")
                                onSubTabChange(subTab)
                            },
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            when (selectedSubTab) {
                ShugeSubTab.ANTHOLOGY -> {
                    AnthologyPage(
                        anthologiesList = anthologiesList,
                        selectedAnthologyId = selectedAnthologyId,
                        onAnthologyChange = onAnthologyChange,
                        uiState = anthologyUiState,
                        onRetry = onRetry,
                        onWorkClick = onWorkClick,
                    )
                }
                ShugeSubTab.CLASSIC -> {
                    ClassicCatalogPage(
                        classicsList = classicsList,
                        isLoading = isClassicsLoading,
                        onClassicClick = onClassicClick,
                    )
                }
            }
        }
    }
}

@Composable
private fun ClassicCatalogPage(
    classicsList: List<ClassicBookInfo>,
    isLoading: Boolean,
    onClassicClick: (String) -> Unit,
) {
    val classicGridState = rememberLazyGridState()

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        when {
            isLoading && classicsList.isEmpty() -> {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
            classicsList.isEmpty() -> {
                Text(
                    text = "暂无典籍目录",
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    state = classicGridState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(
                        items = classicsList,
                        key = { it.id },
                    ) { classic ->
                        ClassicGridCard(
                            classic = classic,
                            onClick = {
                                AppLogger.interaction("CategoryScreen", "ClassicCard", "Click", "SUCCESS", "点击典籍: ${classic.name} (${classic.id})")
                                onClassicClick(classic.id)
                            },
                        )
                    }
                }
            }
        }
    }
}

/**
 * 典籍目录网格卡片（三列水墨卡片风格，展示书名与四部分类/作者）
 */
@Composable
private fun ClassicGridCard(
    classic: ClassicBookInfo,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val appTheme = LocalAppTheme.current
    val isDark = appTheme.themeId.isDark
    val itemCardBg = appTheme.customTokens.resolvedCardBackground(isDark)
    val itemBorder = appTheme.customTokens.resolvedCardBorder(isDark)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(62.dp),
        onClick = onClick,
        shape = RoundedCornerShape(com.shi.yun.ui.theme.ThemeVisualSpecs.CORNER_RADIUS_ANTHOLOGY_CARD),
        color = itemCardBg,
        border = BorderStroke(com.shi.yun.ui.theme.ThemeVisualSpecs.BORDER_WIDTH_CARD, itemBorder),
        tonalElevation = com.shi.yun.ui.theme.ThemeVisualSpecs.ELEVATION_ZERO,
        shadowElevation = com.shi.yun.ui.theme.ThemeVisualSpecs.ELEVATION_ZERO,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = classic.name,
                fontSize = if (classic.name.length > 5) 12.sp else 13.sp,
                lineHeight = if (classic.name.length > 5) 14.5.sp else 16.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(1.5.dp))
            val subText = listOfNotNull(
                classic.sikuCategory?.takeIf { it.isNotBlank() },
                classic.authorName?.takeIf { it.isNotBlank() },
            ).joinToString(" · ").ifBlank { "典籍" }
            Text(
                text = subText,
                fontSize = 10.5.sp,
                lineHeight = 12.sp,
                color = MaterialTheme.colorScheme.outline,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AuthorPage(
    eraOptions: List<EraOption>,
    selectedEraId: String,
    onEraChange: (String) -> Unit,
    uiState: AuthorCategoryUiState,
    listState: LazyListState,
    classicNames: Set<String>,
    onRetry: () -> Unit,
    onAuthorClick: (String) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        EraFilterGrid(
            eraOptions = eraOptions,
            selectedEraId = selectedEraId,
            onEraChange = onEraChange,
            logWidgetName = "AuthorEraChip",
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            when (uiState) {
                is AuthorCategoryUiState.Loading -> {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
                is AuthorCategoryUiState.Empty -> {
                    Text(
                        text = "暂无符合条件的作者",
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.outline,
                    )
                }
                is AuthorCategoryUiState.Error -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(24.dp),
                    ) {
                        Text(
                            text = uiState.message,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.error,
                        )
                        Button(onClick = onRetry) { Text(text = "重试") }
                    }
                }
                is AuthorCategoryUiState.Success -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(
                            items = uiState.authors,
                            key = { it.id },
                        ) { author ->
                            val isPseudoAuthor = isPseudoClassicAuthorName(author.name, classicNames)
                            AuthorCategoryCard(
                                author = author,
                                clickable = !isPseudoAuthor,
                                onClick = {
                                    AppLogger.interaction(
                                        "CategoryScreen",
                                        "AuthorListCard",
                                        "Click",
                                        "SUCCESS",
                                        "点击作者卡片跳转详情: ${author.name} (${author.id})",
                                    )
                                    onAuthorClick(author.id)
                                },
                            )
                        }
                        item { Spacer(modifier = Modifier.height(16.dp)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthorCategoryCard(
    author: AuthorProfile,
    clickable: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val appTheme = LocalAppTheme.current
    val isDark = appTheme.themeId.isDark
    val itemCardBg = appTheme.customTokens.resolvedCardBackground(isDark)
    val itemBorder = appTheme.customTokens.resolvedCardBorder(isDark)

    val countLabel = "收录作品：${author.workCount} 篇"
    val briefIntro = remember(author.intro, author.biography) {
        val raw = author.intro?.trim()?.takeIf { it.isNotEmpty() }
            ?: author.biography?.trim()?.takeIf { it.isNotEmpty() }
        raw?.replace("\r\n", " ")
            ?.replace("\n", " ")
            ?.removeSuffix("▲")
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(com.shi.yun.ui.theme.ThemeVisualSpecs.CORNER_RADIUS_LIST_CARD))
            .background(itemCardBg)
            .border(
                com.shi.yun.ui.theme.ThemeVisualSpecs.BORDER_WIDTH_CARD,
                itemBorder,
                RoundedCornerShape(com.shi.yun.ui.theme.ThemeVisualSpecs.CORNER_RADIUS_LIST_CARD),
            )
            .then(if (clickable) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 18.dp, vertical = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = author.name,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (author.dynastyName.isNotBlank()) {
                Text(
                    text = author.dynastyName,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.padding(start = 12.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = countLabel,
            fontSize = 12.5.sp,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        if (!briefIntro.isNullOrEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = briefIntro,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 18.5.sp,
            )
        }
    }
}

private fun isPseudoClassicAuthorName(authorName: String, classicNames: Set<String>): Boolean {
    if (classicNames.isEmpty()) return false
    val normalized = authorName.trim().removePrefix("《").removeSuffix("》").trim()
    if (normalized.isEmpty()) return false
    return classicNames.any { it.trim().removePrefix("《").removeSuffix("》").trim() == normalized }
}

@Composable
private fun AnthologyPage(
    anthologiesList: List<Anthology>,
    selectedAnthologyId: String,
    onAnthologyChange: (String) -> Unit,
    uiState: CategoryUiState,
    onRetry: () -> Unit,
    onWorkClick: (Work, List<Work>?, Rect?) -> Unit,
) {
    // 目录网格独立滚动状态与按文集 ID 隔离的详情列表状态字典，彻底避免滑动位置联动错位
    val catalogGridState = rememberLazyGridState()
    val anthologyDetailStates = remember { mutableMapOf<String, LazyListState>() }

    val sortedAnthologies = remember(anthologiesList) {
        sortAnthologiesForCatalog(anthologiesList)
    }

    if (selectedAnthologyId.isBlank()) {
        // ========== 一级：经典选集三列平铺网格目录 ==========
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            state = catalogGridState,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(
                items = sortedAnthologies,
                key = { it.id },
            ) { anthology ->
                AnthologyGridCard(
                    anthology = anthology,
                    onClick = {
                        AppLogger.interaction("CategoryScreen", "AnthologyCard", "Click", "SUCCESS", "打开选集: ${anthology.name} (${anthology.id})")
                        onAnthologyChange(anthology.id)
                    },
                )
            }
        }
    } else {
        // ========== 二级：具体选集详情与作品条目列表 ==========
        val currentAnthologyListState = anthologyDetailStates.getOrPut(selectedAnthologyId) { LazyListState() }

        Column(modifier = Modifier.fillMaxSize()) {
            // 返回全部选集导航条
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onAnthologyChange("") }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "← 全部选集",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.weight(1f))
                if (uiState is CategoryUiState.AnthologySuccess) {
                    Text(
                        text = uiState.anthology?.name ?: "",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                when (uiState) {
                    is CategoryUiState.Loading -> CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    is CategoryUiState.Empty -> Text(text = "暂无收录条目", fontSize = 15.sp, color = MaterialTheme.colorScheme.outline)
                    is CategoryUiState.Error -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(24.dp),
                        ) {
                            Text(text = uiState.message, fontSize = 14.sp, color = MaterialTheme.colorScheme.error)
                            Button(onClick = onRetry) { Text(text = "重试") }
                        }
                    }
                    is CategoryUiState.AnthologySuccess -> {
                        val anthologyWorks = remember(uiState.items) {
                            uiState.items.map { it.work }
                        }
                        LazyColumn(
                            state = currentAnthologyListState,
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            uiState.anthology?.let { anth ->
                                item(key = "anthology_header") {
                                    val appTheme = com.shi.yun.ui.theme.LocalAppTheme.current
                                    val isDark = appTheme.themeId.isDark
                                    val itemCardBg = appTheme.customTokens.resolvedCardBackground(isDark)
                                    val itemBorder = appTheme.customTokens.resolvedCardBorder(isDark)

                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 8.dp)
                                            .clip(RoundedCornerShape(com.shi.yun.ui.theme.ThemeVisualSpecs.CORNER_RADIUS_LIST_CARD))
                                            .background(itemCardBg)
                                            .border(com.shi.yun.ui.theme.ThemeVisualSpecs.BORDER_WIDTH_CARD, itemBorder, RoundedCornerShape(com.shi.yun.ui.theme.ThemeVisualSpecs.CORNER_RADIUS_LIST_CARD))
                                            .padding(horizontal = 18.dp, vertical = 12.dp),
                                    ) {
                                        Text(
                                            text = "${anth.name} · ${uiState.items.size} 篇",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        if (anth.compiler.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = "编选：${anth.compiler}",
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.outline,
                                            )
                                        }
                                        val displayDesc = anth.description.ifBlank { anth.editionNote }
                                        if (displayDesc.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = displayDesc,
                                                fontSize = 13.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                lineHeight = 18.sp,
                                            )
                                        }
                                    }
                                }
                            }

                            items(
                                items = uiState.items,
                                key = { it.item.id },
                            ) { item ->
                                var itemBounds by remember { mutableStateOf<Rect?>(null) }
                                AnthologyWorkRowItem(
                                    item = item,
                                    onClick = { onWorkClick(item.work, anthologyWorks, itemBounds) },
                                    modifier = Modifier.onGloballyPositioned { coordinates ->
                                        itemBounds = coordinates.boundsInRoot()
                                    },
                                )
                            }

                            item { Spacer(modifier = Modifier.height(16.dp)) }
                        }
                    }
                    is CategoryUiState.Success -> Unit
                }
            }
        }
    }
}

/**
 * 文集目录网格卡片（每行三个，统一尺寸，标题居中置顶，收录篇数置底）
 */
@Composable
private fun AnthologyGridCard(
    anthology: Anthology,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val appTheme = com.shi.yun.ui.theme.LocalAppTheme.current
    val isDark = appTheme.themeId.isDark
    val itemCardBg = appTheme.customTokens.resolvedCardBackground(isDark)
    val itemBorder = appTheme.customTokens.resolvedCardBorder(isDark)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(58.dp),
        onClick = onClick,
        shape = RoundedCornerShape(com.shi.yun.ui.theme.ThemeVisualSpecs.CORNER_RADIUS_ANTHOLOGY_CARD),
        color = itemCardBg,
        border = BorderStroke(com.shi.yun.ui.theme.ThemeVisualSpecs.BORDER_WIDTH_CARD, itemBorder),
        tonalElevation = com.shi.yun.ui.theme.ThemeVisualSpecs.ELEVATION_ZERO,
        shadowElevation = com.shi.yun.ui.theme.ThemeVisualSpecs.ELEVATION_ZERO,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = anthology.name,
                fontSize = if (anthology.name.length > 5) 12.sp else 13.sp,
                lineHeight = if (anthology.name.length > 5) 14.5.sp else 16.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(1.5.dp))
            val countText = if (anthology.targetCount > 0) "${anthology.targetCount}篇" else "精选"
            Text(
                text = countText,
                fontSize = 10.5.sp,
                lineHeight = 12.sp,
                color = MaterialTheme.colorScheme.outline,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}

/**
 * 统一定义的分类胶囊按钮（等宽、居中、自适应、无手势冲突）
 */
@Composable
private fun CategoryTabChip(
    label: String,
    isSelected: Boolean,
    width: Dp,
    height: Dp,
    fontSize: androidx.compose.ui.unit.TextUnit = 12.sp,
    onClick: () -> Unit,
) {
    val appTheme = LocalAppTheme.current
    val isDark = appTheme.themeId.isDark
    val tagBg = appTheme.customTokens.categoryTagBackground

    // 选中状态：使用分类页面标签专属强调色 (tagBg)
    // 未选中状态：统一使用卡片底色 (cardBackground)，浅色0.42f、暗色0.60f，与诗词列表卡片底色与质感完全同源
    val containerColor = if (isSelected) {
        tagBg
    } else {
        appTheme.customTokens.resolvedCardBackground(isDark)
    }
    val contentColor = if (isSelected) {
        appTheme.customTokens.categoryTagTextColor
    } else {
        appTheme.customTokens.titleText.copy(alpha = 0.85f)
    }
    // 边框统一：未选中态使用与列表卡片完全一致的轻柔边框 (0.5dp, 浅色0.25f, 暗色0.40f)
    val borderStroke = if (isSelected) {
        BorderStroke(com.shi.yun.ui.theme.ThemeVisualSpecs.BORDER_WIDTH_SELECTED_TAG, tagBg)
    } else {
        BorderStroke(com.shi.yun.ui.theme.ThemeVisualSpecs.BORDER_WIDTH_CARD, appTheme.customTokens.resolvedCardBorder(isDark))
    }

    Surface(
        onClick = onClick,
        modifier = Modifier
            .width(width)
            .height(height),
        shape = RoundedCornerShape(com.shi.yun.ui.theme.ThemeVisualSpecs.CORNER_RADIUS_TAG),
        color = containerColor,
        border = borderStroke,
        tonalElevation = com.shi.yun.ui.theme.ThemeVisualSpecs.ELEVATION_ZERO,
        shadowElevation = com.shi.yun.ui.theme.ThemeVisualSpecs.ELEVATION_ZERO,
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                fontSize = fontSize,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                color = contentColor,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/**
 * 选本专属列表项：包含原书篇目序号（如 001）、分卷体裁、标题、作者与名句摘录
 */
@Composable
private fun AnthologyWorkRowItem(
    item: AnthologyWorkItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val appTheme = com.shi.yun.ui.theme.LocalAppTheme.current
    val isDark = appTheme.themeId.isDark
    val itemCardBg = appTheme.customTokens.resolvedCardBackground(isDark)
    val itemBorder = appTheme.customTokens.resolvedCardBorder(isDark)

    val work = item.work
    val orderStr = String.format(java.util.Locale.CHINA, "%03d", item.item.orderIndex)
    val authorText = work.formatAuthorDynasty().ifEmpty { work.author }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(com.shi.yun.ui.theme.ThemeVisualSpecs.CORNER_RADIUS_LIST_CARD))
            .background(itemCardBg)
            .border(com.shi.yun.ui.theme.ThemeVisualSpecs.BORDER_WIDTH_CARD, itemBorder, RoundedCornerShape(com.shi.yun.ui.theme.ThemeVisualSpecs.CORNER_RADIUS_LIST_CARD))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f, fill = false),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = orderStr,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(end = 8.dp),
                )

                Text(
                    text = work.title,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }

            Text(
                text = authorText,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.outline,
                textAlign = TextAlign.End,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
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

/**
 * 列表项组件：纯净雅致的文字排版
 */
@Composable
private fun CategoryWorkItem(
    work: Work,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val appTheme = com.shi.yun.ui.theme.LocalAppTheme.current
    val isDark = appTheme.themeId.isDark
    val itemCardBg = appTheme.customTokens.resolvedCardBackground(isDark)
    val itemBorder = appTheme.customTokens.resolvedCardBorder(isDark)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(com.shi.yun.ui.theme.ThemeVisualSpecs.CORNER_RADIUS_LIST_CARD))
            .background(itemCardBg)
            .border(com.shi.yun.ui.theme.ThemeVisualSpecs.BORDER_WIDTH_CARD, itemBorder, RoundedCornerShape(com.shi.yun.ui.theme.ThemeVisualSpecs.CORNER_RADIUS_LIST_CARD))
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
