package com.tcc.soundidentifier.service

import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder

object AudioFileHelper {
    private const val TAG = "AudioFileHelper"

    const val AUDIO_DURATION = 4000L
    const val SAMPLE_RATE =
        16000 // TODO: There is an error in the Python Project that the audio is loaded with the Sample Rate 22050 in the librosa.load()
    private const val CHANNEL_CONFIG = 1
    private const val BIT_DEPTH = 16

    /**
     * Safely deletes a WAV file with proper error handling
     */
    fun deleteWavFile(fileName: String): Boolean {
        return try {
            val file = File(fileName)
            Log.i(TAG, "[DELETE FILE]: $fileName")

            if (file.exists()) {
                if (file.delete()) {
                    Log.i(TAG, "[FILE DELETED]: $fileName")
                    true
                } else {
                    Log.w(TAG, "[FAIL TO DELETE FILE]: $fileName")
                    false
                }
            } else {
                Log.i(TAG, "[FILE DOESN'T EXIST]: $fileName")
                true // Consider it "deleted" if it doesn't exist
            }
        } catch (e: Exception) {
            Log.e(TAG, "[ERROR DELETING FILE]: $fileName - ${e.message}", e)
            false
        }
    }

    /**
     * Writes audio data to a WAV file with proper error handling
     *
     * @param fileName The output file path
     * @param audioData The audio data to write
     * @param sampleRate The sample rate (default: 16000)
     * @param channels The number of channels (default: 1 for mono)
     * @param bitDepth The bit depth (default: 16)
     * @return true if successful, false otherwise
     */
    fun writeWavFile(
        fileName: String,
        audioData: ByteArray,
        sampleRate: Int = SAMPLE_RATE,
        channels: Int = CHANNEL_CONFIG,
        bitDepth: Int = BIT_DEPTH
    ): Boolean {
        var outputStream: FileOutputStream? = null

        return try {
            // Validate input parameters
            if (audioData.isEmpty()) {
                Log.w(TAG, "[WARNING] Attempting to write empty audio data")
                return false
            }

            if (sampleRate <= 0 || channels <= 0 || bitDepth <= 0) {
                Log.e(
                    TAG,
                    "[ERROR] Invalid audio parameters: sampleRate=$sampleRate, channels=$channels, bitDepth=$bitDepth"
                )
                return false
            }

            // Create parent directories if they don't exist
            val file = File(fileName)
            file.parentFile?.mkdirs()

            outputStream = FileOutputStream(file)

            // Calculate file sizes
            val audioDataSize = audioData.size
            val totalFileSize = 36 + audioDataSize

            // Write WAV header
            writeWavHeader(
                outputStream,
                totalFileSize,
                audioDataSize,
                sampleRate,
                channels,
                bitDepth
            )

            // Write audio data
            outputStream.write(audioData)
            outputStream.flush()

            Log.i(TAG, "[WAV FILE WRITTEN]: $fileName (${audioDataSize} bytes)")
            true

        } catch (e: IOException) {
            Log.e(TAG, "[ERROR WRITING WAV FILE]: $fileName - ${e.message}", e)
            false
        } catch (e: Exception) {
            Log.e(TAG, "[UNEXPECTED ERROR WRITING WAV FILE]: $fileName - ${e.message}", e)
            false
        } finally {
            try {
                outputStream?.close()
            } catch (e: IOException) {
                Log.e(TAG, "[ERROR CLOSING OUTPUT STREAM]: ${e.message}", e)
            }
        }
    }

    /**
     * Writes the WAV file header with proper byte order handling
     */
    private fun writeWavHeader(
        outputStream: FileOutputStream,
        totalFileSize: Int,
        audioDataSize: Int,
        sampleRate: Int,
        channels: Int,
        bitDepth: Int
    ) {
        // RIFF + File Size + WAVE
        outputStream.write("RIFF".toByteArray())
        writeInt(outputStream, totalFileSize)
        outputStream.write("WAVE".toByteArray())

        // FMT + FMT Size + Audio Format (PCM = 1) + Number of Channels + Sample Rate + Bytes
        // per second + Bytes per frame + Bit Depth
        outputStream.write("fmt ".toByteArray())
        writeInt(outputStream, 16) // FMT chunk size for PCM
        writeShort(outputStream, 1) // Audio format (PCM = 1)
        writeShort(outputStream, channels.toShort())
        writeInt(outputStream, sampleRate)
        writeInt(outputStream, sampleRate * channels * (bitDepth / 8)) // Byte rate
        writeShort(outputStream, (channels * (bitDepth / 8)).toShort()) // Block align
        writeShort(outputStream, bitDepth.toShort())

        // DATA + Data Size
        outputStream.write("data".toByteArray())
        writeInt(outputStream, audioDataSize)
    }

    /**
     * Writes a 32-bit integer in little-endian format
     */
    private fun writeInt(outputStream: FileOutputStream, value: Int) {
        val byteBuffer = ByteBuffer.allocate(4)
        byteBuffer.order(ByteOrder.LITTLE_ENDIAN)
        byteBuffer.putInt(value)
        outputStream.write(byteBuffer.array())
    }

    /**
     * Writes a 16-bit short in little-endian format
     */
    private fun writeShort(outputStream: FileOutputStream, value: Short) {
        val byteBuffer = ByteBuffer.allocate(2)
        byteBuffer.order(ByteOrder.LITTLE_ENDIAN)
        byteBuffer.putShort(value)
        outputStream.write(byteBuffer.array())
    }
}