package com.shi.yun.data.local.mapper

import com.shi.yun.data.local.entity.ContentComponentEntity
import com.shi.yun.data.model.AnnotationItem
import com.shi.yun.data.model.AuxiliaryContent
import com.shi.yun.data.model.LicenseType
import com.shi.yun.data.model.SourceInfo
import org.json.JSONArray

/**
 * 诗云 v0.4.0 辅助内容映射器
 *
 * 将 [ContentComponentEntity] 列表按 `componentType`（TRANSLATION / ANNOTATION / APPRECIATION / BACKGROUND）
 * 分组映射为领域模型 [AuxiliaryContent]。
 *
 * 字段对照与缺省说明：
 * - `AuxiliaryContent.translation` ← `content_components(type="TRANSLATION").content`
 * - `AuxiliaryContent.annotations` ← `content_components(type="ANNOTATION").content`（兼容 JSON 数组与行文本格式）
 * - `AuxiliaryContent.appreciation` ← `content_components(type="APPRECIATION").content`
 * - `AuxiliaryContent.background` ← `content_components(type="BACKGROUND").content`
 * - `translationSource` / `annotationSource` / `appreciationSource` / `backgroundSource`：
 *   v0.4.0 已移除 `content_attributions` 与 `external_source_links` 表；由于 [AuxiliaryContent] 要求
 *   正文非空时来源不可为 null，此处统一以 `component.title`（缺省用默认底本名）构建默认 [SourceInfo]。
 */
object AuxiliaryContentMapper {

    private const val TYPE_TRANSLATION = "TRANSLATION"
    private const val TYPE_ANNOTATION = "ANNOTATION"
    private const val TYPE_APPRECIATION = "APPRECIATION"
    private const val TYPE_BACKGROUND = "BACKGROUND"

    fun toDomain(components: List<ContentComponentEntity>): AuxiliaryContent? {
        if (components.isEmpty()) return null

        val sorted = components.sortedBy { it.sortOrder }

        val translationComponents = sorted.filter {
            it.componentType.equals(TYPE_TRANSLATION, ignoreCase = true) && it.content.isNotBlank()
        }
        val annotationComponents = sorted.filter {
            it.componentType.equals(TYPE_ANNOTATION, ignoreCase = true) && it.content.isNotBlank()
        }
        val appreciationComponents = sorted.filter {
            it.componentType.equals(TYPE_APPRECIATION, ignoreCase = true) && it.content.isNotBlank()
        }
        val backgroundComponents = sorted.filter {
            it.componentType.equals(TYPE_BACKGROUND, ignoreCase = true) && it.content.isNotBlank()
        }

        val translationText = translationComponents
            .map { it.content.trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n\n")
            .takeIf { it.isNotEmpty() }
        val translationSource = if (translationText != null) {
            defaultSourceInfo(
                title = translationComponents.firstOrNull()?.title,
                defaultName = "译文底本",
                defaultNote = "诗云 v0.4.0 收录译文"
            )
        } else null

        val annotationsList = parseAnnotationComponents(annotationComponents)
        val annotationSource = if (!annotationsList.isNullOrEmpty()) {
            defaultSourceInfo(
                title = annotationComponents.firstOrNull()?.title,
                defaultName = "注释底本",
                defaultNote = "诗云 v0.4.0 收录注释"
            )
        } else null

        val backgroundText = backgroundComponents
            .map { it.content.trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n\n")
            .takeIf { it.isNotEmpty() }
        val backgroundSource = if (backgroundText != null) {
            defaultSourceInfo(
                title = backgroundComponents.firstOrNull()?.title,
                defaultName = "创作背景资料",
                defaultNote = "诗云 v0.4.0 收录创作背景"
            )
        } else null

        val appreciationText = appreciationComponents
            .mapNotNull { cleanAppreciationPayload(it.content) }
            .joinToString("\n\n")
            .takeIf { it.isNotEmpty() }
        val appreciationSource = if (appreciationText != null) {
            defaultSourceInfo(
                title = appreciationComponents.firstOrNull()?.title,
                defaultName = "文学赏析资料",
                defaultNote = "诗云 v0.4.0 收录文学赏析"
            )
        } else null

        if (translationText == null &&
            annotationsList.isNullOrEmpty() &&
            backgroundText == null &&
            appreciationText == null
        ) {
            return null
        }

        return AuxiliaryContent(
            translation = translationText,
            translationSource = translationSource,
            annotations = annotationsList,
            annotationSource = annotationSource,
            appreciation = appreciationText,
            appreciationSource = appreciationSource,
            background = backgroundText,
            backgroundSource = backgroundSource
        )
    }

    private fun defaultSourceInfo(
        title: String?,
        defaultName: String,
        defaultNote: String
    ): SourceInfo {
        val sourceName = title?.trim()?.takeIf { it.isNotEmpty() } ?: defaultName
        return SourceInfo(
            sourceName = sourceName,
            licenseType = LicenseType.UNKNOWN,
            referenceUrl = null,
            licenseNote = defaultNote
        )
    }

    private fun parseAnnotationComponents(
        components: List<ContentComponentEntity>
    ): List<AnnotationItem>? {
        if (components.isEmpty()) return null
        val allItems = mutableListOf<AnnotationItem>()
        for (component in components) {
            val parsed = parseAnnotations(component.content) ?: continue
            for (item in parsed) {
                allItems.add(item.copy(index = allItems.size + 1))
            }
        }
        return allItems.takeIf { it.isNotEmpty() }
    }

    /**
     * 解析注释文本，兼容 JSON 数组格式与纯文本逐行格式
     */
    fun parseAnnotations(payload: String): List<AnnotationItem>? {
        val trimmed = payload.trim()
        if (trimmed.isEmpty()) return null

        if (trimmed.startsWith("[") && trimmed.endsWith("]")) {
            try {
                val array = JSONArray(trimmed)
                val list = mutableListOf<AnnotationItem>()
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val quote = obj.optString("quote", "").trim()
                    val note = obj.optString("note", "").trim()
                    if (quote.isNotEmpty() && note.isNotEmpty()) {
                        val index = obj.optInt("index", i + 1)
                        val phonetic = obj.optString("phonetic", "")
                            .trim()
                            .takeIf { it.isNotEmpty() && it != "null" }
                        val targetLine = if (obj.has("targetLine") && !obj.isNull("targetLine")) {
                            obj.getInt("targetLine")
                        } else null
                        list.add(AnnotationItem(index, quote, note, phonetic, targetLine))
                    }
                }
                if (list.isNotEmpty()) return list
            } catch (_: Exception) {
                // 回退至纯文本按行解析
            }
        }

        val lines = trimmed.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return null

        val list = mutableListOf<AnnotationItem>()
        for (line in lines) {
            val colonIdx = line.indexOfAny(charArrayOf(':', '：'))
            if (colonIdx in 1 until line.length - 1) {
                val rawQuote = line.substring(0, colonIdx).trim()
                val rawNote = line.substring(colonIdx + 1).trim()
                val cleanQuote = rawQuote.replace(Regex("^\\[?\\d+[] .\\s、]+"), "").trim()
                val effectiveQuote = cleanQuote.ifEmpty { rawQuote }
                if (effectiveQuote.isNotEmpty() && rawNote.isNotEmpty()) {
                    list.add(AnnotationItem(index = list.size + 1, quote = effectiveQuote, note = rawNote))
                }
            } else {
                val quote = line.take(10).trim()
                if (quote.isNotEmpty()) {
                    list.add(AnnotationItem(index = list.size + 1, quote = quote, note = line))
                }
            }
        }
        return list.takeIf { it.isNotEmpty() }
    }

    /**
     * 清理赏析文本中的残留元数据与旧版 JSON 数组包装
     */
    fun cleanAppreciationPayload(rawPayload: String?): String? {
        if (rawPayload.isNullOrBlank()) return null
        val trimmed = rawPayload.trim()

        if (trimmed.startsWith("[") && trimmed.endsWith("]")) {
            try {
                val jsonArray = JSONArray(trimmed)
                val articles = mutableListOf<String>()
                val seenContents = mutableSetOf<String>()

                for (i in 0 until jsonArray.length()) {
                    val item = jsonArray.optJSONObject(i) ?: continue
                    val content = item.optString("shortContent")
                        .ifBlank { item.optString("content") }
                        .trim()
                    if (content.isBlank() || !seenContents.add(content)) continue

                    val bookTitle = item.optString("bookTitle").trim()
                    val authorsArr = item.optJSONArray("authors")
                    val authorList = mutableListOf<String>()
                    if (authorsArr != null) {
                        for (j in 0 until authorsArr.length()) {
                            val a = authorsArr.optString(j).trim()
                            if (a.isNotEmpty()) authorList.add(a)
                        }
                    }
                    val authorStr = when {
                        authorList.isEmpty() -> ""
                        authorList.all { it.length == 1 } -> authorList.joinToString("")
                        else -> authorList.joinToString("、")
                    }

                    val header = when {
                        bookTitle.isNotEmpty() && authorStr.isNotEmpty() -> "【赏析】（选自《$bookTitle》· $authorStr）"
                        bookTitle.isNotEmpty() -> "【赏析】（选自《$bookTitle》）"
                        authorStr.isNotEmpty() -> "【赏析】（文 / $authorStr）"
                        else -> ""
                    }
                    articles.add(if (header.isNotEmpty()) "$header\n$content" else content)
                }

                if (articles.isNotEmpty()) {
                    return articles.joinToString("\n\n")
                }
            } catch (_: Exception) {
                // 回退至文本行清理
            }
        }

        val cleanedLines = trimmed.split("\n").filterNot { line ->
            val l = line.trim()
            (l.contains("bookId", ignoreCase = true) ||
                l.contains("articleId", ignoreCase = true) ||
                l.contains("aiticleId", ignoreCase = true) ||
                l.contains("book_id", ignoreCase = true) ||
                l.contains("article_id", ignoreCase = true)) &&
                (l.contains(":") || l.contains("：") || l.contains("\""))
        }

        return cleanedLines.joinToString("\n").trim().takeIf { it.isNotEmpty() }
    }
}
