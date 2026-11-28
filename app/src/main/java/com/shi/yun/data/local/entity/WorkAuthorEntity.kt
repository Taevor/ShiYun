package com.shi.yun.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

/**
 * 作品与作者多对多关联表 (work_authors) — v0.4.0
 */
@Entity(
    tableName = "work_authors",
    primaryKeys = ["work_id", "author_id"],
    foreignKeys = [
        ForeignKey(
            entity = WorksEntity::class,
            parentColumns = ["id"],
            childColumns = ["work_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = AuthorEntity::class,
            parentColumns = ["id"],
            childColumns = ["author_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["author_id"], name = "idx_wa_author")
    ]
)
data class WorkAuthorEntity(
    @ColumnInfo(name = "work_id")
    val workId: String,

    @ColumnInfo(name = "author_id")
    val authorId: String,

    @ColumnInfo(name = "role", defaultValue = "'AUTHOR'")
    val role: String = "AUTHOR",

    @ColumnInfo(name = "sort_order", defaultValue = "1")
    val sortOrder: Int = 1
)
