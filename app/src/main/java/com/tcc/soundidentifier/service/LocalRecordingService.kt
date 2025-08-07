package com.tcc.soundidentifier.service

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.CombinedVibration
import android.os.Environment
import android.os.IBinder
import android.os.VibrationEffect
import android.os.VibratorManager
import android.util.Log
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.chaquo.python.PyObject
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import com.tcc.soundidentifier.R
import com.tcc.soundidentifier.constants.RecognizedClass
import com.tcc.soundidentifier.constants.Settings
import com.tcc.soundidentifier.constants.UserData
import org.tensorflow.lite.Interpreter
import org.tensorflow.lite.support.common.FileUtil

class LocalRecordingService : Service() {

    private lateinit var audioRecord: AudioRecord
    private lateinit var thread: Thread
    private lateinit var tfLite: Interpreter

    // Boolean for service status
    private var isServiceRunning = false

    // Variable to control timestamp between classifications
    private var lastClassificationTimestamp = 0L

    private var recognizedClasses: List<RecognizedClass> = listOf()

    override fun onCreate() {
        super.onCreate()
        recognizedClasses = listOf(
            RecognizedClass(
                "car_horn",
                "Foi detectado uma buzina perto de você",
                isEnabled = UserData.carHorn,
                vibration = UserData.carHornVibration
            ),
            RecognizedClass(
                "default",
                "",
                isEnabled = false,
                vibration = -1
            ),
            RecognizedClass(
                "dog_bark",
                "Foi detectado um latido perto de você",
                isEnabled = UserData.dogBark,
                vibration = UserData.dogBarkVibration
            ),
            RecognizedClass(
                "gun_shot",
                "Foi detectado um tiroteio perto de você",
                isEnabled = UserData.gunShot,
                vibration = UserData.gunShotVibration
            ),
            RecognizedClass("people_talking", "", isEnabled = false, vibration = -1),
            RecognizedClass(
                "siren",
                "Foi detectado uma sirene perto de você",
                isEnabled = UserData.siren,
                vibration = UserData.sirenVibration
            )
        )
        startForeground(1, createNotification())
    }

    override fun onStart(intent: Intent?, startId: Int) {
        runCatching {
            Log.i(TAG, "Start service")
            isServiceRunning = true

            // Initialize TensorFlow Lite with error handling
            try {
                tfLite = Interpreter(FileUtil.loadMappedFile(this, "mel_model.tflite"))
                Log.i(TAG, "TensorFlow Lite initialized successfully")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to initialize TensorFlow Lite: ${e.message}")
                stopSelf()
                return
            }

            // Initialize Python with error handling
            try {
                if (!Python.isStarted()) {
                    Python.start(AndroidPlatform(this))
                    Log.i(TAG, "Python initialized successfully")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to initialize Python: ${e.message}")
                stopSelf()
                return
            }

            startAudioRecording()
        }.onFailure { exception ->
            Log.e(TAG, "Service startup failed: $exception")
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

        // Safely stop and release audioRecord only if it has been initialized
        if (::audioRecord.isInitialized) {
            try {
                audioRecord.stop()
                audioRecord.release()
            } catch (e: Exception) {
                Log.e(TAG, "Error stopping audioRecord: ${e.message}")
            }
        }

        // Safely interrupt thread only if it has been initialized
        if (::thread.isInitialized) {
            thread.interrupt()
        }
    }

    private fun createNotification(
        title: String = getString(R.string.foreground_notification_title),
        description: String = getString(R.string.foreground_notification_description)
    ): Notification {
        return NotificationCompat.Builder(this, getString(R.string.notification_channel_id))
            .setContentTitle(title)
            .setContentText(description)
            .setSmallIcon(R.drawable.ic_favicon)
            .build()
    }

    private fun formatMelSpectrogram(melSpectrogram: Array<FloatArray>): Array<Array<Array<FloatArray>>> {
        val input = Array(1) { Array(MEL_BANDS) { Array(NUM_COLUMNS) { FloatArray(1) } } }
        for (i in 0 until MEL_BANDS) {
            for (j in 0 until NUM_COLUMNS) {
                input[0][i][j][0] = melSpectrogram[i][j]
            }
        }

        return input
    }

    private fun getClassWithHigherPercentage(output: FloatArray): Pair<Int, Float> {
        val percentages = output.map { it * 100f }
        val maxIndex = percentages.indices.maxByOrNull { percentages[it] } ?: -1

        Log.i(TAG, "[PREDICTED LABEL]: ${recognizedClasses[maxIndex].className}")
        Log.i(TAG, "[PREDICTED ACC]: ${"%.2f".format(percentages[maxIndex])}%")

        return Pair(maxIndex, percentages[maxIndex])
    }

    private fun getMelSpectrogramFeatures(
        audioProcessingHelper: PyObject,
        fileName: String
    ): Array<FloatArray>? {
        return try {
            val audioFeatures: PyObject? = audioProcessingHelper.callAttr(
                "get_mel_spectrogram",
                fileName,
                MEL_BANDS,
                NUM_COLUMNS
            )

            if (audioFeatures != null && audioFeatures.toString() != "None") {
                audioFeatures.asList().map { row ->
                    row.asList().map { it.toFloat() }.toFloatArray()
                }.toTypedArray()
            } else {
                Log.e(TAG, "[ERROR] Failed to extract audio features")
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Python mel spectrogram extraction failed: ${e.message}")
            null
        }
    }

    private fun recordAudio() {
        val buffer = ByteArray(BUFFER_SIZE)
        var audioData = byteArrayOf()
        val startRecordingTime = System.currentTimeMillis()
        val fileName =
            "${getExternalFilesDir(Environment.DIRECTORY_MUSIC)}/audio_$startRecordingTime.wav"
        val audioProcessingHelper = Python.getInstance().getModule("audio_processing_helper")

        do {
            val readResult = audioRecord.read(buffer, 0, buffer.size)
            if (readResult > 0) {
                audioData = audioData.plus(buffer)
            }
        } while (System.currentTimeMillis() - startRecordingTime < AudioFileHelper.AUDIO_DURATION)

        Log.i(TAG, "--------------------------------------------------------------------")
        Log.i(TAG, "[START ANALYSIS]: $startRecordingTime")

        AudioFileHelper.writeWavFile(fileName, audioData)
        startClassification(audioProcessingHelper, fileName)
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

    @SuppressLint("MissingPermission")
    private fun startClassification(audioProcessingHelper: PyObject, fileName: String) {
        Thread {
            try {
                val audioFeatures = getMelSpectrogramFeatures(audioProcessingHelper, fileName)
                if (audioFeatures != null) {
                    val output = Array(1) { FloatArray(6) }

                    tfLite.run(formatMelSpectrogram(audioFeatures), output)
                    val classInfo = getClassWithHigherPercentage(output[0])
                    val recognizedClass = recognizedClasses[classInfo.first]
                    val currentTimestamp = System.currentTimeMillis()

                    if (currentTimestamp - lastClassificationTimestamp >= 10000) {
                        // If the audio classified are not from the classes DEFAULT or PEOPLE TALKING
                        // and the accuracy of the classification is higher than 85%, then the user
                        // should be notified.
                        if (
                            recognizedClass.className != "default" &&
                            recognizedClass.className != "people_talking" &&
                            recognizedClass.isEnabled &&
                            classInfo.second > 85
                        ) {
                            with(NotificationManagerCompat.from(this)) {
                                notify(
                                    2, createNotification(
                                        title = recognizedClass.notificationTitle,
                                        description = ""
                                    )
                                )
                            }
                            startClassificationVibration(recognizedClass)
                            lastClassificationTimestamp = currentTimestamp
                        }
                    } else {
                        Log.i(TAG, "Usuário já recebeu uma classificação nos últimos 10 segundos")
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Audio analysis failed: ${e.message}")
            } finally {
                try {
                    AudioFileHelper.deleteWavFile(fileName)
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to delete audio file: ${e.message}")
                }
            }
        }.start()
    }

    private fun startClassificationVibration(recognizedClasses: RecognizedClass) {
        val vibratorManager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager

        val vibrationPattern = when (recognizedClasses.vibration) {
            Settings.defaultVibration -> Settings.defaultVibrationArray
            Settings.shortVibration -> Settings.shortVibrationArray
            Settings.longVibration -> Settings.longVibrationArray
            Settings.doubleVibration -> Settings.doubleVibrationArray
            Settings.tripleVibration -> Settings.tripleVibrationArray
            else -> Settings.defaultVibrationArray
        }

        vibratorManager.vibrate(
            CombinedVibration.createParallel(
                VibrationEffect.createWaveform(vibrationPattern, VibrationEffect.DEFAULT_AMPLITUDE)
            )
        )
    }

    companion object {
        private const val TAG = "LocalRecordingService"

        // Configs for record audio
        private const val SAMPLE_RATE = 16000
        private const val MEL_BANDS = 40
        private const val NUM_COLUMNS = 213
        private const val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO
        private const val AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT
        private val BUFFER_SIZE =
            AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL_CONFIG, AUDIO_FORMAT)
    }
}