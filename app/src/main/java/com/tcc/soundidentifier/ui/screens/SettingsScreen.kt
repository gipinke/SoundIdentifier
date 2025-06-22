package com.tcc.soundidentifier.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tcc.soundidentifier.R
import com.tcc.soundidentifier.ui.viewmodel.SettingsViewModel

enum class SoundType(
    val titleRes: Int,
    val toggleFunction: (SettingsViewModel, Boolean) -> Unit,
    val vibrationFunction: (SettingsViewModel, Int) -> Unit
) {
    DOG_BARK(
        R.string.dog_bark,
        { vm, enabled -> vm.toggleDogBark(enabled) },
        { vm, pos -> vm.setDogBarkVibration(pos) }),
    CAR_HORN(
        R.string.car_horn,
        { vm, enabled -> vm.toggleCarHorn(enabled) },
        { vm, pos -> vm.setCarHornVibration(pos) }),
    GUN_SHOT(
        R.string.gun_shot,
        { vm, enabled -> vm.toggleGunShot(enabled) },
        { vm, pos -> vm.setGunShotVibration(pos) }),
    SIREN(
        R.string.siren,
        { vm, enabled -> vm.toggleSiren(enabled) },
        { vm, pos -> vm.setSirenVibration(pos) })
}

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = viewModel(),
    onBackStackNavigation: () -> Unit
) {
    val settingsState by viewModel.settingsState.collectAsStateWithLifecycle()
    val showVibrationSection by viewModel.showVibrationSection.collectAsStateWithLifecycle()

    // Dropdown expanded states
    var expandedDropdown by remember { mutableStateOf<SoundType?>(null) }

    // Vibration options
    val vibrationOptions = listOf(
        stringResource(R.string.vibration_default),
        stringResource(R.string.vibration_short),
        stringResource(R.string.vibration_long),
        stringResource(R.string.vibration_double),
        stringResource(R.string.vibration_triple)
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        IconButton(
            onClick = onBackStackNavigation,
            modifier = Modifier.size(50.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.settings_icon),
                modifier = Modifier.size(30.dp),
                tint = MaterialTheme.colorScheme.onSurface
            )
        }

        // Title
        Text(
            text = stringResource(R.string.settings_title),
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        // Sound Settings Section
        Column(
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            SoundType.entries.forEach { soundType ->
                val isEnabled = when (soundType) {
                    SoundType.DOG_BARK -> settingsState.dogBark.enabled
                    SoundType.CAR_HORN -> settingsState.carHorn.enabled
                    SoundType.GUN_SHOT -> settingsState.gunShot.enabled
                    SoundType.SIREN -> settingsState.siren.enabled
                }

                SoundSettingRow(
                    title = stringResource(soundType.titleRes),
                    enabled = isEnabled,
                    onToggle = { soundType.toggleFunction(viewModel, it) }
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Vibration Settings Section
        if (showVibrationSection) {
            Text(
                text = stringResource(R.string.settings_title2),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Column(
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                SoundType.entries.forEach { soundType ->
                    val isEnabled = when (soundType) {
                        SoundType.DOG_BARK -> settingsState.dogBark.enabled
                        SoundType.CAR_HORN -> settingsState.carHorn.enabled
                        SoundType.GUN_SHOT -> settingsState.gunShot.enabled
                        SoundType.SIREN -> settingsState.siren.enabled
                    }

                    val vibrationType = when (soundType) {
                        SoundType.DOG_BARK -> settingsState.dogBark.vibrationType
                        SoundType.CAR_HORN -> settingsState.carHorn.vibrationType
                        SoundType.GUN_SHOT -> settingsState.gunShot.vibrationType
                        SoundType.SIREN -> settingsState.siren.vibrationType
                    }

                    if (isEnabled) {
                        VibrationSettingRow(
                            title = stringResource(soundType.titleRes),
                            selectedIndex = vibrationType,
                            options = vibrationOptions,
                            expanded = expandedDropdown == soundType,
                            onExpandedChange = { expanded ->
                                expandedDropdown = if (expanded) soundType else null
                            },
                            onOptionSelected = {
                                soundType.vibrationFunction(viewModel, it)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SoundSettingRow(
    title: String,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            fontSize = 16.sp,
            modifier = Modifier.weight(1f)
        )

        Switch(
            checked = enabled,
            onCheckedChange = onToggle
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VibrationSettingRow(
    title: String,
    selectedIndex: Int,
    options: List<String>,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onOptionSelected: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            fontSize = 16.sp,
            modifier = Modifier.weight(1f)
        )

        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = onExpandedChange
        ) {
            Text(
                text = options[selectedIndex],
                modifier = Modifier
                    .menuAnchor()
                    .padding(8.dp),
                style = MaterialTheme.typography.bodyMedium
            )

            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { onExpandedChange(false) }
            ) {
                options.forEachIndexed { index, option ->
                    DropdownMenuItem(
                        text = { Text(option) },
                        onClick = {
                            onOptionSelected(index)
                            onExpandedChange(false)
                        }
                    )
                }
            }
        }
    }
} 