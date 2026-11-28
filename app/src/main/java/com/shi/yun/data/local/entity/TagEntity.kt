package com.shi.yun.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 专题标签字典表 (tags) — v0.4.0
 */
@Entity(
    tableName = "tags",
    indices = [
        Index(value = ["tag_category"], name = "idx_tags_category")
    ]
)
data class TagEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "tag_category")
    val tagCategory: String,

    @ColumnInfo(name = "name")
    val name: String,

    @ColumnInfo(name = "sort_order", defaultValue = "0")
    val sortOrder: Int = 0
)
