package com.example.data

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import java.io.File

/**
 * Lightweight local audio recorder capturing crisp 16kHz mono M4A/AAC voice clips optimized
 * for Groq Whisper Large v3 & Large v3 Turbo (Bangla, English & Banglish speech recognition).
 * Temporary files are deleted immediately after upload.
 */
class AudioRecorderManager(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var currentFile: File? = null

    fun startRecording(): Result<File> {
        return runCatching {
            stopAndDiscard()
            val outFile = File(context.cacheDir, "pocket_voice_${System.currentTimeMillis()}.m4a")
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.apply {
                setAudioSource(MediaRecorder.AudioSource.VOICE_RECOGNITION)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioChannels(1)
                setAudioSamplingRate(16000)
                setAudioEncodingBitRate(96000)
                setOutputFile(outFile.absolutePath)
                prepare()
                start()
            }
            recorder = mr
            currentFile = outFile
            outFile
        }
    }

    /**
     * Returns live normalized microphone amplitude [0f..1f] for responsive voice waveform animation.
     */
    fun getNormalizedAmplitude(): Float {
        val raw = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
        return (raw / 18000f).coerceIn(0f, 1f)
    }

    fun stopRecording(): File? {
        val file = currentFile
        try {
            recorder?.apply {
                stop()
                reset()
                release()
            }
        } catch (_: Exception) {
            // Recording too short or failed
        } finally {
            recorder = null
            currentFile = null
        }
        return file?.takeIf { it.exists() && it.length() > 256L }
    }

    fun stopAndDiscard() {
        val file = currentFile
        try {
            recorder?.apply {
                stop()
                reset()
                release()
            }
        } catch (_: Exception) {
            // Ignore cleanup errors
        } finally {
            recorder = null
            currentFile = null
        }
        file?.delete()
    }
}
