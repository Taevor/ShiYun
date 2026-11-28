package com.shi.yun.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 诗云 v0.4.0 普通全文检索表 (works_search)
 *
 * 用于替代 Android 原生 SQLite 不支持的 FTS5 虚表 `works_fts`，
 * 在数据库迁移 MIGRATION_2_3 与首次建库回调中聚合填充，支持普通 LIKE 检索。
 */
@Entity(tableName = "works_search")
data class WorksSearchEntity(
    @PrimaryKey
    @ColumnInfo(name = "work_id")
    val workId: String,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "author_name")
    val authorName: String,
    @ColumnInfo(name = "content")
    val content: String
)
