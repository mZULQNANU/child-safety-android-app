package com.fyp.childsafety.service

import android.Manifest
import android.app.Notification
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics. ImageFormat
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.YuvImage
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import android.util.Base64
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import com.fyp.childsafety.ChildSafetyApp
import com.fyp.childsafety.utils.FirebaseConfig
import com.google.firebase.Firebase
import com.google.firebase.database.database
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream

/**
 * Service to stream camera and audio data to Firebase Realtime Database.
 * Inherits from LifecycleService to provide a LifecycleOwner for CameraX.
 */
class LiveStreamService : LifecycleService() {

    companion object {
        const val NOTIFICATION_ID = 2001
        const val ACTION_START    = "LIVE_START"
        const val ACTION_STOP     = "LIVE_STOP"

        const val LIVE_PATH       = "liveStream"
        const val VIDEO_PATH      = "liveStream/video/currentFrame"
        const val AUDIO_PATH      = "liveStream/audio/currentChunk"
        const val STATUS_PATH     = "liveStream/status"
    }

    private val db = FirebaseConfig.db
    private val scope = CoroutineScope(Dispatchers.IO)

    private var audioRecord: AudioRecord? = null
    private var audioJob: Job? = null
    private var isStreaming = false

    private val sampleRate = 16000
    private val audioBufferSize by lazy {
        AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_START -> startStreaming()
            ACTION_STOP  -> {
                stopStreaming()
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun startStreaming() {
        // Requirements for Android 14 (API 34) Foreground Services
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val foregroundType = ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA or 
                                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            startForeground(NOTIFICATION_ID, buildNotification(), foregroundType)
        } else {
            startForeground(NOTIFICATION_ID, buildNotification())
        }

        isStreaming = true
        db.child(STATUS_PATH).setValue("live")

        startCameraStream()
        startAudioStream()
    }

    // ─── CAMERA STREAMING ────────────────────────────────────────────────────

    private fun startCameraStream() {
        val imageAnalysis = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
            .build()

        imageAnalysis.setAnalyzer(
            ContextCompat.getMainExecutor(this)
        ) { imageProxy ->
            if (isStreaming) {
                processAndUploadFrame(imageProxy)
            } else {
                imageProxy.close()
            }
        }

        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()
            try {
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    this,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    imageAnalysis
                )
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun processAndUploadFrame(imageProxy: ImageProxy) {
        scope.launch {
            try {
                val bitmap = imageProxyToBitmap(imageProxy)
                imageProxy.close()

                if (bitmap != null) {
                    val resized = Bitmap.createScaledBitmap(bitmap, 480, 360, true)
                    val stream = ByteArrayOutputStream()
                    resized.compress(Bitmap.CompressFormat.JPEG, 40, stream)
                    val bytes = stream.toByteArray()

                    val base64Frame = Base64.encodeToString(bytes, Base64.NO_WRAP)
                    db.child(VIDEO_PATH).setValue(base64Frame)

                    bitmap.recycle()
                    resized.recycle()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun imageProxyToBitmap(imageProxy: ImageProxy): Bitmap? {
        val yBuffer = imageProxy.planes[0].buffer
        val uBuffer = imageProxy.planes[1].buffer
        val vBuffer = imageProxy.planes[2].buffer

        val ySize = yBuffer.remaining()
        val uSize = uBuffer.remaining()
        val vSize = vBuffer.remaining()

        val nv21 = ByteArray(ySize + uSize + vSize)

        yBuffer.get(nv21, 0, ySize)
        vBuffer.get(nv21, ySize, vSize)
        uBuffer.get(nv21, ySize + vSize, uSize)

        val yuvImage = YuvImage(nv21, ImageFormat.NV21, imageProxy.width, imageProxy.height, null)
        val out = ByteArrayOutputStream()
        yuvImage.compressToJpeg(Rect(0, 0, yuvImage.width, yuvImage.height), 100, out)
        val imageBytes = out.toByteArray()
        val bitmap = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)

        val matrix = Matrix()
        matrix.postRotate(imageProxy.imageInfo.rotationDegrees.toFloat())
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    // ─── AUDIO STREAMING ─────────────────────────────────────────────────────

    private fun startAudioStream() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            return
        }

        try {
            audioRecord = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                audioBufferSize
            )
            audioRecord?.startRecording()

            audioJob = scope.launch {
                val buffer = ShortArray(audioBufferSize)
                while (isStreaming) {
                    val bytesRead = audioRecord?.read(buffer, 0, audioBufferSize) ?: 0
                    if (bytesRead > 0) {
                        uploadAudioChunk(buffer.copyOf(bytesRead))
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun uploadAudioChunk(chunk: ShortArray) {
        val byteBuffer = ByteArray(chunk.size * 2)
        for (i in chunk.indices) {
            byteBuffer[i * 2]     = (chunk[i].toInt() and 0xFF).toByte()
            byteBuffer[i * 2 + 1] = (chunk[i].toInt() shr 8).toByte()
        }

        val base64Audio = Base64.encodeToString(byteBuffer, Base64.NO_WRAP)
        db.child(AUDIO_PATH).setValue(base64Audio)
    }

    // ─── STOP STREAMING ──────────────────────────────────────────────────────

    private fun stopStreaming() {
        isStreaming = false
        db.child(STATUS_PATH).setValue("stopped")
        db.child(LIVE_PATH).removeValue()

        audioJob?.cancel()
        try {
            audioRecord?.stop()
        } catch (e: Exception) {}
        audioRecord?.release()
        audioRecord = null
    }

    private fun buildNotification(): Notification {
        return NotificationCompat.Builder(this, ChildSafetyApp.MONITORING_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentTitle("Live Monitoring Active")
            .setContentText("Parent is watching live feed")
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        super.onDestroy()
        stopStreaming()
    }

    override fun onBind(intent: Intent): IBinder? {
        return super.onBind(intent)
    }
}