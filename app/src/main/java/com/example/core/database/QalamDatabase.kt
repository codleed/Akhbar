package com.example.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.core.database.dao.EpaperDao
import com.example.core.database.dao.ReaderDao
import com.example.core.database.entity.AnnotationEntity
import com.example.core.database.entity.BookmarkEntity
import com.example.core.database.entity.DocumentStateEntity
import com.example.core.database.entity.EpaperEditionEntity
import com.example.core.database.entity.EpaperPageEntity
import com.example.core.database.entity.FormEntryEntity

@Database(
    entities = [
        EpaperEditionEntity::class,
        EpaperPageEntity::class,
        DocumentStateEntity::class,
        BookmarkEntity::class,
        AnnotationEntity::class,
        FormEntryEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class QalamDatabase : RoomDatabase() {
    abstract fun epaperDao(): EpaperDao
    abstract fun readerDao(): ReaderDao

    companion object {
        @Volatile
        private var INSTANCE: QalamDatabase? = null

        fun getInstance(context: Context): QalamDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    QalamDatabase::class.java,
                    "qalam_reader.db",
                ).fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
