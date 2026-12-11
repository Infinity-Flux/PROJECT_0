package com.infinityflux.asciivideo

import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {
    private val worker: ExecutorService = Executors.newSingleThreadExecutor()
    private val playbackHandler = Handler(Looper.getMainLooper())
    private lateinit var status: TextView
    private lateinit var preview: TextView
    private lateinit var widthInput: EditText
    private lateinit var convertButton: MaterialButton
    private lateinit var exportButton: MaterialButton
    private lateinit var exportMp4Button: MaterialButton
    private lateinit var playButton: MaterialButton
    private lateinit var seekBar: SeekBar
    private lateinit var frameCounter: TextView
    private lateinit var progress: ProgressBar
    private var selectedVideo: Uri? = null
    private var selectedName: String = "video"
    private var convertedText: String? = null
    private var convertedFrames: List<String> = emptyList()
    private var convertedWidth = 80
    private var frameDelayMs = 1_000L
    private var frameIndex = 0
    private var isPlaying = false

    private val advanceFrame = object : Runnable {
        override fun run() {
            if (!isPlaying || convertedFrames.isEmpty()) return
            frameIndex = (frameIndex + 1) % convertedFrames.size
            showFrame()
            playbackHandler.postDelayed(this, frameDelayMs)
        }
    }

    private val pickVideo = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            pausePlayback()
            selectedVideo = uri
            selectedName = displayName(uri)
            convertedText = null
            convertedFrames = emptyList()
            status.text = "Selected: $selectedName"
            preview.text = "Convert your video to start ASCII playback."
            exportButton.isEnabled = false
            exportMp4Button.isEnabled = false
            convertButton.isEnabled = true
            playButton.isEnabled = false
            seekBar.isEnabled = false
            updateFrameCounter()
        }
    }

    private val createExport = registerForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) saveExport(uri)
    }

    private val createMp4Export = registerForActivityResult(ActivityResultContracts.CreateDocument("video/mp4")) { uri ->
        if (uri != null) saveMp4Export(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(19, 20, 29)
        window.navigationBarColor = Color.rgb(19, 20, 29)
        setContentView(createContent())
    }

    private fun createContent(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(getColor(R.color.app_background))
        }
        val toolbar = MaterialToolbar(this).apply {
            setBackgroundColor(getColor(R.color.surface))
            title = "ASCII Video"
            subtitle = "VIDEO TO ASCII ANIMATION"
            setTitleTextColor(Color.WHITE)
            setSubtitleTextColor(getColor(R.color.text_muted))
            elevation = dp(3).toFloat()
            setContentInsetsRelative(dp(20), dp(20))
        }
        root.addView(toolbar, LinearLayout.LayoutParams(-1, dp(68)))

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(16), dp(20), dp(18))
        }
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            addView(content)
        }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val logo = ImageView(this).apply {
            setImageResource(R.drawable.ascii_videos_logo)
            contentDescription = "ASCII Videos logo"
            adjustViewBounds = true
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        content.addView(logo, LinearLayout.LayoutParams(-1, dp(118)).apply {
            bottomMargin = dp(8)
        })
        content.addView(label(
            "Turn your videos into living text.",
            18f,
            Color.WHITE,
        ).apply {
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(4))
        }, matchWidthWrap())
        content.addView(label(
            "Everything is processed privately on your device.",
            14f,
            getColor(R.color.text_muted),
        ).apply {
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(18))
        }, matchWidthWrap())

        val chooseButton = materialButton(
            "Choose video",
            R.drawable.ic_video,
            R.color.surface_variant,
        ).apply {
            setOnClickListener { pickVideo.launch(arrayOf("video/*")) }
        }
        content.addView(chooseButton, fullWidthButton())

        val settings = MaterialCardView(this).apply {
            setCardBackgroundColor(getColor(R.color.surface))
            strokeColor = getColor(R.color.outline)
            strokeWidth = dp(1)
            radius = dp(16).toFloat()
            cardElevation = 0f
            useCompatPadding = false
        }
        val settingRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(8))
        }
        settingRow.addView(label("Character width", 16f, Color.WHITE), LinearLayout.LayoutParams(0, -2, 1f))
        widthInput = EditText(this).apply {
            setText("80")
            textSize = 17f
            setTextColor(Color.WHITE)
            setHintTextColor(getColor(R.color.text_muted))
            hint = "24–140"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            gravity = Gravity.CENTER
            setEms(5)
            backgroundTintList = ContextCompat.getColorStateList(context, R.color.accent)
            contentDescription = "ASCII character width"
        }
        settingRow.addView(widthInput, LinearLayout.LayoutParams(dp(96), dp(54)))
        settings.addView(settingRow)
        content.addView(settings, matchWidthWrap().apply {
            topMargin = dp(14)
            bottomMargin = dp(14)
        })

        convertButton = materialButton("Convert video", R.drawable.ic_convert, R.color.accent).apply {
            isEnabled = false
            setOnClickListener { convertVideo() }
        }
        content.addView(convertButton, fullWidthButton())

        exportButton = materialButton("Export .ascii file", R.drawable.ic_download, R.color.surface_variant).apply {
            isEnabled = false
            setOnClickListener {
                createExport.launch("${selectedName.substringBeforeLast('.', selectedName)}.ascii")
            }
        }
        content.addView(exportButton, fullWidthButton().apply { topMargin = dp(10) })

        exportMp4Button = materialButton("Export MP4 video", R.drawable.ic_movie, R.color.surface_variant).apply {
            isEnabled = false
            setOnClickListener {
                createMp4Export.launch("${selectedName.substringBeforeLast('.', selectedName)}.mp4")
            }
        }
        content.addView(exportMp4Button, fullWidthButton().apply { topMargin = dp(10) })

        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            visibility = View.GONE
            isIndeterminate = true
            indeterminateTintList = ContextCompat.getColorStateList(context, R.color.accent)
        }
        content.addView(progress, matchWidthWrap().apply { topMargin = dp(8) })

        status = label("Choose a video to get started.", 14f, getColor(R.color.text_muted)).apply {
            setPadding(dp(2), dp(12), dp(2), dp(14))
            contentDescription = "Conversion status"
        }
        content.addView(status, matchWidthWrap())

        content.addView(label("LIVE PREVIEW", 12f, getColor(R.color.accent)).apply {
            letterSpacing = 0.12f
            setPadding(dp(2), 0, 0, dp(8))
        }, matchWidthWrap())

        val previewCard = MaterialCardView(this).apply {
            setCardBackgroundColor(getColor(R.color.preview_background))
            strokeColor = getColor(R.color.outline)
            strokeWidth = dp(1)
            radius = dp(16).toFloat()
            cardElevation = 0f
        }
        val previewColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        preview = label("Your ASCII animation will appear here.", 8f, getColor(R.color.ascii_green)).apply {
            typeface = android.graphics.Typeface.MONOSPACE
            gravity = Gravity.TOP or Gravity.START
            setTextIsSelectable(true)
            setPadding(dp(6), dp(6), dp(6), dp(12))
        }
        val previewScroll = ScrollView(this).apply {
            isFillViewport = false
            addView(preview)
        }
        previewColumn.addView(previewScroll, LinearLayout.LayoutParams(-1, dp(280), 1f))
        val playbackControls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        playButton = materialButton("Play", R.drawable.ic_play, R.color.accent).apply {
            isEnabled = false
            setOnClickListener { togglePlayback() }
            minWidth = dp(92)
            insetTop = 0
            insetBottom = 0
        }
        playbackControls.addView(playButton, LinearLayout.LayoutParams(-2, dp(44)))
        seekBar = SeekBar(this).apply {
            max = 0
            isEnabled = false
            progressTintList = ContextCompat.getColorStateList(context, R.color.accent)
            thumbTintList = ContextCompat.getColorStateList(context, R.color.accent)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                    if (fromUser && convertedFrames.isNotEmpty()) {
                        frameIndex = progress.coerceIn(convertedFrames.indices)
                        showFrame()
                    }
                }

                override fun onStartTrackingTouch(seekBar: SeekBar) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar) = Unit
            })
        }
        playbackControls.addView(seekBar, LinearLayout.LayoutParams(0, dp(44), 1f).apply {
            marginStart = dp(8)
        })
        frameCounter = label("0 / 0", 12f, getColor(R.color.text_muted)).apply {
            gravity = Gravity.CENTER
        }
        playbackControls.addView(frameCounter, LinearLayout.LayoutParams(dp(52), dp(44)))
        previewColumn.addView(playbackControls, matchWidthWrap().apply { topMargin = dp(8) })
        previewCard.addView(previewColumn)
        content.addView(previewCard, matchWidthWrap())

        root.addView(label("ASCII VIDEOS  •  PRIVATE BY DESIGN", 11f, getColor(R.color.text_muted)).apply {
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }, matchWidthWrap())
        return root
    }

    private fun convertVideo() {
        val uri = selectedVideo ?: return
        val width = widthInput.text.toString().toIntOrNull()
        if (width == null || width !in 24..140) {
            widthInput.error = "Enter a width from 24 to 140"
            return
        }
        pausePlayback()
        setBusy(true, "Reading video…")
        worker.execute {
            try {
                val result = VideoAsciiConverter.convert(applicationContext, uri, width)
                runOnUiThread {
                    convertedText = result.text
                    convertedFrames = result.frames
                    convertedWidth = result.width
                    frameDelayMs = result.frameDelayMs
                    frameIndex = 0
                    seekBar.max = (convertedFrames.size - 1).coerceAtLeast(0)
                    seekBar.progress = 0
                    seekBar.isEnabled = convertedFrames.size > 1
                    showFrame()
                    status.text = "Converted ${result.frameCount} frames at ${result.width} characters wide."
                    exportButton.isEnabled = result.frameCount > 0
                    exportMp4Button.isEnabled = result.frameCount > 0
                    playButton.isEnabled = convertedFrames.size > 1
                    playButton.text = "Play"
                    setBusy(false)
                }
            } catch (error: Exception) {
                runOnUiThread {
                    status.text = "Could not convert video: ${error.message ?: "unknown error"}"
                    setBusy(false)
                }
            }
        }
    }

    private fun togglePlayback() {
        if (convertedFrames.size < 2) return
        if (isPlaying) {
            pausePlayback()
        } else {
            isPlaying = true
            playButton.text = "Pause"
            playButton.setIconResource(R.drawable.ic_pause)
            playbackHandler.postDelayed(advanceFrame, frameDelayMs)
        }
    }

    private fun pausePlayback() {
        isPlaying = false
        playbackHandler.removeCallbacks(advanceFrame)
        if (::playButton.isInitialized) {
            playButton.text = "Play"
            playButton.setIconResource(R.drawable.ic_play)
        }
    }

    private fun showFrame() {
        if (convertedFrames.isEmpty()) return
        preview.text = convertedFrames[frameIndex]
        seekBar.progress = frameIndex
        updateFrameCounter()
    }

    private fun updateFrameCounter() {
        frameCounter.text = if (convertedFrames.isEmpty()) "0 / 0" else "${frameIndex + 1} / ${convertedFrames.size}"
    }

    private fun saveExport(uri: Uri) {
        val text = convertedText ?: return
        setBusy(true, "Saving ASCII animation…")
        worker.execute {
            try {
                contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(text) }
                    ?: error("Android could not open the selected destination")
                runOnUiThread {
                    status.text = "ASCII animation saved successfully."
                    Toast.makeText(this, "Export saved", Toast.LENGTH_SHORT).show()
                    setBusy(false)
                }
            } catch (error: Exception) {
                runOnUiThread {
                    status.text = "Could not save export: ${error.message ?: "unknown error"}"
                    setBusy(false)
                }
            }
        }
    }

    private fun saveMp4Export(uri: Uri) {
        val frames = convertedFrames
        if (frames.isEmpty()) return
        val temporaryFile = File(cacheDir, "ascii-video-${System.nanoTime()}.mp4")
        setBusy(true, "Rendering MP4 video…")
        worker.execute {
            try {
                AsciiMp4Exporter.write(temporaryFile, frames, convertedWidth, frameDelayMs)
                contentResolver.openOutputStream(uri)?.use { output ->
                    temporaryFile.inputStream().use { input -> input.copyTo(output) }
                } ?: error("Android could not open the selected destination")
                runOnUiThread {
                    status.text = "ASCII video exported as MP4."
                    Toast.makeText(this, "MP4 export saved", Toast.LENGTH_SHORT).show()
                    setBusy(false)
                }
            } catch (error: Exception) {
                runOnUiThread {
                    status.text = "Could not export MP4: ${error.message ?: "unknown error"}"
                    setBusy(false)
                }
            } finally {
                temporaryFile.delete()
            }
        }
    }

    private fun setBusy(busy: Boolean, message: String? = null) {
        progress.visibility = if (busy) View.VISIBLE else View.GONE
        convertButton.isEnabled = !busy && selectedVideo != null
        exportButton.isEnabled = !busy && convertedText != null
        exportMp4Button.isEnabled = !busy && convertedFrames.isNotEmpty()
        if (message != null) status.text = message
    }

    private fun displayName(uri: Uri): String {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) return cursor.getString(0) ?: "video"
        }
        return "video"
    }

    private fun materialButton(text: String, icon: Int, background: Int): MaterialButton =
        MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            this.text = text
            setIconResource(icon)
            iconGravity = MaterialButton.ICON_GRAVITY_TEXT_START
            iconPadding = dp(10)
            backgroundTintList = ContextCompat.getColorStateList(context, background)
            setTextColor(Color.WHITE)
            cornerRadius = dp(14)
            insetTop = 0
            insetBottom = 0
            minHeight = dp(54)
            contentDescription = text
        }

    private fun label(text: String, size: Float, color: Int) = TextView(this).apply {
        this.text = text
        textSize = size
        setTextColor(color)
    }

    private fun fullWidthButton() = LinearLayout.LayoutParams(-1, dp(54))
    private fun matchWidthWrap() = LinearLayout.LayoutParams(-1, -2)
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    override fun onStop() {
        pausePlayback()
        super.onStop()
    }

    override fun onDestroy() {
        playbackHandler.removeCallbacksAndMessages(null)
        worker.shutdownNow()
        super.onDestroy()
    }
}
