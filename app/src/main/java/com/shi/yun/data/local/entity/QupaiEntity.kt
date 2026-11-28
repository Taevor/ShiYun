package com.shi.yun.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 曲牌字典表 (qupais) — v0.4.0
 */
@Entity(
    tableName = "qupais",
    indices = [
        Index(value = ["name"], name = "idx_qupais_name")
    ]
)
data class QupaiEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "name")
    val name: String,

    @ColumnInfo(name = "aliases")
    val aliases: String? = null,

    @ColumnInfo(name = "gongdiao")
    val gongdiao: String? = null,

    @ColumnInfo(name = "origin_desc")
    val originDesc: String? = null
)
