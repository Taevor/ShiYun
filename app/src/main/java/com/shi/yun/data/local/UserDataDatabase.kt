package com.shi.yun.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.shi.yun.data.local.dao.UserDao
import com.shi.yun.data.local.entity.UserAnthologyEntity
import com.shi.yun.data.local.entity.UserAnthologyItemEntity
import com.shi.yun.data.local.entity.UserFavoriteEntity
import com.shi.yun.data.local.entity.UserNoteEntity

/**
 * 诗云 v0.4.0 独立用户数据库 (UserDataDatabase)
 *
 * 与只读内容库 shiyun.db 物理隔离，持久化存储用户收藏、笔记与自建选集 (user_data.db)。
 */
@Database(
    entities = [
        UserFavoriteEntity::class,
        UserNoteEntity::class,
        UserAnthologyEntity::class,
        UserAnthologyItemEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class UserDataDatabase : RoomDatabase() {

    abstract fun userDao(): UserDao

    companion object {
        const val DATABASE_NAME = "user_data.db"

        private val DB_CALLBACK = object : RoomDatabase.Callback() {
            override fun onOpen(db: SupportSQLiteDatabase) {
                super.onOpen(db)
                db.execSQL("PRAGMA foreign_keys = ON;")
            }

            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                db.execSQL("PRAGMA foreign_keys = ON;")
            }
        }

        @Volatile
        private var INSTANCE: UserDataDatabase? = null

        fun getInstance(context: Context): UserDataDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    UserDataDatabase::class.java,
                    DATABASE_NAME
                )
                    .addCallback(DB_CALLBACK)
                    .build().also { INSTANCE = it }
            }
        }
    }
}
