package com.example.transportschedule.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.transportschedule.data.local.RouteEntity
import com.example.transportschedule.data.repo.AuthRepository
import com.example.transportschedule.data.repo.AuthResult
import com.example.transportschedule.data.repo.SessionStore
import com.example.transportschedule.data.repo.TransportRepository
import com.example.transportschedule.domain.Departure
import com.example.transportschedule.domain.ScheduleUtils
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

// ---------------- Авторизация ----------------
data class AuthUiState(
    val isRegister: Boolean = false,
    val name: String = "",
    val email: String = "",
    val password: String = "",
    val repeatPassword: String = "",
    val error: String? = null,
    val loading: Boolean = false,
    val done: Boolean = false
)

class AuthViewModel(
    private val authRepo: AuthRepository,
    private val session: SessionStore
) : ViewModel() {
    private val _state = MutableStateFlow(AuthUiState())
    val state: StateFlow<AuthUiState> = _state

    fun onName(v: String) = _state.update { it.copy(name = v, error = null) }
    fun onEmail(v: String) = _state.update { it.copy(email = v, error = null) }
    fun onPassword(v: String) = _state.update { it.copy(password = v, error = null) }
    fun onRepeatPassword(v: String) = _state.update { it.copy(repeatPassword = v, error = null) }
    fun toggleMode() = _state.update { it.copy(isRegister = !it.isRegister, error = null) }

    fun submit() {
        val s = _state.value
        if (s.loading) return
        if (s.isRegister && s.password != s.repeatPassword) {
            _state.update { it.copy(error = "Пароли не совпадают") }
            return
        }
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            val result = if (s.isRegister) authRepo.register(s.name, s.email, s.password)
            else authRepo.login(s.email, s.password)
            when (result) {
                is AuthResult.Success -> {
                    session.setUser(result.userId, result.name)
                    _state.update { it.copy(loading = false, done = true) }
                }
                is AuthResult.Error -> _state.update { it.copy(loading = false, error = result.message) }
            }
        }
    }
}

// ---------------- Главная ----------------
enum class HomeTab(val label: String, val type: String?) {
    ALL("Все", null),
    BUS("Автобусы", "BUS"),
    TROLLEY("Троллейбусы", "TROLLEY"),
    TRAM("Трамваи", "TRAM"),
    STOPS("Остановки", null)
}

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(private val repo: TransportRepository) : ViewModel() {
    val query = MutableStateFlow("")
    val tab = MutableStateFlow(HomeTab.ALL)

    /** Показываем только остановки и маршруты, у которых есть рейсы в текущий день недели. */
    private val todayMask = ScheduleUtils.dayMask(LocalDate.now().dayOfWeek.value)

    val stops = query.flatMapLatest { repo.searchStops(it, todayMask) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val rawRoutes = query.flatMapLatest { repo.searchRoutes(it, todayMask) }

    /** Если запрос состоит из цифр — ищем только по номеру маршрута, а не по названию. */
    private fun applyQuery(list: List<RouteEntity>, q: String): List<RouteEntity> {
        val text = q.trim()
        return if (text.isNotEmpty() && text.all { it.isDigit() }) {
            list.filter { ScheduleUtils.matchesNumber(it.number, text) }
        } else list
    }

    /** Маршруты выбранной вкладки: точные совпадения номера первыми, затем по порядку номеров. */
    val routes: StateFlow<List<RouteEntity>> = combine(rawRoutes, query, tab) { list, q, t ->
        val text = q.trim()
        applyQuery(list, q)
            .filter { t.type == null || it.type.equals(t.type, ignoreCase = true) }
            .sortedWith(
                compareBy<RouteEntity> { !(text.isNotEmpty() && it.number.startsWith(text, ignoreCase = true)) }
                    .thenComparator { a, b -> ScheduleUtils.compareRouteNumbers(a.number, b.number) }
            )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Количество найденных маршрутов по типам (для счётчиков на вкладках). */
    val counts: StateFlow<Map<String, Int>> = combine(rawRoutes, query) { list, q ->
        applyQuery(list, q).groupingBy { it.type.uppercase() }.eachCount()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    init {
        viewModelScope.launch { _message.value = repo.sync().message }
    }

    fun onQuery(v: String) { query.value = v }
    fun onTab(t: HomeTab) { tab.value = t }
    fun dismissMessage() { _message.value = null }
}

// ---------------- Остановка ----------------
data class Clock(val seconds: Int, val day: Int)

@OptIn(ExperimentalCoroutinesApi::class)
class StopViewModel(
    private val repo: TransportRepository,
    private val session: SessionStore,
    private val stopId: Int
) : ViewModel() {
    val stop = repo.stop(stopId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val trips = repo.tripsForStop(stopId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private fun nowClock(): Clock {
        val n = LocalDateTime.now()
        return Clock(n.toLocalTime().toSecondOfDay(), n.dayOfWeek.value)
    }

    private val clock = flow {
        while (true) {
            emit(nowClock())
            delay(1000)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), nowClock())

    /** Сегодняшний день недели по часам устройства (ISO, 1 = Пн). */
    val today: StateFlow<Int> = clock.map { it.day }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), nowClock().day)

    /** День, выбранный пользователем вручную; null — следовать за сегодняшним (меняется в полночь). */
    private val pickedDay = MutableStateFlow<Int?>(null)
    val selectedDay: StateFlow<Int> = combine(pickedDay, today) { picked, now -> picked ?: now }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), nowClock().day)

    val selectedRoute = MutableStateFlow<Int?>(null)

    /** Все маршруты, проходящие через остановку. */
    val routesAtStop = trips
        .map { list -> list.distinctBy { it.routeId }.map { it.routeId to it.number } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * Рейсы выбранного дня с обратным отсчётом от текущего момента.
     * Если сегодня рейсов больше нет, показываются рейсы ближайшего дня, в который они есть.
     */
    val departures: StateFlow<List<Departure>> =
        combine(trips, clock, selectedRoute, selectedDay) { list, c, route, day ->
            val ahead = ScheduleUtils.daysAhead(c.day, day)
            var result = ScheduleUtils.upcomingOnDay(ScheduleUtils.forDay(list, day), c.seconds, ahead, route)
            if (result.isEmpty() && ahead == 0) {
                for (k in 1..7) {
                    val d = ScheduleUtils.dayAfter(c.day, k)
                    val next = ScheduleUtils.upcomingOnDay(ScheduleUtils.forDay(list, d), c.seconds, k, route)
                    if (next.isNotEmpty()) {
                        result = next
                        break
                    }
                }
            }
            result
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val isFavorite = session.userId
        .flatMapLatest { repo.isFavorite(it, "STOP", stopId) }
        .map { it > 0 }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun selectRoute(id: Int?) { selectedRoute.value = id }

    fun selectDay(day: Int) { pickedDay.value = day }

    fun toggleFavorite() {
        viewModelScope.launch {
            repo.setFavorite(session.userId.value, "STOP", stopId, !isFavorite.value)
        }
    }
}

// ---------------- Маршрут ----------------
@OptIn(ExperimentalCoroutinesApi::class)
class RouteViewModel(
    private val repo: TransportRepository,
    private val session: SessionStore,
    private val routeId: Int
) : ViewModel() {
    val route = repo.route(routeId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val stops = repo.routeStops(routeId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Индекс выбранной остановки ("я сажусь здесь"), -1 — не выбрана. */
    val selectedIndex = MutableStateFlow(-1)

    val isFavorite = session.userId
        .flatMapLatest { repo.isFavorite(it, "ROUTE", routeId) }
        .map { it > 0 }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun select(index: Int) { selectedIndex.value = index }

    fun toggleFavorite() {
        viewModelScope.launch {
            repo.setFavorite(session.userId.value, "ROUTE", routeId, !isFavorite.value)
        }
    }
}

// ---------------- Избранное ----------------
@OptIn(ExperimentalCoroutinesApi::class)
class FavoritesViewModel(
    private val repo: TransportRepository,
    private val session: SessionStore
) : ViewModel() {
    val stops = session.userId.flatMapLatest { repo.favoriteStops(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val routes = session.userId.flatMapLatest { repo.favoriteRoutes(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun removeStop(id: Int) {
        viewModelScope.launch { repo.setFavorite(session.userId.value, "STOP", id, false) }
    }

    fun removeRoute(id: Int) {
        viewModelScope.launch { repo.setFavorite(session.userId.value, "ROUTE", id, false) }
    }
}

// ---------------- Настройки ----------------
class SettingsViewModel(
    private val repo: TransportRepository,
    private val session: SessionStore
) : ViewModel() {
    val userName = session.userName
    val darkTheme = session.darkTheme

    private val _status = MutableStateFlow<String?>(null)
    val status: StateFlow<String?> = _status
    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading

    fun setDark(v: Boolean) = session.setDarkTheme(v)

    fun refresh() {
        if (_loading.value) return
        _loading.value = true
        viewModelScope.launch {
            _status.value = repo.sync().message
            _loading.value = false
        }
    }

    fun logout() = session.logout()
}
