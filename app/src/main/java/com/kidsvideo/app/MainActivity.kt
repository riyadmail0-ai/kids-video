
package com.kidsvideo.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.database.Cursor
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlin.math.abs

class MainActivity : Activity() {

    private lateinit var root: FrameLayout
    private lateinit var playerView: PlayerView
    private lateinit var emptyMessage: TextView
    private lateinit var addButton: TextView
    private lateinit var libraryButton: TextView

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

        playerView = PlayerView(this).apply {
            useController = false
            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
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
                            if (dy < 0) nextVideo()
                            else previousVideo()
                        }
                        true
                    }

                    else -> true
                }
            }
        }

        root.addView(
            playerView,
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

        val buttonSize = (52 * resources.displayMetrics.density).toInt()
        val margin = (16 * resources.displayMetrics.density).toInt()

        libraryButton = TextView(this).apply {
            text = "☰"
            textSize = 27f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setBackgroundColor(0x99000000.toInt())
            contentDescription = "Video library"
            elevation = 12f
            setOnClickListener {
                showVideoLibrary()
            }
        }

        val libraryParams = FrameLayout.LayoutParams(
            buttonSize,
            buttonSize,
            Gravity.TOP or Gravity.START
        )
        libraryParams.setMargins(margin, margin, 0, 0)
        root.addView(libraryButton, libraryParams)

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

        val addParams = FrameLayout.LayoutParams(
            buttonSize,
            buttonSize,
            Gravity.TOP or Gravity.END
        )
        addParams.setMargins(0, margin, margin, 0)
        root.addView(addButton, addParams)

        setContentView(root)
        updateEmptyState()
    }

    private fun initializePlayer() {
        player = ExoPlayer.Builder(this).build().also { exoPlayer ->
            playerView.player = exoPlayer

            exoPlayer.addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_ENDED) {
                        nextVideo()
                    }
                }

                override fun onPlayerError(
                    error: androidx.media3.common.PlaybackException
                ) {
                    Toast.makeText(
                        this@MainActivity,
                        "Playback error: ${error.errorCodeName}",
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

        if (requestCode != pickVideosRequest ||
            resultCode != RESULT_OK || data == null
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
            if (currentIndex !in videos.indices) currentIndex = 0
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

    private fun showVideoLibrary() {
        if (videos.isEmpty()) {
            AlertDialog.Builder(this)
                .setTitle("My Videos")
                .setMessage("No videos added yet.")
                .setPositiveButton("Close", null)
                .show()
            return
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 8, 16, 8)
        }

        val scrollView = ScrollView(this).apply {
            addView(container)
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle("My Videos (${videos.size})")
            .setView(scrollView)
            .setNegativeButton("Close", null)
            .create()

        videos.forEachIndexed { index, video ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(4, 10, 4, 10)
            }

            val name = TextView(this).apply {
                text = getVideoName(Uri.parse(video))
                textSize = 15f
                setTextColor(Color.BLACK)
                maxLines = 2
                layoutParams = LinearLayout.LayoutParams(
                    0,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    1f
                )
            }

            val removeButton = Button(this).apply {
                text = "Remove"
                setOnClickListener {
                    AlertDialog.Builder(this@MainActivity)
                        .setTitle("Remove video?")
                        .setMessage(
                            "Remove this video from Kids Video? " +
                            "The original file will remain on your phone."
                        )
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Remove") { _, _ ->
                            removeVideo(index)
                            dialog.dismiss()
                            if (videos.isNotEmpty()) {
                                showVideoLibrary()
                            }
                        }
                        .show()
                }
            }

            row.addView(name)
            row.addView(removeButton)
            container.addView(row)

            val divider = View(this).apply {
                setBackgroundColor(0xFFDDDDDD.toInt())
            }

            container.addView(
                divider,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    1
                )
            )
        }

        dialog.show()
    }

    private fun getVideoName(uri: Uri): String {
        var result: String? = null
        var cursor: Cursor? = null

        try {
            cursor = contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )

            if (cursor != null && cursor.moveToFirst()) {
                val column = cursor.getColumnIndex(
                    OpenableColumns.DISPLAY_NAME
                )
                if (column >= 0) {
                    result = cursor.getString(column)
                }
            }
        } catch (_: Exception) {
        } finally {
            cursor?.close()
        }

        return result ?: "Video"
    }

    private fun removeVideo(index: Int) {
        if (index !in videos.indices) return

        val removedCurrent = index == currentIndex

        videos.removeAt(index)
        saveVideos()

        if (videos.isEmpty()) {
            currentIndex = 0
            player?.stop()
            player?.clearMediaItems()
        } else if (removedCurrent) {
            currentIndex = index.coerceAtMost(videos.lastIndex)
            playAt(currentIndex)
        } else if (index < currentIndex) {
            currentIndex--
        }

        updateEmptyState()

        Toast.makeText(
            this,
            "Video removed from app",
            Toast.LENGTH_SHORT
        ).show()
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
        if (videos.isNotEmpty()) playAt(currentIndex + 1)
    }

    private fun previousVideo() {
        if (videos.isNotEmpty()) playAt(currentIndex - 1)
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
                if (value.isNotBlank()) videos.add(value)
            }
        } catch (_: Exception) {
            videos.clear()
        }
    }

    private fun saveVideos() {
        val array = org.json.JSONArray()
        videos.forEach { array.put(it) }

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
        if (videos.isNotEmpty()) player?.play()
    }

    override fun onDestroy() {
        playerView.player = null
        player?.release()
        player = null
        super.onDestroy()
    }
}
