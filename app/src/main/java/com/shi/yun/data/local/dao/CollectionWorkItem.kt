package com.shi.yun.data.local.dao

import androidx.room.ColumnInfo
import androidx.room.Embedded
import com.shi.yun.data.local.entity.WorksEntity

/**
 * 选本收录作品条目投影（含分组名与条目排序）
 */
data class CollectionWorkItem(
    @Embedded
    val work: WorksEntity,

    @ColumnInfo(name = "section_name")
    val sectionName: String?,

    @ColumnInfo(name = "item_order")
    val itemOrder: Int
)
