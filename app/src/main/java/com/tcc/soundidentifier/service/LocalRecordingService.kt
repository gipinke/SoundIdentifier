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

/**
 * Service responsible for continuous audio recording and sound classification
 * using TensorFlow Lite and Python audio processing.
 */
class LocalRecordingService : Service() {

    // ============================================================================
    // PROPERTIES
    // ============================================================================

    private lateinit var audioRecord: AudioRecord
    private lateinit var recordingThread: Thread
    private lateinit var tensorFlowInterpreter: Interpreter

    private var isServiceRunning = false
    private var lastClassificationTimestamp = 0L
    private var recognizedClasses: List<RecognizedClass> = listOf()

    // ============================================================================
    // SERVICE LIFECYCLE
    // ============================================================================

    override fun onCreate() {
        super.onCreate()
        initializeRecognizedClasses()
        startForeground(NOTIFICATION_ID, createNotification())
    }

    override fun onStart(intent: Intent?, startId: Int) {
        runCatching {
            Log.i(TAG, "Starting sound identification service")
            isServiceRunning = true

            initializeTensorFlowLite()
            initializePython()
            startAudioRecording()
        }.onFailure { exception ->
            Log.e(TAG, "Service startup failed: $exception")
            if (isServiceRunning) {
                Log.i(TAG, "Service stopped due to initialization failure")
            }
            stopSelf()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        Log.d(TAG, "Destroying sound identification service")
        isServiceRunning = false
        cleanupResources()
    }

    // ============================================================================
    // INITIALIZATION METHODS
    // ============================================================================

    /**
     * Initialize the list of recognized sound classes with user preferences
     */
    private fun initializeRecognizedClasses() {
        recognizedClasses = listOf(
            RecognizedClass(
                className = "car_horn",
                notificationTitle = "Foi detectado uma buzina perto de você",
                isEnabled = UserData.carHorn,
                vibration = UserData.carHornVibration
            ),
            RecognizedClass(
                className = "default",
                notificationTitle = "",
                isEnabled = false,
                vibration = -1
            ),
            RecognizedClass(
                className = "dog_bark",
                notificationTitle = "Foi detectado um latido perto de você",
                isEnabled = UserData.dogBark,
                vibration = UserData.dogBarkVibration
            ),
            RecognizedClass(
                className = "gun_shot",
                notificationTitle = "Foi detectado um tiroteio perto de você",
                isEnabled = UserData.gunShot,
                vibration = UserData.gunShotVibration
            ),
            RecognizedClass(
                className = "people_talking",
                notificationTitle = "",
                isEnabled = false,
                vibration = -1
            ),
            RecognizedClass(
                className = "siren",
                notificationTitle = "Foi detectado uma sirene perto de você",
                isEnabled = UserData.siren,
                vibration = UserData.sirenVibration
            )
        )
    }

    /**
     * Initialize TensorFlow Lite interpreter with error handling
     */
    private fun initializeTensorFlowLite() {
        try {
            tensorFlowInterpreter = Interpreter(FileUtil.loadMappedFile(this, "mel_model.tflite"))
            Log.i(TAG, "TensorFlow Lite initialized successfully")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize TensorFlow Lite: ${e.message}")
            throw e
        }
    }

    /**
     * Initialize Python environment with error handling
     */
    private fun initializePython() {
        try {
            if (!Python.isStarted()) {
                Python.start(AndroidPlatform(this))
                Log.i(TAG, "Python initialized successfully")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize Python: ${e.message}")
            throw e
        }
    }

    // ============================================================================
    // AUDIO RECORDING METHODS
    // ============================================================================

    /**
     * Start continuous audio recording in a background thread
     */
    private fun startAudioRecording() {
        validateAudioPermission()
        initializeAudioRecorder()
        startRecordingThread()
    }

    /**
     * Validate that audio recording permission is granted
     */
    private fun validateAudioPermission() {
        if (ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            throw Exception("Record audio permission not granted")
        }
    }

    /**
     * Initialize and start the AudioRecord instance
     */
    private fun initializeAudioRecorder() {
        audioRecord = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            SAMPLE_RATE,
            CHANNEL_CONFIG,
            AUDIO_FORMAT,
            BUFFER_SIZE
        ).also {
            Log.i(TAG, "Starting audio recording")
            it.startRecording()
        }
    }

    /**
     * Start the background thread for continuous audio recording
     */
    private fun startRecordingThread() {
        recordingThread = Thread {
            runCatching {
                while (isServiceRunning) {
                    recordAudioSegment()
                }
            }.onFailure { exception ->
                Log.i(TAG, "Recording thread stopped - $exception")
            }
        }.also {
            it.start()
        }
    }

    /**
     * Record a single audio segment and process it
     */
    private fun recordAudioSegment() {
        val buffer = ByteArray(BUFFER_SIZE)
        var audioData = byteArrayOf()
        val recordingStartTime = System.currentTimeMillis()
        val audioFileName = "${getExternalFilesDir(Environment.DIRECTORY_MUSIC)}/audio_$recordingStartTime.wav"
        val audioProcessingHelper = Python.getInstance().getModule("audio_processing_helper")

        // Record audio for the specified duration
        do {
            val bytesRead = audioRecord.read(buffer, 0, buffer.size)
            if (bytesRead > 0) {
                audioData = audioData.plus(buffer)
            }
        } while (System.currentTimeMillis() - recordingStartTime < AudioFileHelper.AUDIO_DURATION)

        Log.i(TAG, "--------------------------------------------------------------------")
        Log.i(TAG, "[START ANALYSIS]: $recordingStartTime")

        AudioFileHelper.writeWavFile(audioFileName, audioData)
        startClassification(audioProcessingHelper, audioFileName)
    }

    // ============================================================================
    // AUDIO CLASSIFICATION METHODS
    // ============================================================================

    /**
     * Start the classification process for recorded audio
     */
    @SuppressLint("MissingPermission")
    private fun startClassification(audioProcessingHelper: PyObject, audioFileName: String) {
        Thread {
            try {
                processAudioClassification(audioProcessingHelper, audioFileName)
            } catch (e: Exception) {
                Log.e(TAG, "Audio analysis failed: ${e.message}")
            } finally {
                cleanupAudioFile(audioFileName)
            }
        }.start()
    }

    /**
     * Process audio classification and handle results
     */
    private fun processAudioClassification(audioProcessingHelper: PyObject, audioFileName: String) {
        val audioFeatures = getMelSpectrogramFeatures(audioProcessingHelper, audioFileName)
        if (audioFeatures != null) {
            val classificationResult = performClassification(audioFeatures)
            handleClassificationResult(classificationResult)
        }
    }

    /**
     * Perform TensorFlow Lite classification on audio features
     */
    private fun performClassification(audioFeatures: Array<FloatArray>): Pair<Int, Float> {
        val output = Array(1) { FloatArray(6) }
        tensorFlowInterpreter.run(formatMelSpectrogram(audioFeatures), output)
        return getClassWithHigherPercentage(output[0])
    }

    /**
     * Handle classification results and trigger notifications if needed
     */
    private fun handleClassificationResult(classificationResult: Pair<Int, Float>) {
        val (classIndex, confidence) = classificationResult
        val recognizedClass = recognizedClasses[classIndex]
        val currentTimestamp = System.currentTimeMillis()

        if (shouldNotifyUser(currentTimestamp, recognizedClass, confidence)) {
            Log.i(TAG, "[LAUNCH NOTIFICATION]")
            sendNotification(recognizedClass)
            triggerVibration(recognizedClass)
            lastClassificationTimestamp = currentTimestamp
        } else {
            logClassificationSkipped(currentTimestamp, recognizedClass, confidence)
        }
    }

    /**
     * Check if user should be notified based on classification criteria
     */
    private fun shouldNotifyUser(
        currentTimestamp: Long,
        recognizedClass: RecognizedClass,
        confidence: Float
    ): Boolean {
        val timeSinceLastClassification = currentTimestamp - lastClassificationTimestamp
        val isNotificationIntervalElapsed = timeSinceLastClassification >= NOTIFICATION_INTERVAL_MS
        
        val isRelevantClass = recognizedClass.className !in listOf("default", "people_talking")
        val isClassEnabled = recognizedClass.isEnabled
        val isConfidenceHigh = confidence > MIN_CONFIDENCE_THRESHOLD

        return isNotificationIntervalElapsed && isRelevantClass && isClassEnabled && isConfidenceHigh
    }

    /**
     * Log why a classification notification was skipped
     */
    private fun logClassificationSkipped(
        currentTimestamp: Long,
        recognizedClass: RecognizedClass,
        confidence: Float
    ) {
        val timeSinceLastClassification = currentTimestamp - lastClassificationTimestamp
        val isNotificationIntervalElapsed = timeSinceLastClassification >= NOTIFICATION_INTERVAL_MS
        val isRelevantClass = recognizedClass.className !in listOf("default", "people_talking")
        val isClassEnabled = recognizedClass.isEnabled
        val isConfidenceHigh = confidence > MIN_CONFIDENCE_THRESHOLD

        val reason = when {
            !isNotificationIntervalElapsed -> "time interval not elapsed (${timeSinceLastClassification}ms < ${NOTIFICATION_INTERVAL_MS}ms)"
            !isRelevantClass -> "class not relevant (${recognizedClass.className})"
            !isClassEnabled -> "class not enabled (${recognizedClass.className})"
            !isConfidenceHigh -> "confidence too low (${"%.2f".format(confidence)}% < ${MIN_CONFIDENCE_THRESHOLD}%)"
            else -> "unknown reason"
        }

        Log.d(TAG, "Classification skipped for ${recognizedClass.className} (${"%.2f".format(confidence)}%): $reason")
    }

    // ============================================================================
    // AUDIO PROCESSING METHODS
    // ============================================================================

    /**
     * Extract mel spectrogram features from audio file using Python
     */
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

    /**
     * Format mel spectrogram for TensorFlow Lite input
     */
    private fun formatMelSpectrogram(melSpectrogram: Array<FloatArray>): Array<Array<Array<FloatArray>>> {
        val input = Array(1) { Array(MEL_BANDS) { Array(NUM_COLUMNS) { FloatArray(1) } } }
        for (i in 0 until MEL_BANDS) {
            for (j in 0 until NUM_COLUMNS) {
                input[0][i][j][0] = melSpectrogram[i][j]
            }
        }
        return input
    }

    /**
     * Get the class with the highest confidence percentage
     */
    private fun getClassWithHigherPercentage(output: FloatArray): Pair<Int, Float> {
        val percentages = output.map { it * 100f }
        val maxIndex = percentages.indices.maxByOrNull { percentages[it] } ?: -1

        Log.i(TAG, "[PREDICTED LABEL]: ${recognizedClasses[maxIndex].className}")
        Log.i(TAG, "[PREDICTED ACC]: ${"%.2f".format(percentages[maxIndex])}%")

        return Pair(maxIndex, percentages[maxIndex])
    }

    // ============================================================================
    // NOTIFICATION AND VIBRATION METHODS
    // ============================================================================

    /**
     * Create notification for foreground service or classification results
     */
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

    /**
     * Send notification to user about detected sound
     */
    private fun sendNotification(recognizedClass: RecognizedClass) {
        with(NotificationManagerCompat.from(this)) {
            notify(
                CLASSIFICATION_NOTIFICATION_ID,
                createNotification(
                    title = recognizedClass.notificationTitle,
                    description = ""
                )
            )
        }
    }

    /**
     * Trigger vibration based on recognized class settings
     */
    private fun triggerVibration(recognizedClass: RecognizedClass) {
        val vibratorManager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
        val vibrationPattern = getVibrationPattern(recognizedClass.vibration)

        vibratorManager.vibrate(
            CombinedVibration.createParallel(
                VibrationEffect.createWaveform(vibrationPattern, VibrationEffect.DEFAULT_AMPLITUDE)
            )
        )
    }

    /**
     * Get vibration pattern based on vibration type
     */
    private fun getVibrationPattern(vibrationType: Int): LongArray {
        return when (vibrationType) {
            Settings.defaultVibration -> Settings.defaultVibrationArray
            Settings.shortVibration -> Settings.shortVibrationArray
            Settings.longVibration -> Settings.longVibrationArray
            Settings.doubleVibration -> Settings.doubleVibrationArray
            Settings.tripleVibration -> Settings.tripleVibrationArray
            else -> Settings.defaultVibrationArray
        }
    }

    // ============================================================================
    // CLEANUP METHODS
    // ============================================================================

    /**
     * Clean up all resources when service is destroyed
     */
    private fun cleanupResources() {
        cleanupAudioRecorder()
        cleanupRecordingThread()
    }

    /**
     * Safely stop and release audio recorder
     */
    private fun cleanupAudioRecorder() {
        if (::audioRecord.isInitialized) {
            try {
                audioRecord.stop()
                audioRecord.release()
            } catch (e: Exception) {
                Log.e(TAG, "Error stopping audioRecord: ${e.message}")
            }
        }
    }

    /**
     * Safely interrupt recording thread
     */
    private fun cleanupRecordingThread() {
        if (::recordingThread.isInitialized) {
            recordingThread.interrupt()
        }
    }

    /**
     * Clean up temporary audio file
     */
    private fun cleanupAudioFile(fileName: String) {
        try {
            AudioFileHelper.deleteWavFile(fileName)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to delete audio file: ${e.message}")
        }
    }

    // ============================================================================
    // COMPANION OBJECT - CONSTANTS
    // ============================================================================

    companion object {
        private const val TAG = "LocalRecordingService"

        // Notification constants
        private const val NOTIFICATION_ID = 1
        private const val CLASSIFICATION_NOTIFICATION_ID = 2
        private const val NOTIFICATION_INTERVAL_MS = 10000L
        private const val MIN_CONFIDENCE_THRESHOLD = 85f

        // Audio recording configuration
        private const val SAMPLE_RATE = 16000
        private const val MEL_BANDS = 40
        private const val NUM_COLUMNS = 213
        private const val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO
        private const val AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT
        private val BUFFER_SIZE = AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL_CONFIG, AUDIO_FORMAT)
    }
}