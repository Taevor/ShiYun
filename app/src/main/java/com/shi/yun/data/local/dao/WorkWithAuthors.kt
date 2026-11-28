package com.shi.yun.data.local.dao

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Junction
import androidx.room.Relation
import com.shi.yun.data.local.entity.AuthorEntity
import com.shi.yun.data.local.entity.WorkAuthorEntity
import com.shi.yun.data.local.entity.WorksEntity

/**
 * 作品关联作者详情投影（含 work_authors 中的角色与排序）
 */
data class WorkAuthorInfo(
    @Embedded
    val author: AuthorEntity,

    @ColumnInfo(name = "role")
    val role: String,

    @ColumnInfo(name = "sort_order")
    val sortOrder: Int
)

/**
 * 作品及其关联作者集合 (Room @Relation 组合 POJO)
 */
data class WorkWithAuthors(
    @Embedded
    val work: WorksEntity,

    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(
            value = WorkAuthorEntity::class,
            parentColumn = "work_id",
            entityColumn = "author_id"
        )
    )
    val authors: List<AuthorEntity>
)
