package com.shi.yun.data.dictionary

import com.shi.yun.data.model.DictionaryEntry
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.util.regex.Pattern

/**
 * 百度汉语 HTML 解析器
 *
 * 专门解析百度汉语返回的单字、普通词语和成语的释义页面，
 * 提取拼音、部首、笔画及详细释义列表，自动过滤广告、推荐、诗词列表及脚本。
 */
object BaiduHanyuParser {

    private val PINYIN_BRACKET_PATTERN = Pattern.compile("\\[\\s*([^]]+)\\s*\\]")

    /**
     * 解析百度汉语网页 HTML
     *
     * @param keyword 原始查询关键词
     * @param html 网页 HTML 文本
     * @return 解析成功的 [DictionaryEntry]，若无有效释义则返回 null
     */
    fun parse(keyword: String, html: String): DictionaryEntry? {
        if (html.isBlank()) return null

        val doc: Document = Jsoup.parse(html)

        // 优先提取 #content-panel 核心区域
        val contentPanel = doc.selectFirst("#content-panel") ?: doc

        var pinyin: String? = null
        val definitions = mutableListOf<String>()

        // 场景 1: 成语 / 词语专用页面结构 (含 #basicmean-wrapper，例如 "海阔天空")
        val basicmean = contentPanel.selectFirst("#basicmean-wrapper")
        if (basicmean != null) {
            // 提取拼音
            val pinyinFont = doc.selectFirst("#term-header #pinyin .pinyin-font, #word-header #pinyin .pinyin-font, #pinyin .pinyin-font")
            if (pinyinFont != null && pinyinFont.text().isNotBlank()) {
                pinyin = pinyinFont.text().trim()
            } else {
                val pinyinHeader = doc.selectFirst("#term-header, #word-header, #pinyin, dt.pinyin")
                val pinyinText = pinyinHeader?.text() ?: basicmean.text()
                val matcher = PINYIN_BRACKET_PATTERN.matcher(pinyinText)
                if (matcher.find()) {
                    pinyin = matcher.group(1)?.trim()
                }
            }

            // 清理无关按钮与干扰元素
            basicmean.select("h1, .more-button, .disactive, script, style, .seg, .download-wrapper").remove()

            // 提取各释义段落 (dd, p, dl)
            val pElements = basicmean.select("p, dd")
            for (p in pElements) {
                var text = p.text().trim()
                // 移除行首可能残留的拼音标注 [ ... ]
                text = text.replaceFirst("^\\[\\s*[^]]+\\s*\\]".toRegex(), "").trim()
                if (text.isNotBlank() &&
                    text != "基本释义" &&
                    text != "详细释义" &&
                    text != "︾查看更多" &&
                    text != "︽收起更多" &&
                    !definitions.contains(text)
                ) {
                    definitions.add(text)
                }
            }
        }

        // 场景 2: 单字 / 词语诗词整合页面结构 (含 .poem-list-item 或 .poem-detail-item，例如 "山", "月", "明月", "春风")
        if (definitions.isEmpty()) {
            val firstItem = contentPanel.selectFirst(".poem-list-item, .poem-detail-item")
            if (firstItem != null) {
                // 提取拼音
                val itemText = firstItem.text()
                val matcher = PINYIN_BRACKET_PATTERN.matcher(itemText)
                if (matcher.find()) {
                    pinyin = matcher.group(1)?.trim()
                }

                // 提取正文释义
                val bodyElement = firstItem.selectFirst(".poem-list-item-body")
                val bodyText = bodyElement?.text()?.trim()
                if (!bodyText.isNullOrBlank()) {
                    definitions.add(bodyText)
                }
            }
        }

        // 场景 3: 兜底通用解析 (常规释义容器 .means 或 .tab-content)
        if (definitions.isEmpty()) {
            val means = contentPanel.selectFirst(".means, .tab-content")
            if (means != null) {
                means.select("script, style, .more-button, .disactive").remove()
                for (el in means.select("p, dd")) {
                    val t = el.text().trim().replaceFirst("^\\[\\s*[^]]+\\s*\\]".toRegex(), "").trim()
                    if (t.isNotBlank() && !definitions.contains(t)) {
                        definitions.add(t)
                    }
                }
            }
        }

        // 格式化并清理释义文本
        val cleanedDefinitions = mutableListOf<String>()
        for (def in definitions) {
            // 支持换行段落拆分
            val lines = def.split("\n")
                .map { it.replace("\\s+".toRegex(), " ").trim() }
                .filter { it.isNotBlank() }
            for (line in lines) {
                if (line.isNotBlank() && !cleanedDefinitions.contains(line)) {
                    cleanedDefinitions.add(line)
                }
            }
        }

        // 如果最终未提取到任何释义内容，返回 null
        if (cleanedDefinitions.isEmpty()) {
            return null
        }

        // 清理拼音中的特殊格式 (如去掉内部多余字词名)
        val cleanPinyin = pinyin?.let { raw ->
            val matcher = PINYIN_BRACKET_PATTERN.matcher(raw)
            if (matcher.find()) {
                matcher.group(1)?.trim()
            } else {
                raw.replace("[\\[\\]]".toRegex(), "").trim()
            }
        }?.takeIf { it.isNotBlank() }

        return DictionaryEntry(
            keyword = keyword,
            pinyin = cleanPinyin,
            definitions = cleanedDefinitions,
            sourceAttribution = "百度汉语",
        )
    }
}
