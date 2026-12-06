package com.example.transportschedule.data.repo

import android.content.Context
import androidx.room.withTransaction
import com.example.transportschedule.data.local.*
import com.example.transportschedule.data.remote.ScheduleApi
import com.example.transportschedule.data.remote.ScheduleDto
import com.example.transportschedule.data.remote.StopDto
import com.example.transportschedule.data.remote.RouteDto
import com.example.transportschedule.data.remote.TripDto
import com.example.transportschedule.domain.ScheduleUtils
import com.google.gson.Gson
import com.google.gson.stream.JsonReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class SyncResult(val message: String) {
    ONLINE("Расписание обновлено с сервера"),
    OFFLINE_CACHE("Нет связи с сервером, используется сохранённое расписание"),
    OFFLINE_SEED("Нет связи с сервером, загружено встроенное расписание"),
    FAILED("Не удалось загрузить расписание")
}

private const val BATCH = 5000

class TransportRepository(
    private val context: Context,
    private val db: AppDatabase,
    private val api: ScheduleApi
) {
    private val dao = db.transportDao()

    fun searchStops(q: String, mask: Int) = dao.searchStops(q.trim(), mask)
    fun searchRoutes(q: String, mask: Int) = dao.searchRoutes(q.trim(), mask)
    fun stop(id: Int) = dao.stop(id)
    fun route(id: Int) = dao.route(id)
    fun routeStops(routeId: Int) = dao.routeStops(routeId)
    fun tripsForStop(stopId: Int) = dao.tripsForStop(stopId)

    fun favoriteStops(userId: Long) = dao.favoriteStops(userId)
    fun favoriteRoutes(userId: Long) = dao.favoriteRoutes(userId)
    fun isFavorite(userId: Long, type: String, id: Int) =
        dao.favoriteCount(userId, type, id)

    suspend fun setFavorite(userId: Long, type: String, id: Int, favorite: Boolean) {
        if (favorite) dao.addFavorite(FavoriteEntity(userId, type, id))
        else dao.removeFavorite(userId, type, id)
    }

    /**
     * Загрузка расписания: сеть -> кэш (Room) -> встроенный файл assets/schedule.json.
     * Встроенный файл перезагружается, если приложение было обновлено/переустановлено
     * (иначе в базе навсегда оставалось бы расписание от старой версии schedule.json).
     */
    suspend fun sync(): SyncResult = withContext(Dispatchers.IO) {
        try {
            save(api.getSchedule())
            markSeedLoaded()
            SyncResult.ONLINE
        } catch (e: Exception) {
            if (dao.stopCount() > 0 && !seedChanged()) {
                SyncResult.OFFLINE_CACHE
            } else {
                try {
                    saveSeedStreaming()
                    markSeedLoaded()
                    SyncResult.OFFLINE_SEED
                } catch (e2: Exception) {
                    if (dao.stopCount() > 0) SyncResult.OFFLINE_CACHE else SyncResult.FAILED
                }
            }
        }
    }

    private val prefs get() = context.getSharedPreferences("schedule_meta", Context.MODE_PRIVATE)

    /** Метка версии сборки: время последнего обновления APK меняется при каждой установке. */
    private fun seedStamp(): Long = try {
        context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
    } catch (e: Exception) { 0L }

    private fun seedChanged() = prefs.getLong("seed_stamp", -1L) != seedStamp()
    private fun markSeedLoaded() = prefs.edit().putLong("seed_stamp", seedStamp()).apply()

    /**
     * Потоковая загрузка assets/schedule.json: файл большой (миллионы времён отправления),
     * целиком в память его читать нельзя, поэтому вставляем порциями.
     */
    private suspend fun saveSeedStreaming() {
        context.assets.open("schedule.json").bufferedReader().use { br ->
            val reader = JsonReader(br)
            val gson = Gson()
            val stops = ArrayList<StopEntity>()
            val routeEntities = ArrayList<RouteEntity>()
            val routeStops = ArrayList<RouteStopEntity>()
            db.withTransaction {
                dao.clearTrips(); dao.clearRouteStops(); dao.clearRoutes(); dao.clearStops()
                reader.beginObject()
                while (reader.hasNext()) {
                    when (reader.nextName()) {
                        "stops" -> {
                            reader.beginArray()
                            while (reader.hasNext()) {
                                val d = gson.fromJson<StopDto>(reader, StopDto::class.java)
                                stops.add(StopEntity(d.id, d.name, d.district ?: ""))
                            }
                            reader.endArray()
                            if (stops.isEmpty()) throw IllegalStateException("Пустое расписание")
                            dao.insertStops(stops)
                        }
                        "routes" -> {
                            reader.beginArray()
                            while (reader.hasNext()) {
                                val r = gson.fromJson<RouteDto>(reader, RouteDto::class.java)
                                routeEntities.add(RouteEntity(r.id, r.number, r.type, r.name))
                                (r.stopIds ?: emptyList()).forEachIndexed { i, sid ->
                                    routeStops.add(RouteStopEntity(r.id, i, sid))
                                }
                            }
                            reader.endArray()
                            dao.insertRoutes(routeEntities)
                            dao.insertRouteStops(routeStops)
                        }
                        "trips" -> {
                            val buf = ArrayList<TripEntity>(BATCH + 200)
                            reader.beginArray()
                            while (reader.hasNext()) {
                                val t = gson.fromJson<TripDto>(reader, TripDto::class.java)
                                val mask = ScheduleUtils.maskOf(t.days)
                                for (txt in t.times ?: emptyList()) {
                                    val m = ScheduleUtils.parseMinutes(txt) ?: continue
                                    buf.add(TripEntity(routeId = t.routeId, stopId = t.stopId, minutes = m, days = mask))
                                }
                                if (buf.size >= BATCH) { dao.insertTrips(buf); buf.clear() }
                            }
                            reader.endArray()
                            if (buf.isNotEmpty()) dao.insertTrips(buf)
                        }
                        else -> reader.skipValue()
                    }
                }
                reader.endObject()
            }
        }
    }

    private suspend fun save(dto: ScheduleDto) {
        val stops = (dto.stops ?: emptyList()).map { StopEntity(it.id, it.name, it.district ?: "") }
        val routes = (dto.routes ?: emptyList())
        val routeEntities = routes.map { RouteEntity(it.id, it.number, it.type, it.name) }
        val routeStops = routes.flatMap { r ->
            (r.stopIds ?: emptyList()).mapIndexed { index, stopId -> RouteStopEntity(r.id, index, stopId) }
        }
        val trips = (dto.trips ?: emptyList()).flatMap { t ->
            (t.times ?: emptyList()).mapNotNull { ScheduleUtils.parseMinutes(it) }
                .map { TripEntity(routeId = t.routeId, stopId = t.stopId, minutes = it, days = ScheduleUtils.maskOf(t.days)) }
        }
        if (stops.isEmpty()) throw IllegalStateException("Пустое расписание")
        db.withTransaction {
            dao.clearTrips(); dao.clearRouteStops(); dao.clearRoutes(); dao.clearStops()
            dao.insertStops(stops)
            dao.insertRoutes(routeEntities)
            dao.insertRouteStops(routeStops)
            dao.insertTrips(trips)
        }
    }
}
