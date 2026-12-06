package com.example.transportschedule.data.remote

import retrofit2.http.GET

data class StopDto(val id: Int, val name: String, val district: String?)

data class RouteDto(
    val id: Int,
    val number: String,
    val type: String,
    val name: String,
    val stopIds: List<Int>?
)

/** Расписание остановки для маршрута: список времён отправления "HH:mm". */
/** days — дни недели ISO (1 = понедельник ... 7 = воскресенье); если не указано, рейс ходит ежедневно. */
data class TripDto(val routeId: Int, val stopId: Int, val times: List<String>?, val days: List<Int>? = null)

data class ScheduleDto(
    val stops: List<StopDto>?,
    val routes: List<RouteDto>?,
    val trips: List<TripDto>?
)

interface ScheduleApi {
    @GET("schedule.json")
    suspend fun getSchedule(): ScheduleDto
}
