package com.example.transportschedule.domain

import com.example.transportschedule.data.local.StopTrip
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale

/** secondsLeft — секунд до отправления от текущего момента; daysAhead — через сколько дней (0 = сегодня). */
data class Departure(val trip: StopTrip, val secondsLeft: Int, val daysAhead: Int = 0)

object ScheduleUtils {
    const val ALL_DAYS = 127

    /** День недели ISO (1 = Пн ... 7 = Вс) -> бит маски. */
    fun dayMask(isoDay: Int): Int = 1 shl (isoDay - 1)

    /** Список дней ISO -> маска; пусто или null = все дни. */
    fun maskOf(days: List<Int>?): Int {
        if (days.isNullOrEmpty()) return ALL_DAYS
        val mask = days.filter { it in 1..7 }.fold(0) { acc, d -> acc or dayMask(d) }
        return if (mask == 0) ALL_DAYS else mask
    }

    fun runsOn(mask: Int, isoDay: Int): Boolean = (mask and dayMask(isoDay)) != 0

    fun forDay(trips: List<StopTrip>, isoDay: Int): List<StopTrip> =
        trips.filter { runsOn(it.days, isoDay) }

    fun dayShort(isoDay: Int): String =
        listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")[isoDay - 1]

    /** Ближайшие отправления сегодня (после текущего момента), по возрастанию времени. */
    fun upcoming(
        trips: List<StopTrip>,
        nowSeconds: Int,
        routeFilter: Int? = null,
        limit: Int = 50
    ): List<Departure> = upcomingOnDay(trips, nowSeconds, 0, routeFilter, limit)

    /**
     * Рейсы дня, который наступит через daysAhead дней (0 = сегодня), с временем до отправления
     * от текущего момента. Для сегодняшнего дня уже ушедшие рейсы отбрасываются.
     */
    fun upcomingOnDay(
        trips: List<StopTrip>,
        nowSeconds: Int,
        daysAhead: Int,
        routeFilter: Int? = null,
        limit: Int = 200
    ): List<Departure> =
        trips.asSequence()
            .filter { routeFilter == null || it.routeId == routeFilter }
            .map { Departure(it, daysAhead * 86400 + it.minutes * 60 - nowSeconds, daysAhead) }
            .filter { it.secondsLeft >= 0 }
            .sortedBy { it.secondsLeft }
            .take(limit)
            .toList()

    /** Через сколько дней наступит день недели toIso, считая от fromIso (0..6). */
    fun daysAhead(fromIso: Int, toIso: Int): Int = ((toIso - fromIso) % 7 + 7) % 7

    /** День недели ISO через k дней после fromIso. */
    fun dayAfter(fromIso: Int, k: Int): Int = (fromIso - 1 + k) % 7 + 1

    fun formatTime(minutes: Int): String =
        String.format(Locale.US, "%02d:%02d", minutes / 60, minutes % 60)

    /** "06:15" -> 375; неверный формат -> null. */
    fun parseMinutes(text: String): Int? {
        val parts = text.trim().split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    fun formatCountdown(seconds: Int): String = when {
        seconds < 60 -> "менее минуты"
        seconds < 3600 -> "${seconds / 60} мин"
        seconds >= 86400 -> "${seconds / 86400} д ${(seconds % 86400) / 3600} ч"
        else -> String.format(Locale.US, "%d ч %02d мин", seconds / 3600, (seconds % 3600) / 60)
    }

    fun typePlural(type: String): String = when (type.uppercase()) {
        "BUS" -> "Автобусы"
        "TROLLEY" -> "Троллейбусы"
        "TRAM" -> "Трамваи"
        else -> "Другое"
    }

    fun dayFull(isoDay: Int): String =
        listOf("Понедельник", "Вторник", "Среда", "Четверг", "Пятница", "Суббота", "Воскресенье")[isoDay - 1]

    /** Естественный порядок номеров маршрутов: 2 < 10 < 100 < 100А < К-1. */
    fun compareRouteNumbers(a: String, b: String): Int {
        val na = a.takeWhile { it.isDigit() }.toIntOrNull()
        val nb = b.takeWhile { it.isDigit() }.toIntOrNull()
        return when {
            na != null && nb != null -> if (na != nb) na.compareTo(nb) else a.compareTo(b)
            na != null -> -1
            nb != null -> 1
            else -> a.compareTo(b)
        }
    }

    fun matchesNumber(number: String, query: String): Boolean =
        number.contains(query.trim(), ignoreCase = true)

    fun typeLabel(type: String): String = when (type.uppercase()) {
        "BUS" -> "Автобус"
        "TRAM" -> "Трамвай"
        "TROLLEY" -> "Троллейбус"
        "MINIBUS" -> "Маршрутка"
        else -> "Транспорт"
    }
}

object Validators {
    private val emailRegex = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    fun isValidEmail(email: String): Boolean = emailRegex.matches(email.trim())

    fun isValidName(name: String): Boolean = name.trim().length >= 2

    /** null — пароль подходит, иначе текст ошибки. */
    fun passwordError(password: String): String? = when {
        password.length < 8 -> "Пароль должен содержать не менее 8 символов"
        password.none { it.isDigit() } -> "Пароль должен содержать хотя бы одну цифру"
        password.none { it.isLetter() } -> "Пароль должен содержать хотя бы одну букву"
        else -> null
    }
}

object PasswordHasher {
    fun newSalt(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.toHex()
    }

    fun hash(salt: String, password: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        return digest.digest((salt + password).toByteArray(Charsets.UTF_8)).toHex()
    }

    private fun ByteArray.toHex(): String = joinToString("") { String.format("%02x", it) }
}
