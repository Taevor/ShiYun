package com.shi.yun.data.model

/**
 * 典籍目录树节点领域模型
 */
data class ClassicNodeItem(
    val id: String,
    val parentId: String? = null,
    val nodeType: String = "SECTION",
    val title: String,
    val sortOrder: Int = 0,
    val workId: String? = null,
    val hasAnnotation: Boolean = false,
    val hasTranslation: Boolean = false,
    val children: List<ClassicNodeItem> = emptyList(),
) {
    val isGroup: Boolean
        get() = children.isNotEmpty() ||
            nodeType.equals("CHAPTER", ignoreCase = true) ||
            nodeType.equals("VOLUME", ignoreCase = true)

    fun auxBadgeLabel(): String? = when {
        hasAnnotation && hasTranslation -> "含注释/译文"
        hasAnnotation -> "含注释"
        hasTranslation -> "含译文"
        else -> null
    }
}
