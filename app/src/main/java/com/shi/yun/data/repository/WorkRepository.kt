package com.shi.yun.data.repository

import com.shi.yun.data.model.AuthorProfile
import com.shi.yun.data.model.AuxiliaryContent
import com.shi.yun.data.model.CipaiInfo
import com.shi.yun.data.model.ClassicBookInfo
import com.shi.yun.data.model.ClassicNodeItem
import com.shi.yun.data.model.EraInfo
import com.shi.yun.data.model.GenreInfo
import com.shi.yun.data.model.Work
import com.shi.yun.data.model.WorkListItem
import com.shi.yun.data.model.toWork
import com.shi.yun.data.model.toWorkListItem
import kotlinx.coroutines.flow.StateFlow

/**
 * 诗词数据仓库接口
 *
 * 遵循规范“阶段 A：将数据放入本地 JSON 资源，建立数据模型和 Repository 接口”。
 * UI 层只面向此接口获取数据，不直接依赖底层是 JSON 文件还是未来的 Room 数据库。
 */
interface WorkRepository {
    /**
     * 获取所有作品列表
     */
    suspend fun getAllWorks(): List<Work>

    /**
     * 获取轻量作品列表（用于首页推荐、分类列表等高效展示场景）
     */
    suspend fun getWorkList(): List<WorkListItem> = getAllWorks().map { it.toWorkListItem() }

    /**
     * 高效获取首页推荐精选作品候选集（毫秒级冷启动响应，严格优先经典名作）
     */
    suspend fun getHomeRecommendations(count: Int = 40): List<Work> =
        getWorkList().shuffled().take(count).map { it.toWork() }

    /**
     * 根据唯一 ID 查询单篇作品
     */
    suspend fun getWorkById(id: String): Work?

    /**
     * 单独获取作品的辅助内容（注释、译文、赏析等）
     */
    suspend fun getAuxiliaryContent(workId: String): AuxiliaryContent? = getWorkById(workId)?.auxiliary

    /**
     * 随机获取一篇作品（供推荐流使用）
     */
    suspend fun getRandomWork(): Work?

    /**
     * 根据体裁筛选作品（如 "poem" 为诗，"ci" 为词）
     */
    suspend fun getWorksByGenre(genre: String): List<Work>

    /**
     * 根据朝代筛选作品（如 "唐"、"宋"）
     */
    suspend fun getWorksByDynasty(dynasty: String): List<Work>

    /**
     * 根据关键字本地模糊搜索作品（匹配标题、作者、正文）
     */
    suspend fun searchWorks(keyword: String): List<Work>

    /**
     * 根据作者 ID 获取作者完整档案
     */
    suspend fun getAuthorById(authorId: String): AuthorProfile? = null

    /**
     * 根据作者 ID 查询该作者的所有作品
     */
    suspend fun getWorksByAuthorId(authorId: String): List<Work> = emptyList()

    /**
     * 模糊搜索作者（最多返回 limit 条）
     */
    suspend fun searchAuthors(query: String, limit: Int = 3): List<AuthorProfile> = emptyList()

    /**
     * 根据词牌 ID（或名称）查询作品列表
     */
    suspend fun getWorksByCipai(cipaiId: String): List<Work> = emptyList()

    /**
     * 根据朝代 ID 查询作品列表
     */
    suspend fun getWorksByDynastyId(dynastyId: String): List<Work> = emptyList()

    /**
     * 根据历史时代 ID 查询作品列表
     */
    suspend fun getWorksByEraId(eraId: String): List<Work> = emptyList()

    /**
     * 获取词牌字典列表
     */
    suspend fun getAllCipais(): List<CipaiInfo> = emptyList()

    /**
     * 获取历史时代列表（按时间先后排序）
     */
    suspend fun getEras(): List<EraInfo> = emptyList()

    /**
     * 按层级获取体裁列表（level=1 返回一级体裁）
     */
    suspend fun getGenres(level: Int = 1): List<GenreInfo> = emptyList()

    /**
     * 按父级 ID 获取二级体裁列表
     */
    suspend fun getGenres(parentId: String): List<GenreInfo> = emptyList()

    /**
     * 根据作品 ID 查询其所属典籍名称（普通独立诗词返回 null）
     */
    suspend fun getClassicNameByWorkId(workId: String): String? = null

    /**
     * 根据作品 ID 反查其所属典籍 ID（普通独立诗词返回 null）
     */
    suspend fun getClassicIdByWorkId(workId: String): String? = null

    /**
     * 获取全部典籍书名集合（用于拦截与典籍同名的伪作者跳转）
     */
    suspend fun getAllClassicNames(): Set<String> = emptySet()

    /**
     * 获取所有典籍列表（书阁-典籍展示）
     */
    suspend fun getAllClassics(): List<ClassicBookInfo> = emptyList()

    /**
     * 根据典籍 ID 查询典籍元数据
     */
    suspend fun getClassicById(classicId: String): ClassicBookInfo? = null

    /**
     * 根据典籍 ID 获取组装后的目录树（根节列表，按 sortOrder 升序）
     */
    suspend fun getClassicNodes(classicId: String): List<ClassicNodeItem> = emptyList()

    /**
     * 根据目录节点 ID 查询对应的作品 ID
     */
    suspend fun getWorkIdByClassicNodeId(nodeId: String): String? = null

    /**
     * 获取所有作者列表（按作品数量降序，支持按历史时代 ID 筛选）
     */
    suspend fun getAuthorsWithWorkCount(eraId: String? = null): List<AuthorProfile> = emptyList()

    /**
     * 获取所有作者列表（兼容旧调用，默认按作品数量降序）
     */
    suspend fun getAllAuthors(eraId: String? = null): List<AuthorProfile> =
        getAuthorsWithWorkCount(eraId)

    /**
     * 响应式已收藏作品 ID 集合流（供 UI 快速判断是否收藏）
     */
    val favoriteIdsFlow: StateFlow<Set<String>>

    /**
     * 按照收藏时间倒序返回所有已收藏的完整作品列表
     */
    suspend fun getFavoriteWorks(): List<Work>

    /**
     * 切换收藏状态：若未收藏则添加至首位，若已收藏则移除
     *
     * @param id 目标作品的唯一 ID
     * @return 切换后的状态（true 表示已收藏，false 表示已取消收藏）
     */
    suspend fun toggleFavorite(id: String): Boolean

    /**
     * 获取所有可用的经典选本列表（如《唐诗三百首》、《宋词三百首》）
     */
    suspend fun getAnthologies(): List<com.shi.yun.data.model.Anthology>

    /**
     * 根据选本 ID 获取选本实体
     */
    suspend fun getAnthologyById(id: String): com.shi.yun.data.model.Anthology?

    /**
     * 获取指定选本内的作品列表（严格按 orderIndex 升序对齐）
     */
    suspend fun getWorksByAnthology(anthologyId: String): List<com.shi.yun.data.model.AnthologyWorkItem>
}
