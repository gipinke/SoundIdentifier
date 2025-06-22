package com.tcc.soundidentifier.ui.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tcc.soundidentifier.constants.UserData
import com.tcc.soundidentifier.database.repository.UserSettingsRepository
import com.tcc.soundidentifier.database.table.UserSettingsTableModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SoundSetting(
    val enabled: Boolean,
    val vibrationType: Int
)

data class SettingsState(
    val dogBark: SoundSetting,
    val carHorn: SoundSetting,
    val gunShot: SoundSetting,
    val siren: SoundSetting
)

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val userSettingsRepository = UserSettingsRepository.getInstance(application)

    private val _settingsState = MutableStateFlow(
        SettingsState(
            dogBark = SoundSetting(UserData.dogBark, UserData.dogBarkVibration),
            carHorn = SoundSetting(UserData.carHorn, UserData.carHornVibration),
            gunShot = SoundSetting(UserData.gunShot, UserData.gunShotVibration),
            siren = SoundSetting(UserData.siren, UserData.sirenVibration)
        )
    )

    val settingsState: StateFlow<SettingsState> = _settingsState.asStateFlow()
    val showVibrationSection: StateFlow<Boolean> = _settingsState.map { state ->
        state.dogBark.enabled || state.carHorn.enabled || state.gunShot.enabled || state.siren.enabled
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private fun toggleSound(
        soundType: String,
        enabled: Boolean,
        updateUserData: (Boolean) -> Unit
    ) {
        Log.d(TAG, "Clicou em $soundType: $enabled")

        _settingsState.value = _settingsState.value.copy(
            dogBark = if (soundType == "dogBark") _settingsState.value.dogBark.copy(enabled = enabled) else _settingsState.value.dogBark,
            carHorn = if (soundType == "carHorn") _settingsState.value.carHorn.copy(enabled = enabled) else _settingsState.value.carHorn,
            gunShot = if (soundType == "gunShot") _settingsState.value.gunShot.copy(enabled = enabled) else _settingsState.value.gunShot,
            siren = if (soundType == "siren") _settingsState.value.siren.copy(enabled = enabled) else _settingsState.value.siren
        )

        updateUserData(enabled)
        insertEnableSoundsInDatabase()
    }

    private fun setVibration(
        soundType: String,
        position: Int,
        updateUserData: (Int) -> Unit
    ) {
        if (position == getCurrentVibration(soundType)) return
        Log.d(TAG, "Clicou em $soundType")

        _settingsState.value = _settingsState.value.copy(
            dogBark = if (soundType == "dogBark") _settingsState.value.dogBark.copy(vibrationType = position) else _settingsState.value.dogBark,
            carHorn = if (soundType == "carHorn") _settingsState.value.carHorn.copy(vibrationType = position) else _settingsState.value.carHorn,
            gunShot = if (soundType == "gunShot") _settingsState.value.gunShot.copy(vibrationType = position) else _settingsState.value.gunShot,
            siren = if (soundType == "siren") _settingsState.value.siren.copy(vibrationType = position) else _settingsState.value.siren
        )

        updateUserData(position)
        insertEnableSoundsInDatabase()
    }

    private fun getCurrentVibration(soundType: String): Int {
        return when (soundType) {
            "dogBark" -> _settingsState.value.dogBark.vibrationType
            "carHorn" -> _settingsState.value.carHorn.vibrationType
            "gunShot" -> _settingsState.value.gunShot.vibrationType
            "siren" -> _settingsState.value.siren.vibrationType
            else -> 0
        }
    }

    // Sound toggle functions
    fun toggleDogBark(enabled: Boolean) {
        toggleSound("dogBark", enabled) { UserData.dogBark = it }
    }

    fun toggleCarHorn(enabled: Boolean) {
        toggleSound("carHorn", enabled) { UserData.carHorn = it }
    }

    fun toggleGunShot(enabled: Boolean) {
        toggleSound("gunShot", enabled) { UserData.gunShot = it }
    }

    fun toggleSiren(enabled: Boolean) {
        toggleSound("siren", enabled) { UserData.siren = it }
    }

    // Vibration selection functions
    fun setDogBarkVibration(position: Int) {
        setVibration("dogBark", position) { UserData.dogBarkVibration = it }
    }

    fun setCarHornVibration(position: Int) {
        setVibration("carHorn", position) { UserData.carHornVibration = it }
    }

    fun setGunShotVibration(position: Int) {
        setVibration("gunShot", position) { UserData.gunShotVibration = it }
    }

    fun setSirenVibration(position: Int) {
        setVibration("siren", position) { UserData.sirenVibration = it }
    }

    private fun insertEnableSoundsInDatabase() {
        Log.d(TAG, "Inserindo no BD")
        viewModelScope.launch {
            userSettingsRepository.insertUserSettings(
                UserSettingsTableModel(
                    UserData.dogBark,
                    UserData.dogBarkVibration,
                    UserData.gunShot,
                    UserData.gunShotVibration,
                    UserData.carHorn,
                    UserData.carHornVibration,
                    UserData.siren,
                    UserData.sirenVibration
                )
            )
        }
    }

    companion object {
        private val TAG = this::class.java.simpleName
    }
} 