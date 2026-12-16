package com.neolauncher.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.neolauncher.data.CalEvent
import com.neolauncher.data.CalendarState
import com.neolauncher.ui.components.BText
import com.neolauncher.ui.components.BrutalBox
import com.neolauncher.ui.components.PressRow
import com.neolauncher.ui.components.Rule
import com.neolauncher.ui.theme.LocalNeo
import com.neolauncher.ui.theme.displayStyle
import com.neolauncher.ui.theme.monoStyle
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Locale

private fun eventLabel(event: CalEvent, today: LocalDate, use24h: Boolean): String {
    val zone = ZoneId.systemDefault()
    val start = Instant.ofEpochMilli(event.begin).atZone(zone)
    val date = start.toLocalDate()
    val time = if (event.allDay) {
        "ALL DAY"
    } else {
        start.format(DateTimeFormatter.ofPattern(if (use24h) "HH:mm" else "h:mma", Locale.US)).uppercase(Locale.US)
    }
    return when {
        date.isAfter(today) && event.allDay -> date.format(DateTimeFormatter.ofPattern("EEE dd", Locale.getDefault())).uppercase()
        date == today || date.isBefore(today) -> time
        date == today.plusDays(1) -> "TMR $time"
        else -> date.format(DateTimeFormatter.ofPattern("EEE", Locale.getDefault())).uppercase() + " " + time
    }
}

@Composable
fun CalendarWidget(
    today: LocalDate,
    state: CalendarState,
    use24h: Boolean,
    maxEvents: Int,
    onOpenCalendar: () -> Unit,
    onEvent: (CalEvent) -> Unit,
    onAllow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val neo = LocalNeo.current
    val firstDay = WeekFields.of(Locale.getDefault()).firstDayOfWeek
    val weekStart = today.with(TemporalAdjusters.previousOrSame(firstDay))

    BrutalBox(modifier) {
        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PressRow(Modifier.fillMaxWidth().height(54.dp), onTap = { onOpenCalendar() }) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Today block: always inverted.
                    Column(
                        Modifier.size(54.dp).background(neo.fg),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        BText(today.dayOfMonth.toString(), displayStyle(28f, 0f), color = neo.bg)
                        BText(
                            today.format(DateTimeFormatter.ofPattern("MMM", Locale.getDefault())).uppercase(),
                            monoStyle(10f, bold = true, tracking = 1f), color = neo.bg,
                        )
                    }
                    Row(Modifier.weight(1f).fillMaxHeight()) {
                        for (i in 0 until 7) {
                            val d = weekStart.plusDays(i.toLong())
                            val isToday = d == today
                            Column(
                                Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .background(if (isToday) neo.fg else androidx.compose.ui.graphics.Color.Transparent),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                BText(
                                    d.dayOfWeek.getDisplayName(java.time.format.TextStyle.NARROW, Locale.getDefault()).uppercase(),
                                    monoStyle(10f, tracking = 0f),
                                    color = if (isToday) neo.bg else neo.dim,
                                )
                                BText(
                                    d.dayOfMonth.toString(),
                                    monoStyle(13f, bold = true, tracking = 0f),
                                    color = if (isToday) neo.bg else neo.fg,
                                )
                            }
                        }
                    }
                }
            }
            Rule()
            when (state) {
                CalendarState.NeedsPermission -> PressRow(Modifier.fillMaxWidth().height(28.dp), onTap = { onAllow() }) {
                    BText("ALLOW CALENDAR ACCESS", monoStyle(11f, bold = true, tracking = 1f), Modifier.padding(horizontal = 6.dp))
                }
                is CalendarState.Ready -> {
                    if (state.events.isEmpty()) {
                        BText("NO EVENTS", monoStyle(11f, bold = true, tracking = 1f), Modifier.padding(horizontal = 6.dp, vertical = 4.dp), color = neo.dim)
                    } else {
                        Column {
                            state.events.take(maxEvents).forEach { event ->
                                PressRow(Modifier.fillMaxWidth().height(28.dp), onTap = { onEvent(event) }) {
                                    Row(Modifier.fillMaxSize().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        BText(eventLabel(event, today, use24h), monoStyle(11f, bold = true, tracking = 0.5f), Modifier.width(82.dp))
                                        BText(event.title.uppercase(), monoStyle(11f, tracking = 0.5f), Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
