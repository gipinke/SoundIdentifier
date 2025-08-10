package com.tcc.soundidentifier.ui.viewmodel

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class RecorderViewModel : ViewModel() {
    
    // Screen state management
    private val _screenChange = MutableStateFlow(false)
    val screenChange: StateFlow<Boolean> = _screenChange.asStateFlow()

    /**
     * Sets the screen change state
     * @param value The new screen change value
     */
    fun setScreenChange(value: Boolean) {
        _screenChange.value = value
    }
} 