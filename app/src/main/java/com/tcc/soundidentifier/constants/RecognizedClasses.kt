package com.tcc.soundidentifier.constants

data class RecognizedClass(
    val className: String,
    val notificationTitle: String,
    var isEnabled: Boolean,
    var vibration: Int
)