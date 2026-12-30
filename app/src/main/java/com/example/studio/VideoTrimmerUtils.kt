package com.example.studio

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer

object VideoTrimmerUtils {

    suspend fun getVideoDurationMs(context: Context, uri: Uri): Long = withContext(Dispatchers.IO) {
        runCatching {
            val retriever = MediaMetadataRetriever()
            retriever.setDataSource(context, uri)
            val dur = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            retriever.release()
            dur
        }.getOrDefault(0L)
    }

    /**
     * Real lossless MP4 trimmer using Android MediaExtractor + MediaMuxer (no external FFmpeg needed).
     * Saves trimmed output directly to Movies/CutieStudio via MediaStore.
     */
    suspend fun trimAndSaveVideo(
        context: Context,
        sourceUri: Uri,
        startMs: Long,
        endMs: Long
    ): Uri = withContext(Dispatchers.IO) {
        val tempOut = File(context.cacheDir, "cutie_trim_${System.currentTimeMillis()}.mp4")
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null

        try {
            val pfd = context.contentResolver.openFileDescriptor(sourceUri, "r")
                ?: throw IllegalStateException("Selected video open nahi ho paya.")
            pfd.use {
                extractor.setDataSource(it.fileDescriptor)
            }

            muxer = MediaMuxer(tempOut.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val trackIndexMap = mutableMapOf<Int, Int>()
            var maxBufferSize = 1024 * 1024

            val trackCount = extractor.trackCount
            for (i in 0 until trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("video/") || mime.startsWith("audio/")) {
                    extractor.selectTrack(i)
                    val dstIndex = muxer.addTrack(format)
                    trackIndexMap[i] = dstIndex
                    if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                        maxBufferSize = maxOf(maxBufferSize, format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
                    }
                    if (format.containsKey(MediaFormat.KEY_ROTATION)) {
                        runCatching { muxer.setOrientationHint(format.getInteger(MediaFormat.KEY_ROTATION)) }
                    }
                }
            }

            if (trackIndexMap.isEmpty()) {
                throw IllegalStateException("Video me valid audio/video track nahi mila.")
            }

            val startUs = startMs.coerceAtLeast(0L) * 1000L
            val endUs = endMs.coerceAtLeast(startMs + 500L) * 1000L

            muxer.start()
            val buffer = ByteBuffer.allocate(maxBufferSize)
            val info = MediaCodec.BufferInfo()

            extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            var baseTimeUs = -1L

            while (true) {
                info.offset = 0
                info.size = extractor.readSampleData(buffer, 0)
                if (info.size < 0) break

                val sampleTimeUs = extractor.sampleTime
                if (sampleTimeUs > endUs) break

                if (sampleTimeUs >= startUs) {
                    if (baseTimeUs < 0L) baseTimeUs = sampleTimeUs
                    info.presentationTimeUs = (sampleTimeUs - baseTimeUs).coerceAtLeast(0L)
                    @Suppress("WrongConstant")
                    info.flags = extractor.sampleFlags
                    val dstTrack = trackIndexMap[extractor.sampleTrackIndex]
                    if (dstTrack != null) {
                        muxer.writeSampleData(dstTrack, buffer, info)
                    }
                }
                extractor.advance()
            }

            muxer.stop()
            muxer.release()
            muxer = null
            extractor.release()

            val filename = "CutieReel_${System.currentTimeMillis()}.mp4"
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, filename)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/CutieStudio")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val savedUri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Gallery mein save nahi ho paya.")
            resolver.openOutputStream(savedUri)?.use { out ->
                tempOut.inputStream().use { inp -> inp.copyTo(out) }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(savedUri, values, null, null)
            }
            savedUri
        } finally {
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
            runCatching { tempOut.delete() }
        }
    }
}
