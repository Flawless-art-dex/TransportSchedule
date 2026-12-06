package com.example.transportschedule.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.transportschedule.data.local.StopEntity
import com.example.transportschedule.domain.Departure
import com.example.transportschedule.domain.ScheduleUtils

// ======================= базовые элементы дизайна =======================

/** Карточка с закруглёнными углами и мягкой тенью; нажимается, если задан onClick. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    val color = MaterialTheme.colorScheme.surface
    if (onClick != null) {
        Surface(
            onClick = onClick, modifier = modifier.fillMaxWidth(), shape = shape,
            color = color, shadowElevation = 2.dp
        ) { Column(content = content) }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(), shape = shape,
            color = color, shadowElevation = 2.dp
        ) { Column(content = content) }
    }
}

/** Фирменная шапка экрана с градиентом; занимает область под строкой состояния. */
@Composable
fun GradientHeader(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .background(Brand.Gradient, RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        content = content
    )
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text, modifier.padding(top = 8.dp, bottom = 2.dp),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

// ======================= иконки вида транспорта =======================

/** Простые иконки автобуса, троллейбуса и трамвая, нарисованные на Canvas. */
@Composable
fun TypeIcon(type: String, modifier: Modifier = Modifier, tint: Color = Color.White) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.075f
        val line = Stroke(width = stroke)
        when (type.uppercase()) {
            "TRAM" -> {
                drawRoundRect(tint, Offset(w * 0.15f, h * 0.30f), Size(w * 0.70f, h * 0.46f), CornerRadius(w * 0.10f), style = line)
                drawLine(tint, Offset(w * 0.15f, h * 0.54f), Offset(w * 0.85f, h * 0.54f), stroke)
                drawLine(tint, Offset(w * 0.50f, h * 0.30f), Offset(w * 0.50f, h * 0.12f), stroke)
                drawLine(tint, Offset(w * 0.30f, h * 0.12f), Offset(w * 0.70f, h * 0.12f), stroke)
                drawCircle(tint, w * 0.07f, Offset(w * 0.32f, h * 0.88f))
                drawCircle(tint, w * 0.07f, Offset(w * 0.68f, h * 0.88f))
            }
            "TROLLEY" -> {
                drawRoundRect(tint, Offset(w * 0.12f, h * 0.34f), Size(w * 0.76f, h * 0.42f), CornerRadius(w * 0.10f), style = line)
                drawLine(tint, Offset(w * 0.12f, h * 0.52f), Offset(w * 0.88f, h * 0.52f), stroke)
                drawLine(tint, Offset(w * 0.34f, h * 0.34f), Offset(w * 0.52f, h * 0.08f), stroke)
                drawLine(tint, Offset(w * 0.48f, h * 0.34f), Offset(w * 0.66f, h * 0.08f), stroke)
                drawCircle(tint, w * 0.07f, Offset(w * 0.30f, h * 0.86f))
                drawCircle(tint, w * 0.07f, Offset(w * 0.70f, h * 0.86f))
            }
            else -> {
                drawRoundRect(tint, Offset(w * 0.14f, h * 0.18f), Size(w * 0.72f, h * 0.58f), CornerRadius(w * 0.12f), style = line)
                drawLine(tint, Offset(w * 0.14f, h * 0.44f), Offset(w * 0.86f, h * 0.44f), stroke)
                drawCircle(tint, w * 0.07f, Offset(w * 0.32f, h * 0.88f))
                drawCircle(tint, w * 0.07f, Offset(w * 0.68f, h * 0.88f))
            }
        }
    }
}

/** Значок маршрута: номер на цветном фоне вида транспорта. */
@Composable
fun RouteBadge(number: String, type: String, modifier: Modifier = Modifier, size: Dp = 52.dp) {
    Box(
        modifier.size(size).clip(RoundedCornerShape(size * 0.28f)).background(typeColor(type)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            number, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1,
            fontSize = (if (number.length > 3) size.value * 0.26f else size.value * 0.36f).sp
        )
    }
}

/** Значок остановки. */
@Composable
fun StopMarker(modifier: Modifier = Modifier, diameter: Dp = 44.dp) {
    val color = MaterialTheme.colorScheme.primary
    Box(
        modifier.size(diameter).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(diameter * 0.5f)) {
            val d = this.size.minDimension
            drawCircle(color, d / 2f, style = Stroke(width = d * 0.16f))
            drawCircle(color, d * 0.18f)
        }
    }
}

// ======================= кастомные компоненты =======================

/**
 * Кастомный компонент №1: карточка рейса с динамическим обратным отсчётом.
 * Таймер в «пилюле» меняет цвет по мере приближения отправления, а при отправлении
 * менее чем через 3 минуты рядом с ним мигает индикатор.
 */
@Composable
fun DepartureCard(departure: Departure, modifier: Modifier = Modifier, dayLabel: String? = null) {
    val trip = departure.trip
    val seconds = departure.secondsLeft
    val urgency = when {
        seconds < 180 -> 0
        seconds < 600 -> 1
        else -> 2
    }
    val target = when (urgency) {
        0 -> Brand.Soon
        1 -> Brand.Medium
        else -> Brand.Later
    }
    val color by animateColorAsState(target, tween(500), label = "urgencyColor")
    val transition = rememberInfiniteTransition(label = "blink")
    val blink by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.2f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "blinkValue"
    )

    AppCard(modifier) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            RouteBadge(trip.number, trip.type)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    trip.routeName, style = MaterialTheme.typography.titleSmall,
                    maxLines = 2, overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    ScheduleUtils.typeLabel(trip.type) + " · " +
                        (if (dayLabel != null) "$dayLabel, " else "") +
                        ScheduleUtils.formatTime(trip.minutes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            Row(
                Modifier.clip(RoundedCornerShape(14.dp)).background(color.copy(alpha = 0.14f))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (urgency == 0) {
                    Box(Modifier.size(8.dp).alpha(blink).background(color, CircleShape))
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    ScheduleUtils.formatCountdown(seconds),
                    color = color, fontWeight = FontWeight.Bold, fontSize = 14.sp
                )
            }
        }
    }
}

/**
 * Кастомный компонент №2: линия маршрута с остановками и анимированным индикатором прогресса.
 * Участок линии до выбранной остановки закрашивается плавно, выбранная остановка пульсирует.
 */
@Composable
fun RouteLine(
    stops: List<StopEntity>,
    selectedIndex: Int,
    accent: Color,
    onSelect: (Int) -> Unit,
    onOpenStop: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier) {
        stops.forEachIndexed { index, stop ->
            RouteLineRow(
                name = stop.name,
                district = stop.district,
                index = index,
                last = stops.lastIndex,
                selectedIndex = selectedIndex,
                accent = accent,
                onClick = { onSelect(index) },
                onOpen = { onOpenStop(stop.id) }
            )
        }
    }
}

@Composable
private fun RouteLineRow(
    name: String,
    district: String,
    index: Int,
    last: Int,
    selectedIndex: Int,
    accent: Color,
    onClick: () -> Unit,
    onOpen: () -> Unit
) {
    val inactive = MaterialTheme.colorScheme.outlineVariant
    val selected = index == selectedIndex

    val above by animateColorAsState(if (index <= selectedIndex) accent else inactive, tween(400), label = "above")
    val below by animateColorAsState(if (index < selectedIndex) accent else inactive, tween(400), label = "below")
    val dot by animateColorAsState(if (index <= selectedIndex) accent else MaterialTheme.colorScheme.outline, tween(400), label = "dot")

    val pulse = rememberInfiniteTransition(label = "pulse")
    val radius by pulse.animateFloat(
        initialValue = 7f,
        targetValue = 11f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "radius"
    )

    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).clickable(onClick = onClick)) {
        Canvas(Modifier.width(36.dp).fillMaxHeight()) {
            val cx = size.width / 2
            val cy = 24.dp.toPx()
            val stroke = 5.dp.toPx()
            if (index > 0) drawLine(above, Offset(cx, 0f), Offset(cx, cy), stroke)
            if (index < last) drawLine(below, Offset(cx, cy), Offset(cx, size.height), stroke)
            val r = if (selected) radius.dp.toPx() else 7.dp.toPx()
            drawCircle(dot, r, Offset(cx, cy))
        }
        Column(Modifier.weight(1f).padding(vertical = 12.dp)) {
            Text(
                name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
            )
            if (district.isNotBlank()) {
                Text(district, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (selected) {
                TextButton(onClick = onOpen) { Text("Расписание остановки") }
            }
        }
    }
}

/** Кастомный компонент №3: переключатель дней недели; точка отмечает сегодняшний день. */
@Composable
fun DayPicker(selected: Int, today: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        for (d in 1..7) {
            val isSel = d == selected
            val bg by animateColorAsState(
                if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                tween(250), label = "dayBg"
            )
            val fg = if (isSel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(bg)
                    .clickable { onSelect(d) }.padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(ScheduleUtils.dayShort(d), color = fg, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Spacer(Modifier.height(4.dp))
                Box(
                    Modifier.size(5.dp).clip(CircleShape).background(
                        if (d == today) (if (isSel) Brand.Amber else MaterialTheme.colorScheme.tertiary) else Color.Transparent
                    )
                )
            }
        }
    }
}

/** Вкладка типа транспорта. */
data class TabItem(val label: String, val type: String?, val count: Int?)

/** Вкладки по типам транспорта: у каждой свой цвет, иконка и счётчик найденного. */
@Composable
fun TypeTabs(tabs: List<TabItem>, selectedIndex: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    LazyRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
    ) {
        itemsIndexed(tabs) { index, tab ->
            val selected = index == selectedIndex
            val accent = if (tab.type != null) typeColor(tab.type) else MaterialTheme.colorScheme.primary
            val bg by animateColorAsState(if (selected) accent else MaterialTheme.colorScheme.surface, tween(250), label = "tabBg")
            val fg = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
            Row(
                Modifier.clip(RoundedCornerShape(50)).background(bg).clickable { onSelect(index) }
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (tab.type != null) {
                    TypeIcon(tab.type, Modifier.size(18.dp), tint = if (selected) Color.White else accent)
                    Spacer(Modifier.width(6.dp))
                }
                Text(tab.label, color = fg, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                if (tab.count != null) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        tab.count.toString(),
                        color = fg.copy(alpha = if (selected) 0.85f else 0.55f),
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}

/** Универсальная карточка списка с произвольной иконкой слева и действием справа. */
@Composable
fun InfoCard(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: @Composable (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null
) {
    AppCard(modifier, onClick = onClick) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            if (leading != null) {
                leading()
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (subtitle.isNotBlank()) {
                    Text(
                        subtitle, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (trailing != null) trailing()
        }
    }
}
