package com.tcc.soundidentifier.constants

/**
 * Represents a recognized sound class with its notification and vibration settings
 * 
 * @property className The unique identifier for the sound class
 * @property notificationTitle The title to display in notifications
 * @property isEnabled Whether this sound class should trigger notifications
 * @property vibration The vibration pattern to use (see Settings constants)
 */
data class RecognizedClass(
    val className: String,
    val notificationTitle: String,
    var isEnabled: Boolean = false,
    var vibration: Int = Settings.defaultVibration
)