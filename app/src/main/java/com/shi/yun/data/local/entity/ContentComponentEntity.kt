package com.shi.yun.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 作品附属内容组件表 (content_components) — v0.4.0
 *
 * 存储注释、译文、赏析、创作背景、名家评点等组件，直接外键关联 works(id)。
 */
@Entity(
    tableName = "content_components",
    foreignKeys = [
        ForeignKey(
            entity = WorksEntity::class,
            parentColumns = ["id"],
            childColumns = ["work_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["work_id", "component_type"], name = "idx_cc_work_type")
    ]
)
data class ContentComponentEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "work_id")
    val workId: String,

    @ColumnInfo(name = "component_type")
    val componentType: String,

    @ColumnInfo(name = "title")
    val title: String? = null,

    @ColumnInfo(name = "content")
    val content: String,

    @ColumnInfo(name = "sort_order", defaultValue = "0")
    val sortOrder: Int = 0
)
