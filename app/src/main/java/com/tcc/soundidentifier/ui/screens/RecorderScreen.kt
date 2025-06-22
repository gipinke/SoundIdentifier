package com.tcc.soundidentifier.ui.screens

import android.app.ActivityManager
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.rememberLottieComposition
import com.tcc.soundidentifier.R
import com.tcc.soundidentifier.service.localRecordingService.LocalRecordingService
import com.tcc.soundidentifier.ui.viewmodel.RecorderViewModel
import kotlin.system.exitProcess

@Composable
fun RecorderScreen(
    viewModel: RecorderViewModel = viewModel(),
    onNavigateToSettings: () -> Unit = {}
) {
    val context = LocalContext.current
    
    // Lottie animation composition
    val composition by rememberLottieComposition(
        LottieCompositionSpec.Url("https://assets8.lottiefiles.com/datafiles/eCv8mq45S0yVDRg3EzN5TM03iYrd7HurlldGqxV1/xtv_listen_state/data.json")
    )
    val isPlaying by remember { mutableStateOf(true) }
    val speed by remember { mutableFloatStateOf(1f) }

    // Service connection state
    var serviceConnection by remember { mutableStateOf<ServiceConnection?>(null) }

    // Start service on screen creation
    LaunchedEffect(Unit) {
        if (!isMyServiceRunning(context, LocalRecordingService::class.java)) {
            serviceConnection = startService(context, viewModel)
        }
    }

    // Handle cleanup when screen is disposed
    DisposableEffect(Unit) {
        onDispose {
            // Unbind service when screen is disposed
            serviceConnection?.let { connection ->
                try {
                    context.unbindService(connection)
                } catch (e: Exception) {
                    Log.e("RecorderScreen", "Error unbinding service: ${e.message}")
                }
            }
        }
    }

    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Lottie Animation
            LottieAnimation(
                composition = composition,
                isPlaying = isPlaying,
                speed = speed,
                iterations = LottieConstants.IterateForever,
                modifier = Modifier.size(250.dp)
            )

            Spacer(modifier = Modifier.height(32.dp))

            // Recording description text
            Text(
                text = stringResource(R.string.recording_description),
                fontSize = 16.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        // Settings button (positioned at top-left)
        IconButton(
            onClick = {
                Log.d("RecorderScreen", "Redirecionar para tela de configurações")
                viewModel.setScreenChange(true)
                
                // Unbind service first
                serviceConnection?.let { connection ->
                    try {
                        context.unbindService(connection)
                        serviceConnection = null
                    } catch (e: Exception) {
                        Log.e("RecorderScreen", "Error unbinding service: ${e.message}")
                    }
                }
                
                // Safely stop service only if it's running
                try {
                    if (isMyServiceRunning(context, LocalRecordingService::class.java)) {
                        context.stopService(Intent(context, LocalRecordingService::class.java))
                    }
                } catch (e: Exception) {
                    Log.e("RecorderScreen", "Error stopping service: ${e.message}")
                }
                
                onNavigateToSettings()
            },
            modifier = Modifier
                .padding(16.dp)
                .size(50.dp)
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_settings),
                contentDescription = stringResource(R.string.settings_icon),
                modifier = Modifier.size(30.dp),
                tint = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

private fun isMyServiceRunning(context: Context, serviceClass: Class<*>): Boolean {
    val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    for (service in manager.getRunningServices(Int.MAX_VALUE)) {
        if (serviceClass.name == service.service.className) {
            return true
        }
    }
    return false
}

private fun startService(context: Context, viewModel: RecorderViewModel): ServiceConnection {
    context.startService(Intent(context, LocalRecordingService::class.java))
    val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {}
        override fun onServiceDisconnected(componentName: ComponentName) {}
        override fun onBindingDied(name: ComponentName?) {
            super.onBindingDied(name)
            if (!viewModel.screenChange.value) {
                alertMessage(context)
            }
        }
    }
    context.bindService(
        Intent(context, LocalRecordingService::class.java),
        connection,
        Context.BIND_AUTO_CREATE
    )
    return connection
}

private fun alertMessage(context: Context) {
    val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    val text = context.getString(R.string.timeout_error_text)
    val subtext = context.getString(R.string.error_subtext)
    val alertButtonText = context.getString(R.string.alert_button_text)

    try {
        androidx.appcompat.app.AlertDialog.Builder(context)
            .setTitle(text)
            .setMessage(subtext)
            .setPositiveButton(alertButtonText) { _, _ ->
                Log.d("RecorderScreen", "Fechando app")
                if (context is androidx.activity.ComponentActivity) {
                    context.finishAffinity()
                }
                notificationManager.cancelAll()
                exitProcess(0)
            }
            .setCancelable(false)
            .create()
            .show()
    } catch (e: Exception) {
        Log.d("RecorderScreen", "Erro ao mostrar o alert")
    }
} 