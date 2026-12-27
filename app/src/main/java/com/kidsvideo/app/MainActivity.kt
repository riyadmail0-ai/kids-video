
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
import android.graphics.Color
import android.graphics.Typeface
import android.widget.Toast
import android.view.TextureView
import android.view.ViewGroup
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import kotlin.math.abs

class MainActivity : Activity() {

    private lateinit var root: FrameLayout
    private lateinit var textureView: TextureView
    private lateinit var emptyMessage: TextView
    private lateinit var addButton: TextView

    private var player: ExoPlayer? = null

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

        loadSavedVideos()
        buildScreen()
        initializePlayer()

        if (videos.isNotEmpty()) {
            playAt(currentIndex)
        }
    }

    private fun buildScreen() {

        root = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
        }

        textureView = TextureView(this).apply {
            setBackgroundColor(Color.BLACK)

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

                        if (abs(dy) > 65 && abs(dy) > abs(dx)) {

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
            textureView,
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
            elevation = 12f

            setOnClickListener {
                openVideoPicker()
            }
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

    private fun initializePlayer() {

        player = ExoPlayer.Builder(this).build().apply {

            setVideoTextureView(textureView)

            addListener(object : Player.Listener {

                override fun onPlaybackStateChanged(
                    playbackState: Int
                ) {

                    if (playbackState == Player.STATE_ENDED) {
                        nextVideo()
                    }
                }

                override fun onVideoSizeChanged(
                    videoSize: VideoSize
                ) {

                    val width = videoSize.width
                    val height = videoSize.height

                    if (width <= 0 || height <= 0) return

                    val videoRatio =
                        (width * videoSize.pixelWidthHeightRatio) / height

                    val screenWidth =
                        resources.displayMetrics.widthPixels

                    val screenHeight =
                        resources.displayMetrics.heightPixels

                    val screenRatio =
                        screenWidth.toFloat() / screenHeight

                    val newWidth: Int
                    val newHeight: Int

                    if (screenRatio > videoRatio) {
                        newHeight = screenHeight
                        newWidth = (screenHeight * videoRatio).toInt()
                    } else {
                        newWidth = screenWidth
                        newHeight = (screenWidth / videoRatio).toInt()
                    }

                    textureView.layoutParams =
                        FrameLayout.LayoutParams(
                            newWidth,
                            newHeight,
                            Gravity.CENTER
                        )
                }

                override fun onPlayerError(
                    error: androidx.media3.common.PlaybackException
                ) {

                    Toast.makeText(
                        this@MainActivity,
                        "Video playback error: ${error.errorCodeName}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            })
        }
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

    @Deprecated("Kept for compatibility")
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

        if (data.clipData == null) {
            data.data?.let { selected.add(it) }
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
            if (currentIndex !in videos.indices) {
                currentIndex = 0
            }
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

            val uri = Uri.parse(videos[currentIndex])

            textureView.layoutParams =
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )

            player?.apply {

                stop()

                clearMediaItems()

                setMediaItem(MediaItem.fromUri(uri))

                prepare()

                playWhenReady = true
            }

            updateEmptyState()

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

            val array = org.json.JSONArray(raw)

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

        val array = org.json.JSONArray()

        videos.forEach {
            array.put(it)
        }

        prefs.edit()
            .putString("video_uris", array.toString())
            .apply()
    }

    override fun onPause() {
        player?.pause()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()

        if (videos.isNotEmpty()) {
            player?.play()
        }
    }

    override fun onDestroy() {

        player?.release()
        player = null

        super.onDestroy()
    }
}
