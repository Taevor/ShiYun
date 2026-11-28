package com.shi.yun.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 作品核心表 (works) — v0.4.0
 *
 * 合并了原作品身份、版本与正文内容，直接存储标题、序言与正文。
 */
@Entity(
    tableName = "works",
    foreignKeys = [
        ForeignKey(
            entity = DynastyEntity::class,
            parentColumns = ["id"],
            childColumns = ["dynasty_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["title"], name = "idx_works_title"),
        Index(value = ["dynasty_id"], name = "idx_works_dynasty")
    ]
)
data class WorksEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "title")
    val title: String,

    @ColumnInfo(name = "foreword")
    val foreword: String? = null,

    @ColumnInfo(name = "content")
    val content: String,

    @ColumnInfo(name = "dynasty_id")
    val dynastyId: String? = null,

    @ColumnInfo(name = "status", defaultValue = "'NORMAL'")
    val status: String = "NORMAL",

    @ColumnInfo(name = "sort_order", defaultValue = "0")
    val sortOrder: Int = 0,

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long
)
