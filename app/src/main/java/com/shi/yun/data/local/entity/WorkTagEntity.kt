package com.shi.yun.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

/**
 * 作品与标签多对多关联表 (work_tags) — v0.4.0
 */
@Entity(
    tableName = "work_tags",
    primaryKeys = ["work_id", "tag_id"],
    foreignKeys = [
        ForeignKey(
            entity = WorksEntity::class,
            parentColumns = ["id"],
            childColumns = ["work_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TagEntity::class,
            parentColumns = ["id"],
            childColumns = ["tag_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tag_id"], name = "idx_wt_tag")
    ]
)
data class WorkTagEntity(
    @ColumnInfo(name = "work_id")
    val workId: String,

    @ColumnInfo(name = "tag_id")
    val tagId: String
)
