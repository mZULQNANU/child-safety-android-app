package com.fyp.childsafety.ui

import android.graphics.BitmapFactory
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.fyp.childsafety.databinding.FragmentParentLiveBinding
import com.fyp.childsafety.service.FirebaseCommandListener
import com.fyp.childsafety.service.LiveStreamService
import com.fyp.childsafety.service.ScreenStreamService
import com.fyp.childsafety.utils.FirebaseConfig
import com.google.android.material.tabs.TabLayout
import com.google.firebase.Firebase
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.ValueEventListener
import com.google.firebase.database.database

class ParentLiveFragment : Fragment() {

    private var _binding: FragmentParentLiveBinding? = null
    private val binding get() = _binding!!

    private val db = FirebaseConfig.db
    private val uiHandler = Handler(Looper.getMainLooper())

    // Firebase listeners
    private var videoListener:  ValueEventListener? = null
    private var audioListener:  ValueEventListener? = null
    private var screenListener: ValueEventListener? = null
    private var statusListener: ValueEventListener? = null
    private var screenStatusListener: ValueEventListener? = null

    // Audio playback
    private var audioTrack: AudioTrack? = null
    private var isMuted = false

    // Current view mode
    private var isShowingScreen = false

    // Signal quality tracking
    private var frameCount = 0
    private var lastFrameTime = 0L

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentParentLiveBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupAudioTrack()
        setupButtons()
        setupTabs()
        sendStartCommand()
        listenForStatus()
    }

    // ─── SEND COMMANDS TO CHILD ───────────────────────────────────────────────

    private fun sendStartCommand() {
        // Start camera + audio stream
        db.child(FirebaseCommandListener.COMMANDS_PATH)
            .child(FirebaseCommandListener.START_KEY)
            .setValue(true)

        binding.layoutConnecting.visibility  = View.VISIBLE
        binding.tvConnectStatus.text = "Connecting to child's device…"
        binding.tvLiveBadge.visibility = View.GONE
    }

    private fun sendStartScreenCommand() {
        // Tell child's phone to start screen capture
        db.child(FirebaseCommandListener.COMMANDS_PATH)
            .child(FirebaseCommandListener.START_SCREEN_KEY)
            .setValue(true)

        binding.tvConnectStatus.text = "Starting screen stream…"
        binding.layoutConnecting.visibility = View.VISIBLE
    }

    private fun sendStopScreenCommand() {
        db.child(FirebaseCommandListener.COMMANDS_PATH)
            .child(FirebaseCommandListener.STOP_SCREEN_KEY)
            .setValue(true)
    }

    // ─── TABS — switch between Camera and Screen ──────────────────────────────

    private fun setupTabs() {
        binding.tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) {
                when (tab?.position) {
                    0 -> showCameraView()   // Camera tab
                    1 -> showScreenView()   // Screen tab
                }
            }
            override fun onTabUnselected(tab: TabLayout.Tab?) {}
            override fun onTabReselected(tab: TabLayout.Tab?) {}
        })
    }

    private fun showCameraView() {
        isShowingScreen = false
        binding.ivLiveFeed.visibility    = View.VISIBLE
        binding.ivScreenFeed.visibility  = View.GONE
        // Stop screen stream to save data
        sendStopScreenCommand()
        stopListeningToScreen()
    }

    private fun showScreenView() {
        isShowingScreen = true
        binding.ivLiveFeed.visibility    = View.GONE
        binding.ivScreenFeed.visibility  = View.VISIBLE
        // Request screen stream from child's phone
        sendStartScreenCommand()
        listenForScreenStatus()
    }

    // ─── LISTEN FOR STATUS FROM CHILD ────────────────────────────────────────

    private fun listenForStatus() {
        statusListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val status = snapshot.getValue(String::class.java) ?: return
                if (status == "live") {
                    uiHandler.post {
                        binding.layoutConnecting.visibility = View.GONE
                        binding.tvLiveBadge.visibility      = View.VISIBLE
                        binding.tvAudioStatus.text          = "🎙️ Audio live"
                    }
                    startReceivingVideo()
                    startReceivingAudio()
                }
            }
            override fun onCancelled(error: DatabaseError) {}
        }
        db.child(LiveStreamService.STATUS_PATH).addValueEventListener(statusListener!!)
    }

    private fun listenForScreenStatus() {
        screenStatusListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val status = snapshot.getValue(String::class.java) ?: return
                if (status == "live") {
                    uiHandler.post {
                        binding.layoutConnecting.visibility = View.GONE
                    }
                    startReceivingScreen()
                }
            }
            override fun onCancelled(error: DatabaseError) {}
        }
        db.child(ScreenStreamService.SCREEN_STATUS).addValueEventListener(screenStatusListener!!)
    }

    // ─── RECEIVE CAMERA FRAMES ────────────────────────────────────────────────

    private fun startReceivingVideo() {
        videoListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (isShowingScreen) return   // don't update if on screen tab
                val base64 = snapshot.getValue(String::class.java) ?: return
                decodeAndShow(base64, isScreen = false)
            }
            override fun onCancelled(error: DatabaseError) {}
        }
        db.child(LiveStreamService.VIDEO_PATH).addValueEventListener(videoListener!!)
    }

    // ─── RECEIVE SCREEN FRAMES ────────────────────────────────────────────────

    private fun startReceivingScreen() {
        screenListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (!isShowingScreen) return  // don't update if on camera tab
                val base64 = snapshot.getValue(String::class.java) ?: return
                decodeAndShow(base64, isScreen = true)
            }
            override fun onCancelled(error: DatabaseError) {}
        }
        db.child(ScreenStreamService.SCREEN_PATH).addValueEventListener(screenListener!!)
    }

    // ─── DECODE BASE64 → BITMAP → IMAGEVIEW ──────────────────────────────────

    private fun decodeAndShow(base64: String, isScreen: Boolean) {
        try {
            val bytes  = Base64.decode(base64, Base64.NO_WRAP)
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return

            uiHandler.post {
                if (isScreen) {
                    binding.ivScreenFeed.setImageBitmap(bitmap)
                } else {
                    binding.ivLiveFeed.setImageBitmap(bitmap)
                    updateSignalQuality()
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // ─── RECEIVE AND PLAY AUDIO ───────────────────────────────────────────────

    private fun startReceivingAudio() {
        audioListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (isMuted) return
                val base64Audio = snapshot.getValue(String::class.java) ?: return
                try {
                    val bytes = Base64.decode(base64Audio, Base64.NO_WRAP)
                    audioTrack?.write(bytes, 0, bytes.size)
                } catch (e: Exception) { e.printStackTrace() }
            }
            override fun onCancelled(error: DatabaseError) {}
        }
        db.child(LiveStreamService.AUDIO_PATH).addValueEventListener(audioListener!!)
    }

    // ─── AUDIO SETUP ─────────────────────────────────────────────────────────

    private fun setupAudioTrack() {
        val sampleRate = 16000
        val bufferSize = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        audioTrack = AudioTrack(
            AudioManager.STREAM_MUSIC,
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            bufferSize,
            AudioTrack.MODE_STREAM
        )
        audioTrack?.play()
    }

    // ─── BUTTONS ─────────────────────────────────────────────────────────────

    private fun setupButtons() {

        binding.btnMute.setOnClickListener {
            isMuted = !isMuted
            binding.btnMute.text = if (isMuted) "🔊 Unmute" else "🔇 Mute"
            binding.tvAudioStatus.text = if (isMuted) "🎙️ Audio muted" else "🎙️ Audio live"
        }

        binding.btnScreenToggle.setOnClickListener {
            // Switch to screen tab programmatically
            binding.tabLayout.getTabAt(1)?.select()
        }

        binding.btnStopLive.setOnClickListener {
            stopEverything()
        }
    }

    // ─── STOP EVERYTHING ─────────────────────────────────────────────────────

    private fun stopEverything() {
        // Send stop commands to child
        db.child(FirebaseCommandListener.COMMANDS_PATH)
            .child(FirebaseCommandListener.STOP_KEY).setValue(true)
        sendStopScreenCommand()

        // Remove all listeners
        removeAllListeners()

        // Stop audio
        audioTrack?.stop()
        audioTrack?.release()
        audioTrack = null

        // Go back
        findNavController().popBackStack()
    }

    private fun stopListeningToScreen() {
        screenListener?.let {
            db.child(ScreenStreamService.SCREEN_PATH).removeEventListener(it)
        }
        screenStatusListener?.let {
            db.child(ScreenStreamService.SCREEN_STATUS).removeEventListener(it)
        }
    }

    private fun removeAllListeners() {
        videoListener?.let  { db.child(LiveStreamService.VIDEO_PATH).removeEventListener(it) }
        audioListener?.let  { db.child(LiveStreamService.AUDIO_PATH).removeEventListener(it) }
        statusListener?.let { db.child(LiveStreamService.STATUS_PATH).removeEventListener(it) }
        stopListeningToScreen()
    }

    // ─── SIGNAL QUALITY ───────────────────────────────────────────────────────

    private fun updateSignalQuality() {
        frameCount++
        val now = System.currentTimeMillis()
        if (frameCount % 10 == 0) {
            val fps = if (lastFrameTime > 0) (10_000 / (now - lastFrameTime)).toInt() else 0
            lastFrameTime = now
            val quality = when {
                fps >= 2  -> "Good"
                fps >= 1  -> "Fair"
                else      -> "Poor"
            }
            binding.tvQuality.text = "Signal: $quality"
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        stopEverything()
        _binding = null
    }
}
