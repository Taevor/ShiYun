package com.shi.yun.data.model

/**
 * 在线字典查询条目实体
 *
 * @param keyword 查询关键词
 * @param pinyin 拼音标注（如 "shān", "hǎi kuò tiān kōng"）
 * @param radical 部首（单字适用，若有）
 * @param strokeCount 笔画数（单字适用，若有）
 * @param definitions 释义段落列表
 * @param sourceAttribution 来源标注，默认 "百度汉语"
 */
data class DictionaryEntry(
    val keyword: String,
    val pinyin: String? = null,
    val radical: String? = null,
    val strokeCount: String? = null,
    val definitions: List<String> = emptyList(),
    val sourceAttribution: String = "百度汉语",
)

/**
 * 字典 UI 状态
 */
sealed interface DictionaryUiState {
    data object Idle : DictionaryUiState
    data class Loading(val keyword: String) : DictionaryUiState
    data class Success(val entry: DictionaryEntry) : DictionaryUiState
    data class Error(val keyword: String, val message: String, val canRetry: Boolean = true) : DictionaryUiState
}
