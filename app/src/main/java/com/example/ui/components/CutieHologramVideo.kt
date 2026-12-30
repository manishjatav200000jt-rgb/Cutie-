package com.example.ui.components

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import androidx.annotation.RawRes
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView

/**
 * Seamless looping, muted TextureView video player for Cutie's hologram hero video.
 * Applies center-crop scaling matrix so there are never black letterbox bars.
 */
@Composable
fun CutieHologramVideo(
    @RawRes videoResId: Int,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val mediaPlayer = remember(videoResId) { MediaPlayer() }

    DisposableEffect(videoResId) {
        onDispose {
            runCatching {
                if (mediaPlayer.isPlaying) mediaPlayer.stop()
                mediaPlayer.release()
            }
        }
    }

    AndroidView(
        modifier = modifier.fillMaxSize(),
        factory = { ctx ->
            TextureView(ctx).apply {
                isOpaque = false
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(
                        surfaceTexture: SurfaceTexture,
                        width: Int,
                        height: Int
                    ) {
                        runCatching {
                            val surface = Surface(surfaceTexture)
                            val uri = Uri.parse("android.resource://${context.packageName}/$videoResId")
                            mediaPlayer.reset()
                            mediaPlayer.setSurface(surface)
                            mediaPlayer.setDataSource(context, uri)
                            mediaPlayer.isLooping = true
                            mediaPlayer.setVolume(0f, 0f)
                            mediaPlayer.setOnVideoSizeChangedListener { _, vw, vh ->
                                applyCenterCrop(this@apply, width, height, vw, vh)
                            }
                            mediaPlayer.setOnPreparedListener { mp ->
                                applyCenterCrop(this@apply, width, height, mp.videoWidth, mp.videoHeight)
                                mp.start()
                            }
                            mediaPlayer.prepareAsync()
                        }
                    }

                    override fun onSurfaceTextureSizeChanged(
                        surfaceTexture: SurfaceTexture,
                        width: Int,
                        height: Int
                    ) {
                        runCatching {
                            if (mediaPlayer.videoWidth > 0 && mediaPlayer.videoHeight > 0) {
                                applyCenterCrop(this@apply, width, height, mediaPlayer.videoWidth, mediaPlayer.videoHeight)
                            }
                        }
                    }

                    override fun onSurfaceTextureDestroyed(surfaceTexture: SurfaceTexture): Boolean {
                        runCatching {
                            if (mediaPlayer.isPlaying) mediaPlayer.pause()
                            mediaPlayer.setSurface(null)
                        }
                        return true
                    }

                    override fun onSurfaceTextureUpdated(surfaceTexture: SurfaceTexture) {}
                }
            }
        }
    )
}

private fun applyCenterCrop(view: TextureView, viewW: Int, viewH: Int, videoW: Int, videoH: Int) {
    if (viewW == 0 || viewH == 0 || videoW == 0 || videoH == 0) return
    val scaleX = viewW.toFloat() / videoW.toFloat()
    val scaleY = viewH.toFloat() / videoH.toFloat()
    val scale = maxOf(scaleX, scaleY)
    val scaledW = videoW * scale
    val scaledH = videoH * scale
    val dx = (viewW - scaledW) / 2f
    val dy = (viewH - scaledH) / 2f
    val matrix = Matrix()
    matrix.setScale(scaledW / viewW, scaledH / viewH)
    matrix.postTranslate(dx, dy)
    view.setTransform(matrix)
}
