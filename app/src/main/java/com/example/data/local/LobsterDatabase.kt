package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ChatMessageEntity::class,
        MemoryFactEntity::class,
        BridgeConfigEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class LobsterDatabase : RoomDatabase() {
    abstract fun lobsterDao(): LobsterDao

    companion object {
        @Volatile
        private var INSTANCE: LobsterDatabase? = null

        fun getInstance(context: Context): LobsterDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LobsterDatabase::class.java,
                    "lobster_ai_local.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
