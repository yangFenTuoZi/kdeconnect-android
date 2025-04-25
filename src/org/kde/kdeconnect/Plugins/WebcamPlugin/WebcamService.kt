/*
 * SPDX-FileCopyrightText: 2025 Adam Fallon <adam.eric.fallon@gmail.com>
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

package org.kde.kdeconnect.Plugins.WebcamPlugin

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.media.AudioFormat
import android.media.MediaCodecInfo.CodecProfileLevel.AVCProfileConstrainedBaseline
import android.media.MediaFormat
import android.os.IBinder
import android.util.Log
import android.util.Size
import android.view.Surface
import androidx.annotation.RequiresPermission
import androidx.core.app.NotificationCompat
import androidx.core.content.getSystemService
import androidx.lifecycle.MutableLiveData
import io.github.thibaultbee.streampack.core.elements.encoders.VideoCodecConfig.Companion.getBestBitrate
import io.github.thibaultbee.streampack.core.elements.sources.audio.audiorecord.MicrophoneSourceFactory
import io.github.thibaultbee.streampack.core.elements.sources.video.camera.CameraSourceFactory
import io.github.thibaultbee.streampack.core.elements.sources.video.camera.extensions.defaultCameraId
import io.github.thibaultbee.streampack.core.interfaces.startStream
import io.github.thibaultbee.streampack.core.streamers.single.SingleStreamer
import io.github.thibaultbee.streampack.core.streamers.lifecycle.StreamerActivityLifeCycleObserver
import io.github.thibaultbee.streampack.core.streamers.orientation.IRotationProvider
import io.github.thibaultbee.streampack.core.streamers.orientation.SensorRotationProvider
import io.github.thibaultbee.streampack.core.streamers.single.AudioConfig
import io.github.thibaultbee.streampack.core.streamers.single.VideoConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.kde.kdeconnect.Helpers.NotificationHelper
import org.kde.kdeconnect_tp.R

class WebcamService : Service() {
    private val serviceScope = CoroutineScope(Dispatchers.Default + Job())

    private val streamerRequiredPermissions =
        listOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)

    private val streamer by lazy {
        SingleStreamer(this, withAudio = true, withVideo = true)

    }
    val rotationProvider by lazy {
        val rotationProvider = SensorRotationProvider(this)
        rotationProvider.addListener(object : IRotationProvider.Listener {
            override fun onOrientationChanged(rotation: Int) {
                serviceScope.launch {
                    streamer.setTargetRotation(rotation)
                }
            }
        })
        rotationProvider
    }
    private val streamerLifeCycleObserver by lazy { StreamerActivityLifeCycleObserver(streamer) }
    //private val rotationRepository by lazy { RotationRepository.getInstance(applicationContext) }
    private val isTryingConnectionLiveData = MutableLiveData<Boolean>()

    var addresses: Array<String> = arrayOf()
    var port: Int = -1

    override fun onBind(p0: Intent?): IBinder? {
        return null
    }

    @RequiresPermission(allOf = [Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO])
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when(intent?.action) {
            Actions.START.toString() -> {
                val eAddresses = intent.extras?.getStringArray("addresses")
                val ePort = intent.extras?.getInt("port")
                if (eAddresses == null || ePort == null) {
                    Log.e(LOG_TAG, "No provided address or port for webcam")
                    return super.onStartCommand(intent, flags, startId)
                }

                addresses = eAddresses
                port = ePort

                val eWidth = intent.extras?.getInt("width") ?: 640
                val eHeight = intent.extras?.getInt("height") ?: 480
                val eFps = intent.extras?.getInt("fps") ?: 30
                val eRotation = intent.extras?.getInt("rotation") ?: 0
                val eBitrate = intent.extras?.getInt("bitrate") ?: -1;

                start(Size(eWidth, eHeight), eFps, eRotation, eBitrate)
            }
            Actions.STOP.toString() -> stopSelf()
        }

        return super.onStartCommand(intent, flags, startId)
    }

    @RequiresPermission(allOf = [Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO])
    private fun start(resolution: Size, fps: Int, rotation: Int, bitrate: Int) {
        serviceScope.launch {
            streamer.stopStream()

            setAVSource()
            setVideoConfig(resolution, fps, rotation, bitrate)

            isTryingConnectionLiveData.postValue(true)

            var success = false
            for (address in addresses) {
                try {
                    Log.i(LOG_TAG, "Trying $address:$port")
                    streamer.startStream("srt://$address:$port")
                    success = true
                    break
                } catch (e: Exception) {
                    continue
                }
            }

            if (!success) {
                notify("Failed to start webcam stream")
            }
        }

        var stopIntent = Intent(this, WebcamService::class.java).also {
            it.action = WebcamService.Actions.STOP.toString()
        }

        var pendingStopIntent = PendingIntent.getService(this, 0, stopIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        val notification = NotificationCompat.Builder(this, NotificationHelper.Channels.PERSISTENT).apply {
            setContentTitle("KDE Connect Webcam")
            setContentText("KDE Connect webcam is active")
            setSmallIcon(R.drawable.ic_notification)
            setOngoing(true)
            setPriority(NotificationCompat.PRIORITY_MIN)
            setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            setAutoCancel(false)
            addAction(R.drawable.ic_stop, "Stop", pendingStopIntent)
        }

        startForeground(1237809, notification.build())
    }

    @RequiresPermission(allOf = [Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO])
    private suspend fun setAVSource() {
        streamer.setAudioSource(MicrophoneSourceFactory())
        streamer.setVideoSource(CameraSourceFactory(this@WebcamService.defaultCameraId))
    }

    @RequiresPermission(allOf = [Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO])
    private suspend fun setVideoConfig(resolution: Size, fps: Int, rotation: Int, bitrate: Int) {
        var startBitrate = getBestBitrate(resolution)
        if (bitrate >= 0) {
            startBitrate = bitrate
        }

        val videoConfig = VideoConfig(
            mimeType = MediaFormat.MIMETYPE_VIDEO_AVC,
            resolution = resolution,
            startBitrate = startBitrate,
            fps = fps,
            profile = AVCProfileConstrainedBaseline
        )

        val audioConfig = AudioConfig(
            mimeType = MediaFormat.MIMETYPE_AUDIO_AAC,
            sampleRate = 44100,
            channelConfig = AudioFormat.CHANNEL_IN_STEREO
        )

        when (rotation) {
            0 -> streamer.setTargetRotation(Surface.ROTATION_0)
            1 -> streamer.setTargetRotation(Surface.ROTATION_90)
            2 -> streamer.setTargetRotation(Surface.ROTATION_180)
            3 -> streamer.setTargetRotation(Surface.ROTATION_270)
            else -> streamer.setTargetRotation(Surface.ROTATION_0)
        }

        streamer.setConfig(audioConfig, videoConfig)
    }

    private fun notify(message: String) {
        val notificationManager = this.getSystemService<NotificationManager>()

        val notification = NotificationCompat.Builder(this, NotificationHelper.Channels.DEFAULT)
            .setContentTitle("KDE Connect Webcam")
            .setContentText(message)
            .setTicker(message)
            .setSmallIcon(R.drawable.ic_notification)
            .setDefaults(Notification.DEFAULT_ALL)
            .build()

        NotificationHelper.notifyCompat(notificationManager, 578938, notification)
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.i(LOG_TAG, "Destroying webcam service")
        serviceScope.launch {
            streamer.stopStream()
            serviceScope.cancel()
        }
    }

    enum class Actions {
        START,
        STOP
    }

    companion object {
        val LOG_TAG = "WebcamService"
    }
}