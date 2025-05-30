package com.tcc.soundidentifier.service.localRecordingService

import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

object AudioFileHelper {
    val TAG = AudioFileHelper::class.java.simpleName

    const val AUDIO_DURATION = 4000
    const val SAMPLE_RATE = 16000 // TODO: There is an error in the Python Project that the audio is loaded with the Sample Rate 22050 in the librosa.load()
    private const val CHANNEL_CONFIG = 1
    private const val BIT_DEPTH = 16

    fun deleteWavFile(fileName: String) {
        val file = File(fileName)
        Log.i(TAG, "[DELETE FILE]: $fileName")
        if (file.exists()) {
            if(file.delete()) {
                Log.i(TAG, "[FILE DELETED]: $fileName")
            } else {
                Log.i(TAG, "[FAIL TO DELETE FILE]: $fileName")
            }
        } else {
            Log.i(TAG, "[FILE DOESN'T EXIST]")
        }
    }

    // Write with the help of the following documents:
    // - WAV Explanation: https://docs.fileformat.com/audio/wav/
    // - https://stackoverflow.com/questions/9179536/writing-pcm-recorded-data-into-a-wav-file-java-android
    fun writeWavFile(
        fileName: String,
        audioData: ByteArray,
        sampleRate: Int = SAMPLE_RATE,
        channels: Int = CHANNEL_CONFIG,
        bitDepth: Int = BIT_DEPTH
    ) {
        // Create file and calculate the total size of it (Wav Header + Audio Data)
        val outputStream = FileOutputStream(File(fileName))
        val audioDataSize = audioData.size
        val totalFileSize = 36 + audioDataSize

        // RIFF + File Size + WAVE
        outputStream.write("RIFF".toByteArray())
        writeInt(outputStream, totalFileSize)
        outputStream.write("WAVE".toByteArray())

        // FMT + FMT Size + Audio Format (PCM = 1) + Number of Channels + Sample Rate + Bytes
        // per second + Bytes per frame + Bit Depth
        outputStream.write("fmt ".toByteArray())
        // Since we are using an audio without compression, we are going to use the PCM (16)
        writeInt(outputStream, 16)
        writeShort(outputStream, 1)
        writeShort(outputStream, channels.toShort())
        writeInt(outputStream, sampleRate)
        writeInt(outputStream, sampleRate * channels * (bitDepth / 8))
        writeShort(outputStream, (channels * (bitDepth / 8)).toShort())
        writeShort(outputStream, bitDepth.toShort())

        // DATA + Data Size
        outputStream.write("data".toByteArray())
        writeInt(outputStream, audioDataSize)

        // Add the Audio Data
        outputStream.write(audioData)
        outputStream.close()
    }

    private fun writeInt(outputStream: FileOutputStream, value: Int) {
        val byteBuffer = ByteBuffer.allocate(4)
        byteBuffer.order(ByteOrder.LITTLE_ENDIAN)
        byteBuffer.putInt(value)
        outputStream.write(byteBuffer.array())
    }

    private fun writeShort(outputStream: FileOutputStream, value: Short) {
        val byteBuffer = ByteBuffer.allocate(2)
        byteBuffer.order(ByteOrder.LITTLE_ENDIAN)
        byteBuffer.putShort(value)
        outputStream.write(byteBuffer.array())
    }
}