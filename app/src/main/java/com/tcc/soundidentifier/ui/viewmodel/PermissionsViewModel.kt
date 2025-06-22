package com.tcc.soundidentifier.ui.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tcc.soundidentifier.constants.UserData
import com.tcc.soundidentifier.database.repository.UserSettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class PermissionsViewModel(application: Application) : AndroidViewModel(application) {
    private val userSettingsRepository = UserSettingsRepository.getInstance(application)

    // Permission state
    private val _permissionsCalled = MutableStateFlow(0)
    val permissionsCalled: StateFlow<Int> = _permissionsCalled.asStateFlow()

    init {
        initializeApp()
    }

    private fun initializeApp() {
        viewModelScope.launch {
            try {
                // Initialize database values
                initializeClassifiedSoundsValues()

                Log.d(TAG, "App initialization completed successfully")
            } catch (e: Exception) {
                Log.e(TAG, "Error during app initialization", e)
            }
        }
    }

    private suspend fun initializeClassifiedSoundsValues() {
        try {
            Log.d(TAG, "Initializing classified sounds values from database")
            val result = userSettingsRepository.getLastUserSettings()

            result.fold(
                onSuccess = { lastRow ->
                    if (lastRow != null) {
                        UserData.dogBark = lastRow.dog_bark
                        UserData.dogBarkVibration = lastRow.dog_bark_vibration
                        UserData.gunShot = lastRow.gun_shot
                        UserData.gunShotVibration = lastRow.gun_shot_vibration
                        UserData.carHorn = lastRow.car_horn
                        UserData.carHornVibration = lastRow.car_horn_vibration
                        UserData.siren = lastRow.siren
                        UserData.sirenVibration = lastRow.siren_vibration

                        Log.d(TAG, "User settings loaded successfully from database")
                    } else {
                        Log.d(TAG, "No existing user settings found, using defaults")
                    }
                },
                onFailure = { exception ->
                    Log.e(TAG, "Failed to load user settings from database", exception)
                    throw exception
                }
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error initializing classified sounds values", e)
            throw e
        }
    }

    fun increasePermissionsCalled() {
        _permissionsCalled.value += 1
    }

    companion object {
        private val TAG = this::class.simpleName
    }
}