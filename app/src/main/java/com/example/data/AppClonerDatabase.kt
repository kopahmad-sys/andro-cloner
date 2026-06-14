package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [ClonedAppInstance::class, SavedCredential::class], version = 1, exportSchema = false)
abstract class AppClonerDatabase : RoomDatabase() {
    abstract fun clonerDao(): AppClonerDao

    companion object {
        @Volatile
        private var INSTANCE: AppClonerDatabase? = null

        fun getDatabase(context: Context): AppClonerDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppClonerDatabase::class.java,
                    "app_cloner_db"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
