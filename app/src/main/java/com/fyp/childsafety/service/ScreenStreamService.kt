package com.fyp.childsafety.service

import android.app.Notification
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.IBinder
import android.util.Base64
import android.util.DisplayMetrics
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.fyp.childsafety.ChildSafetyApp
import com.fyp.childsafety.utils.FirebaseConfig
import com.google.firebase.Firebase
import com.google.firebase.database.database
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream

class ScreenStreamService : Service() {

    companion object {
        const val NOTIFICATION_ID   = 3001
        const val ACTION_START      = "SCREEN_STREAM_START"
        const val ACTION_STOP       = "SCREEN_STREAM_STOP"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_DATA        = "data"

        // Firebase path for screen frames
        const val SCREEN_PATH = "liveStream/screen/currentFrame"
        const val SCREEN_STATUS = "liveStream/screenStatus"

        // How often to capture a frame (milliseconds)
        const val FRAME_INTERVAL_MS = 600L
    }

    private val db = FirebaseConfig.db
    private val scope = CoroutineScope(Dispatchers.IO)

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay?   = null
    private var imageReader: ImageReader?          = null
    private var captureJob: Job?                   = null
    private var isStreaming = false

    // Screen dimensions
    private var screenWidth  = 0
    private var screenHeight = 0
    private var screenDensity = 0

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, -1)
                val data = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_DATA, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(EXTRA_DATA)
                }

                if (resultCode != -1 && data != null) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        startForeground(
                            NOTIFICATION_ID,
                            buildNotification(),
                            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                        )
                    } else {
                        startForeground(NOTIFICATION_ID, buildNotification())
                    }
                    setupScreenCapture(resultCode, data)
                }
            }
            ACTION_STOP -> {
                stopScreenStream()
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun setupScreenCapture(resultCode: Int, data: Intent) {
        val windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val metrics = windowManager.currentWindowMetrics
            val bounds = metrics.bounds
            screenWidth = bounds.width() / 2
            screenHeight = bounds.height() / 2
            screenDensity = resources.displayMetrics.densityDpi
        } else {
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getMetrics(metrics)
            screenWidth = metrics.widthPixels / 2
            screenHeight = metrics.heightPixels / 2
            screenDensity = metrics.densityDpi
        }

        val projectionManager = getSystemService(MediaProjectionManager::class.java)
        mediaProjection = projectionManager.getMediaProjection(resultCode, data)

        imageReader = ImageReader.newInstance(
            screenWidth,
            screenHeight,
            PixelFormat.RGBA_8888,
            2
        )

        virtualDisplay = mediaProjection?.createVirtualDisplay(
            "ChildSafetyScreenCapture",
            screenWidth,
            screenHeight,
            screenDensity,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            imageReader!!.surface,
            null,
            null
        )

        isStreaming = true
        db.child(SCREEN_STATUS).setValue("live")
        startCapturingFrames()
    }

    private fun startCapturingFrames() {
        captureJob = scope.launch {
            while (isStreaming) {
                captureAndUploadFrame()
                delay(FRAME_INTERVAL_MS)
            }
        }
    }

    private fun captureAndUploadFrame() {
        try {
            val image = imageReader?.acquireLatestImage() ?: return
            val planes = image.planes
            val buffer = planes[0].buffer

            val pixelStride = planes[0].pixelStride
            val rowStride   = planes[0].rowStride
            val rowPadding  = rowStride - pixelStride * screenWidth

            val bitmap = Bitmap.createBitmap(
                screenWidth + rowPadding / pixelStride,
                screenHeight,
                Bitmap.Config.ARGB_8888
            )
            bitmap.copyPixelsFromBuffer(buffer)

            val croppedBitmap = Bitmap.createBitmap(bitmap, 0, 0, screenWidth, screenHeight)

            val stream = ByteArrayOutputStream()
            croppedBitmap.compress(Bitmap.CompressFormat.JPEG, 35, stream)
            val bytes = stream.toByteArray()

            val base64Frame = Base64.encodeToString(bytes, Base64.NO_WRAP)
            db.child(SCREEN_PATH).setValue(base64Frame)

            image.close()
            bitmap.recycle()
            croppedBitmap.recycle()

        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun stopScreenStream() {
        isStreaming = false
        captureJob?.cancel()

        db.child(SCREEN_STATUS).setValue("stopped")
        db.child(SCREEN_PATH).removeValue()

        imageReader?.close()
        virtualDisplay?.release()
        mediaProjection?.stop()

        imageReader    = null
        virtualDisplay = null
        mediaProjection = null
    }

    private fun buildNotification(): Notification {
        return NotificationCompat.Builder(this, ChildSafetyApp.MONITORING_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_slideshow)
            .setContentTitle("Screen Monitoring Active")
            .setContentText("Parent is viewing the screen")
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        super.onDestroy()
        stopScreenStream()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
