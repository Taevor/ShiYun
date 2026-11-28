package com.shi.yun.data.local.dao

import androidx.room.ColumnInfo

/**
 * FTS5 全文检索结果投影 (works_fts)
 */
data class FtsResult(
    @ColumnInfo(name = "work_id")
    val workId: String,

    @ColumnInfo(name = "title")
    val title: String,

    @ColumnInfo(name = "author_name")
    val authorName: String,

    @ColumnInfo(name = "snippet")
    val snippet: String
)
