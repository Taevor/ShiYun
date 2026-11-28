package com.shi.yun.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 名句表 (quotes) — v0.4.0
 */
@Entity(
    tableName = "quotes",
    foreignKeys = [
        ForeignKey(
            entity = WorksEntity::class,
            parentColumns = ["id"],
            childColumns = ["work_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["work_id"], name = "idx_quotes_work")
    ]
)
data class QuoteEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "work_id")
    val workId: String? = null,

    @ColumnInfo(name = "quote_text")
    val quoteText: String,

    @ColumnInfo(name = "author_name")
    val authorName: String,

    @ColumnInfo(name = "work_title")
    val workTitle: String,

    @ColumnInfo(name = "dynasty_name")
    val dynastyName: String? = null,

    @ColumnInfo(name = "sort_order", defaultValue = "0")
    val sortOrder: Int = 0
)
