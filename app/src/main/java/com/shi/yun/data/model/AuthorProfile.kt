package com.shi.yun.data.model

/**
 * 作者档案领域模型
 */
data class AuthorProfile(
    val id: String,
    val name: String,
    val dynastyName: String = "",
    val eraId: String? = null,
    val dynastyId: String? = null,
    val birthYear: Int? = null,
    val deathYear: Int? = null,
    val zi: String? = null,
    val hao: String? = null,
    val birthplace: String? = null,
    val intro: String? = null,
    val biography: String? = null,
    val workCount: Int = 0,
) {
    /**
     * 格式化生卒年份，如 "701—762"、"前340—前278"、"1037—？"
     */
    fun formatLifeYears(): String? {
        if (birthYear == null && deathYear == null) return null
        val birth = birthYear?.let(::formatYear) ?: "？"
        val death = deathYear?.let(::formatYear) ?: "？"
        return "$birth—$death"
    }

    /**
     * 顶部次级信息汇总（朝代、生卒年、字、号，有则显示无则隐藏）
     */
    fun formatSubtitleItems(): List<String> {
        val items = mutableListOf<String>()
        dynastyName.trim().takeIf { it.isNotEmpty() }?.let { items.add(it) }
        formatLifeYears()?.let { items.add(it) }
        zi?.trim()?.takeIf { it.isNotEmpty() }?.let { items.add("字$it") }
        hao?.trim()?.takeIf { it.isNotEmpty() }?.let { items.add("号$it") }
        return items
    }

    /**
     * 优先返回 biography，若为空则回退 intro，并清理末尾杂散标记
     */
    fun resolveDisplayBiography(): String? {
        val raw = biography?.trim()?.takeIf { it.isNotEmpty() }
            ?: intro?.trim()?.takeIf { it.isNotEmpty() }
            ?: return null
        return raw
            .replace("\r\n", "\n")
            .removeSuffix("▲")
            .trim()
            .takeIf { it.isNotEmpty() }
    }

    private fun formatYear(year: Int): String {
        return if (year < 0) "前${-year}" else year.toString()
    }
}

/**
 * 词牌基础信息模型
 */
data class CipaiInfo(
    val id: String,
    val name: String,
)
