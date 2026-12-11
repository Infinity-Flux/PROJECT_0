package com.infinityflux.asciivideo

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import kotlin.math.max
import kotlin.math.roundToInt

internal data class ConversionResult(
    val text: String,
    val frames: List<String>,
    val frameCount: Int,
    val width: Int,
    val frameDelayMs: Long,
)

/** Decodes evenly spaced video frames using Android's media codecs and maps pixels to glyphs. */
internal object VideoAsciiConverter {
    private const val RAMP = " .'`^\",:;Il!i~+_-?][}{1)(|/tfjrxnuvczXYUJCLQ0OZmwqpdbkhao*#MW&8%B@$"
    private const val MAX_FRAMES = 120

    fun convert(context: Context, uri: Uri, width: Int): ConversionResult {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()?.coerceAtLeast(1L) ?: error("Video duration is unavailable")
            val frameCount = (durationMs / 1_000L).coerceIn(1L, MAX_FRAMES.toLong()).toInt()
            val frames = ArrayList<String>(frameCount)
            for (index in 0 until frameCount) {
                val timeUs = if (frameCount == 1) 0L else index.toLong() * durationMs * 1_000L / frameCount
                val bitmap = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST) ?: continue
                try {
                    frames += bitmap.toAscii(width)
                } finally {
                    bitmap.recycle()
                }
            }
            if (frames.isEmpty()) error("No frames could be decoded from this video")
            val output = buildString {
                frames.forEachIndexed { index, frame ->
                    if (index > 0) append("\n\n")
                    append("--- Frame ${index + 1}/${frames.size} ---\n")
                    append(frame)
                }
            }
            return ConversionResult(output, frames, frames.size, width, (durationMs / frames.size).coerceAtLeast(40L))
        } finally {
            retriever.release()
        }
    }

    private fun Bitmap.toAscii(targetWidth: Int): String {
        val targetHeight = max(1, (height.toDouble() / this.width * targetWidth * 0.5).roundToInt())
        val scaled = Bitmap.createScaledBitmap(this, targetWidth, targetHeight, true)
        return try {
            val pixels = IntArray(targetWidth * targetHeight)
            scaled.getPixels(pixels, 0, targetWidth, 0, 0, targetWidth, targetHeight)
            buildString(targetHeight * (targetWidth + 1)) {
                for (y in 0 until targetHeight) {
                    for (x in 0 until targetWidth) {
                        val color = pixels[y * targetWidth + x]
                        val red = color shr 16 and 0xff
                        val green = color shr 8 and 0xff
                        val blue = color and 0xff
                        val luminance = (red * 0.2126 + green * 0.7152 + blue * 0.0722).roundToInt()
                        val rampIndex = (luminance * (RAMP.length - 1) / 255.0).roundToInt()
                        append(RAMP[rampIndex])
                    }
                    if (y < targetHeight - 1) append('\n')
                }
            }
        } finally {
            if (scaled !== this) scaled.recycle()
        }
    }
}
