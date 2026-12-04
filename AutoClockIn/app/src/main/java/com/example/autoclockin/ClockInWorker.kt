package com.example.autoclockin

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import java.util.concurrent.TimeUnit

class ClockInWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    private val prefs = Prefs.getInstance(applicationContext)
    private val fusedLocationClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(applicationContext)

    // Notification channel
    private val NOTIFICATION_CHANNEL_ID = "autoclockin_channel"
    private val NOTIFICATION_ID = 1001

    override suspend fun doWork(): Result {
        return try {
            // Check if auto clock-in is enabled
            if (!prefs.autoClockInEnabled) {
                LogManager.addLog(prefs, "Auto clock-in disabled, skipping", LogType.INFO)
                return Result.success()
            }

            // Check if today is an enabled day
            if (!isTodayEnabled()) {
                LogManager.addLog(prefs, "Today not in enabled days, skipping", LogType.INFO)
                return Result.success()
            }

            // Check if within clock-in time window
            if (!isWithinClockInWindow()) {
                LogManager.addLog(prefs, "Outside clock-in time window, skipping", LogType.INFO)
                return Result.success()
            }

            // Create notification channel
            createNotificationChannel()

            // Get current location
            val currentLocation = getCurrentLocation()

            // Check if at workplace
            if (!isAtWorkplace(currentLocation)) {
                val distance = distanceToWorkplace(currentLocation)
                LogManager.addLog(prefs, "Skipped - not at workplace location (${distance.toInt()}m away)", LogType.WARNING)
                return Result.success()
            }

            // At workplace - proceed with clock-in
            LogManager.addLog(prefs, "At workplace location, proceeding with clock-in", LogType.INFO)

            // Ensure location is enabled
            ensureLocationEnabled()

            // Small delay for GPS to settle
            delay(2000)

            // Launch Keka
            launchKekaApp()

            // Signal accessibility service to click
            prefs.awaitingKekaClick = true
            LogManager.addLog(prefs, "Launched Keka, awaiting accessibility click", LogType.INFO)

            // Show notification
            showNotification("Clock-In Triggered", "Auto clock-in initiated at workplace")

            Result.success()
        } catch (e: Exception) {
            LogManager.addLog(prefs, "Error: ${e.message}", LogType.ERROR)
            Result.retry()
        }
    }

    private fun isTodayEnabled(): Boolean {
        val calendar = java.util.Calendar.getInstance()
        val dayOfWeek = calendar.get(java.util.Calendar.DAY_OF_WEEK)
        // Convert to bitmask: 1=Sun, 2=Mon, 4=Tue, 8=Wed, 16=Thu, 32=Fri, 64=Sat
        val dayBit = when (dayOfWeek) {
            java.util.Calendar.SUNDAY -> 64
            java.util.Calendar.MONDAY -> 1
            java.util.Calendar.TUESDAY -> 2
            java.util.Calendar.WEDNESDAY -> 4
            java.util.Calendar.THURSDAY -> 8
            java.util.Calendar.FRIDAY -> 16
            java.util.Calendar.SATURDAY -> 32
            else -> 0
        }
        return (prefs.enabledDays and dayBit) != 0
    }

    private fun isWithinClockInWindow(): Boolean {
        val calendar = java.util.Calendar.getInstance()
        val currentMinutes = calendar.get(java.util.Calendar.HOUR_OF_DAY) * 60 + calendar.get(java.util.Calendar.MINUTE)
        // Allow 30 minute window before and after scheduled time
        return currentMinutes >= (prefs.clockInTimeMinutes - 30) && currentMinutes <= (prefs.clockInTimeMinutes + 30)
    }

    private suspend fun getCurrentLocation(): Location {
        // Check permissions
        if (ActivityCompat.checkSelfPermission(applicationContext, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
            ActivityCompat.checkSelfPermission(applicationContext, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            throw SecurityException("Location permission not granted")
        }

        // Try to get last known location first
        val lastLocationDeferred = CompletableDeferred<Location?>()
        fusedLocationClient.lastLocation.addOnSuccessListener { location ->
            lastLocationDeferred.complete(location)
        }.addOnFailureListener { lastLocationDeferred.complete(null) }

        val lastLocation = lastLocationDeferred.await()
        if (lastLocation != null) {
            // Update last known location
            prefs.lastKnownLatitude = lastLocation.latitude
            prefs.lastKnownLongitude = lastLocation.longitude
            return lastLocation
        }

        // Request fresh location
        return requestFreshLocation()
    }

    private suspend fun requestFreshLocation(): Location {
        val locationRequest = LocationRequest.create().apply {
            priority = LocationRequest.PRIORITY_HIGH_ACCURACY
            interval = 5000
            fastestInterval = 2000
            maxWaitTime = 10000
        }

        val deferred = CompletableDeferred<Location>()
        val cancellationTokenSource = CancellationTokenSource()
        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { location ->
                    if (!deferred.isCompleted) {
                        deferred.complete(location)
                    }
                }
            }
        }

        fusedLocationClient.requestLocationUpdates(
            locationRequest,
            callback,
            Looper.getMainLooper()
        )

        try {
            val location = deferred.await()
            prefs.lastKnownLatitude = location.latitude
            prefs.lastKnownLongitude = location.longitude
            return location
        } finally {
            fusedLocationClient.removeLocationUpdates(callback)
            cancellationTokenSource.cancel()
        }
    }

    private fun isAtWorkplace(location: Location): Boolean {
        val workplaceLoc = Location("workplace").apply {
            latitude = prefs.workplaceLatitude
            longitude = prefs.workplaceLongitude
        }
        return location.distanceTo(workplaceLoc) <= prefs.geofenceRadius
    }

    private fun distanceToWorkplace(location: Location): Float {
        val workplaceLoc = Location("workplace").apply {
            latitude = prefs.workplaceLatitude
            longitude = prefs.workplaceLongitude
        }
        return location.distanceTo(workplaceLoc)
    }

    private fun ensureLocationEnabled() {
        val locationManager = applicationContext.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val gpsEnabled = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
        val networkEnabled = locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)

        if (!gpsEnabled || !networkEnabled) {
            val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            applicationContext.startActivity(intent)
        }
    }

    private fun launchKekaApp() {
        val packageName = "com.keka.attendance"
        val intent = applicationContext.packageManager.getLaunchIntentForPackage(packageName)
        if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
            applicationContext.startActivity(intent)
        } else {
            throw RuntimeException("Keka app not found")
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                "Auto Clock In",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Notifications for auto clock-in events"
            }
            val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun showNotification(title: String, message: String) {
        val notification = NotificationCompat.Builder(applicationContext, NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID, notification)
    }
}