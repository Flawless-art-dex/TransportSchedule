package com.example.transportschedule.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TransportDao {
    @Query(
        "SELECT * FROM stops s WHERE s.name LIKE '%' || :q || '%' " +
            "AND EXISTS (SELECT 1 FROM trips t WHERE t.stopId = s.id AND (t.days & :mask) != 0) ORDER BY s.name"
    )
    fun searchStops(q: String, mask: Int): Flow<List<StopEntity>>

    @Query(
        "SELECT * FROM routes r WHERE (r.number LIKE '%' || :q || '%' OR r.name LIKE '%' || :q || '%') " +
            "AND EXISTS (SELECT 1 FROM trips t WHERE t.routeId = r.id AND (t.days & :mask) != 0) ORDER BY r.number"
    )
    fun searchRoutes(q: String, mask: Int): Flow<List<RouteEntity>>

    @Query("SELECT * FROM stops WHERE id = :id")
    fun stop(id: Int): Flow<StopEntity?>

    @Query("SELECT * FROM routes WHERE id = :id")
    fun route(id: Int): Flow<RouteEntity?>

    @Query(
        "SELECT s.* FROM stops s INNER JOIN route_stops rs ON rs.stopId = s.id " +
            "WHERE rs.routeId = :routeId ORDER BY rs.position"
    )
    fun routeStops(routeId: Int): Flow<List<StopEntity>>

    @Query(
        "SELECT r.id AS routeId, r.number AS number, r.type AS type, r.name AS routeName, t.minutes AS minutes, t.days AS days " +
            "FROM trips t INNER JOIN routes r ON r.id = t.routeId " +
            "WHERE t.stopId = :stopId ORDER BY t.minutes"
    )
    fun tripsForStop(stopId: Int): Flow<List<StopTrip>>

    @Query("SELECT COUNT(*) FROM stops")
    suspend fun stopCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStops(items: List<StopEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoutes(items: List<RouteEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRouteStops(items: List<RouteStopEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrips(items: List<TripEntity>)

    @Query("DELETE FROM stops") suspend fun clearStops()
    @Query("DELETE FROM routes") suspend fun clearRoutes()
    @Query("DELETE FROM route_stops") suspend fun clearRouteStops()
    @Query("DELETE FROM trips") suspend fun clearTrips()

    // --- избранное ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavorite(item: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE userId = :userId AND type = :type AND targetId = :targetId")
    suspend fun removeFavorite(userId: Long, type: String, targetId: Int)

    @Query("SELECT COUNT(*) FROM favorites WHERE userId = :userId AND type = :type AND targetId = :targetId")
    fun favoriteCount(userId: Long, type: String, targetId: Int): Flow<Int>

    @Query(
        "SELECT s.* FROM stops s INNER JOIN favorites f ON f.targetId = s.id " +
            "WHERE f.userId = :userId AND f.type = 'STOP' ORDER BY s.name"
    )
    fun favoriteStops(userId: Long): Flow<List<StopEntity>>

    @Query(
        "SELECT r.* FROM routes r INNER JOIN favorites f ON f.targetId = r.id " +
            "WHERE f.userId = :userId AND f.type = 'ROUTE' ORDER BY r.number"
    )
    fun favoriteRoutes(userId: Long): Flow<List<RouteEntity>>
}

@Dao
interface UserDao {
    @Insert
    suspend fun insert(user: UserEntity): Long

    @Query("SELECT * FROM users WHERE email = :email LIMIT 1")
    suspend fun findByEmail(email: String): UserEntity?
}
