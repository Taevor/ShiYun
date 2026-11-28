package com.shi.yun.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 词牌字典表 (cipais) — v0.4.0
 */
@Entity(
    tableName = "cipais",
    indices = [
        Index(value = ["name"], name = "idx_cipais_name")
    ]
)
data class CipaiEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "name")
    val name: String,

    @ColumnInfo(name = "aliases")
    val aliases: String? = null,

    @ColumnInfo(name = "origin_desc")
    val originDesc: String? = null,

    @ColumnInfo(name = "word_count")
    val wordCount: Int? = null
)
