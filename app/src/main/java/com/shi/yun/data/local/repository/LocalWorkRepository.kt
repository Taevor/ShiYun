package com.shi.yun.data.local.repository

import com.shi.yun.common.log.AppLogger
import com.shi.yun.data.local.ShiYunDatabase
import com.shi.yun.data.local.UserDataDatabase
import com.shi.yun.data.local.dao.AuthorDao
import com.shi.yun.data.local.dao.CategoryDao
import com.shi.yun.data.local.dao.ClassicDao
import com.shi.yun.data.local.dao.CollectionDao
import com.shi.yun.data.local.dao.QuoteDao
import com.shi.yun.data.local.dao.SearchDao
import com.shi.yun.data.local.dao.UserDao
import com.shi.yun.data.local.dao.WorkDao
import com.shi.yun.data.local.entity.AuthorEntity
import com.shi.yun.data.local.entity.GenreEntity
import com.shi.yun.data.local.entity.UserAnthologyEntity
import com.shi.yun.data.local.entity.UserAnthologyItemEntity
import com.shi.yun.data.local.entity.UserFavoriteEntity
import com.shi.yun.data.local.entity.UserNoteEntity
import com.shi.yun.data.local.entity.WorksEntity
import com.shi.yun.data.local.mapper.AuxiliaryContentMapper
import com.shi.yun.data.local.mapper.CollectionMapper
import com.shi.yun.data.local.mapper.WorkDetailMapper
import com.shi.yun.data.local.mapper.WorkListItemMapper
import com.shi.yun.data.model.Anthology
import com.shi.yun.data.model.AnthologyWorkItem
import com.shi.yun.data.model.AuthorProfile
import com.shi.yun.data.model.AuxiliaryContent
import com.shi.yun.data.model.CipaiInfo
import com.shi.yun.data.model.ClassicBookInfo
import com.shi.yun.data.model.ClassicNodeItem
import com.shi.yun.data.model.EraInfo
import com.shi.yun.data.model.Genre
import com.shi.yun.data.model.GenreInfo
import com.shi.yun.data.model.Work
import com.shi.yun.data.model.WorkListItem
import com.shi.yun.data.model.toWork
import com.shi.yun.data.repository.WorkRepository
import com.shi.yun.data.util.PoemCoupletExtractor
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 诗云本地双库协同数据仓库实现 ([LocalWorkRepository])
 *
 * 面向统一 [WorkRepository] 接口，协同操作：
 * - [ShiYunDatabase]：只读内容库 (`shiyun.db`)
 * - [UserDataDatabase]：独立用户资产库 (`user_data.db`)
 */
class LocalWorkRepository(
    contentDb: ShiYunDatabase,
    userDb: UserDataDatabase,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO
) : WorkRepository {

    private val workDao: WorkDao = contentDb.workDao()
    private val authorDao: AuthorDao = contentDb.authorDao()
    private val categoryDao: CategoryDao = contentDb.categoryDao()
    private val classicDao: ClassicDao = contentDb.classicDao()
    private val searchDao: SearchDao = contentDb.searchDao()
    private val quoteDao: QuoteDao = contentDb.quoteDao()
    private val collectionDao: CollectionDao = contentDb.collectionDao()
    private val userDao: UserDao = userDb.userDao()

    private val repositoryScope = CoroutineScope(dispatcher + SupervisorJob())
    private val _favoriteIdsFlow = MutableStateFlow<Set<String>>(emptySet())
    override val favoriteIdsFlow: StateFlow<Set<String>> = _favoriteIdsFlow.asStateFlow()

    @Volatile
    private var cachedDynastyNames: Map<String, String>? = null

    @Volatile
    private var cachedDynastyEraIds: Map<String, String>? = null

    @Volatile
    private var cachedEraNames: Map<String, String>? = null

    @Volatile
    private var cachedAuthorNames: Map<String, String>? = null

    @Volatile
    private var cachedWorkGenres: Map<String, Genre>? = null

    @Volatile
    private var cachedWorkList: List<WorkListItem>? = null

    @Volatile
    private var cachedAnthologies: List<Anthology>? = null

    @Volatile
    private var cachedClassicNames: Set<String>? = null

    @Volatile
    private var cachedClassics: List<ClassicBookInfo>? = null

    init {
        repositoryScope.launch {
            try {
                val favorites = userDao.getAllFavorites()
                _favoriteIdsFlow.value = favorites.map { it.workId }.toSet()
            } catch (e: Exception) {
                AppLogger.w("LocalWorkRepository", "收藏流初始化异常: ${e.message}")
            }
        }
    }

    override suspend fun getAllWorks(): List<Work> = withContext(dispatcher) {
        val result = mutableListOf<Work>()
        val pageSize = 500
        var offset = 0
        while (true) {
            val page = workDao.getWorksPaged(limit = pageSize, offset = offset)
            if (page.isEmpty()) break
            for (entity in page) {
                if (!entity.status.equals("DEPRECATED", ignoreCase = true)) {
                    getWorkById(entity.id)?.let { result.add(it) }
                }
            }
            if (page.size < pageSize) break
            offset += pageSize
        }
        result
    }

    override suspend fun getWorkList(): List<WorkListItem> = withContext(dispatcher) {
        cachedWorkList?.let { return@withContext it }
        val startMs = System.currentTimeMillis()
        val dynastyMap = getDynastyNameMap()
        val authorMap = getWorkAuthorNameMap()
        val genreMap = getWorkGenreMap()

        val list = mutableListOf<WorkListItem>()
        val pageSize = 1000
        var offset = 0
        while (true) {
            val page = workDao.getWorksPaged(limit = pageSize, offset = offset)
            if (page.isEmpty()) break
            for (entity in page) {
                if (entity.status.equals("DEPRECATED", ignoreCase = true)) continue
                list.add(
                    WorkListItemMapper.fromWork(
                        work = entity,
                        authorName = authorMap[entity.id],
                        dynastyName = entity.dynastyId?.let { dynastyMap[it] },
                        genre = genreMap[entity.id] ?: Genre.POEM
                    )
                )
            }
            if (page.size < pageSize) break
            offset += pageSize
        }
        cachedWorkList = list
        val duration = System.currentTimeMillis() - startMs
        AppLogger.i("LocalWorkRepository", "v0.4.0 作品列表装载完成: 总数=${list.size}首, 耗时=${duration}ms")
        list
    }

    /**
     * v0.4.0 分页作品列表查询
     */
    suspend fun getWorksPaged(limit: Int, offset: Int): List<WorkListItem> = withContext(dispatcher) {
        val page = workDao.getWorksPaged(limit = limit, offset = offset)
        if (page.isEmpty()) return@withContext emptyList()
        val dynastyMap = getDynastyNameMap()
        val authorMap = getWorkAuthorNameMap()
        val genreMap = getWorkGenreMap()
        page.filterNot { it.status.equals("DEPRECATED", ignoreCase = true) }
            .map { entity ->
                val resolvedAuthor = authorMap[entity.id]
                    ?: workDao.getAuthorsByWorkId(entity.id).joinToString("、") { it.author.name }
                val resolvedGenre = genreMap[entity.id]
                    ?: WorkDetailMapper.resolveGenre(workDao.getGenresByWorkId(entity.id))
                WorkListItemMapper.fromWork(
                    work = entity,
                    authorName = resolvedAuthor,
                    dynastyName = entity.dynastyId?.let { dynastyMap[it] },
                    genre = resolvedGenre
                )
            }
    }

    override suspend fun getHomeRecommendations(count: Int): List<Work> = withContext(dispatcher) {
        val startMs = System.currentTimeMillis()
        val targetCount = count.coerceAtLeast(1)
        val collected = LinkedHashMap<String, Work>()

        try {
            if (targetCount == 1) {
                repeat(8) {
                    val quote = quoteDao.getRandomQuote()
                    val workId = quote?.workId
                    if (workId != null) {
                        val work = buildWorkWithExcerpt(workId, quote.quoteText)
                        if (work != null && work.genre == Genre.POEM && PoemCoupletExtractor.extractCouplet(work) != null) {
                            collected[work.id] = work
                            val duration = System.currentTimeMillis() - startMs
                            AppLogger.i("LocalWorkRepository", "首页名句推荐装载成功(单条): 耗时=${duration}ms")
                            return@withContext collected.values.toList()
                        }
                    }
                }
            }

            val candidateOffsets = listOf((0..40).random() * 200, 0)
            val batchSize = (targetCount * 3).coerceAtLeast(60)
            for (offset in candidateOffsets) {
                if (collected.size >= targetCount) break
                val quotes = quoteDao.getQuotesPaged(limit = batchSize, offset = offset)
                if (quotes.isEmpty()) continue
                for (quote in quotes.shuffled()) {
                    if (collected.size >= targetCount) break
                    val workId = quote.workId ?: continue
                    if (collected.containsKey(workId)) continue
                    val work = buildWorkWithExcerpt(workId, quote.quoteText) ?: continue
                    if (work.genre == Genre.POEM && PoemCoupletExtractor.extractCouplet(work) != null) {
                        collected[workId] = work
                    }
                }
            }

            if (collected.size < targetCount) {
                val fallbackWorks = workDao.getWorksPaged(limit = (targetCount * 4).coerceAtLeast(80), offset = 0)
                for (entity in fallbackWorks.shuffled()) {
                    if (collected.size >= targetCount) break
                    if (collected.containsKey(entity.id)) continue
                    val work = getWorkById(entity.id) ?: continue
                    if (work.genre == Genre.POEM && PoemCoupletExtractor.extractCouplet(work) != null) {
                        collected[work.id] = work
                    }
                }
            }

            val duration = System.currentTimeMillis() - startMs
            AppLogger.i("LocalWorkRepository", "首页推荐集装载成功: count=${collected.size}, 耗时=${duration}ms")
            collected.values.take(targetCount)
        } catch (e: Exception) {
            val duration = System.currentTimeMillis() - startMs
            AppLogger.e("LocalWorkRepository", "首页推荐集装载失败: 耗时=${duration}ms, 原因=${e.message}", e)
            emptyList()
        }
    }

    override suspend fun getWorkById(id: String): Work? = withContext(dispatcher) {
        buildWorkWithExcerpt(id, excerptOverride = null)
    }

    private suspend fun buildWorkWithExcerpt(id: String, excerptOverride: String?): Work? {
        val detail = workDao.getWorkDetail(id) ?: return null
        if (detail.work.status.equals("DEPRECATED", ignoreCase = true)) {
            return null
        }
        val orderedAuthors = workDao.getAuthorsByWorkId(id)
        val dynastyMap = getDynastyNameMap()
        val dynastyEraMap = getDynastyEraIdMap()
        val dynastyName = detail.work.dynastyId?.let { dynastyMap[it] } ?: ""
        val eraId = detail.work.dynastyId?.let { dynastyEraMap[it] }
        return WorkDetailMapper.toDomain(
            detail = detail,
            dynastyName = dynastyName,
            orderedAuthors = orderedAuthors,
            excerptOverride = excerptOverride,
            eraId = eraId
        )
    }

    override suspend fun getAuxiliaryContent(workId: String): AuxiliaryContent? = withContext(dispatcher) {
        val components = workDao.getComponentsByWorkId(workId)
        AuxiliaryContentMapper.toDomain(components)
    }

    override suspend fun getRandomWork(): Work? = withContext(dispatcher) {
        val quoteWorkId = quoteDao.getRandomQuote()?.workId
        if (quoteWorkId != null) {
            getWorkById(quoteWorkId)?.let { return@withContext it }
        }
        val fallback = workDao.getWorksPaged(limit = 50, offset = 0).randomOrNull() ?: return@withContext null
        getWorkById(fallback.id)
    }

    override suspend fun getWorksByGenre(genre: String): List<Work> = withContext(dispatcher) {
        val trimmed = genre.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()

        val genreIds = resolveGenreIds(trimmed)
        if (genreIds.isEmpty()) return@withContext emptyList()

        val dynastyMap = getDynastyNameMap()
        val authorMap = getWorkAuthorNameMap()
        val seenIds = HashSet<String>()
        val result = mutableListOf<Work>()

        for (genreId in genreIds) {
            val resolvedGenre = mapGenreIdToDomain(genreId)
            val pageSize = 1000
            var offset = 0
            while (true) {
                val page = categoryDao.getWorksByGenrePaged(genreId = genreId, limit = pageSize, offset = offset)
                if (page.isEmpty()) break
                for (entity in page) {
                    if (entity.status.equals("DEPRECATED", ignoreCase = true)) continue
                    if (!seenIds.add(entity.id)) continue
                    val listItem = WorkListItemMapper.fromWork(
                        work = entity,
                        authorName = authorMap[entity.id],
                        dynastyName = entity.dynastyId?.let { dynastyMap[it] },
                        genre = resolvedGenre
                    )
                    result.add(listItem.toWork().copy(content = entity.content))
                }
                if (page.size < pageSize) break
                offset += pageSize
            }
        }
        result
    }

    /**
     * v0.4.0 分页体裁筛选
     */
    suspend fun getWorksByGenrePaged(genreId: String, limit: Int, offset: Int): List<WorkListItem> = withContext(dispatcher) {
        val page = categoryDao.getWorksByGenrePaged(genreId, limit, offset)
        mapWorksToListItems(page, forcedGenre = mapGenreIdToDomain(genreId))
    }

    override suspend fun getWorksByDynasty(dynasty: String): List<Work> = withContext(dispatcher) {
        val trimmed = dynasty.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()

        val normalized = trimmed.removeSuffix("代").trim()
        val allDynasties = categoryDao.getAllDynasties()
        val matched = allDynasties.firstOrNull {
            it.id.equals(trimmed, ignoreCase = true) ||
                it.name == trimmed ||
                it.name == normalized ||
                it.name.removeSuffix("代") == normalized
        } ?: return@withContext emptyList()

        val authorMap = getWorkAuthorNameMap()
        val genreMap = getWorkGenreMap()
        val result = mutableListOf<Work>()
        val pageSize = 1000
        var offset = 0
        while (true) {
            val page = categoryDao.getWorksByDynastyPaged(dynastyId = matched.id, limit = pageSize, offset = offset)
            if (page.isEmpty()) break
            for (entity in page) {
                if (entity.status.equals("DEPRECATED", ignoreCase = true)) continue
                val listItem = WorkListItemMapper.fromWork(
                    work = entity,
                    authorName = authorMap[entity.id],
                    dynastyName = matched.name,
                    genre = genreMap[entity.id] ?: Genre.POEM
                )
                result.add(listItem.toWork().copy(content = entity.content))
            }
            if (page.size < pageSize) break
            offset += pageSize
        }
        result
    }

    /**
     * v0.4.0 获取 12 历史时代（按 sort_order 升序）
     */
    override suspend fun getEras(): List<EraInfo> = withContext(dispatcher) {
        categoryDao.getEras().map { EraInfo(id = it.id, name = it.name) }
    }

    /**
     * v0.4.0 按层级获取体裁列表（level=1 返回诗/词/曲/赋/文 5 类）
     */
    override suspend fun getGenres(level: Int): List<GenreInfo> = withContext(dispatcher) {
        categoryDao.getGenres(level).map { GenreInfo(id = it.id, name = it.name) }
    }

    /**
     * v0.4.0 按父级 ID 获取二级体裁列表
     */
    override suspend fun getGenres(parentId: String): List<GenreInfo> = withContext(dispatcher) {
        categoryDao.getGenres(parentId).map { GenreInfo(id = it.id, name = it.name) }
    }

    /**
     * v0.4.0 按时代筛选作品（works JOIN dynasties WHERE dynasties.era_id = :eraId）
     */
    suspend fun getWorksByEra(
        eraId: String,
        limit: Int = 20000,
        offset: Int = 0
    ): List<Work> = withContext(dispatcher) {
        val page = categoryDao.getWorksByEra(eraId = eraId, limit = limit, offset = offset)
        if (page.isEmpty()) return@withContext emptyList()
        val contentById = page.associate { it.id to it.content }
        mapWorksToListItems(page).map { item ->
            item.toWork().copy(content = contentById[item.id].orEmpty())
        }
    }

    /**
     * v0.4.0 分页朝代筛选
     */
    suspend fun getWorksByDynastyPaged(dynastyId: String, limit: Int, offset: Int): List<WorkListItem> = withContext(dispatcher) {
        val page = categoryDao.getWorksByDynastyPaged(dynastyId, limit, offset)
        mapWorksToListItems(page)
    }

    /**
     * v0.4.0 分页词牌筛选
     */
    suspend fun getWorksByCipaiPaged(cipaiId: String, limit: Int, offset: Int): List<WorkListItem> = withContext(dispatcher) {
        val page = categoryDao.getWorksByCipaiPaged(cipaiId, limit, offset)
        mapWorksToListItems(page, forcedGenre = Genre.CI)
    }

    /**
     * v0.4.0 分页曲牌筛选
     */
    suspend fun getWorksByQupaiPaged(qupaiId: String, limit: Int, offset: Int): List<WorkListItem> = withContext(dispatcher) {
        val page = categoryDao.getWorksByQupaiPaged(qupaiId, limit, offset)
        mapWorksToListItems(page, forcedGenre = Genre.QU)
    }

    override suspend fun getAuthorById(authorId: String): AuthorProfile? = withContext(dispatcher) {
        val entity = authorDao.getAuthorById(authorId) ?: return@withContext null
        mapAuthorToProfile(entity)
    }

    override suspend fun getWorksByAuthorId(authorId: String): List<Work> = withContext(dispatcher) {
        val entities = authorDao.getWorksByAuthorId(authorId)
        if (entities.isEmpty()) return@withContext emptyList()
        val contentById = entities.associate { it.id to it.content }
        mapWorksToListItems(entities).map { item ->
            item.toWork().copy(content = contentById[item.id].orEmpty())
        }
    }

    override suspend fun searchAuthors(query: String, limit: Int): List<AuthorProfile> = withContext(dispatcher) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()
        authorDao.searchAuthors(trimmed, limit.coerceAtLeast(1)).map { mapAuthorToProfile(it) }
    }

    override suspend fun getWorksByCipai(cipaiId: String): List<Work> = withContext(dispatcher) {
        val trimmed = cipaiId.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()
        val resolvedId = categoryDao.getCipaiById(trimmed)?.id
            ?: categoryDao.getCipaiByName(trimmed)?.id
            ?: trimmed
        val entities = categoryDao.getWorksByCipai(resolvedId)
        if (entities.isEmpty()) return@withContext emptyList()
        val contentById = entities.associate { it.id to it.content }
        mapWorksToListItems(entities, forcedGenre = Genre.CI).map { item ->
            item.toWork().copy(content = contentById[item.id].orEmpty())
        }
    }

    override suspend fun getWorksByDynastyId(dynastyId: String): List<Work> = withContext(dispatcher) {
        val entities = categoryDao.getWorksByDynastyId(dynastyId)
        if (entities.isEmpty()) return@withContext emptyList()
        val contentById = entities.associate { it.id to it.content }
        mapWorksToListItems(entities).map { item ->
            item.toWork().copy(content = contentById[item.id].orEmpty())
        }
    }

    override suspend fun getWorksByEraId(eraId: String): List<Work> = withContext(dispatcher) {
        val entities = categoryDao.getWorksByEraId(eraId)
        if (entities.isEmpty()) return@withContext emptyList()
        val contentById = entities.associate { it.id to it.content }
        mapWorksToListItems(entities).map { item ->
            item.toWork().copy(content = contentById[item.id].orEmpty())
        }
    }

    override suspend fun getAllCipais(): List<CipaiInfo> = withContext(dispatcher) {
        categoryDao.getAllCipais().map { CipaiInfo(id = it.id, name = it.name) }
    }

    override suspend fun getClassicNameByWorkId(workId: String): String? = withContext(dispatcher) {
        classicDao.getClassicNameByWorkId(workId)?.trim()?.takeIf { it.isNotEmpty() }
    }

    override suspend fun getClassicIdByWorkId(workId: String): String? = withContext(dispatcher) {
        val trimmed = workId.trim()
        if (trimmed.isEmpty()) return@withContext null
        classicDao.getClassicIdByWorkId(trimmed)?.trim()?.takeIf { it.isNotEmpty() }
    }

    override suspend fun getAllClassicNames(): Set<String> = withContext(dispatcher) {
        cachedClassicNames?.let { return@withContext it }
        val names = classicDao.getAllClassicNames()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()
        if (names.isNotEmpty()) {
            cachedClassicNames = names
        }
        names
    }

    override suspend fun getAllClassics(): List<ClassicBookInfo> = withContext(dispatcher) {
        cachedClassics?.let { return@withContext it }
        val list = classicDao.getAllClassics().map { entity ->
            ClassicBookInfo(
                id = entity.id,
                name = entity.name.trim(),
                sikuCategory = entity.sikuCategory?.trim()?.takeIf { it.isNotEmpty() },
                authorName = entity.authorName?.trim()?.takeIf { it.isNotEmpty() },
                intro = entity.intro?.trim()?.takeIf { it.isNotEmpty() },
            )
        }
        if (list.isNotEmpty()) {
            cachedClassics = list
        }
        list
    }

    override suspend fun getClassicById(classicId: String): ClassicBookInfo? = withContext(dispatcher) {
        val trimmed = classicId.trim()
        if (trimmed.isEmpty()) return@withContext null
        val entity = classicDao.getClassicById(trimmed) ?: return@withContext null
        ClassicBookInfo(
            id = entity.id,
            name = entity.name.trim(),
            sikuCategory = entity.sikuCategory?.trim()?.takeIf { it.isNotEmpty() },
            authorName = entity.authorName?.trim()?.takeIf { it.isNotEmpty() },
            intro = entity.intro?.trim()?.takeIf { it.isNotEmpty() },
        )
    }

    override suspend fun getWorkIdByClassicNodeId(nodeId: String): String? = withContext(dispatcher) {
        val trimmed = nodeId.trim()
        if (trimmed.isEmpty()) return@withContext null
        classicDao.getWorkIdByNodeId(trimmed)?.trim()?.takeIf { it.isNotEmpty() }
    }

    override suspend fun getClassicNodes(classicId: String): List<ClassicNodeItem> = withContext(dispatcher) {
        val trimmed = classicId.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()

        val nodeEntities = classicDao.getNodesByClassicId(trimmed)
        if (nodeEntities.isEmpty()) return@withContext emptyList()

        // 建立 node_id -> work_id 映射（保持每节点首个关联作品）
        val nodeWorkMap = HashMap<String, String>(nodeEntities.size)
        classicDao.getNodeWorksByClassicId(trimmed).forEach { row ->
            if (!nodeWorkMap.containsKey(row.nodeId) && row.workId.isNotBlank()) {
                nodeWorkMap[row.nodeId] = row.workId
            }
        }

        // 查询全书关联作品是否包含注释/译文
        val hasAnnotationWorkIds = HashSet<String>()
        val hasTranslationWorkIds = HashSet<String>()
        classicDao.getClassicWorkAuxTypes(trimmed).forEach { row ->
            when (row.componentType.uppercase()) {
                "ANNOTATION" -> hasAnnotationWorkIds.add(row.workId)
                "TRANSLATION" -> hasTranslationWorkIds.add(row.workId)
            }
        }

        // 构建节点 ID 集合及 parentId -> children 索引（保持 sortOrder 升序）
        val nodeIds = nodeEntities.map { it.id }.toHashSet()
        val childrenByParent = HashMap<String?, MutableList<com.shi.yun.data.local.entity.ClassicNodeEntity>>()
        for (entity in nodeEntities) {
            val normalizedParent = entity.parentId?.takeIf { it.isNotBlank() && nodeIds.contains(it) }
            childrenByParent.getOrPut(normalizedParent) { mutableListOf() }.add(entity)
        }

        val visited = HashSet<String>(nodeEntities.size)
        fun buildNodeItem(entity: com.shi.yun.data.local.entity.ClassicNodeEntity): ClassicNodeItem {
            if (!visited.add(entity.id)) {
                return ClassicNodeItem(
                    id = entity.id,
                    parentId = entity.parentId,
                    nodeType = entity.nodeType,
                    title = entity.nodeTitle.trim(),
                    sortOrder = entity.sortOrder,
                )
            }
            val workId = nodeWorkMap[entity.id]
            val childEntities = childrenByParent[entity.id].orEmpty()
                .sortedWith(compareBy({ it.sortOrder }, { it.id }))
            val children = childEntities.map { buildNodeItem(it) }
            return ClassicNodeItem(
                id = entity.id,
                parentId = entity.parentId,
                nodeType = entity.nodeType,
                title = entity.nodeTitle.trim(),
                sortOrder = entity.sortOrder,
                workId = workId,
                hasAnnotation = workId != null && hasAnnotationWorkIds.contains(workId),
                hasTranslation = workId != null && hasTranslationWorkIds.contains(workId),
                children = children,
            )
        }

        childrenByParent[null].orEmpty()
            .sortedWith(compareBy({ it.sortOrder }, { it.id }))
            .map { buildNodeItem(it) }
    }

    override suspend fun getAuthorsWithWorkCount(eraId: String?): List<AuthorProfile> = withContext(dispatcher) {
        val targetEra = eraId?.trim()?.takeUnless { it.isEmpty() || it == "ALL" || it == "全部" }
        val dynastyMap = getDynastyNameMap()
        val eraMap = cachedEraNames ?: categoryDao.getEras().associate { it.id to it.name.trim() }.also {
            cachedEraNames = it
        }
        authorDao.getAuthorsWithWorkCount(targetEra).map { row ->
            val entity = row.author
            val resolvedDynastyName = entity.dynastyId?.let { dynastyMap[it] }
                ?: entity.eraId?.let { eraMap[it] }
                ?: ""
            AuthorProfile(
                id = entity.id,
                name = entity.name,
                dynastyName = resolvedDynastyName,
                eraId = entity.eraId,
                dynastyId = entity.dynastyId,
                birthYear = entity.birthYear,
                deathYear = entity.deathYear,
                zi = entity.zi,
                hao = entity.hao,
                birthplace = entity.birthplace,
                intro = entity.intro,
                biography = entity.biography,
                workCount = row.workCount,
            )
        }
    }

    override suspend fun getAllAuthors(eraId: String?): List<AuthorProfile> =
        getAuthorsWithWorkCount(eraId)

    override suspend fun searchWorks(keyword: String): List<Work> = withContext(dispatcher) {
        val trimmed = keyword.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()

        val startMs = System.currentTimeMillis()
        try {
            val rows = searchDao.searchWorks(query = trimmed, limit = 100, offset = 0)
            val dynastyMap = getDynastyNameMap()
            val genreMap = getWorkGenreMap()
            val list = rows.map { row ->
                val entity = workDao.getWorkById(row.workId)
                val dynastyName = entity?.dynastyId?.let { dynastyMap[it] } ?: ""
                val resolvedGenre = genreMap[row.workId] ?: Genre.POEM
                val listItem = WorkListItemMapper.fromWork(
                    work = entity ?: WorksEntity(
                        id = row.workId,
                        title = row.title,
                        foreword = null,
                        content = row.content,
                        dynastyId = null,
                        updatedAt = 0L
                    ),
                    authorName = row.authorName,
                    dynastyName = dynastyName,
                    genre = resolvedGenre
                )
                listItem.toWork().copy(content = row.content)
            }
            val duration = System.currentTimeMillis() - startMs
            AppLogger.i("LocalWorkRepository", "LIKE 搜索完成: 关键词='$trimmed', 命中=${list.size}首, 耗时=${duration}ms")
            list
        } catch (e: Exception) {
            AppLogger.w("LocalWorkRepository", "LIKE 搜索失败，回退内存过滤: ${e.message}")
            getWorkList()
                .filter {
                    it.title.contains(trimmed, ignoreCase = true) ||
                        it.author.contains(trimmed, ignoreCase = true) ||
                        it.excerpt.contains(trimmed, ignoreCase = true)
                }
                .take(100)
                .map { it.toWork() }
        }
    }

    override suspend fun getFavoriteWorks(): List<Work> = withContext(dispatcher) {
        val favorites = userDao.getAllFavorites()
        _favoriteIdsFlow.value = favorites.map { it.workId }.toSet()
        favorites.mapNotNull { fav -> getWorkById(fav.workId) }
    }

    override suspend fun toggleFavorite(id: String): Boolean = withContext(dispatcher) {
        val work = workDao.getWorkById(id)
        if (work == null || work.status.equals("DEPRECATED", ignoreCase = true)) {
            AppLogger.w("LocalWorkRepository", "收藏操作忽略: 目标作品不存在或已废弃: $id")
            return@withContext false
        }

        val isFav = userDao.isFavorite(id)
        if (isFav) {
            val matching = userDao.getAllFavorites().filter { it.workId == id }
            for (fav in matching) {
                userDao.deleteFavorite(fav)
            }
            _favoriteIdsFlow.update { it - id }
            false
        } else {
            userDao.insertFavorite(
                UserFavoriteEntity(
                    id = "fav_${id}_${System.currentTimeMillis()}",
                    workId = id,
                    createdAt = System.currentTimeMillis()
                )
            )
            _favoriteIdsFlow.update { it + id }
            true
        }
    }

    override suspend fun getAnthologies(): List<Anthology> = withContext(dispatcher) {
        cachedAnthologies?.let { return@withContext it }
        val collections = collectionDao.getCollections(category = null)
        val result = collections.map { col ->
            val count = collectionDao.getWorksByCollectionId(col.id).size
            CollectionMapper.toDomain(col, itemCount = count)
        }
        cachedAnthologies = result
        result
    }

    override suspend fun getAnthologyById(id: String): Anthology? = withContext(dispatcher) {
        val col = collectionDao.getCollectionById(id) ?: return@withContext null
        val count = collectionDao.getWorksByCollectionId(col.id).size
        CollectionMapper.toDomain(col, itemCount = count)
    }

    override suspend fun getWorksByAnthology(anthologyId: String): List<AnthologyWorkItem> = withContext(dispatcher) {
        val col = collectionDao.getCollectionById(anthologyId) ?: return@withContext emptyList()
        val items = collectionDao.getWorksByCollectionId(col.id)
        val dynastyMap = getDynastyNameMap()
        val authorMap = getWorkAuthorNameMap()
        val genreMap = getWorkGenreMap()

        items.map { item ->
            val workEntity = item.work
            val resolvedAuthor = authorMap[workEntity.id]
                ?: workDao.getAuthorsByWorkId(workEntity.id).joinToString("、") { it.author.name }
            val resolvedGenre = genreMap[workEntity.id]
                ?: WorkDetailMapper.resolveGenre(workDao.getGenresByWorkId(workEntity.id))
            val work = WorkListItemMapper.fromWork(
                work = workEntity,
                authorName = resolvedAuthor,
                dynastyName = workEntity.dynastyId?.let { dynastyMap[it] },
                genre = resolvedGenre
            ).toWork().copy(content = workEntity.content)
            CollectionMapper.toAnthologyWorkItem(col.id, item, work)
        }
    }

    // ==================== UserDataDatabase 扩展用户能力（笔记与自建诗单） ====================

    suspend fun getNotesByWork(workId: String): List<UserNoteEntity> = withContext(dispatcher) {
        userDao.getNotesByWork(workId)
    }

    suspend fun saveNote(note: UserNoteEntity) = withContext(dispatcher) {
        userDao.insertNote(note)
    }

    suspend fun deleteNote(note: UserNoteEntity) = withContext(dispatcher) {
        userDao.deleteNote(note)
    }

    suspend fun getUserAnthologies(): List<UserAnthologyEntity> = withContext(dispatcher) {
        userDao.getAllAnthologies()
    }

    suspend fun saveUserAnthology(anthology: UserAnthologyEntity) = withContext(dispatcher) {
        userDao.insertAnthology(anthology)
    }

    suspend fun deleteUserAnthology(anthology: UserAnthologyEntity) = withContext(dispatcher) {
        userDao.deleteAnthology(anthology)
    }

    suspend fun addWorkToUserAnthology(item: UserAnthologyItemEntity) = withContext(dispatcher) {
        userDao.insertAnthologyItem(item)
    }

    suspend fun removeWorkFromUserAnthology(item: UserAnthologyItemEntity) = withContext(dispatcher) {
        userDao.deleteAnthologyItem(item)
    }

    suspend fun getItemsByUserAnthology(anthologyId: String): List<UserAnthologyItemEntity> = withContext(dispatcher) {
        userDao.getItemsByAnthology(anthologyId)
    }

    // ==================== 内部字典与检索辅助 ====================

    private suspend fun getDynastyNameMap(): Map<String, String> {
        cachedDynastyNames?.let { return it }
        ensureDynastyCacheLoaded()
        return cachedDynastyNames ?: emptyMap()
    }

    private suspend fun getDynastyEraIdMap(): Map<String, String> {
        cachedDynastyEraIds?.let { return it }
        ensureDynastyCacheLoaded()
        return cachedDynastyEraIds ?: emptyMap()
    }

    private suspend fun ensureDynastyCacheLoaded() {
        val eraMap = categoryDao.getEras().associate { it.id to it.name.trim() }
        val dynasties = categoryDao.getAllDynasties()
        val nameMap = HashMap<String, String>(dynasties.size)
        val eraIdMap = HashMap<String, String>(dynasties.size)
        for (dynasty in dynasties) {
            val eraName = eraMap[dynasty.eraId]?.takeIf { it.isNotEmpty() }
            nameMap[dynasty.id] = eraName ?: dynasty.name.trim()
            eraIdMap[dynasty.id] = dynasty.eraId
        }
        cachedEraNames = eraMap
        cachedDynastyNames = nameMap
        cachedDynastyEraIds = eraIdMap
    }

    private suspend fun mapAuthorToProfile(
        entity: AuthorEntity,
        workCount: Int = 0,
    ): AuthorProfile {
        val dynastyMap = getDynastyNameMap()
        val eraMap = cachedEraNames ?: categoryDao.getEras().associate { it.id to it.name.trim() }.also {
            cachedEraNames = it
        }
        val resolvedDynastyName = entity.dynastyId?.let { dynastyMap[it] }
            ?: entity.eraId?.let { eraMap[it] }
            ?: ""
        return AuthorProfile(
            id = entity.id,
            name = entity.name,
            dynastyName = resolvedDynastyName,
            eraId = entity.eraId,
            dynastyId = entity.dynastyId,
            birthYear = entity.birthYear,
            deathYear = entity.deathYear,
            zi = entity.zi,
            hao = entity.hao,
            birthplace = entity.birthplace,
            intro = entity.intro,
            biography = entity.biography,
            workCount = workCount,
        )
    }

    private suspend fun getWorkAuthorNameMap(): Map<String, String> {
        cachedAuthorNames?.let { return it }
        val rows = workDao.getAllWorkAuthorNames()
        val map = rows
            .groupBy { it.workId }
            .mapValues { (_, list) ->
                list.map { it.name.trim() }
                    .filter { it.isNotEmpty() }
                    .distinct()
                    .joinToString("、")
            }
            .filterValues { it.isNotEmpty() }
        if (map.isNotEmpty()) {
            cachedAuthorNames = map
        }
        return map
    }

    private suspend fun getWorkGenreMap(): Map<String, Genre> {
        cachedWorkGenres?.let { return it }
        val map = HashMap<String, Genre>()
        val primaryPairs = listOf(
            "g_shi" to Genre.POEM,
            "g_ci" to Genre.CI,
            "g_qu" to Genre.QU,
            "g_wen" to Genre.WEN,
            "g_fu" to Genre.WEN
        )
        for ((genreId, domainGenre) in primaryPairs) {
            val pageSize = 5000
            var offset = 0
            while (true) {
                val page = categoryDao.getWorksByGenrePaged(genreId, limit = pageSize, offset = offset)
                if (page.isEmpty()) break
                for (w in page) {
                    map.putIfAbsent(w.id, domainGenre)
                }
                if (page.size < pageSize) break
                offset += pageSize
            }
        }
        if (map.isNotEmpty()) {
            cachedWorkGenres = map
        }
        return map
    }

    private suspend fun mapWorksToListItems(
        works: List<WorksEntity>,
        forcedGenre: Genre? = null
    ): List<WorkListItem> {
        if (works.isEmpty()) return emptyList()
        val dynastyMap = getDynastyNameMap()
        val authorMap = getWorkAuthorNameMap()
        val genreMap = if (forcedGenre == null) getWorkGenreMap() else emptyMap()
        return works.filterNot { it.status.equals("DEPRECATED", ignoreCase = true) }
            .map { entity ->
                val resolvedAuthor = authorMap[entity.id]
                    ?: workDao.getAuthorsByWorkId(entity.id).joinToString("、") { it.author.name }
                val resolvedGenre = forcedGenre
                    ?: genreMap[entity.id]
                    ?: WorkDetailMapper.resolveGenre(workDao.getGenresByWorkId(entity.id))
                WorkListItemMapper.fromWork(
                    work = entity,
                    authorName = resolvedAuthor,
                    dynastyName = entity.dynastyId?.let { dynastyMap[it] },
                    genre = resolvedGenre
                )
            }
    }

    private suspend fun resolveGenreIds(input: String): List<String> {
        val lower = input.lowercase()
        when (lower) {
            "poem", "g_shi", "诗" -> return listOf("g_shi")
            "ci", "g_ci", "词" -> return listOf("g_ci")
            "qu", "g_qu", "曲" -> return listOf("g_qu")
            "wen", "文" -> return listOf("g_wen", "g_fu")
            "g_wen" -> return listOf("g_wen")
            "g_fu", "赋" -> return listOf("g_fu")
        }

        val primaries = categoryDao.getPrimaryGenres()
        val matchedPrimary = primaries.firstOrNull {
            it.id.equals(input, ignoreCase = true) || it.name == input
        }
        if (matchedPrimary != null) return listOf(matchedPrimary.id)

        val secondaries = mutableListOf<GenreEntity>()
        for (p in primaries) {
            secondaries.addAll(categoryDao.getSecondaryGenres(p.id))
        }
        val matchedSecondary = secondaries.firstOrNull {
            it.id.equals(input, ignoreCase = true) || it.name == input
        }
        if (matchedSecondary != null) return listOf(matchedSecondary.id)

        return emptyList()
    }

    private fun mapGenreIdToDomain(genreId: String): Genre {
        return when (genreId.lowercase()) {
            "g_ci" -> Genre.CI
            "g_qu" -> Genre.QU
            "g_wen", "g_fu" -> Genre.WEN
            else -> when {
                genreId.startsWith("g_ci_", ignoreCase = true) -> Genre.CI
                genreId.startsWith("g_qu_", ignoreCase = true) -> Genre.QU
                genreId.startsWith("g_wen_", ignoreCase = true) ||
                    genreId.startsWith("g_fu_", ignoreCase = true) -> Genre.WEN
                else -> Genre.POEM
            }
        }
    }
}
