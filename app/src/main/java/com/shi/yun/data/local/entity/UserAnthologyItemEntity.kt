package com.shi.yun.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 用户自建选集条目表 (user_anthology_items) — v0.4.0 独立用户库
 */
@Entity(
    tableName = "user_anthology_items",
    foreignKeys = [
        ForeignKey(
            entity = UserAnthologyEntity::class,
            parentColumns = ["id"],
            childColumns = ["anthology_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["anthology_id", "work_id"], unique = true, name = "idx_uai_anthology_work"),
        Index(value = ["anthology_id", "sort_order"], name = "idx_uai_order")
    ]
)
data class UserAnthologyItemEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "anthology_id")
    val anthologyId: String,

    @ColumnInfo(name = "work_id")
    val workId: String,

    @ColumnInfo(name = "sort_order", defaultValue = "0")
    val sortOrder: Int = 0,

    @ColumnInfo(name = "added_at")
    val addedAt: Long
)
