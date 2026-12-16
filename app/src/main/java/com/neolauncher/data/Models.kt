package com.neolauncher.data

import android.content.ComponentName
import android.os.UserHandle

/** One launchable activity, for the primary user or a work profile. */
data class AppEntry(
    val key: String,
    val label: String,
    val packageName: String,
    val component: ComponentName,
    val user: UserHandle,
    val isWork: Boolean,
    val installTime: Long,
)

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class AccentChoice(val argb: Long?) {
    ORANGE(0xFFFF3B1F),
    BLUE(0xFF2B4CFF),
    YELLOW(0xFFFFD400),
    GREEN(0xFF00B84A),
    OFF(null),
}

enum class DateFormat { DAY_MON_DD, DD_MM_YYYY, ISO }
enum class TempUnit { C, F }
enum class LocationMode { AUTO, MANUAL }
enum class DrawerSort { A_Z, Z_A, NEWEST }
enum class AnimMode { FULL, REDUCED, OFF }

const val MAX_DOCK = 5

data class LauncherSettings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val accent: AccentChoice = AccentChoice.ORANGE,
    val use24h: Boolean = true,
    val showSeconds: Boolean = false,
    val dateFormat: DateFormat = DateFormat.DAY_MON_DD,
    val unit: TempUnit = TempUnit.C,
    val locationMode: LocationMode = LocationMode.AUTO,
    val manualCity: String = "",
    val manualLat: Double = 0.0,
    val manualLon: Double = 0.0,
    val weatherRefreshMin: Int = 30,
    /** Empty set means "all calendars". */
    val calendarIds: Set<Long> = emptySet(),
    /** Ordered app keys. Null means the dock was never edited (defaults are used). */
    val dock: List<String>? = null,
    val drawerSort: DrawerSort = DrawerSort.A_Z,
    val showRail: Boolean = true,
    val searchAutoLaunch: Boolean = true,
    val hidden: Set<String> = emptySet(),
    val anim: AnimMode = AnimMode.FULL,
    val haptics: Boolean = true,
)

sealed interface WeatherState {
    data object Loading : WeatherState
    data object NeedsPermission : WeatherState
    data object NoLocation : WeatherState
    data object Offline : WeatherState
    data class Ready(val tempC: Double, val code: Int, val place: String, val fetchedAt: Long) : WeatherState
}

data class CalEvent(val id: Long, val title: String, val begin: Long, val end: Long, val allDay: Boolean)
data class CalendarInfo(val id: Long, val name: String)

sealed interface CalendarState {
    data object NeedsPermission : CalendarState
    data class Ready(val events: List<CalEvent>) : CalendarState
}

data class BatteryState(val level: Int = 0, val charging: Boolean = false)

enum class CityStatus { IDLE, SEARCHING, NOT_FOUND, SAVED }

private fun startsWithLetter(a: AppEntry) = a.label.firstOrNull()?.isLetter() == true

/** Sorts apps for the drawer. Labels that do not start with a letter go last for A-Z. */
fun sortApps(apps: List<AppEntry>, order: DrawerSort): List<AppEntry> {
    val az = compareBy<AppEntry>({ !startsWithLetter(it) }, { it.label.lowercase() })
    return when (order) {
        DrawerSort.A_Z -> apps.sortedWith(az)
        DrawerSort.Z_A -> apps.sortedWith(az.reversed())
        DrawerSort.NEWEST -> apps.sortedByDescending { it.installTime }
    }
}
