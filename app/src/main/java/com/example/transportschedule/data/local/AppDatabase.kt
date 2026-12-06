package com.example.transportschedule.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        StopEntity::class, RouteEntity::class, RouteStopEntity::class,
        TripEntity::class, FavoriteEntity::class, UserEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun transportDao(): TransportDao
    abstract fun userDao(): UserDao
}
