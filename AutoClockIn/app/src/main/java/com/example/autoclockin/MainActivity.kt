package com.example.autoclockin

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import androidx.work.WorkInfo
import com.example.autoclockin.databinding.ActivityMainBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.switchmaterial.SwitchMaterial
import java.util.concurrent.TimeUnit

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var prefs: Prefs
    private lateinit var logAdapter: LogAdapter
    private val LOCATION_PERMISSION_REQUEST = 1001
    private val ACCESSIBILITY_SETTINGS_REQUEST = 1002

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefs = Prefs.getInstance(this)
        setupUI()
        setupObservers()
        checkPermissions()
        updateUI()
    }

    private fun setupUI() {
        // RecyclerView for logs
        logAdapter = LogAdapter(emptyList())
        binding.rvLogs.layoutManager = LinearLayoutManager(this)
        binding.rvLogs.adapter = logAdapter

        // Toggle button
        binding.btnToggle.setOnClickListener { toggleAutoClockIn() }

        // Open Keka button
        binding.btnOpenKeka.setOnClickListener { openKekaApp() }

        // Test accessibility click
        binding.btnTestClick.setOnClickListener { testAccessibilityClick() }

        // Settings button
        binding.btnSettings.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        // Refresh logs button (long press on logs title)
        binding.tvLogsTitle.setOnLongClickListener {
            refreshLogs()
            true
        }
    }

    private fun setupObservers() {
        // Observe WorkManager status
        WorkManager.getInstance(this)
            .getWorkInfosByTagLiveData("clock_in_periodic_work")
            .observe(this) { workInfos ->
                if (workInfos.isNotEmpty()) {
                    val workInfo = workInfos[0]
                    updateNextRunTime(workInfo)
                }
            }

        // Refresh logs when activity resumes
        lifecycle.addObserver(object : LifecycleEventObserver {
            override fun onStateChanged(source: LifecycleOwner, event: Lifecycle.Event) {
                if (event == Lifecycle.Event.ON_RESUME) {
                    refreshLogs()
                    updateUI()
                }
            }
        })
    }

    private fun checkPermissions() {
        // Check location permission
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), LOCATION_PERMISSION_REQUEST)
        }

        // Check notification permission (Android 13+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1003)
            }
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == LOCATION_PERMISSION_REQUEST) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, "Location permission granted", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Location permission required for geo-fencing", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun toggleAutoClockIn() {
        val newState = !prefs.autoClockInEnabled
        prefs.autoClockInEnabled = newState

        if (newState) {
            // Enable: schedule work
            schedulePeriodicWork()
            checkAccessibilityService()
        } else {
            // Disable: cancel work
            WorkManager.getInstance(this).cancelUniqueWork("clock_in_periodic_work")
            LogManager.addLog(prefs, "Auto clock-in disabled by user", LogType.INFO)
        }
        updateUI()
        refreshLogs()
    }

    private fun schedulePeriodicWork() {
        // Check if workplace coordinates are set
        if (prefs.workplaceLatitude == 0.0 && prefs.workplaceLongitude == 0.0) {
            showWorkplaceCoordinatesDialog()
            prefs.autoClockInEnabled = false
            updateUI()
            return
        }

        val initialDelay = calculateInitialDelay(prefs.clockInTimeMinutes)

        val workRequest = PeriodicWorkRequestBuilder<ClockInWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(initialDelay, TimeUnit.MILLISECONDS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "clock_in_periodic_work",
            ExistingPeriodicWorkPolicy.KEEP,
            workRequest
        )

        LogManager.addLog(prefs, "Auto clock-in enabled, scheduled", LogType.SUCCESS)
    }

    private fun calculateInitialDelay(clockInTimeMinutes: Int): Long {
        val calendar = java.util.Calendar.getInstance()
        val currentMinutes = calendar.get(java.util.Calendar.HOUR_OF_DAY) * 60 + calendar.get(java.util.Calendar.MINUTE)
        val targetMinutes = clockInTimeMinutes

        var delayMinutes = targetMinutes - currentMinutes
        if (delayMinutes <= 0) {
            delayMinutes += 24 * 60
        }
        return delayMinutes * 60 * 1000L
    }

    private fun checkAccessibilityService() {
        // Check if accessibility service is enabled
        val enabled = isAccessibilityServiceEnabled()
        if (!enabled) {
            new MaterialAlertDialogBuilder(this)
                .setTitle("Accessibility Service Required")
                .setMessage("Please enable 'Auto Clock In Service' in Settings > Accessibility for auto clock-in to work.")
                .setPositiveButton("Open Settings") { _, _ ->
                    val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                    startActivityForResult(intent, ACCESSIBILITY_SETTINGS_REQUEST)
                }
                .setNegativeButton("Later", null)
                .show()
        }
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val accessibilityManager = getSystemService(android.content.Context.ACCESSIBILITY_SERVICE) as android.view.accessibility.AccessibilityManager
        val services = accessibilityManager.getEnabledAccessibilityServiceList(android.view.accessibility.AccessibilityServiceInfo.FEEDBACK_GENERIC)
        return services.any { it.id.contains("ClockInAccessibilityService") }
    }

    private fun openKekaApp() {
        val packageName = "com.keka.attendance"
        val intent = packageManager.getLaunchIntentForPackage(packageName)
        if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
            prefs.awaitingKekaClick = true
            LogManager.addLog(prefs, "Opened Keka manually", LogType.INFO)
        } else {
            // Open Play Store
            val playStoreIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName"))
            startActivity(playStoreIntent)
        }
    }

    private fun testAccessibilityClick() {
        // Manually trigger accessibility service to look for clock-in button
        prefs.awaitingKekaClick = true
        openKekaApp()
        Toast.makeText(this, "Opened Keka - accessibility service will attempt click", Toast.LENGTH_SHORT).show()
    }

    private fun showWorkplaceCoordinatesDialog() {
        new MaterialAlertDialogBuilder(this)
            .setTitle("Workplace Location Required")
            .setMessage("Please set your workplace coordinates in Settings first. Get coordinates from Google Maps (right-click > What's here?).")
            .setPositiveButton("Open Settings") { _, _ ->
                startActivity(Intent(this, SettingsActivity::class.java))
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun updateUI() {
        val enabled = prefs.autoClockInEnabled
        binding.tvStatus.text = if (enabled) getString(R.string.status_enabled) else getString(R.string.status_disabled)
        binding.tvStatus.setTextColor(if (enabled) ContextCompat.getColor(this, R.color.green) else ContextCompat.getColor(this, R.color.red))
        binding.btnToggle.text = if (enabled) getString(R.string.btn_disable) else getString(R.string.btn_enable)

        // Check accessibility service
        val accessibilityEnabled = isAccessibilityServiceEnabled()
        if (!accessibilityEnabled && enabled) {
            binding.tvStatus.text = "⚠ Accessibility service not enabled"
            binding.tvStatus.setTextColor(ContextCompat.getColor(this, R.color.orange))
        }
    }

    private fun updateNextRunTime(workInfo: WorkInfo) {
        // WorkManager doesn't directly expose next run time for periodic work
        // We calculate it based on schedule
        val calendar = java.util.Calendar.getInstance()
        val clockInMinutes = prefs.clockInTimeMinutes
        calendar.set(java.util.Calendar.HOUR_OF_DAY, clockInMinutes / 60)
        calendar.set(java.util.Calendar.MINUTE, clockInMinutes % 60)
        calendar.set(java.util.Calendar.SECOND, 0)

        if (calendar.timeInMillis <= System.currentTimeMillis()) {
            calendar.add(java.util.Calendar.DAY_OF_MONTH, 1)
        }

        val sdf = java.text.SimpleDateFormat("MMM dd, HH:mm", java.util.Locale.getDefault())
        binding.tvNextRun.text = "Next run: ${sdf.format(calendar.time)}"
    }

    private fun refreshLogs() {
        val logs = LogManager.getLogs(prefs)
        logAdapter = LogAdapter(logs)
        binding.rvLogs.adapter = logAdapter
    }
}