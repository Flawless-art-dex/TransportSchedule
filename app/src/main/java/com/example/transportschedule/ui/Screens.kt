package com.example.transportschedule.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.transportschedule.AppContainer
import com.example.transportschedule.domain.ScheduleUtils
import com.example.transportschedule.viewmodel.*
import java.time.LocalDate

@Composable
inline fun <reified VM : ViewModel> rememberVm(key: String? = null, crossinline build: () -> VM): VM =
    viewModel(
        key = key,
        factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = build() as T
        }
    )

private val fieldShape = RoundedCornerShape(14.dp)

/** Верхняя панель внутренних экранов: тёмно-синяя, как шапки основных экранов. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BrandTopBar(title: String, onBack: () -> Unit, favorite: Boolean, onFavorite: () -> Unit) {
    TopAppBar(
        title = { Text(title, maxLines = 1, style = MaterialTheme.typography.titleLarge) },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
            }
        },
        actions = {
            IconButton(onClick = onFavorite) {
                Icon(
                    Icons.Default.Favorite, contentDescription = "Избранное",
                    tint = if (favorite) Color(0xFFFF5A6E) else Color.White.copy(alpha = 0.5f)
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Brand.Navy,
            titleContentColor = Color.White,
            navigationIconContentColor = Color.White,
            actionIconContentColor = Color.White
        )
    )
}

// ======================= 1. Вход / регистрация =======================
@Composable
fun AuthScreen(container: AppContainer, onAuthenticated: () -> Unit) {
    val vm = rememberVm { AuthViewModel(container.authRepo, container.session) }
    val s by vm.state.collectAsStateWithLifecycle()

    LaunchedEffect(s.done) { if (s.done) onAuthenticated() }

    Box(Modifier.fillMaxSize().background(Brand.Gradient)) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                .verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(32.dp))
            Box(
                Modifier.size(88.dp).clip(RoundedCornerShape(28.dp)).background(Color.White.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) { TypeIcon("BUS", Modifier.size(54.dp)) }
            Spacer(Modifier.height(16.dp))
            Text(
                "Расписание транспорта", color = Color.White, textAlign = TextAlign.Center,
                style = MaterialTheme.typography.headlineMedium
            )
            Text(
                "Автобусы · троллейбусы · трамваи", color = Color.White.copy(alpha = 0.8f),
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(28.dp))

            AppCard {
                Column(Modifier.padding(20.dp)) {
                    Text(
                        if (s.isRegister) "Регистрация" else "Вход",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Spacer(Modifier.height(16.dp))
                    if (s.isRegister) {
                        OutlinedTextField(
                            value = s.name, onValueChange = vm::onName,
                            label = { Text("Имя") }, singleLine = true, shape = fieldShape,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(12.dp))
                    }
                    OutlinedTextField(
                        value = s.email, onValueChange = vm::onEmail,
                        label = { Text("Электронная почта") }, singleLine = true, shape = fieldShape,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = s.password, onValueChange = vm::onPassword,
                        label = { Text("Пароль") }, singleLine = true, shape = fieldShape,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        supportingText = { if (s.isRegister) Text("Не менее 8 символов, буквы и цифры") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (s.isRegister) {
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = s.repeatPassword, onValueChange = vm::onRepeatPassword,
                            label = { Text("Повторите пароль") }, singleLine = true, shape = fieldShape,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    s.error?.let {
                        Spacer(Modifier.height(4.dp))
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = vm::submit, enabled = !s.loading, shape = fieldShape,
                        modifier = Modifier.fillMaxWidth().height(52.dp)
                    ) { Text(if (s.isRegister) "Зарегистрироваться" else "Войти") }
                    TextButton(onClick = vm::toggleMode, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                        Text(if (s.isRegister) "Уже есть аккаунт? Войти" else "Нет аккаунта? Зарегистрироваться")
                    }
                }
            }
        }
    }
}

// ======================= 2. Главная =======================
@Composable
fun HomeScreen(container: AppContainer, onStop: (Int) -> Unit, onRoute: (Int) -> Unit) {
    val vm = rememberVm { HomeViewModel(container.transportRepo) }
    val query by vm.query.collectAsStateWithLifecycle()
    val tab by vm.tab.collectAsStateWithLifecycle()
    val stops by vm.stops.collectAsStateWithLifecycle()
    val routes by vm.routes.collectAsStateWithLifecycle()
    val counts by vm.counts.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val todayName = remember { ScheduleUtils.dayFull(LocalDate.now().dayOfWeek.value) }

    val tabs = HomeTab.values().map { t ->
        TabItem(
            label = t.label,
            type = t.type,
            count = when (t) {
                HomeTab.ALL -> counts.values.sum()
                HomeTab.STOPS -> stops.size
                else -> counts[t.type.orEmpty()] ?: 0
            }
        )
    }

    Column(Modifier.fillMaxSize()) {
        GradientHeader {
            Text("Расписание", color = Color.White, style = MaterialTheme.typography.headlineMedium)
            Text(
                "Сегодня: $todayName", color = Color.White.copy(alpha = 0.8f),
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(14.dp))
            SearchField(
                value = query, onValueChange = vm::onQuery,
                placeholder = if (tab == HomeTab.STOPS) "Название остановки" else "Номер маршрута или название"
            )
            Spacer(Modifier.height(4.dp))
        }

        message?.let {
            AppCard(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
                Row(Modifier.padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(it, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = vm::dismissMessage) { Text("OK") }
                }
            }
        }

        TypeTabs(tabs, selectedIndex = tab.ordinal, onSelect = { vm.onTab(HomeTab.values()[it]) })

        LazyColumn(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp)
        ) {
            if (tab == HomeTab.STOPS) {
                if (stops.isEmpty()) item { EmptyHint("Остановки не найдены") }
                items(stops, key = { "s${it.id}" }) {
                    InfoCard(
                        it.name, it.district, onClick = { onStop(it.id) },
                        leading = { StopMarker() }
                    )
                }
            } else {
                if (routes.isEmpty()) item { EmptyHint("Маршруты не найдены. Проверьте номер или выберите другую вкладку.") }
                if (tab == HomeTab.ALL) {
                    // в общем списке маршруты сгруппированы по видам транспорта
                    val grouped = routes.groupBy { it.type.uppercase() }
                    val order = listOf("BUS", "TROLLEY", "TRAM") + grouped.keys.filter { it !in listOf("BUS", "TROLLEY", "TRAM") }
                    order.forEach { type ->
                        val list = grouped[type] ?: return@forEach
                        item(key = "h$type") { SectionTitle(ScheduleUtils.typePlural(type)) }
                        items(list, key = { "r${it.id}" }) {
                            InfoCard(
                                it.name, ScheduleUtils.typeLabel(it.type), onClick = { onRoute(it.id) },
                                leading = { RouteBadge(it.number, it.type) }
                            )
                        }
                    }
                } else {
                    items(routes, key = { "r${it.id}" }) {
                        InfoCard(
                            it.name, ScheduleUtils.typeLabel(it.type), onClick = { onRoute(it.id) },
                            leading = { RouteBadge(it.number, it.type) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchField(value: String, onValueChange: (String) -> Unit, placeholder: String) {
    TextField(
        value = value, onValueChange = onValueChange,
        placeholder = { Text(placeholder) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(Icons.Default.Close, contentDescription = "Очистить")
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.White,
            unfocusedContainerColor = Color.White,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            focusedTextColor = Color(0xFF121826),
            unfocusedTextColor = Color(0xFF121826),
            focusedPlaceholderColor = Color(0xFF6B7280),
            unfocusedPlaceholderColor = Color(0xFF6B7280),
            focusedLeadingIconColor = Brand.Blue,
            unfocusedLeadingIconColor = Color(0xFF6B7280),
            focusedTrailingIconColor = Color(0xFF6B7280),
            unfocusedTrailingIconColor = Color(0xFF6B7280),
            cursorColor = Brand.Blue
        ),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun EmptyHint(text: String) {
    Text(
        text, Modifier.fillMaxWidth().padding(vertical = 24.dp), textAlign = TextAlign.Center,
        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium
    )
}

// ======================= 3. Расписание остановки =======================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StopScreen(container: AppContainer, stopId: Int, onBack: () -> Unit, onRoute: (Int) -> Unit) {
    val vm = rememberVm(key = "stop$stopId") {
        StopViewModel(container.transportRepo, container.session, stopId)
    }
    val stop by vm.stop.collectAsStateWithLifecycle()
    val departures by vm.departures.collectAsStateWithLifecycle()
    val routesAtStop by vm.routesAtStop.collectAsStateWithLifecycle()
    val selected by vm.selectedRoute.collectAsStateWithLifecycle()
    val day by vm.selectedDay.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    val fav by vm.isFavorite.collectAsStateWithLifecycle()
    val isToday = day == today
    // сегодня рейсов больше нет — показаны рейсы ближайшего дня
    val rolledOver = isToday && (departures.firstOrNull()?.daysAhead ?: 0) > 0

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { BrandTopBar(stop?.name ?: "", onBack, fav, vm::toggleFavorite) }
    ) { pad ->
        Column(Modifier.padding(pad)) {
            Spacer(Modifier.height(12.dp))
            DayPicker(selected = day, today = today, onSelect = vm::selectDay)

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
            ) {
                item {
                    FilterChip(
                        selected = selected == null, onClick = { vm.selectRoute(null) },
                        label = { Text("Все маршруты") }
                    )
                }
                items(routesAtStop, key = { it.first }) { (id, number) ->
                    FilterChip(
                        selected = selected == id, onClick = { vm.selectRoute(id) },
                        label = { Text(number) }
                    )
                }
            }
            if (departures.isEmpty()) {
                EmptyHint(if (isToday) "Рейсов нет" else "В этот день рейсов нет")
            } else if (rolledOver) {
                Text(
                    "Сегодня рейсов больше нет. Показаны ближайшие рейсы:",
                    Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp)
            ) {
                items(departures, key = { "${it.daysAhead}-${it.trip.routeId}-${it.trip.minutes}" }) { d ->
                    DepartureCard(
                        d,
                        Modifier.clickable { onRoute(d.trip.routeId) },
                        dayLabel = if (d.daysAhead > 0) {
                            ScheduleUtils.dayShort(ScheduleUtils.dayAfter(today, d.daysAhead))
                        } else null
                    )
                }
            }
        }
    }
}

// ======================= 4. Маршрут =======================
@Composable
fun RouteScreen(container: AppContainer, routeId: Int, onBack: () -> Unit, onOpenStop: (Int) -> Unit) {
    val vm = rememberVm(key = "route$routeId") {
        RouteViewModel(container.transportRepo, container.session, routeId)
    }
    val route by vm.route.collectAsStateWithLifecycle()
    val stops by vm.stops.collectAsStateWithLifecycle()
    val selected by vm.selectedIndex.collectAsStateWithLifecycle()
    val fav by vm.isFavorite.collectAsStateWithLifecycle()
    val accent = typeColor(route?.type ?: "")

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            BrandTopBar(route?.let { ScheduleUtils.typeLabel(it.type) + " " + it.number } ?: "", onBack, fav, vm::toggleFavorite)
        }
    ) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(16.dp)) {
            route?.let {
                AppCard {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        RouteBadge(it.number, it.type, size = 60.dp)
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text(it.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${ScheduleUtils.typeLabel(it.type)} · остановок: ${stops.size}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                if (selected < 0) "Нажмите на остановку, чтобы отметить, где вы садитесь"
                else "До конечной: ${stops.lastIndex - selected} ост.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            RouteLine(stops, selected, accent, onSelect = vm::select, onOpenStop = onOpenStop)
        }
    }
}

// ======================= 5. Избранное =======================
@Composable
fun FavoritesScreen(container: AppContainer, onStop: (Int) -> Unit, onRoute: (Int) -> Unit) {
    val vm = rememberVm { FavoritesViewModel(container.transportRepo, container.session) }
    val stops by vm.stops.collectAsStateWithLifecycle()
    val routes by vm.routes.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize()) {
        GradientHeader {
            Text("Избранное", color = Color.White, style = MaterialTheme.typography.headlineMedium)
            Text(
                "Остановок: ${stops.size} · маршрутов: ${routes.size}",
                color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.bodyMedium
            )
        }
        LazyColumn(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(16.dp)
        ) {
            if (stops.isEmpty() && routes.isEmpty()) {
                item { EmptyHint("Пока пусто. Нажмите ♥ на экране остановки или маршрута.") }
            }
            if (stops.isNotEmpty()) item { SectionTitle("Остановки") }
            items(stops, key = { "s${it.id}" }) {
                InfoCard(
                    it.name, it.district, onClick = { onStop(it.id) },
                    leading = { StopMarker() },
                    trailing = {
                        IconButton(onClick = { vm.removeStop(it.id) }) {
                            Icon(Icons.Default.Favorite, contentDescription = "Убрать из избранного", tint = Color(0xFFFF5A6E))
                        }
                    }
                )
            }
            if (routes.isNotEmpty()) item { SectionTitle("Маршруты") }
            items(routes, key = { "r${it.id}" }) {
                InfoCard(
                    it.name, ScheduleUtils.typeLabel(it.type), onClick = { onRoute(it.id) },
                    leading = { RouteBadge(it.number, it.type) },
                    trailing = {
                        IconButton(onClick = { vm.removeRoute(it.id) }) {
                            Icon(Icons.Default.Favorite, contentDescription = "Убрать из избранного", tint = Color(0xFFFF5A6E))
                        }
                    }
                )
            }
        }
    }
}

// ======================= 6. Настройки и профиль =======================
@Composable
fun SettingsScreen(container: AppContainer, onLogout: () -> Unit) {
    val vm = rememberVm { SettingsViewModel(container.transportRepo, container.session) }
    val name by vm.userName.collectAsStateWithLifecycle()
    val dark by vm.darkTheme.collectAsStateWithLifecycle()
    val status by vm.status.collectAsStateWithLifecycle()
    val loading by vm.loading.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize()) {
        GradientHeader {
            Text("Настройки", color = Color.White, style = MaterialTheme.typography.headlineMedium)
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AppCard {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(52.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            name.firstOrNull()?.uppercase() ?: "?",
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Bold, fontSize = 22.sp
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Профиль", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            AppCard {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Тёмная тема", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = dark, onCheckedChange = vm::setDark)
                }
            }
            AppCard {
                Column(Modifier.padding(16.dp)) {
                    Button(
                        onClick = vm::refresh, enabled = !loading, shape = fieldShape,
                        modifier = Modifier.fillMaxWidth().height(50.dp)
                    ) { Text(if (loading) "Загрузка…" else "Обновить расписание") }
                    status?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            OutlinedButton(
                onClick = { vm.logout(); onLogout() }, shape = fieldShape,
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) { Text("Выйти из аккаунта", color = MaterialTheme.colorScheme.error) }
        }
    }
}
