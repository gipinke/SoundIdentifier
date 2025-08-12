package com.tcc.soundidentifier.service

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.IBinder
import android.util.Log
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import com.tcc.soundidentifier.R
import com.tcc.soundidentifier.constants.UserData
import com.tcc.soundidentifier.ui.MainActivity
import java.io.DataOutputStream
import java.net.InetSocketAddress
import java.net.Socket

class RecordingService : Service() {
    private val TAG = "RecordingService"

    // Configs for socket server
    private lateinit var streamThread: Thread
    private lateinit var socket: Socket
    private val port = 5001
    private val connectionTimeout = 5000
    private val host = "192.168.15.187"

    // Configs for record audio
    private lateinit var recorder: AudioRecord
    private val sampleRate = 16000 // 44100 for music
    private val channelConfig = AudioFormat.CHANNEL_IN_MONO
    private val audioFormat = AudioFormat.ENCODING_PCM_16BIT
    private var minBufSize = AudioRecord.getMinBufferSize(sampleRate, channelConfig, audioFormat)

    // Boolean for service status
    private var isServiceRunning = false

    override fun onCreate() {
        if (ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            recorder = AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                sampleRate,
                channelConfig,
                audioFormat,
                minBufSize * 10
            )
            startForeground(1, createForegroundServiceNotification())
        } else {
            Log.d(TAG, "User doesn't have permission to run Recording Service")
            stopSelf()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        connectToRemoteServer()
        return super.onStartCommand(intent, flags, startId)
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }

    override fun onDestroy() {
        Log.d(TAG, "Destroy service")
        isServiceRunning = false
        socket.close()
        streamThread.interrupt()
    }

    private fun connectToRemoteServer() {
        streamThread = Thread {
            runCatching {
                isServiceRunning = true
                socket = Socket()
                socket.connect(InetSocketAddress(host, port), connectionTimeout)
                Log.d(TAG, "Socket connected")

                socket.soTimeout = connectionTimeout

                val dOut = DataOutputStream(socket.getOutputStream())

                val chunkSize = 1280 // must match constants.CHUNK on server

                // Send Firebase token (padded)
                val token = (UserData.firebaseToken ?: "").toByteArray()
                val tokenPadded = ByteArray(chunkSize)
                System.arraycopy(token, 0, tokenPadded, 0, token.size.coerceAtMost(chunkSize))
                dOut.write(tokenPadded)
                dOut.flush()

                // Send sound config (padded)
                val configStr = "${UserData.carHorn} ${UserData.gunShot} ${UserData.dogBark} ${UserData.siren}"
                val configBytes = configStr.toByteArray()
                val configPadded = ByteArray(chunkSize)
                System.arraycopy(configBytes, 0, configPadded, 0, configBytes.size.coerceAtMost(chunkSize))
                dOut.write(configPadded)
                dOut.flush()

                // Now send audio stream
                val buffer = ByteArray(minBufSize)
                recorder.startRecording()

                while (isServiceRunning) {
                    val readBytes = recorder.read(buffer, 0, buffer.size)
                    if (readBytes > 0) {
                        dOut.write(buffer, 0, readBytes)
                    }
                }
            }.onFailure { exception ->
                Log.d(TAG, "onFailure - ${exception.message}")
                stopSelf()
                if (isServiceRunning) createErrorNotification()
            }
        }
        streamThread.start()
    }

    private fun createErrorNotification() {
        val builder =
            NotificationCompat.Builder(this, getString(R.string.notification_channel_id)).also {
                it.setSmallIcon(R.drawable.ic_favicon)
                    .setContentTitle(getString(R.string.timeout_error_text))
                    .setContentText(getString(R.string.error_subtext))
                    .setContentIntent(
                        PendingIntent.getActivity(
                            this,
                            0,
                            Intent(this, MainActivity::class.java),
                            PendingIntent.FLAG_IMMUTABLE
                        )
                    )
                    .setAutoCancel(true)
                    .priority = NotificationCompat.PRIORITY_HIGH
            }

        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).notify(0, builder.build())
    }

    private fun createForegroundServiceNotification(
        title: String = getString(R.string.foreground_notification_title),
        description: String = getString(R.string.foreground_notification_description)
    ): Notification {
        return NotificationCompat.Builder(this, getString(R.string.notification_channel_id))
            .setContentTitle(title)
            .setContentText(description)
            .setSmallIcon(R.drawable.ic_favicon)
            .build()
    }
}