package com.example.linkloom.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [ItemEntity::class, TagEntity::class, ItemTagCrossRef::class],
    version = 1,
    exportSchema = false,
)
abstract class LinkLoomDatabase : RoomDatabase() {

    abstract fun itemDao(): ItemDao

    abstract fun tagDao(): TagDao

    companion object {
        @Volatile
        private var instance: LinkLoomDatabase? = null

        fun get(context: Context): LinkLoomDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    LinkLoomDatabase::class.java,
                    "linkloom.db",
                ).build().also { instance = it }
            }
    }
}
