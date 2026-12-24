
package com.kidsvideo.app

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.VideoView
import android.graphics.Color
import android.graphics.Typeface
import android.widget.Toast
import org.json.JSONArray
import kotlin.math.abs

class MainActivity : Activity() {

    private lateinit var root: FrameLayout
    private lateinit var videoView: VideoView
    private lateinit var emptyMessage: TextView
    private lateinit var addButton: TextView

    private val videos = mutableListOf<String>()

    private var currentIndex = 0
    private var downX = 0f
    private var downY = 0f

    private val prefs by lazy {
        getSharedPreferences("kids_video", MODE_PRIVATE)
    }

    private val pickVideosRequest = 4102

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.setFlags(
            WindowManager.LayoutParams.FLAG_FULLSCREEN,
            WindowManager.LayoutParams.FLAG_FULLSCREEN
        )

        window.navigationBarColor = Color.BLACK
        window.statusBarColor = Color.BLACK

        loadSavedVideos()
        buildScreen()

        if (videos.isNotEmpty()) {
            playAt(currentIndex)
        }
    }

    private fun buildScreen() {

        root = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
        }

        videoView = VideoView(this).apply {

            setBackgroundColor(Color.BLACK)

            setOnPreparedListener { player ->
                player.isLooping = false
                player.setVolume(1f, 1f)
                start()
                updateEmptyState()
            }

            setOnCompletionListener {
                nextVideo()
            }

            setOnErrorListener { _, what, extra ->
                Toast.makeText(
                    this@MainActivity,
                    "Playback error: $what / $extra",
                    Toast.LENGTH_LONG
                ).show()
                true
            }

            setOnTouchListener { _, event ->

                when (event.action) {

                    MotionEvent.ACTION_DOWN -> {
                        downX = event.x
                        downY = event.y
                        true
                    }

                    MotionEvent.ACTION_UP -> {

                        val dx = event.x - downX
                        val dy = event.y - downY

                        if (
                            abs(dy) > 65 &&
                            abs(dy) > abs(dx)
                        ) {

                            if (dy < 0) {
                                nextVideo()
                            } else {
                                previousVideo()
                            }
                        }

                        true
                    }

                    else -> true
                }
            }
        }

        root.addView(
            videoView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        emptyMessage = TextView(this).apply {

            text = "No videos yet\nTap + to add videos"

            setTextColor(Color.WHITE)
            textSize = 22f
            gravity = Gravity.CENTER

            setLineSpacing(8f, 1f)
        }

        root.addView(
            emptyMessage,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        addButton = TextView(this).apply {

            text = "+"
            textSize = 30f
            gravity = Gravity.CENTER

            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD

            setBackgroundColor(0x99000000.toInt())

            contentDescription = "Add videos"

            setOnClickListener {
                openVideoPicker()
            }

            elevation = 12f
        }

        val buttonSize =
            (52 * resources.displayMetrics.density).toInt()

        val margin =
            (16 * resources.displayMetrics.density).toInt()

        val buttonParams = FrameLayout.LayoutParams(
            buttonSize,
            buttonSize,
            Gravity.TOP or Gravity.END
        )

        buttonParams.setMargins(0, margin, margin, 0)

        root.addView(addButton, buttonParams)

        setContentView(root)

        updateEmptyState()
    }

    private fun openVideoPicker() {

        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {

            addCategory(Intent.CATEGORY_OPENABLE)

            type = "video/*"

            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)

            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
            )
        }

        startActivityForResult(intent, pickVideosRequest)
    }

    @Deprecated("Deprecated by Android")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {

        super.onActivityResult(requestCode, resultCode, data)

        if (
            requestCode != pickVideosRequest ||
            resultCode != RESULT_OK ||
            data == null
        ) return

        val selected = mutableListOf<Uri>()

        data.clipData?.let { clip ->

            for (i in 0 until clip.itemCount) {
                selected.add(clip.getItemAt(i).uri)
            }
        }

        data.data?.let {
            if (selected.isEmpty()) selected.add(it)
        }

        var added = 0

        selected.forEach { uri ->

            try {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
            }

            if (!videos.contains(uri.toString())) {
                videos.add(uri.toString())
                added++
            }
        }

        saveVideos()

        if (videos.isNotEmpty()) {
            currentIndex = 0
            playAt(currentIndex)
        }

        updateEmptyState()

        if (added > 0) {
            Toast.makeText(
                this,
                "$added video(s) added",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun playAt(index: Int) {

        if (videos.isEmpty()) {
            updateEmptyState()
            return
        }

        currentIndex =
            ((index % videos.size) + videos.size) % videos.size

        try {

            videoView.stopPlayback()

            videoView.visibility = View.VISIBLE

            videoView.setOnPreparedListener { player ->

                player.isLooping = false

                player.setVolume(1f, 1f)

                videoView.start()

                updateEmptyState()
            }

            videoView.setOnErrorListener { _, what, extra ->

                Toast.makeText(
                    this,
                    "Video error: $what / $extra",
                    Toast.LENGTH_LONG
                ).show()

                true
            }

            videoView.setVideoURI(
                Uri.parse(videos[currentIndex])
            )

        } catch (e: Exception) {

            Toast.makeText(
                this,
                "Unable to open video: ${e.message}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun nextVideo() {

        if (videos.isNotEmpty()) {
            playAt(currentIndex + 1)
        }
    }

    private fun previousVideo() {

        if (videos.isNotEmpty()) {
            playAt(currentIndex - 1)
        }
    }

    private fun updateEmptyState() {

        emptyMessage.visibility =
            if (videos.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun loadSavedVideos() {

        val raw = prefs.getString("video_uris", "[]") ?: "[]"

        try {

            val array = JSONArray(raw)

            for (i in 0 until array.length()) {

                val value = array.optString(i)

                if (value.isNotBlank()) {
                    videos.add(value)
                }
            }

        } catch (_: Exception) {

            videos.clear()
        }
    }

    private fun saveVideos() {

        val array = JSONArray()

        videos.forEach {
            array.put(it)
        }

        prefs.edit()
            .putString("video_uris", array.toString())
            .apply()
    }

    override fun onPause() {

        if (
            ::videoView.isInitialized &&
            videoView.isPlaying
        ) {
            videoView.pause()
        }

        super.onPause()
    }

    override fun onResume() {

        super.onResume()

        if (
            ::videoView.isInitialized &&
            videos.isNotEmpty() &&
            !videoView.isPlaying
        ) {
            videoView.start()
        }
    }
}
