package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
  entities = [ConversationEntity::class, MessageEntity::class, NoteEntity::class],
  version = 1,
  exportSchema = false,
)
abstract class VyroxDatabase : RoomDatabase() {
  abstract fun vyroxDao(): VyroxDao

  companion object {
    @Volatile
    private var INSTANCE: VyroxDatabase? = null

    fun getInstance(context: Context): VyroxDatabase {
      return INSTANCE ?: synchronized(this) {
        INSTANCE ?: Room.databaseBuilder(
          context.applicationContext,
          VyroxDatabase::class.java,
          "vyrox_ai.db",
        ).fallbackToDestructiveMigration(dropAllTables = false)
          .build()
          .also { INSTANCE = it }
      }
    }
  }
}
