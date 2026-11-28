package com.shi.yun.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 用户收藏表 (user_favorites) — v0.4.0 独立用户库
 */
@Entity(
    tableName = "user_favorites",
    indices = [
        Index(value = ["work_id"], unique = true, name = "idx_uf_work")
    ]
)
data class UserFavoriteEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "work_id")
    val workId: String,

    @ColumnInfo(name = "created_at")
    val createdAt: Long
)
