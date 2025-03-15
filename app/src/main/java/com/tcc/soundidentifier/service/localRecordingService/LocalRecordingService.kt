package com.tcc.soundidentifier.service.localRecordingService

import android.Manifest
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.IBinder
import android.util.Log
import androidx.core.app.ActivityCompat

class LocalRecordingService : Service() {

    private lateinit var audioRecord: AudioRecord
    private lateinit var thread: Thread

    // Boolean for service status
    private var isServiceRunning = false

    override fun onStart(intent: Intent?, startId: Int) {
        runCatching {
            Log.i(TAG, "Start service")
            isServiceRunning = true
            startAudioRecording()
        }.onFailure { exception ->
            Log.d(TAG, "IllegalStateException - $exception")
            if (isServiceRunning) {
                Log.i(TAG, "Show a notification to the user saying that the service stopped")
            }
            stopSelf()
        }
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }

    override fun onDestroy() {
        Log.d(TAG, "Destroy service")
        isServiceRunning = false
        audioRecord.stop()
        audioRecord.release()
        thread.interrupt()
    }

    private fun startAudioRecording() {
        if (ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            throw Exception("Record audio permission not granted")
        }

        audioRecord = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            SAMPLE_RATE,
            CHANNEL_CONFIG,
            AUDIO_FORMAT,
            BUFFER_SIZE
        ).also {
            Log.i(TAG, "Start recording")
            it.startRecording()
        }

        thread = Thread {
            runCatching {
                while (isServiceRunning) {
                    recordAudio()
                }
            }.onFailure { exception ->
                Log.i(TAG, "Record Thread stopped - $exception")
            }
        }.also {
            it.start()
        }
    }

    private fun recordAudio() {
        val buffer = ByteArray(BUFFER_SIZE)
        var audioData = byteArrayOf()
        val startRecordingTime = System.currentTimeMillis()
        val fileName = "audio_${startRecordingTime}.wav"

        do {
            val readResult = audioRecord.read(buffer, 0, buffer.size)
            if (readResult > 0) {
                audioData = audioData.plus(buffer)
            }
        } while (System.currentTimeMillis() - startRecordingTime < 4000)

        AudioFileHelper.writeWavFile(
            this,
            fileName,
            audioData,
            SAMPLE_RATE,
            1,
            16
        )
        startAudioAnalysis(fileName)
    }

    private fun startAudioAnalysis(fileName: String) {
        Thread {
            Log.i(TAG, "Start audio analysis - $fileName")
        }.start()
    }

    companion object {
        private const val TAG = "LocalRecordingService"

        // Configs for record audio
        private const val SAMPLE_RATE = 16000
        private const val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO
        private const val AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT
        private val BUFFER_SIZE =
            AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL_CONFIG, AUDIO_FORMAT)
    }
}