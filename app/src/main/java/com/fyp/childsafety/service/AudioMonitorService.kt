package com.fyp.childsafety.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.fyp.childsafety.ChildSafetyApp
import com.fyp.childsafety.database.AppDatabase
import com.fyp.childsafety.model.RiskLog
import com.fyp.childsafety.ui.MainActivity
import com.fyp.childsafety.utils.AlertHelper
import com.fyp.childsafety.utils.SharedPrefsHelper
import com.fyp.childsafety.utils.TFLiteHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AudioMonitorService : Service() {

    companion object {
        const val NOTIFICATION_ID = 1001
        const val ACTION_START = "ACTION_START"
        const val ACTION_STOP  = "ACTION_STOP"

        // Broadcast action — send this when ML detects a threat
        // (Your partner's ML code calls this)
        const val ACTION_RISK_DETECTED = "com.fyp.childsafety.RISK_DETECTED"
        const val EXTRA_RISK_LEVEL  = "risk_level"
        const val EXTRA_TRIGGER     = "trigger_type"
        const val EXTRA_CONFIDENCE  = "confidence"
    }
    private lateinit var tfLiteHelper: TFLiteHelper
    private var audioRecord: AudioRecord? = null
    private var isRecording = false
    private val scope = CoroutineScope(Dispatchers.IO)

    private val sampleRate  = 16000
    private val bufferSize by lazy {
        AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> startMonitoring()
            ACTION_STOP  -> stopSelf()
        }
        return START_STICKY   // Service restarts if killed
    }

    private fun startMonitoring() {
        startForeground(NOTIFICATION_ID, buildNotification())

        // ADD THESE ──────────────────────────
        tfLiteHelper = TFLiteHelper(this)
        tfLiteHelper.loadModel()
        // ─────────────────────────────────────

        startAudioCapture()
    }

    private fun startAudioCapture() {
        if (isRecording) return

        audioRecord = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            bufferSize
        )

        isRecording = true
        audioRecord?.startRecording()

        scope.launch {
            val audioBuffer = ShortArray(bufferSize)
            while (isRecording) {
                val bytesRead = audioRecord?.read(audioBuffer, 0, bufferSize) ?: 0
                if (bytesRead > 0) {
                    if (bytesRead > 0) {
                        // ── Run your model ──────────────────────────────────
                        val result = tfLiteHelper.analyse(audioBuffer)
                        if (result != null) {
                            onRiskDetected(result.riskLevel, result.label, result.score)
                        }
                        // ─────────────────────────────────────────────────────
                    }
                }
            }
        }
    }

    // Called by ML module when a threat is detected
    fun onRiskDetected(level: String, triggerType: String, confidence: Float) {
        scope.launch {
            // 1. Save to database
            val log = RiskLog(
                riskLevel = level,
                triggerType = triggerType,
                confidence = confidence
            )
            AppDatabase.getInstance(this@AudioMonitorService)
                .riskLogDao()
                .insert(log)

            // 2. Send notification
            AlertHelper.showAlertNotification(this@AudioMonitorService, level, triggerType)

            // 3. Send SMS if HIGH risk
            if (level == "HIGH") {
                AlertHelper.sendSmsAlert(this@AudioMonitorService, level, triggerType)
            }

            // 4. Broadcast to UI so Dashboard updates
            val broadcast = Intent(ACTION_RISK_DETECTED).apply {
                putExtra(EXTRA_RISK_LEVEL, level)
                putExtra(EXTRA_TRIGGER, triggerType)
                putExtra(EXTRA_CONFIDENCE, confidence)
            }
            sendBroadcast(broadcast)
        }
    }

    private fun buildNotification(): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, ChildSafetyApp.MONITORING_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("Child Safety Active")
            .setContentText("Monitoring in background…")
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .build()
    }

    override fun onDestroy() {
        super.onDestroy()
        isRecording = false
        audioRecord?.stop()
        audioRecord?.release()
        audioRecord = null
        if (::tfLiteHelper.isInitialized) {
            tfLiteHelper.close()
        }
        SharedPrefsHelper.setMonitoringActive(this, false)
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
