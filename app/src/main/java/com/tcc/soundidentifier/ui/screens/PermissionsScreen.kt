package com.tcc.soundidentifier.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tcc.soundidentifier.R
import com.tcc.soundidentifier.ui.viewmodel.PermissionsViewModel

@Composable
fun PermissionsScreen(
    onNavigateToRecorder: () -> Unit = {},
    viewModel: PermissionsViewModel = viewModel()
) {
    val context = LocalContext.current
    val permissionsCalled by viewModel.permissionsCalled.collectAsStateWithLifecycle()

    // Permission launcher
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions[Manifest.permission.RECORD_AUDIO] == true) {
            onNavigateToRecorder()
        }
    }

    // Check permissions on startup
    LaunchedEffect(Unit) {
        checkPermissions(context) { shouldRedirect ->
            if (shouldRedirect) {
                onNavigateToRecorder()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Microphone icon
        Image(
            painter = painterResource(id = R.drawable.ic_permission_microphone),
            contentDescription = stringResource(R.string.permissions_text),
            modifier = Modifier
                .size(238.dp, 255.dp)
        )

        Spacer(modifier = Modifier.height(32.dp))

        // Header text
        Text(
            text = stringResource(R.string.permission_header),
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Description text
        Text(
            text = stringResource(R.string.permissions_text),
            fontSize = 16.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Spacer(modifier = Modifier.height(32.dp))

        // Accept button
        Button(
            onClick = {
                val vibrationConfig = context.getSystemService(Vibrator::class.java)
                vibrationConfig?.vibrate(
                    VibrationEffect.createOneShot(
                        50,
                        VibrationEffect.DEFAULT_AMPLITUDE
                    )
                )

                permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
            },
            modifier = Modifier
                .width(350.dp)
                .height(56.dp),
            shape = CircleShape
        ) {
            Text(
                text = stringResource(R.string.accept),
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

private fun checkPermissions(context: android.content.Context, onResult: (Boolean) -> Unit) {
    val recordAudioPermissionStatus =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
    val writeExternalStoragePermissionStatus =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)

    if (recordAudioPermissionStatus == PackageManager.PERMISSION_GRANTED &&
        writeExternalStoragePermissionStatus == PackageManager.PERMISSION_GRANTED
    ) {
        onResult(true)
    } else {
        onResult(false)
    }
}