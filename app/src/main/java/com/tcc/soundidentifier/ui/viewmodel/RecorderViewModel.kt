package com.tcc.soundidentifier.ui.viewmodel

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class RecorderViewModel : ViewModel() {
    private val _screenChange = MutableStateFlow(false)
    val screenChange: StateFlow<Boolean> = _screenChange.asStateFlow()

    fun setScreenChange(value: Boolean) {
        _screenChange.value = value
    }
} 