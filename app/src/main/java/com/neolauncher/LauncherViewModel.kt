package com.neolauncher

import android.app.Application
import android.content.ContentUris
import android.content.Intent
import android.graphics.Rect
import android.net.Uri
import android.provider.AlarmClock
import android.provider.CalendarContract
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.neolauncher.data.AppEntry
import com.neolauncher.data.AppRepository
import com.neolauncher.data.BatteryState
import com.neolauncher.data.CalEvent
import com.neolauncher.data.CalendarInfo
import com.neolauncher.data.CalendarRepository
import com.neolauncher.data.CalendarState
import com.neolauncher.data.CityStatus
import com.neolauncher.data.Keys
import com.neolauncher.data.LauncherSettings
import com.neolauncher.data.LocationMode
import com.neolauncher.data.MAX_DOCK
import com.neolauncher.data.SettingsRepository
import com.neolauncher.data.WeatherRepository
import com.neolauncher.data.WeatherState
import com.neolauncher.data.batteryFlow
import com.neolauncher.data.sortApps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsRepo = SettingsRepository(application)
    private val appRepo = AppRepository(application)
    private val weatherRepo = WeatherRepository(application)
    private val calendarRepo = CalendarRepository(application)

    /** Null until DataStore has delivered the first value. */
    val settings: StateFlow<LauncherSettings?> =
        settingsRepo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Emits when the Home button is pressed while the launcher is already open. */
    val homePressed = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    // ---- Apps -------------------------------------------------------------------------------

    /** Every launchable app, A-Z, including hidden ones (for settings pickers). */
    val allApps: StateFlow<List<AppEntry>> = appRepo.apps

    /** Apps shown in the drawer: hidden ones removed, user sort applied. */
    val visibleApps: StateFlow<List<AppEntry>> =
        combine(appRepo.apps, settings.filterNotNull()) { apps, s ->
            sortApps(apps.filter { it.key !in s.hidden }, s.drawerSort)
        }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val defaultDock by lazy { appRepo.defaultDockPackages() }

    val dockApps: StateFlow<List<AppEntry>> =
        combine(appRepo.apps, settings.filterNotNull()) { apps, s ->
            val saved = s.dock
            if (saved != null) {
                val byKey = apps.associateBy { it.key }
                saved.mapNotNull { byKey[it] }
            } else {
                defaultDock
                    .mapNotNull { pkg -> apps.firstOrNull { it.packageName == pkg && !it.isWork } }
                    .distinct()
                    .take(MAX_DOCK)
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun launch(app: AppEntry, bounds: Rect) = appRepo.launch(app, bounds)
    fun showInfo(app: AppEntry, bounds: Rect) = appRepo.showInfo(app, bounds)
    fun uninstall(app: AppEntry) = appRepo.uninstall(app)

    // ---- Battery ----------------------------------------------------------------------------

    val battery: StateFlow<BatteryState> =
        batteryFlow(application).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BatteryState())

    // ---- Weather ----------------------------------------------------------------------------

    private val _weather = MutableStateFlow<WeatherState>(weatherRepo.cached() ?: WeatherState.Loading)
    val weather: StateFlow<WeatherState> = _weather.asStateFlow()

    private val _weatherRefreshing = MutableStateFlow(false)
    val weatherRefreshing: StateFlow<Boolean> = _weatherRefreshing.asStateFlow()

    private val weatherTick = MutableStateFlow(0)

    private data class WeatherKey(
        val auto: Boolean,
        val city: String,
        val lat: Double,
        val lon: Double,
        val refreshMin: Int,
        val tick: Int,
    )

    fun refreshWeather() {
        weatherTick.value = weatherTick.value + 1
    }

    // ---- Calendar ---------------------------------------------------------------------------

    private val _calendar = MutableStateFlow<CalendarState>(CalendarState.NeedsPermission)
    val calendar: StateFlow<CalendarState> = _calendar.asStateFlow()

    private val calendarTick = MutableStateFlow(0)

    private val _calendars = MutableStateFlow<List<CalendarInfo>>(emptyList())
    val calendars: StateFlow<List<CalendarInfo>> = _calendars.asStateFlow()

    fun loadCalendars() {
        viewModelScope.launch { _calendars.value = calendarRepo.calendars() }
    }

    // ---- City search ------------------------------------------------------------------------

    private val _cityStatus = MutableStateFlow(CityStatus.IDLE)
    val cityStatus: StateFlow<CityStatus> = _cityStatus.asStateFlow()

    fun setManualCity(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            _cityStatus.value = CityStatus.SEARCHING
            val found = weatherRepo.geocode(name.trim())
            if (found == null) {
                _cityStatus.value = CityStatus.NOT_FOUND
            } else {
                settingsRepo.edit {
                    it[Keys.CITY] = found.third.uppercase()
                    it[Keys.LAT] = found.first
                    it[Keys.LON] = found.second
                }
                _cityStatus.value = CityStatus.SAVED
            }
        }
    }

    init {
        viewModelScope.launch {
            combine(settings.filterNotNull(), weatherTick) { s, tick ->
                WeatherKey(
                    s.locationMode == LocationMode.AUTO, s.manualCity, s.manualLat, s.manualLon,
                    s.weatherRefreshMin, tick,
                )
            }.distinctUntilChanged().collectLatest { key ->
                while (true) {
                    _weatherRefreshing.value = true
                    val result = weatherRepo.fetch(key.auto, key.city, key.lat, key.lon)
                    val previous = _weather.value
                    _weather.value =
                        if (result is WeatherState.Offline && previous is WeatherState.Ready) previous else result
                    _weatherRefreshing.value = false
                    delay(if (result is WeatherState.Offline) 60_000L else key.refreshMin * 60_000L)
                }
            }
        }

        viewModelScope.launch {
            combine(settings.filterNotNull(), calendarTick) { s, _ -> s.calendarIds }
                .distinctUntilChanged()
                .collectLatest { ids ->
                    while (true) {
                        _calendar.value = if (calendarRepo.hasPermission()) {
                            CalendarState.Ready(calendarRepo.upcoming(ids))
                        } else {
                            CalendarState.NeedsPermission
                        }
                        delay(60_000L)
                    }
                }
        }
    }

    fun onResume() {
        calendarTick.value = calendarTick.value + 1
    }

    fun onPermissionsChanged() {
        calendarTick.value = calendarTick.value + 1
        refreshWeather()
        loadCalendars()
    }

    // ---- Settings mutations -----------------------------------------------------------------

    fun <T> set(key: Preferences.Key<T>, value: T) {
        viewModelScope.launch { settingsRepo.edit { it[key] = value } }
    }

    fun setEnum(key: Preferences.Key<String>, value: Enum<*>) = set(key, value.name)

    fun setDock(keys: List<String>) = set(Keys.DOCK, keys.take(MAX_DOCK).joinToString("|"))

    fun toggleHidden(key: String) {
        val current = settings.value?.hidden ?: return
        set(Keys.HIDDEN, if (key in current) current - key else current + key)
    }

    fun setCalendars(ids: Set<Long>) = set(Keys.CALENDARS, ids.map { it.toString() }.toSet())

    fun resetSettings() {
        viewModelScope.launch { settingsRepo.reset() }
    }

    // ---- Intents ----------------------------------------------------------------------------

    fun openCalendar() = start(
        Intent(Intent.ACTION_VIEW, Uri.parse("content://com.android.calendar/time/${System.currentTimeMillis()}")),
    )

    fun openEvent(event: CalEvent) = start(
        Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, event.id)),
    )

    fun openClock() = start(Intent(AlarmClock.ACTION_SHOW_ALARMS))

    private fun start(intent: Intent) {
        runCatching {
            getApplication<Application>().startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
