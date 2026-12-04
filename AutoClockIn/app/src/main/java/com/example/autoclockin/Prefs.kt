package com.example.autoclockin

import android.content.Context
import android.content.SharedPreferences

class Prefs(private val prefs: SharedPreferences) {

    companion object {
        private const val PREFS_NAME = "autoclockin_prefs"
        fun getInstance(context: Context): Prefs = Prefs(context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE))
    }

    // Workplace location
    var workplaceLatitude: Double
        get() = prefs.getFloat("workplace_lat", 0f).toDouble()
        set(value) = prefs.edit().putFloat("workplace_lat", value.toFloat()).apply()

    var workplaceLongitude: Double
        get() = prefs.getFloat("workplace_lng", 0f).toDouble()
        set(value) = prefs.edit().putFloat("workplace_lng", value.toFloat()).apply()

    var geofenceRadius: Float
        get() = prefs.getFloat("geofence_radius", 100f)
        set(value) = prefs.edit().putFloat("geofence_radius", value).apply()

    // Schedule times (in minutes from midnight)
    var clockInTimeMinutes: Int
        get() = prefs.getInt("clock_in_time", 9 * 60) // Default 9:00 AM
        set(value) = prefs.edit().putInt("clock_in_time", value).apply()

    var clockOutTimeMinutes: Int
        get() = prefs.getInt("clock_out_time", 18 * 60) // Default 6:00 PM
        set(value) = prefs.edit().putInt("clock_out_time", value).apply()

    // Enabled days (bitmask: 1=Mon, 2=Tue, 4=Wed, 8=Thu, 16=Fri, 32=Sat, 64=Sun)
    var enabledDays: Int
        get() = prefs.getInt("enabled_days", 31) // Default Mon-Fri
        set(value) = prefs.edit().putInt("enabled_days", value).apply()

    // Auto clock-in enabled
    var autoClockInEnabled: Boolean
        get() = prefs.getBoolean("auto_enabled", false)
        set(value) = prefs.edit().putBoolean("auto_enabled", value).apply()

    // Awaiting Keka click (for accessibility service)
    var awaitingKekaClick: Boolean
        get() = prefs.getBoolean("awaiting_keka_click", false)
        set(value) = prefs.edit().putBoolean("awaiting_keka_click", value).apply()

    // Last known location (for geo-fence)
    var lastKnownLatitude: Double
        get() = prefs.getFloat("last_lat", 0f).toDouble()
        set(value) = prefs.edit().putFloat("last_lat", value.toFloat()).apply()

    var lastKnownLongitude: Double
        get() = prefs.getFloat("last_lng", 0f).toDouble()
        set(value) = prefs.edit().putFloat("last_lng", value.toFloat()).apply()

    // Logs (stored as JSON string)
    var logsJson: String
        get() = prefs.getString("logs_json", "[]")!!
        set(value) = prefs.edit().putString("logs_json", value).apply()
}