package com.shi.yun.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.shi.yun.data.local.entity.UserAnthologyEntity
import com.shi.yun.data.local.entity.UserAnthologyItemEntity
import com.shi.yun.data.local.entity.UserFavoriteEntity
import com.shi.yun.data.local.entity.UserNoteEntity

/**
 * 独立用户数据库数据访问对象 (UserDao) — v0.4.0 (对应 UserDataDatabase)
 */
@Dao
interface UserDao {

    // ==================== 1. 收藏 (user_favorites) ====================

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavorite(favorite: UserFavoriteEntity)

    @Delete
    suspend fun deleteFavorite(favorite: UserFavoriteEntity)

    @Query("SELECT EXISTS(SELECT 1 FROM user_favorites WHERE work_id = :workId)")
    suspend fun isFavorite(workId: String): Boolean

    @Query("SELECT * FROM user_favorites ORDER BY created_at DESC")
    suspend fun getAllFavorites(): List<UserFavoriteEntity>

    // ==================== 2. 笔记 (user_notes) ====================

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: UserNoteEntity)

    @Update
    suspend fun updateNote(note: UserNoteEntity)

    @Delete
    suspend fun deleteNote(note: UserNoteEntity)

    @Query("SELECT * FROM user_notes WHERE work_id = :workId ORDER BY updated_at DESC")
    suspend fun getNotesByWork(workId: String): List<UserNoteEntity>

    // ==================== 3. 自建诗单 (user_anthologies) ====================

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAnthology(anthology: UserAnthologyEntity)

    @Delete
    suspend fun deleteAnthology(anthology: UserAnthologyEntity)

    @Query("SELECT * FROM user_anthologies ORDER BY created_at DESC")
    suspend fun getAllAnthologies(): List<UserAnthologyEntity>

    // ==================== 4. 诗单条目 (user_anthology_items) ====================

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAnthologyItem(item: UserAnthologyItemEntity)

    @Delete
    suspend fun deleteAnthologyItem(item: UserAnthologyItemEntity)

    @Query("SELECT * FROM user_anthology_items WHERE anthology_id = :anthologyId ORDER BY sort_order ASC, added_at ASC")
    suspend fun getItemsByAnthology(anthologyId: String): List<UserAnthologyItemEntity>
}
