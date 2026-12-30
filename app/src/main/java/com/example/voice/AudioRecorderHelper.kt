package com.example.voice

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import java.io.File

private const val TAG = "AudioRecorderHelper"

class AudioRecorderHelper(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var currentFile: File? = null

    fun startRecording(prefix: String = "cutie_sample"): File? {
        stopRecording()
        return runCatching {
            val dir = File(context.filesDir, "recordings").apply { mkdirs() }
            val out = File(dir, "${prefix}_${System.currentTimeMillis()}.m4a")
            val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            r.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(44100)
                setAudioEncodingBitRate(128000)
                setOutputFile(out.absolutePath)
                prepare()
                start()
            }
            recorder = r
            currentFile = out
            out
        }.onFailure {
            Log.e(TAG, "Failed to start recording", it)
            currentFile = null
        }.getOrNull()
    }

    fun getAmplitudeNormalized(): Float {
        return runCatching {
            ((recorder?.maxAmplitude ?: 0) / 28000f).coerceIn(0.08f, 1f)
        }.getOrDefault(0.08f)
    }

    fun stopRecording(): File? {
        val file = currentFile
        runCatching {
            recorder?.stop()
        }.onFailure {
            Log.w(TAG, "Recorder stop threw", it)
        }
        runCatching { recorder?.release() }
        recorder = null
        currentFile = null
        return file?.takeIf { it.exists() && it.length() > 0 }
    }
}
