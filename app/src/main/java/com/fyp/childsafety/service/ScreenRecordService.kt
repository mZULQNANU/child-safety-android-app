package com.fyp.childsafety.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.res.Resources
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.fyp.childsafety.ChildSafetyApp
import com.fyp.childsafety.ui.MainActivity
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

class ScreenRecordService : Service() {

    companion object {
        const val NOTIFICATION_ID = 1002
        const val ACTION_START = "SCREEN_START"
        const val ACTION_STOP  = "SCREEN_STOP"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_DATA        = "data"
    }

    private var mediaProjection: MediaProjection? = null
    private var mediaRecorder: MediaRecorder?     = null
    private var virtualDisplay: VirtualDisplay?   = null
    private var outputFile: File? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, -1)
                val data       = intent.getParcelableExtra<Intent>(EXTRA_DATA) ?: return START_NOT_STICKY

                startForeground(NOTIFICATION_ID, buildNotification())

                val projectionManager = getSystemService(MediaProjectionManager::class.java)
                mediaProjection = projectionManager.getMediaProjection(resultCode, data)
                startScreenRecord()
            }
            ACTION_STOP -> {
                stopScreenRecord()
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun startScreenRecord() {
        outputFile = createOutputFile()
        val width  = Resources.getSystem().displayMetrics.widthPixels
        val height = Resources.getSystem().displayMetrics.heightPixels
        val density = Resources.getSystem().displayMetrics.densityDpi

        mediaRecorder = MediaRecorder().apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setVideoSource(MediaRecorder.VideoSource.SURFACE)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setOutputFile(outputFile!!.absolutePath)
            setVideoSize(width, height)
            setVideoFrameRate(30)
            setVideoEncoder(MediaRecorder.VideoEncoder.H264)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setVideoEncodingBitRate(5 * 1024 * 1024)
            prepare()
        }

        virtualDisplay = mediaProjection?.createVirtualDisplay(
            "ChildSafetyScreenCapture",
            width, height, density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            mediaRecorder!!.surface,
            null, null
        )

        mediaRecorder?.start()
    }

    private fun stopScreenRecord() {
        try {
            mediaRecorder?.stop()
        } catch (_: Exception) {}
        virtualDisplay?.release()
        mediaProjection?.stop()
        mediaRecorder?.release()
        mediaRecorder  = null
        virtualDisplay = null
        mediaProjection = null
    }

    private fun buildNotification(): Notification {
        val stopIntent = Intent(this, ScreenRecordService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this, 0, stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, ChildSafetyApp.MONITORING_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentTitle("Screen Recording Active")
            .setContentText("Recording screen for safety evidence")
            .addAction(android.R.drawable.ic_delete, "Stop", stopPending)
            .setOngoing(true)
            .build()
    }

    private fun createOutputFile(): File {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val dir = File(filesDir, "recordings/screen").apply { mkdirs() }
        return File(dir, "SCR_$timestamp.mp4")
    }

    override fun onDestroy() {
        super.onDestroy()
        stopScreenRecord()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}