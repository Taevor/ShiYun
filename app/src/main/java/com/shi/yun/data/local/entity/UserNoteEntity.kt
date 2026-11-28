package com.shi.yun.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 用户笔记表 (user_notes) — v0.4.0 独立用户库
 */
@Entity(
    tableName = "user_notes",
    indices = [
        Index(value = ["work_id"], name = "idx_un_work")
    ]
)
data class UserNoteEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "work_id")
    val workId: String,

    @ColumnInfo(name = "anchor_text")
    val anchorText: String? = null,

    @ColumnInfo(name = "note_content")
    val noteContent: String,

    @ColumnInfo(name = "created_at")
    val createdAt: Long,

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long
)
