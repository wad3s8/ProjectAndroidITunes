package com.example.projectandroid.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [FavoriteEntity::class], version = 2, exportSchema = true)
abstract class FavoritesDatabase : RoomDatabase() {
    abstract fun favoritesDao(): FavoritesDao

    companion object {
        fun open(context: Context, name: String = "favorites.db"): FavoritesDatabase =
            Room.databaseBuilder(context, FavoritesDatabase::class.java, name)
                .addMigrations(FavoritesMigration)
                .build()
    }
}
