package com.neolauncher

/** Things only the Activity can do (permission prompts, role request, window chrome). */
interface HostActions {
    fun requestCalendarPermission()
    fun requestLocationPermission()
    fun setDefaultLauncher()
    fun applySystemBars(dark: Boolean, background: Int)
}
