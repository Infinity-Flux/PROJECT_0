package com.infinityflux.asciivideo

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.opengl.EGL14
import android.opengl.EGLExt
import android.opengl.GLES20
import android.opengl.GLUtils
import android.view.Surface
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt

internal object AsciiMp4Exporter {
    private const val MIME_TYPE = MediaFormat.MIMETYPE_VIDEO_AVC
    private const val OUTPUT_FPS = 30

    fun write(file: File, frames: List<String>, characterWidth: Int, frameDelayMs: Long) {
        require(frames.isNotEmpty()) { "There are no converted frames to export" }

        val lines = frames.first().lines()
        val columns = maxOf(characterWidth, lines.maxOfOrNull(String::length) ?: characterWidth)
        val outputWidth = (columns * 12).coerceIn(480, 1280).let { it and -2 }
        val outputHeight = calculateHeight(outputWidth, columns, lines.size)
        val fontSize = min(outputWidth.toFloat() / (columns * 0.6f), (outputHeight - 8f) / (lines.size * 1.2f))
        val lineHeight = fontSize * 1.2f
        val bitmap = Bitmap.createBitmap(outputWidth, outputHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(197, 243, 197)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            textSize = fontSize
        }

        val format = MediaFormat.createVideoFormat(MIME_TYPE, outputWidth, outputHeight).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, (outputWidth * outputHeight * 4).coerceIn(1_000_000, 12_000_000))
            setInteger(MediaFormat.KEY_FRAME_RATE, OUTPUT_FPS)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }
        val encoder = MediaCodec.createEncoderByType(MIME_TYPE)
        var inputSurface: Surface? = null
        var renderer: EglFrameRenderer? = null
        val muxer = MediaMuxer(file.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var muxerStarted = false
        var muxerStopped = false
        var encoderStarted = false
        var trackIndex = -1
        val bufferInfo = MediaCodec.BufferInfo()

        fun drainEncoder(endOfStream: Boolean) {
            var finished = false
            while (!finished) {
                when (val outputIndex = encoder.dequeueOutputBuffer(bufferInfo, if (endOfStream) 10_000L else 0L)) {
                    MediaCodec.INFO_TRY_AGAIN_LATER -> {
                        if (!endOfStream) return
                        error("Timed out while encoding the MP4 video")
                    }
                    MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        check(!muxerStarted) { "Encoder changed output format more than once" }
                        trackIndex = muxer.addTrack(encoder.outputFormat)
                        muxer.start()
                        muxerStarted = true
                    }
                    MediaCodec.INFO_OUTPUT_BUFFERS_CHANGED -> Unit
                    else -> if (outputIndex >= 0) {
                        val outputBuffer = encoder.getOutputBuffer(outputIndex)
                            ?: error("Video encoder returned an empty output buffer")
                        if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) {
                            bufferInfo.size = 0
                        }
                        if (bufferInfo.size > 0) {
                            check(muxerStarted) { "Video encoder produced data before its output format" }
                            outputBuffer.position(bufferInfo.offset)
                            outputBuffer.limit(bufferInfo.offset + bufferInfo.size)
                            muxer.writeSampleData(trackIndex, outputBuffer, bufferInfo)
                        }
                        finished = bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                        encoder.releaseOutputBuffer(outputIndex, false)
                    }
                }
            }
        }

        try {
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val encoderSurface = encoder.createInputSurface()
            inputSurface = encoderSurface
            val frameRenderer = EglFrameRenderer(encoderSurface)
            renderer = frameRenderer
            encoder.start()
            encoderStarted = true

            frames.forEachIndexed { index, frame ->
                drawAsciiFrame(canvas, paint, frame, lineHeight)
                val presentationTimeNs = index * frameDelayMs * 1_000_000L
                frameRenderer.draw(bitmap, presentationTimeNs)
                drainEncoder(endOfStream = false)
            }
            drawAsciiFrame(canvas, paint, frames.last(), lineHeight)
            frameRenderer.draw(bitmap, frames.size * frameDelayMs * 1_000_000L)
            encoder.signalEndOfInputStream()
            drainEncoder(endOfStream = true)
            check(muxerStarted) { "Video encoder did not produce an MP4 track" }
            muxer.stop()
            muxerStopped = true
        } finally {
            bitmap.recycle()
            renderer?.release()
            inputSurface?.release()
            if (encoderStarted) {
                try {
                    encoder.stop()
                } catch (_: IllegalStateException) {
                    Unit
                }
            }
            encoder.release()
            if (muxerStarted && !muxerStopped) {
                try {
                    muxer.stop()
                } catch (_: IllegalStateException) {
                    Unit
                }
            }
            muxer.release()
        }
    }

    private fun calculateHeight(width: Int, columns: Int, rows: Int): Int {
        val fontSize = width.toFloat() / (columns * 0.6f)
        return ceil(rows * fontSize * 1.2f + 8f).toInt().coerceIn(2, 1920).let { it + (it % 2) }
    }

    private fun drawAsciiFrame(
        canvas: Canvas,
        paint: Paint,
        frame: String,
        lineHeight: Float,
    ) {
        canvas.drawColor(Color.BLACK)
        frame.lines().forEachIndexed { index, line ->
            canvas.drawText(line, 4f, 4f + paint.textSize + index * lineHeight, paint)
        }
    }

    private class EglFrameRenderer(private val inputSurface: Surface) {
        private val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        private val context: android.opengl.EGLContext
        private val eglSurface: android.opengl.EGLSurface
        private val program: Int
        private val positionAttribute: Int
        private val textureAttribute: Int
        private val textureUniform: Int
        private val positionBuffer = floatBuffer(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f))
        private val textureBuffer = floatBuffer(floatArrayOf(0f, 1f, 1f, 1f, 0f, 0f, 1f, 0f))
        private val texture = IntArray(1)

        init {
            check(display != EGL14.EGL_NO_DISPLAY) { "Could not create an EGL display for MP4 export" }
            val versions = IntArray(2)
            check(EGL14.eglInitialize(display, versions, 0, versions, 1)) {
                "Could not initialize the video encoder's EGL display"
            }
            val configAttributes = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                0x3142, 1,
                EGL14.EGL_NONE,
            )
            val configs = arrayOfNulls<android.opengl.EGLConfig>(1)
            val configCount = IntArray(1)
            check(EGL14.eglChooseConfig(display, configAttributes, 0, configs, 0, 1, configCount, 0) && configCount[0] > 0) {
                "No EGL configuration supports MP4 video encoding"
            }
            val contextAttributes = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
            context = EGL14.eglCreateContext(
                display,
                configs[0],
                EGL14.EGL_NO_CONTEXT,
                contextAttributes,
                0,
            )
            check(context != EGL14.EGL_NO_CONTEXT) { "Could not create an EGL context for MP4 export" }
            eglSurface = EGL14.eglCreateWindowSurface(display, configs[0], inputSurface, intArrayOf(EGL14.EGL_NONE), 0)
            check(eglSurface != EGL14.EGL_NO_SURFACE) { "Could not connect the MP4 encoder surface" }
            check(EGL14.eglMakeCurrent(display, eglSurface, eglSurface, context)) {
                "Could not activate the MP4 encoder surface"
            }
            program = createProgram(VERTEX_SHADER, FRAGMENT_SHADER)
            positionAttribute = GLES20.glGetAttribLocation(program, "aPosition")
            textureAttribute = GLES20.glGetAttribLocation(program, "aTextureCoord")
            textureUniform = GLES20.glGetUniformLocation(program, "uTexture")
            GLES20.glGenTextures(1, texture, 0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture[0])
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        }

        fun draw(bitmap: Bitmap, presentationTimeNs: Long) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture[0])
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
            GLES20.glViewport(0, 0, bitmap.width, bitmap.height)
            GLES20.glUseProgram(program)
            GLES20.glEnableVertexAttribArray(positionAttribute)
            GLES20.glVertexAttribPointer(positionAttribute, 2, GLES20.GL_FLOAT, false, 0, positionBuffer)
            GLES20.glEnableVertexAttribArray(textureAttribute)
            GLES20.glVertexAttribPointer(textureAttribute, 2, GLES20.GL_FLOAT, false, 0, textureBuffer)
            GLES20.glUniform1i(textureUniform, 0)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            EGLExt.eglPresentationTimeANDROID(display, eglSurface, presentationTimeNs)
            check(EGL14.eglSwapBuffers(display, eglSurface)) { "Could not render a frame for the MP4 export" }
        }

        fun release() {
            GLES20.glDeleteTextures(1, texture, 0)
            GLES20.glDeleteProgram(program)
            EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            EGL14.eglDestroySurface(display, eglSurface)
            EGL14.eglDestroyContext(display, context)
            EGL14.eglTerminate(display)
        }

        private fun createProgram(vertexShader: String, fragmentShader: String): Int {
            val vertex = compileShader(GLES20.GL_VERTEX_SHADER, vertexShader)
            val fragment = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentShader)
            val result = GLES20.glCreateProgram()
            GLES20.glAttachShader(result, vertex)
            GLES20.glAttachShader(result, fragment)
            GLES20.glLinkProgram(result)
            val linkStatus = IntArray(1)
            GLES20.glGetProgramiv(result, GLES20.GL_LINK_STATUS, linkStatus, 0)
            GLES20.glDeleteShader(vertex)
            GLES20.glDeleteShader(fragment)
            check(linkStatus[0] == GLES20.GL_TRUE) { "Could not compile the MP4 rendering program" }
            return result
        }

        private fun compileShader(type: Int, source: String): Int {
            val shader = GLES20.glCreateShader(type)
            GLES20.glShaderSource(shader, source)
            GLES20.glCompileShader(shader)
            val compileStatus = IntArray(1)
            GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, compileStatus, 0)
            check(compileStatus[0] == GLES20.GL_TRUE) { "Could not compile the MP4 frame shader" }
            return shader
        }

        private fun floatBuffer(values: FloatArray): FloatBuffer {
            val buffer = ByteBuffer.allocateDirect(values.size * 4)
                .order(ByteOrder.nativeOrder())
                .asFloatBuffer()
            buffer.put(values)
            buffer.position(0)
            return buffer
        }
    }

    private const val VERTEX_SHADER = """
        attribute vec4 aPosition;
        attribute vec2 aTextureCoord;
        varying vec2 vTextureCoord;
        void main() {
            gl_Position = aPosition;
            vTextureCoord = aTextureCoord;
        }
    """

    private const val FRAGMENT_SHADER = """
        precision mediump float;
        varying vec2 vTextureCoord;
        uniform sampler2D uTexture;
        void main() {
            gl_FragColor = texture2D(uTexture, vTextureCoord);
        }
    """
}
