package com.example.auth

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
  entities = [UserEntity::class, SessionEntity::class],
  version = 1,
  exportSchema = false,
)
abstract class AuthDatabase : RoomDatabase() {
  abstract fun authDao(): AuthDao

  companion object {
    @Volatile private var instance: AuthDatabase? = null

    fun getInstance(context: Context): AuthDatabase =
      instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
                context.applicationContext,
                AuthDatabase::class.java,
                "tannu_auth.db",
              )
              .build()
              .also { instance = it }
        }
  }
}
