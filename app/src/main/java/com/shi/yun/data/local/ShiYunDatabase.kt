package com.shi.yun.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.shi.yun.data.local.dao.AuthorDao
import com.shi.yun.data.local.dao.CategoryDao
import com.shi.yun.data.local.dao.ClassicDao
import com.shi.yun.data.local.dao.CollectionDao
import com.shi.yun.data.local.dao.QuoteDao
import com.shi.yun.data.local.dao.SearchDao
import com.shi.yun.data.local.dao.WorkDao
import com.shi.yun.data.local.entity.AppMetadataEntity
import com.shi.yun.data.local.entity.AuthorAliasEntity
import com.shi.yun.data.local.entity.AuthorEntity
import com.shi.yun.data.local.entity.CipaiEntity
import com.shi.yun.data.local.entity.ClassicEntity
import com.shi.yun.data.local.entity.ClassicNodeEntity
import com.shi.yun.data.local.entity.ClassicNodeWorkEntity
import com.shi.yun.data.local.entity.CollectionEntity
import com.shi.yun.data.local.entity.CollectionWorkEntity
import com.shi.yun.data.local.entity.ContentComponentEntity
import com.shi.yun.data.local.entity.DynastyEntity
import com.shi.yun.data.local.entity.EraEntity
import com.shi.yun.data.local.entity.GenreEntity
import com.shi.yun.data.local.entity.QupaiEntity
import com.shi.yun.data.local.entity.QuoteEntity
import com.shi.yun.data.local.entity.TagEntity
import com.shi.yun.data.local.entity.WorkAuthorEntity
import com.shi.yun.data.local.entity.WorkCipaiEntity
import com.shi.yun.data.local.entity.WorkGenreEntity
import com.shi.yun.data.local.entity.WorkQupaiEntity
import com.shi.yun.data.local.entity.WorkTagEntity
import com.shi.yun.data.local.entity.WorksEntity
import com.shi.yun.data.local.entity.WorksSearchEntity

/**
 * 诗云只读内容数据库 (ShiYunDatabase)
 *
 * 包含 23 张普通业务表 Entity（含普通检索表 works_search；旧 works_fts 虚表保留于库文件但不再查询）。
 */
@Database(
    entities = [
        // 1. 作品与作者 (5)
        WorksEntity::class,
        ContentComponentEntity::class,
        AuthorEntity::class,
        AuthorAliasEntity::class,
        WorkAuthorEntity::class,

        // 2. 体裁与历史 (5)
        EraEntity::class,
        DynastyEntity::class,
        GenreEntity::class,
        CipaiEntity::class,
        QupaiEntity::class,

        // 3. 分类关联 (3)
        WorkGenreEntity::class,
        WorkCipaiEntity::class,
        WorkQupaiEntity::class,

        // 4. 标签与名句 (3)
        TagEntity::class,
        WorkTagEntity::class,
        QuoteEntity::class,

        // 5. 选本与典籍 (5)
        CollectionEntity::class,
        CollectionWorkEntity::class,
        ClassicEntity::class,
        ClassicNodeEntity::class,
        ClassicNodeWorkEntity::class,

        // 6. 元数据 (1)
        AppMetadataEntity::class,

        // 7. 普通检索表 (1)
        WorksSearchEntity::class
    ],
    version = 3,
    exportSchema = true
)
abstract class ShiYunDatabase : RoomDatabase() {

    abstract fun workDao(): WorkDao
    abstract fun authorDao(): AuthorDao
    abstract fun categoryDao(): CategoryDao
    abstract fun searchDao(): SearchDao
    abstract fun quoteDao(): QuoteDao
    abstract fun collectionDao(): CollectionDao
    abstract fun classicDao(): ClassicDao

    companion object {
        const val DATABASE_NAME = "shiyun.db"

        private const val SQL_CREATE_WORKS_SEARCH = """
            CREATE TABLE IF NOT EXISTS `works_search` (
                `work_id` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `author_name` TEXT NOT NULL,
                `content` TEXT NOT NULL,
                PRIMARY KEY(`work_id`)
            )
        """

        private const val SQL_POPULATE_WORKS_SEARCH = """
            INSERT OR REPLACE INTO `works_search` (`work_id`, `title`, `author_name`, `content`)
            SELECT w.id, w.title, COALESCE(GROUP_CONCAT(a.name, '、'), ''), w.content
            FROM works w
            LEFT JOIN work_authors wa ON wa.work_id = w.id
            LEFT JOIN authors a ON a.id = wa.author_id
            GROUP BY w.id
        """

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(SQL_CREATE_WORKS_SEARCH)
                db.execSQL(SQL_POPULATE_WORKS_SEARCH)
            }
        }

        private val DB_CALLBACK = object : RoomDatabase.Callback() {
            override fun onOpen(db: SupportSQLiteDatabase) {
                super.onOpen(db)
                db.execSQL("PRAGMA foreign_keys = ON;")
            }

            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                db.execSQL("PRAGMA foreign_keys = ON;")
                // 预置库 user_version 为 0 时首次安装走 onCreate 而非 MIGRATION_2_3，此处同步填充 works_search
                db.execSQL(SQL_CREATE_WORKS_SEARCH)
                db.execSQL(SQL_POPULATE_WORKS_SEARCH)
            }
        }

        @Volatile
        private var INSTANCE: ShiYunDatabase? = null

        fun getInstance(context: Context): ShiYunDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ShiYunDatabase::class.java,
                    DATABASE_NAME
                )
                    .createFromAsset("database/shiyun.db")
                    .addMigrations(MIGRATION_2_3)
                    .addCallback(DB_CALLBACK)
                    .build().also { INSTANCE = it }
            }
        }
    }
}
