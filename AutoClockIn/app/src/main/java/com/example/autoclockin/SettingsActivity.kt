package com.example.autoclockin

import android.app.TimePickerDialog
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.autoclockin.databinding.ActivitySettingsBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.util.Calendar
import java.util.Locale

class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding
    private lateinit var prefs: Prefs

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefs = Prefs.getInstance(this)
        setupUI()
        loadSettings()
    }

    private fun setupUI() {
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = getString(R.string.settings_title)

        // Latitude
        binding.etLatitude.setText(prefs.workplaceLatitude.toString())
        binding.etLongitude.setText(prefs.workplaceLongitude.toString())
        binding.etGeofenceRadius.setText(prefs.geofenceRadius.toInt().toString())

        // Clock-in time
        binding.tvClockInTime.setOnClickListener { showTimePicker(true) }
        binding.tvClockOutTime.setOnClickListener { showTimePicker(false) }

        // Enabled days
        setupDaysCheckboxes()

        // Save button
        binding.btnSave.setOnClickListener { saveSettings() }

        // Get current location button
        binding.btnGetCurrentLocation.setOnClickListener { getCurrentLocation() }

        // Open accessibility settings
        binding.btnAccessibilitySettings.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        // Battery optimization
        binding.btnBatteryOptimization.setOnClickListener {
            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
            intent.data = android.net.Uri.parse("package:${packageName}")
            startActivity(intent)
        }
    }

    private fun loadSettings() {
        updateTimeDisplay()
        updateDaysCheckboxes()
    }

    private fun setupDaysCheckboxes() {
        val days = arrayOf(
            binding.cbMonday, binding.cbTuesday, binding.cbWednesday,
            binding.cbThursday, binding.cbFriday, binding.cbSaturday, binding.cbSunday
        )

        for ((index, cb) in days.withIndex()) {
            cb.setOnClickListener { updateEnabledDays() }
        }
    }

    private fun updateDaysCheckboxes() {
        val days = arrayOf(
            binding.cbMonday, binding.cbTuesday, binding.cbWednesday,
            binding.cbThursday, binding.cbFriday, binding.cbSaturday, binding.cbSunday
        )

        val enabledDays = prefs.enabledDays
        // Bitmask: 1=Mon, 2=Tue, 4=Wed, 8=Thu, 16=Fri, 32=Sat, 64=Sun
        val dayBits = intArrayOf(1, 2, 4, 8, 16, 32, 64)

        for ((index, cb) in days.withIndex()) {
            cb.isChecked = (enabledDays and dayBits[index]) != 0
        }
    }

    private fun updateEnabledDays() {
        val days = arrayOf(
            binding.cbMonday, binding.cbTuesday, binding.cbWednesday,
            binding.cbThursday, binding.cbFriday, binding.cbSaturday, binding.cbSunday
        )

        val dayBits = intArrayOf(1, 2, 4, 8, 16, 32, 64)
        var result = 0

        for ((index, cb) in days.withIndex()) {
            if (cb.isChecked) result = result or dayBits[index]
        }

        prefs.enabledDays = result
    }

    private fun showTimePicker(isClockIn: Boolean) {
        val calendar = Calendar.getInstance()
        val currentMinutes = if (isClockIn) prefs.clockInTimeMinutes else prefs.clockOutTimeMinutes
        calendar.set(Calendar.HOUR_OF_DAY, currentMinutes / 60)
        calendar.set(Calendar.MINUTE, currentMinutes % 60)

        TimePickerDialog(this, { _, hour, minute ->
            val minutes = hour * 60 + minute
            if (isClockIn) {
                prefs.clockInTimeMinutes = minutes
            } else {
                prefs.clockOutTimeMinutes = minutes
            }
            updateTimeDisplay()
        }, calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE), true).show()
    }

    private fun updateTimeDisplay() {
        val clockInCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, prefs.clockInTimeMinutes / 60)
            set(Calendar.MINUTE, prefs.clockInTimeMinutes % 60)
        }
        val clockOutCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, prefs.clockOutTimeMinutes / 60)
            set(Calendar.MINUTE, prefs.clockOutTimeMinutes % 60)
        }

        val format = java.text.SimpleDateFormat("HH:mm", Locale.getDefault())
        binding.tvClockInTime.text = format.format(clockInCal.time)
        binding.tvClockOutTime.text = format.format(clockOutCal.time)
    }

    private fun getCurrentLocation() {
        // Check permission
        if (checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION), 2001)
            return
        }

        // Get last known location from prefs
        if (prefs.lastKnownLatitude != 0.0 && prefs.lastKnownLongitude != 0.0) {
            binding.etLatitude.setText(prefs.lastKnownLatitude.toString())
            binding.etLongitude.setText(prefs.lastKnownLongitude.toString())
            Toast.makeText(this, "Using last known location", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, "No location available yet. Auto clock-in will capture location on first run.", Toast.LENGTH_LONG).show()
        }
    }

    private fun saveSettings() {
        try {
            val lat = binding.etLatitude.text.toString().toDoubleOrNull()
            val lng = binding.etLongitude.text.toString().toDoubleOrNull()
            val radius = binding.etGeofenceRadius.text.toString().toIntOrNull()

            if (lat == null || lng == null) {
                Toast.makeText(this, "Please enter valid coordinates", Toast.LENGTH_SHORT).show()
                return
            }

            prefs.workplaceLatitude = lat
            prefs.workplaceLongitude = lng
            prefs.geofenceRadius = radius?.toFloat() ?: 100f

            // Update enabled days
            updateEnabledDays()

            Toast.makeText(this, getString(R.string.settings_saved), Toast.LENGTH_SHORT).show()
            finish()
        } catch (e: Exception) {
            Toast.makeText(this, "Error saving: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressed()
        return true
    }
}