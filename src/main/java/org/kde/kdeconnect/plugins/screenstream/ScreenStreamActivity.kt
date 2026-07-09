/*
 * SPDX-FileCopyrightText: 2026 KDE Connect Developers
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */
package org.kde.kdeconnect.plugins.screenstream

import android.annotation.SuppressLint
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Rect
import android.os.Bundle
import android.util.Log
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import org.kde.kdeconnect.KdeConnect
import org.kde.kdeconnect.base.BaseActivity
import org.kde.kdeconnect.extensions.viewBinding
import org.kde.kdeconnect.plugins.screenstream.ScreenStreamPlugin.Companion.DEVICE_ID_KEY
import org.kde.kdeconnect_tp.R
import org.kde.kdeconnect_tp.databinding.ActivityScreenStreamBinding

class ScreenStreamActivity : BaseActivity<ActivityScreenStreamBinding>(), ScreenStreamPlugin.Listener {
    override val binding: ActivityScreenStreamBinding by viewBinding(ActivityScreenStreamBinding::inflate)

    private var deviceId: String? = null
    private lateinit var scaleGestureDetector: ScaleGestureDetector

    @Volatile
    private var streamZoom = 1f

    @Volatile
    private var streamPanX = 0f

    @Volatile
    private var streamPanY = 0f

    private var lastTouchX = 0f
    private var lastTouchY = 0f
    private var dragging = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        deviceId = intent.getStringExtra(DEVICE_ID_KEY)
        if (deviceId == null) {
            finish()
            return
        }

        setSupportActionBar(binding.toolbarLayout.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.setDisplayShowHomeEnabled(true)
        supportActionBar?.title = getString(R.string.open_screenstream)

        binding.buttonStart.setOnClickListener {
            plugin()?.startStream()
            updateState()
        }
        binding.buttonStop.setOnClickListener {
            plugin()?.stopStream()
            updateState()
        }
        setupSurfaceGestures()

        updateState()
    }

    override fun onStart() {
        super.onStart()
        plugin()?.addListener(this)
        plugin()?.requestCapabilities()
        updateState()
    }

    override fun onStop() {
        plugin()?.removeListener(this)
        super.onStop()
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }

    override fun onScreenStreamStateChanged() {
        runOnUiThread {
            updateState()
        }
    }

    override fun onScreenStreamFrame(jpegFrame: ByteArray) {
        val bitmap = BitmapFactory.decodeByteArray(jpegFrame, 0, jpegFrame.size) ?: return
        val holder = binding.videoSurface.holder
        if (!holder.surface.isValid) {
            bitmap.recycle()
            return
        }

        val canvas = try {
            holder.lockCanvas()
        } catch (e: IllegalArgumentException) {
            Log.w(LOG_TAG, "Could not lock screen stream surface", e)
            bitmap.recycle()
            return
        } ?: run {
            bitmap.recycle()
            return
        }

        try {
            canvas.drawColor(Color.BLACK)
            canvas.drawBitmap(bitmap, null, fitCenter(bitmap.width, bitmap.height, canvas.width, canvas.height), null)
        } finally {
            holder.unlockCanvasAndPost(canvas)
            bitmap.recycle()
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupSurfaceGestures() {
        scaleGestureDetector = ScaleGestureDetector(this, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                streamZoom = (streamZoom * detector.scaleFactor).coerceIn(1f, MAX_STREAM_ZOOM)
                if (streamZoom <= 1f) {
                    streamPanX = 0f
                    streamPanY = 0f
                }
                return true
            }
        })

        binding.videoSurface.setOnTouchListener { _, event ->
            handleSurfaceTouch(event)
            true
        }
    }

    private fun handleSurfaceTouch(event: MotionEvent) {
        scaleGestureDetector.onTouchEvent(event)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastTouchX = event.x
                lastTouchY = event.y
                dragging = true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!scaleGestureDetector.isInProgress && dragging && streamZoom > 1f) {
                    val deltaX = event.x - lastTouchX
                    val deltaY = event.y - lastTouchY
                    streamPanX += deltaX
                    streamPanY += deltaY
                    lastTouchX = event.x
                    lastTouchY = event.y
                }
            }
            MotionEvent.ACTION_POINTER_UP -> {
                lastTouchX = event.x
                lastTouchY = event.y
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                dragging = false
            }
        }
    }

    private fun plugin(): ScreenStreamPlugin? {
        return KdeConnect.getInstance().getDevicePlugin(deviceId, ScreenStreamPlugin::class.java)
    }

    private fun updateState() {
        val plugin = plugin()
        if (plugin == null) {
            binding.previewStatus.setText(R.string.screenstream_status_unavailable)
            binding.statusText.setText(R.string.screenstream_status_unavailable)
            binding.detailsText.text = ""
            binding.buttonStart.isEnabled = false
            binding.buttonStop.isEnabled = false
            return
        }

        val statusText = when {
            plugin.active -> getString(R.string.screenstream_status_active)
            plugin.status == "starting" -> getString(R.string.screenstream_status_starting)
            plugin.status == "stopping" -> getString(R.string.screenstream_status_stopping)
            plugin.status == "failed" -> plugin.message ?: getString(R.string.screenstream_status_failed)
            plugin.portalAvailable == true -> getString(R.string.screenstream_status_ready)
            plugin.portalAvailable == false -> getString(R.string.screenstream_status_portal_unavailable)
            else -> getString(R.string.screenstream_status_waiting)
        }

        binding.previewStatus.text = if (plugin.active) "" else statusText
        binding.previewStatus.visibility = if (plugin.active) View.GONE else View.VISIBLE
        binding.statusText.text = statusText
        binding.detailsText.text = buildDetails(plugin)
        binding.buttonStart.isEnabled = plugin.portalAvailable == true && !plugin.active && plugin.status != "starting"
        binding.buttonStop.isEnabled = plugin.active || plugin.status == "starting"
    }

    private fun buildDetails(plugin: ScreenStreamPlugin): String {
        val parts = mutableListOf<String>()
        if (plugin.screens.isNotEmpty()) {
            parts += getString(R.string.screenstream_detail_screens, plugin.screens.joinToString())
        }
        if (plugin.sourceTypes.isNotEmpty()) {
            parts += getString(R.string.screenstream_detail_sources, plugin.sourceTypes.joinToString())
        }
        if (plugin.codecs.isNotEmpty()) {
            parts += getString(R.string.screenstream_detail_codecs, plugin.codecs.joinToString())
        }
        if (plugin.transports.isNotEmpty()) {
            parts += getString(R.string.screenstream_detail_transports, plugin.transports.joinToString())
        }
        parts += getString(R.string.screenstream_detail_preferred, plugin.preferredWidth, plugin.preferredHeight, plugin.preferredFps)
        return parts.joinToString(separator = "\n")
    }

    private fun fitCenter(sourceWidth: Int, sourceHeight: Int, targetWidth: Int, targetHeight: Int): Rect {
        if (sourceWidth <= 0 || sourceHeight <= 0 || targetWidth <= 0 || targetHeight <= 0) {
            return Rect(0, 0, targetWidth, targetHeight)
        }

        val scale = minOf(targetWidth.toFloat() / sourceWidth, targetHeight.toFloat() / sourceHeight)
        val zoom = streamZoom
        val width = (sourceWidth * scale * zoom).toInt()
        val height = (sourceHeight * scale * zoom).toInt()
        val maxPanX = maxOf(0f, (width - targetWidth) / 2f)
        val maxPanY = maxOf(0f, (height - targetHeight) / 2f)
        val panX = streamPanX.coerceIn(-maxPanX, maxPanX)
        val panY = streamPanY.coerceIn(-maxPanY, maxPanY)
        streamPanX = panX
        streamPanY = panY
        val left = ((targetWidth - width) / 2f + panX).toInt()
        val top = ((targetHeight - height) / 2f + panY).toInt()
        return Rect(left, top, left + width, top + height)
    }

    companion object {
        private const val LOG_TAG = "ScreenStreamActivity"
        private const val MAX_STREAM_ZOOM = 4f
    }
}
