package com.tcc.soundidentifier.constants

/**
 * Manages user preferences and settings for sound recognition
 * This object holds the current state of user settings
 */
object UserData {
    var firebaseToken: String? = ""
    var dogBark = true
    var carHorn = true
    var gunShot = true
    var siren = true
    var dogBarkVibration = 0
    var carHornVibration = 0
    var gunShotVibration = 0
    var sirenVibration = 0
}