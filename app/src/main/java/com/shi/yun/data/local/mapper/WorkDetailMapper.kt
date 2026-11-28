package com.shi.yun.data.local.mapper

import com.shi.yun.data.local.dao.WorkAuthorInfo
import com.shi.yun.data.local.dao.WorkDetail
import com.shi.yun.data.local.entity.CipaiEntity
import com.shi.yun.data.local.entity.GenreEntity
import com.shi.yun.data.local.entity.QupaiEntity
import com.shi.yun.data.model.Genre
import com.shi.yun.data.model.LayoutType
import com.shi.yun.data.model.Work
import com.shi.yun.data.model.WorkAuthorRef

/**
 * 诗云 v0.4.0 作品详情映射器
 *
 * 将 `dao/v040` 的 [WorkDetail] 组合查询结果映射为现有领域模型 [Work]。
 *
 * 字段对照与缺省/适配说明：
 * - `Work.id` ← `WorksEntity.id`
 * - `Work.title` ← `WorksEntity.title`
 * - `Work.author` ← 优先使用按 `work_authors.sort_order` 排序的 `orderedAuthors`，次选 `WorkDetail.authors`，多位作者以“、”拼接；无作者时为空串 `""`
 * - `Work.dynasty` ← 由调用方根据 `WorksEntity.dynastyId` 查询朝代字典传入 `dynastyName`（`WorkDetail` 未包含 `DynastyEntity` 关联）；缺省为空串 `""`
 * - `Work.genre` ← 由 `WorkDetail.genres` / `cipais` / `qupais` 解析为 [Genre]；v0.4.0 新增一级体裁 `赋 (g_fu)`，因 [Genre] 仅含诗/词/曲/文四项，暂归入 [Genre.WEN]
 * - `Work.content` ← `WorksEntity.content`（v0.4.0 已将正文直接合入 `works` 表，不再拆分版本与正文组件）
 * - `Work.excerpt` ← 优先 `excerptOverride`（如名句表 `quotes.quote_text`），缺省取 `WorksEntity.content` 首行非空句（v0.4.0 `works` 表无独立 `excerpt` 列）
 * - `Work.cipai` ← `WorkDetail.cipais.firstOrNull()?.name ?: WorkDetail.qupais.firstOrNull()?.name`
 * - `Work.subtitle` ← `null`（v0.4.0 `works` 表已移除 `subtitle` 列，词题合入 `title` 或 `foreword`）
 * - `Work.layout` ← 由二级体裁（如 `g_shi_5j`/`g_shi_7l`）与正文段落特征推断 [LayoutType]（v0.4.0 `works` 表已移除 `layout_type` 列）
 * - `Work.preface` ← `WorksEntity.foreword`（为空白时取 `null`）
 * - `Work.textSource` ← `null`（v0.4.0 已移除 `content_attributions` 与 `external_source_links` 表）
 * - `Work.attribution` ← `null`（v0.4.0 `work_authors` 已移除 `determination_status` 与 `evidence` 争议字段）
 * - `Work.auxiliary` ← `AuxiliaryContentMapper.toDomain(WorkDetail.components)`
 * - `Work.source` / `Work.sourceId` / `Work.licenseNote` / `Work.sourceTraces` ← 旧兼容字段，分别默认 `""` / `""` / `""` / `emptyList()`
 */
object WorkDetailMapper {

    fun toDomain(
        detail: WorkDetail,
        dynastyName: String = "",
        orderedAuthors: List<WorkAuthorInfo> = emptyList(),
        excerptOverride: String? = null,
        eraId: String? = null,
    ): Work {
        val work = detail.work

        val authorRefs = if (orderedAuthors.isNotEmpty()) {
            orderedAuthors.sortedBy { it.sortOrder }
                .map { WorkAuthorRef(id = it.author.id, name = it.author.name.trim()) }
                .filter { it.name.isNotEmpty() }
                .distinctBy { it.id }
        } else {
            detail.authors
                .map { WorkAuthorRef(id = it.id, name = it.name.trim()) }
                .filter { it.name.isNotEmpty() }
                .distinctBy { it.id }
        }

        val authorName = authorRefs.joinToString("、") { it.name }

        val resolvedGenre = resolveGenre(
            genres = detail.genres,
            cipais = detail.cipais,
            qupais = detail.qupais
        )

        val primaryCipai = detail.cipais.firstOrNull()
        val resolvedCipai = primaryCipai?.name?.takeIf { it.isNotBlank() }
            ?: detail.qupais.firstOrNull()?.name?.takeIf { it.isNotBlank() }

        val resolvedExcerpt = excerptOverride?.trim()?.takeIf { it.isNotEmpty() }
            ?: WorkListItemMapper.extractExcerpt(work.content)

        val resolvedLayout = inferLayoutType(
            genres = detail.genres,
            resolvedGenre = resolvedGenre,
            content = work.content
        )

        val resolvedPreface = work.foreword?.trim()?.takeIf { it.isNotEmpty() }
        val resolvedAuxiliary = AuxiliaryContentMapper.toDomain(detail.components)

        return Work(
            id = work.id,
            title = work.title,
            author = authorName,
            dynasty = dynastyName.trim(),
            genre = resolvedGenre,
            content = work.content,
            excerpt = resolvedExcerpt,
            cipai = resolvedCipai,
            subtitle = null,
            layout = resolvedLayout,
            preface = resolvedPreface,
            textSource = null,
            attribution = null,
            auxiliary = resolvedAuxiliary,
            source = "",
            sourceId = "",
            licenseNote = "",
            sourceTraces = emptyList(),
            authorRefs = authorRefs,
            dynastyId = work.dynastyId,
            eraId = eraId,
            cipaiId = primaryCipai?.id
        )
    }

    /**
     * 将 v0.4.0 体裁列表（含一级/二级体裁）与词牌/曲牌关联解析为 [Genre] 枚举
     */
    fun resolveGenre(
        genres: List<GenreEntity>,
        cipais: List<CipaiEntity> = emptyList(),
        qupais: List<QupaiEntity> = emptyList()
    ): Genre {
        for (genre in genres) {
            mapGenreEntity(genre)?.let { return it }
        }
        if (cipais.isNotEmpty()) return Genre.CI
        if (qupais.isNotEmpty()) return Genre.QU
        return Genre.POEM
    }

    fun mapGenreEntity(genre: GenreEntity): Genre? {
        val id = genre.id.trim().lowercase()
        val parentId = genre.parentId?.trim()?.lowercase()
        val name = genre.name.trim()

        return when {
            id == "g_shi" || parentId == "g_shi" || id == "poem" || name == "诗" -> Genre.POEM
            id == "g_ci" || parentId == "g_ci" || id == "ci" || name == "词" -> Genre.CI
            id == "g_qu" || parentId == "g_qu" || id == "qu" || name == "曲" -> Genre.QU
            id == "g_wen" || parentId == "g_wen" || id == "wen" || name == "文" -> Genre.WEN
            // v0.4.0 独立体裁“赋”暂无独立 Genre 枚举值，按散体/辞赋统一归入 Genre.WEN
            id == "g_fu" || parentId == "g_fu" || name == "赋" -> Genre.WEN
            name.contains("绝句") || name.contains("律诗") || name.contains("古诗") || name.contains("乐府") -> Genre.POEM
            name.contains("小令") || name.contains("中调") || name.contains("长调") -> Genre.CI
            name.contains("散曲") || name.contains("杂剧") -> Genre.QU
            name.contains("赋") || name.contains("游记") || name.contains("书信") || name.contains("序跋") -> Genre.WEN
            else -> Genre.fromCodeOrNull(id)
        }
    }

    /**
     * 根据 v0.4.0 二级体式与正文分片特征推断 [LayoutType]
     */
    fun inferLayoutType(
        genres: List<GenreEntity>,
        resolvedGenre: Genre,
        content: String
    ): LayoutType? {
        for (g in genres) {
            val id = g.id.trim().lowercase()
            val name = g.name.trim()
            when {
                id == "g_shi_5j" || name == "五言绝句" -> return LayoutType.FIVE_JUEJU
                id == "g_shi_7j" || name == "七言绝句" -> return LayoutType.SEVEN_JUEJU
                id == "g_shi_5l" || name == "五言律诗" -> return LayoutType.FIVE_LVSHI
                id == "g_shi_7l" || name == "七言律诗" -> return LayoutType.SEVEN_LVSHI
                id == "g_shi_5g" || name == "五言古诗" -> return LayoutType.FIVE_GUSHI
                id == "g_shi_7g" || name == "七言古诗" -> return LayoutType.SEVEN_GUSHI
                id == "g_ci_xiaoling" || name == "小令" -> {
                    return if (content.contains("\n\n")) LayoutType.CI_DOUBLE else LayoutType.CI_SINGLE
                }
                id == "g_ci_zhongdiao" || id == "g_ci_changdiao" || name == "中调" || name == "长调" -> {
                    return LayoutType.CI_DOUBLE
                }
                id == "g_wen" || id == "g_fu" || g.parentId == "g_wen" || g.parentId == "g_fu" -> {
                    return LayoutType.PROSE
                }
            }
        }
        return when (resolvedGenre) {
            Genre.CI -> if (content.contains("\n\n")) LayoutType.CI_DOUBLE else LayoutType.CI_SINGLE
            Genre.WEN -> LayoutType.PROSE
            else -> null
        }
    }
}
