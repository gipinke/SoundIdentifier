package com.tcc.soundidentifier.ui

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.navigation.compose.rememberNavController
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import com.tcc.soundidentifier.R
import com.tcc.soundidentifier.ui.navigation.AppNavigation
import com.tcc.soundidentifier.ui.theme.SoundIdentifierTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

// Force light theme to avoid dark mode issues
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)

        // Initialize the application
        initializeSoundIdentifier()

        // Set up the Compose UI
        setContent {
            SoundIdentifierTheme {
                Scaffold { padding ->
                    Surface(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        val navController = rememberNavController()
                        AppNavigation(navController = navController)
                    }
                }
            }
        }
    }

    /**
     * Initializes the Sound Identifier application
     */
    private fun initializeSoundIdentifier() {
        Log.d(TAG, "Initializing Sound Identifier")

        try {
            // Create notification channel for Android O and above
            createNotificationChannel()

            // Initialize Python environment
            initializePythonEnvironment()

            Log.i(TAG, "Sound Identifier initialized successfully")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize Sound Identifier: ${e.message}", e)
            throw e
        }
    }

    /**
     * Creates the notification channel for foreground service
     */
    private fun createNotificationChannel() {
        try {
            val notificationChannel = NotificationChannel(
                getString(R.string.notification_channel_id),
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                setShowBadge(false)
                description = getString(R.string.notification_channel_description)
                enableLights(false)
                enableVibration(false)
            }

            val notificationManager =
                getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(notificationChannel)

            Log.d(TAG, "Notification channel created successfully")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to create notification channel: ${e.message}", e)
            // Don't throw here as notification channel is not critical for app startup
        }
    }

    /**
     * Initializes the Python environment for audio processing
     */
    private fun initializePythonEnvironment() {
        try {
            if (!Python.isStarted()) {
                Python.start(AndroidPlatform(this))
                Log.d(TAG, "Python environment initialized successfully")
            } else {
                Log.d(TAG, "Python environment already initialized")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize Python environment: ${e.message}", e)
            throw e
        }
    }

    /**
     * Handles initialization errors gracefully
     */

    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "MainActivity destroyed")
    }

    companion object {
        private const val TAG = "MainActivity"
    }
}