package com.infinityflux.asciivideo

import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {
    private val worker: ExecutorService = Executors.newSingleThreadExecutor()
    private val playbackHandler = Handler(Looper.getMainLooper())
    private lateinit var status: TextView
    private lateinit var preview: TextView
    private lateinit var selectButton: MaterialButton
    private lateinit var convertButton: MaterialButton
    private lateinit var exportButton: MaterialButton
    private lateinit var exportMp4Button: MaterialButton
    private lateinit var progress: ProgressBar
    private var selectedVideo: Uri? = null
    private var selectedName: String = "video"
    private var convertedText: String? = null
    private var convertedFrames: List<String> = emptyList()
    private var convertedWidth = 80
    private var frameDelayMs = 1_000L
    private var frameIndex = 0
    private var isPlaying = false
    private var isBusy = false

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
            val mimeType = contentResolver.getType(uri)
            if (mimeType?.startsWith("video/") != true) {
                Toast.makeText(this, "Select a video file.", Toast.LENGTH_SHORT).show()
                return@registerForActivityResult
            }
            pausePlayback()
            selectedVideo = uri
            selectedName = displayName(uri)
            convertedText = null
            convertedFrames = emptyList()
            status.text = "Selected: $selectedName"
            preview.text = ">>"
            exportButton.isEnabled = false
            exportMp4Button.isEnabled = false
            convertButton.isEnabled = true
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
        window.statusBarColor = Color.WHITE
        window.navigationBarColor = Color.WHITE
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or
            View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        setContentView(createContent())
    }

    private fun createContent(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(8), dp(8), dp(8))
            setBackgroundColor(Color.WHITE)
        }

        val header = label("ASCII Video", 24f, Color.BLACK).apply {
            gravity = Gravity.CENTER
            setTypeface(null, android.graphics.Typeface.BOLD)
            setBackgroundColor(Color.rgb(151, 139, 190))
        }
        root.addView(header, LinearLayout.LayoutParams(-1, dp(54)).apply {
            bottomMargin = dp(8)
        })

        val selectionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        selectButton = outlinedButton("Select Video to Convert").apply {
            setOnClickListener { pickVideo.launch(arrayOf("video/*")) }
        }
        selectionRow.addView(selectButton, LinearLayout.LayoutParams(0, dp(54), 1f).apply {
            marginEnd = dp(6)
        })
        convertButton = MaterialButton(this).apply {
            text = ""
            setIconResource(R.drawable.ic_convert)
            iconTint = ContextCompat.getColorStateList(context, android.R.color.black)
            backgroundTintList = ContextCompat.getColorStateList(context, R.color.convert_orange)
            strokeColor = ContextCompat.getColorStateList(context, android.R.color.black)
            strokeWidth = dp(2)
            cornerRadius = dp(10)
            insetTop = 0
            insetBottom = 0
            isEnabled = false
            contentDescription = "Convert video; choose character width"
            setOnClickListener { showWidthDialog() }
        }
        selectionRow.addView(convertButton, LinearLayout.LayoutParams(dp(54), dp(54)))
        root.addView(selectionRow, LinearLayout.LayoutParams(-1, dp(54)).apply {
            bottomMargin = dp(6)
        })

        val terminal = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(6), dp(6), dp(6), dp(6))
            setBackgroundColor(Color.rgb(56, 56, 56))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.rgb(56, 56, 56))
                setStroke(dp(2), Color.BLACK)
                cornerRadius = dp(8).toFloat()
            }
        }
        preview = label(">>", 8f, Color.WHITE).apply {
            typeface = android.graphics.Typeface.MONOSPACE
            gravity = Gravity.TOP or Gravity.START
            setTextIsSelectable(true)
            setHorizontallyScrolling(true)
            maxLines = 140
        }
        val horizontalScroll = HorizontalScrollView(this).apply {
            isFillViewport = false
            addView(preview, LinearLayout.LayoutParams(-2, -2))
        }
        val verticalScroll = ScrollView(this).apply {
            isFillViewport = false
            addView(horizontalScroll)
        }
        terminal.addView(verticalScroll, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(terminal, LinearLayout.LayoutParams(-1, 0, 1f).apply {
            bottomMargin = dp(6)
        })

        val exportRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        exportButton = outlinedButton("Export .ascii").apply {
            setTextColor(getColor(R.color.accent))
            isEnabled = false
            setOnClickListener {
                createExport.launch("${selectedName.substringBeforeLast('.', selectedName)}.ascii")
            }
        }
        exportRow.addView(exportButton, LinearLayout.LayoutParams(0, dp(54), 1f).apply {
            marginEnd = dp(6)
        })
        exportMp4Button = outlinedButton("Export .mp4").apply {
            setTextColor(getColor(R.color.accent))
            isEnabled = false
            setOnClickListener {
                createMp4Export.launch("${selectedName.substringBeforeLast('.', selectedName)}.mp4")
            }
        }
        exportRow.addView(exportMp4Button, LinearLayout.LayoutParams(0, dp(54), 1f))
        root.addView(exportRow, LinearLayout.LayoutParams(-1, dp(54)).apply {
            bottomMargin = dp(6)
        })

        val statusPanel = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(4), dp(8), dp(4))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.WHITE)
                setStroke(dp(2), Color.BLACK)
                cornerRadius = dp(8).toFloat()
            }
        }
        progress = ProgressBar(this).apply {
            visibility = View.GONE
            isIndeterminate = true
        }
        statusPanel.addView(progress, LinearLayout.LayoutParams(dp(22), dp(22)).apply {
            marginEnd = dp(8)
        })
        status = label("Choose a video to get started.", 13f, Color.DKGRAY)
        statusPanel.addView(status, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(statusPanel, LinearLayout.LayoutParams(-1, dp(44)))
        return root
    }

    private fun showWidthDialog() {
        if (selectedVideo == null || isBusy) return
        val widthInput = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(convertedWidth.toString())
            setSelection(text.length)
            hint = "24–140 characters"
            contentDescription = "ASCII character width"
        }
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle("Character width")
            .setMessage("Choose the width for the ASCII conversion (24–140).")
            .setView(widthInput)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Convert", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val width = widthInput.text.toString().toIntOrNull()
                if (width == null || width !in 24..140) {
                    widthInput.error = "Enter a width from 24 to 140"
                } else {
                    dialog.dismiss()
                    convertVideo(width)
                }
            }
        }
        dialog.show()
    }

    private fun convertVideo(width: Int) {
        val uri = selectedVideo ?: return
        pausePlayback()
        setBusy(true, "Converting video to ASCII…")
        worker.execute {
            try {
                val result = VideoAsciiConverter.convert(applicationContext, uri, width)
                runOnUiThread {
                    convertedText = result.text
                    convertedFrames = result.frames
                    convertedWidth = result.width
                    frameDelayMs = result.frameDelayMs
                    frameIndex = 0
                    showFrame()
                    status.text = "Converted ${result.frameCount} frames at ${result.width} characters wide."
                    exportButton.isEnabled = result.frameCount > 0
                    exportMp4Button.isEnabled = result.frameCount > 0
                    isPlaying = convertedFrames.size > 1
                    if (isPlaying) playbackHandler.postDelayed(advanceFrame, frameDelayMs)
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

    private fun showFrame() {
        if (convertedFrames.isEmpty()) return
        preview.text = convertedFrames[frameIndex]
            .lineSequence()
            .take(140)
            .joinToString("\n") { it.take(100) }
    }

    private fun pausePlayback() {
        isPlaying = false
        playbackHandler.removeCallbacks(advanceFrame)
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
        setBusy(true, "Rendering ASCII animation as MP4…")
        worker.execute {
            try {
                AsciiMp4Exporter.write(temporaryFile, frames, convertedWidth, frameDelayMs)
                contentResolver.openOutputStream(uri)?.use { output ->
                    temporaryFile.inputStream().use { input -> input.copyTo(output) }
                } ?: error("Android could not open the selected destination")
                runOnUiThread {
                    status.text = "ASCII animation exported as MP4."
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
        isBusy = busy
        progress.visibility = if (busy) View.VISIBLE else View.GONE
        selectButton.isEnabled = !busy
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

    private fun outlinedButton(text: String): MaterialButton =
        MaterialButton(this).apply {
            this.text = text
            setTextColor(Color.DKGRAY)
            backgroundTintList = ContextCompat.getColorStateList(context, android.R.color.white)
            strokeColor = ContextCompat.getColorStateList(context, android.R.color.black)
            strokeWidth = dp(2)
            cornerRadius = dp(8)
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
