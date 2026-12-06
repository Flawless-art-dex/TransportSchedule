package com.example.transportschedule.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "stops")
data class StopEntity(
    @PrimaryKey val id: Int,
    val name: String,
    val district: String
)

@Entity(tableName = "routes")
data class RouteEntity(
    @PrimaryKey val id: Int,
    val number: String,
    val type: String,
    val name: String
)

@Entity(tableName = "route_stops", primaryKeys = ["routeId", "position"])
data class RouteStopEntity(
    val routeId: Int,
    val position: Int,
    val stopId: Int
)

@Entity(tableName = "trips", indices = [Index("stopId")])
data class TripEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val routeId: Int,
    val stopId: Int,
    val minutes: Int,
    /** Битовая маска дней недели: бит 0 — понедельник ... бит 6 — воскресенье. */
    val days: Int = 127
)

@Entity(tableName = "favorites", primaryKeys = ["userId", "type", "targetId"])
data class FavoriteEntity(
    val userId: Long,
    val type: String,
    val targetId: Int
)

@Entity(tableName = "users", indices = [Index(value = ["email"], unique = true)])
data class UserEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val email: String,
    val name: String,
    val salt: String,
    val passwordHash: String
)

/** Рейс на остановке вместе с данными маршрута (результат JOIN). */
data class StopTrip(
    val routeId: Int,
    val number: String,
    val type: String,
    val routeName: String,
    val minutes: Int,
    val days: Int = 127
)
