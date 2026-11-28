package com.shi.yun.data.local.mapper

import com.shi.yun.data.local.dao.FtsResult
import com.shi.yun.data.local.dao.WorkWithAuthors
import com.shi.yun.data.local.entity.WorksEntity
import com.shi.yun.data.model.Genre
import com.shi.yun.data.model.WorkListItem

/**
 * 诗云 v0.4.0 轻量列表项映射器
 *
 * 将 [WorksEntity]、[WorkWithAuthors] 或全文检索投影 [FtsResult] 映射为 [WorkListItem]。
 *
 * 字段对照与缺省说明：
 * - `WorkListItem.id` ← `WorksEntity.id` / `FtsResult.workId`
 * - `WorkListItem.title` ← `WorksEntity.title` / `FtsResult.title`（FTS 结果会去除中文分词空格）
 * - `WorkListItem.author` ← 作者姓名，空值或空白时统一回退至 `"佚名"`
 * - `WorkListItem.dynasty` ← 根据 `WorksEntity.dynastyId` 查询朝代字典得到的朝代名，缺省为 `""`
 * - `WorkListItem.genre` ← 由体裁关联解析得到的 [Genre]，缺省为 [Genre.POEM]
 * - `WorkListItem.excerpt` ← `WorksEntity.content` 首行非空句，或清理高亮标签与分词空格后的 `FtsResult.snippet`
 */
object WorkListItemMapper {

    // 匹配两个中文汉字（或常见全角标点与汉字）之间因 unicode61 分词插入的空格
    private val CJK_SPACE_REGEX = Regex("(?<=[\\u4E00-\\u9FFF])\\s+(?=[\\u4E00-\\u9FFF])")
    private val FTS_HIGHLIGHT_TAG_REGEX = Regex("</?b>", RegexOption.IGNORE_CASE)

    fun fromWork(
        work: WorksEntity,
        authorName: String? = null,
        dynastyName: String? = null,
        genre: Genre = Genre.POEM,
        excerptOverride: String? = null
    ): WorkListItem {
        return WorkListItem(
            id = work.id,
            title = work.title,
            author = authorName?.trim()?.takeIf { it.isNotEmpty() } ?: "佚名",
            dynasty = dynastyName?.trim() ?: "",
            genre = genre,
            excerpt = excerptOverride?.trim()?.takeIf { it.isNotEmpty() } ?: extractExcerpt(work.content)
        )
    }

    fun fromWorkWithAuthors(
        workWithAuthors: WorkWithAuthors,
        dynastyName: String? = null,
        genre: Genre = Genre.POEM,
        excerptOverride: String? = null
    ): WorkListItem {
        val joinedAuthor = workWithAuthors.authors
            .map { it.name.trim() }
            .filter { it.isNotEmpty() }
            .joinToString("、")
        return fromWork(
            work = workWithAuthors.work,
            authorName = joinedAuthor,
            dynastyName = dynastyName,
            genre = genre,
            excerptOverride = excerptOverride
        )
    }

    fun fromFtsResult(
        fts: FtsResult,
        dynastyName: String? = null,
        genre: Genre = Genre.POEM,
        excerptOverride: String? = null
    ): WorkListItem {
        val cleanTitle = normalizeFtsText(fts.title)
        val cleanAuthor = normalizeFtsText(fts.authorName).ifBlank { "佚名" }
        val cleanSnippet = excerptOverride?.trim()?.takeIf { it.isNotEmpty() }
            ?: normalizeFtsText(fts.snippet)

        return WorkListItem(
            id = fts.workId,
            title = cleanTitle,
            author = cleanAuthor,
            dynasty = dynastyName?.trim() ?: "",
            genre = genre,
            excerpt = cleanSnippet
        )
    }

    /**
     * 从作品完整正文中提炼首句非空摘要
     */
    fun extractExcerpt(content: String): String {
        return content.lines()
            .firstOrNull { it.isNotBlank() }
            ?.trim()
            ?: ""
    }

    /**
     * 清理 FTS5 snippet 高亮标签与 `works_fts` 为适配 `unicode61` 预插入的汉字间空格
     */
    fun normalizeFtsText(raw: String): String {
        if (raw.isBlank()) return ""
        val withoutTags = raw.replace(FTS_HIGHLIGHT_TAG_REGEX, "")
        return withoutTags.replace(CJK_SPACE_REGEX, "").trim()
    }
}
