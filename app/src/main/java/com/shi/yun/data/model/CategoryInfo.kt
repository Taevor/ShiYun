package com.shi.yun.data.model

/**
 * 历史时代基础信息模型
 */
data class EraInfo(
    val id: String,
    val name: String,
)

/**
 * 体裁分类基础信息模型
 */
data class GenreInfo(
    val id: String,
    val name: String,
)

/**
 * 典籍基础信息模型
 */
data class ClassicBookInfo(
    val id: String,
    val name: String,
    val sikuCategory: String? = null,
    val authorName: String? = null,
    val intro: String? = null,
)
