package com.example.autoclockin

import android.app.Application
import android.content.Context
import androidx.work.WorkManager
import androidx.work.Configuration
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Executors

class AutoClockInApplication : Application(), Configuration.Provider {

    private val coroutineDispatcher: CoroutineDispatcher = Executors.newFixedThreadPool(4).asCoroutineDispatcher()

    override fun getWorkManagerConfiguration(): Configuration {
        return Configuration.Builder()
            .setTaskExecutor(coroutineDispatcher)
            .build()
    }

    override fun onCreate() {
        super.onCreate()
        // Initialize WorkManager (auto-initialized via ContentProvider)
    }

    companion object {
        @Volatile
        private var instance: AutoClockInApplication? = null

        fun getInstance(): AutoClockInApplication = instance!!

        fun init(context: Context) {
            instance = context.applicationContext as AutoClockInApplication
        }
    }
}