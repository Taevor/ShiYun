package com.shi.yun.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

/**
 * 作品与体裁多对多关联表 (work_genres) — v0.4.0
 */
@Entity(
    tableName = "work_genres",
    primaryKeys = ["work_id", "genre_id"],
    foreignKeys = [
        ForeignKey(
            entity = WorksEntity::class,
            parentColumns = ["id"],
            childColumns = ["work_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = GenreEntity::class,
            parentColumns = ["id"],
            childColumns = ["genre_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["genre_id"], name = "idx_wg_genre")
    ]
)
data class WorkGenreEntity(
    @ColumnInfo(name = "work_id")
    val workId: String,

    @ColumnInfo(name = "genre_id")
    val genreId: String
)
