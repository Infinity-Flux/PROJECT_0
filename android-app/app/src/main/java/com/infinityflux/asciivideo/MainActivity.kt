package com.infinityflux.asciivideo

import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {
    private val worker: ExecutorService = Executors.newSingleThreadExecutor()
    private lateinit var status: TextView
    private lateinit var preview: TextView
    private lateinit var widthInput: EditText
    private lateinit var convertButton: Button
    private lateinit var exportButton: Button
    private lateinit var progress: ProgressBar
    private var selectedVideo: Uri? = null
    private var selectedName: String = "video"
    private var convertedText: String? = null

    private val pickVideo = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            selectedVideo = uri
            selectedName = displayName(uri)
            convertedText = null
            status.text = "Selected: $selectedName"
            preview.text = "Tap Convert to create an ASCII preview."
            exportButton.isEnabled = false
            convertButton.isEnabled = true
        }
    }

    private val createExport = registerForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) saveExport(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(18, 22, 30)
        window.navigationBarColor = Color.rgb(18, 22, 30)
        setContentView(createContent())
    }

    private fun createContent(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 20, 20, 16)
            setBackgroundColor(Color.rgb(18, 22, 30))
        }
        root.addView(TextView(this).apply {
            text = "ASCII Video"
            textSize = 26f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER_VERTICAL
        }, matchWidthWrap())
        root.addView(TextView(this).apply {
            text = "Convert a video into a text-based ASCII animation. Videos stay on your device."
            textSize = 14f
            setTextColor(Color.LTGRAY)
            setPadding(0, 6, 0, 16)
        }, matchWidthWrap())

        val chooseButton = Button(this).apply {
            text = "Choose video"
            setOnClickListener { pickVideo.launch(arrayOf("video/*")) }
        }
        root.addView(chooseButton, matchWidthWrap())

        val options = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        options.addView(TextView(this).apply {
            text = "Character width"
            setTextColor(Color.WHITE)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        widthInput = EditText(this).apply {
            setText("80")
            textSize = 16f
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            hint = "24–140"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            gravity = Gravity.CENTER
            setEms(5)
        }
        options.addView(widthInput, LinearLayout.LayoutParams(-2, -2))
        root.addView(options, matchWidthWrap())

        convertButton = Button(this).apply {
            text = "Convert"
            isEnabled = false
            setOnClickListener { convertVideo() }
        }
        root.addView(convertButton, matchWidthWrap())
        exportButton = Button(this).apply {
            text = "Export .ascii file"
            isEnabled = false
            setOnClickListener { createExport.launch("${selectedName.substringBeforeLast('.', selectedName)}.ascii") }
        }
        root.addView(exportButton, matchWidthWrap())

        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            visibility = View.GONE
            isIndeterminate = true
        }
        root.addView(progress, matchWidthWrap())
        status = TextView(this).apply {
            text = "Choose a video to get started."
            setTextColor(Color.LTGRAY)
            setPadding(0, 8, 0, 8)
        }
        root.addView(status, matchWidthWrap())

        preview = TextView(this).apply {
            text = "Your ASCII preview will appear here."
            textSize = 8f
            typeface = android.graphics.Typeface.MONOSPACE
            setTextColor(Color.rgb(190, 245, 190))
            setPadding(8, 8, 8, 8)
            setBackgroundColor(Color.rgb(8, 11, 14))
            setTextIsSelectable(true)
        }
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            addView(preview)
        }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        return root
    }

    private fun convertVideo() {
        val uri = selectedVideo ?: return
        val width = widthInput.text.toString().toIntOrNull()
        if (width == null || width !in 24..140) {
            widthInput.error = "Enter a width from 24 to 140"
            return
        }
        setBusy(true, "Reading video…")
        worker.execute {
            try {
                val result = VideoAsciiConverter.convert(applicationContext, uri, width)
                runOnUiThread {
                    convertedText = result.text
                    preview.text = result.firstFrame.ifBlank { "No video frames could be decoded." }
                    status.text = "Converted ${result.frameCount} frames at ${result.width} characters wide. Export saves the full animation."
                    exportButton.isEnabled = result.frameCount > 0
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

    private fun setBusy(busy: Boolean, message: String? = null) {
        progress.visibility = if (busy) View.VISIBLE else View.GONE
        convertButton.isEnabled = !busy && selectedVideo != null
        exportButton.isEnabled = !busy && convertedText != null
        if (message != null) status.text = message
    }

    private fun displayName(uri: Uri): String {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) return cursor.getString(0) ?: "video"
        }
        return "video"
    }

    private fun matchWidthWrap() = LinearLayout.LayoutParams(-1, -2)

    override fun onDestroy() {
        worker.shutdownNow()
        super.onDestroy()
    }
}
