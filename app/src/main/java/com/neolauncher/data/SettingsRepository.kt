package com.neolauncher.data

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.neoStore by preferencesDataStore(name = "neo_settings")

/** Every persisted setting key. */
object Keys {
    val THEME = stringPreferencesKey("theme")
    val ACCENT = stringPreferencesKey("accent")
    val H24 = booleanPreferencesKey("h24")
    val SECONDS = booleanPreferencesKey("seconds")
    val DATE_FORMAT = stringPreferencesKey("date_format")
    val UNIT = stringPreferencesKey("unit")
    val LOCATION_MODE = stringPreferencesKey("location_mode")
    val CITY = stringPreferencesKey("city")
    val LAT = doublePreferencesKey("lat")
    val LON = doublePreferencesKey("lon")
    val REFRESH = intPreferencesKey("refresh_min")
    val CALENDARS = stringSetPreferencesKey("calendars")
    val DOCK = stringPreferencesKey("dock")
    val SORT = stringPreferencesKey("sort")
    val RAIL = booleanPreferencesKey("rail")
    val AUTO_LAUNCH = booleanPreferencesKey("auto_launch")
    val HIDDEN = stringSetPreferencesKey("hidden")
    val ANIM = stringPreferencesKey("anim")
    val HAPTICS = booleanPreferencesKey("haptics")
}

class SettingsRepository(private val context: Context) {

    val settings: Flow<LauncherSettings> = context.neoStore.data
        .catch { emit(emptyPreferences()) }
        .map { p ->
            val d = LauncherSettings()
            LauncherSettings(
                theme = p.enumOf(Keys.THEME, d.theme),
                accent = p.enumOf(Keys.ACCENT, d.accent),
                use24h = p[Keys.H24] ?: d.use24h,
                showSeconds = p[Keys.SECONDS] ?: d.showSeconds,
                dateFormat = p.enumOf(Keys.DATE_FORMAT, d.dateFormat),
                unit = p.enumOf(Keys.UNIT, d.unit),
                locationMode = p.enumOf(Keys.LOCATION_MODE, d.locationMode),
                manualCity = p[Keys.CITY] ?: d.manualCity,
                manualLat = p[Keys.LAT] ?: d.manualLat,
                manualLon = p[Keys.LON] ?: d.manualLon,
                weatherRefreshMin = p[Keys.REFRESH] ?: d.weatherRefreshMin,
                calendarIds = p[Keys.CALENDARS]?.mapNotNull { it.toLongOrNull() }?.toSet() ?: d.calendarIds,
                dock = p[Keys.DOCK]?.let { if (it.isEmpty()) emptyList() else it.split("|") },
                drawerSort = p.enumOf(Keys.SORT, d.drawerSort),
                showRail = p[Keys.RAIL] ?: d.showRail,
                searchAutoLaunch = p[Keys.AUTO_LAUNCH] ?: d.searchAutoLaunch,
                hidden = p[Keys.HIDDEN] ?: d.hidden,
                anim = p.enumOf(Keys.ANIM, d.anim),
                haptics = p[Keys.HAPTICS] ?: d.haptics,
            )
        }

    suspend fun edit(block: (MutablePreferences) -> Unit) {
        context.neoStore.edit { block(it) }
    }

    suspend fun reset() {
        context.neoStore.edit { it.clear() }
    }

    private inline fun <reified E : Enum<E>> Preferences.enumOf(key: Preferences.Key<String>, default: E): E {
        val name = this[key] ?: return default
        return enumValues<E>().firstOrNull { it.name == name } ?: default
    }
}
