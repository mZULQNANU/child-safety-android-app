package com.fyp.childsafety.utils

import android.content.Context
import android.util.Log
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import kotlin.math.*

class TFLiteHelper(private val context: Context) {

    companion object {
        private const val TAG = "TFLiteHelper"

        // ── Your model file name ──
        private const val MODEL_FILE = "audio_model.tflite"

        // ── Your model's exact input shape ──
        // Discovered by reading audio_model.tflite
        // Input: [1, 40, 100, 1] = batch, MFCC features, time frames, channel
        private const val NUM_MFCC       = 40    // rows
        private const val NUM_FRAMES     = 100   // columns
        private const val SAMPLE_RATE    = 22050 // standard for audio models
        private const val HOP_LENGTH     = 512   // samples between frames
        // Total audio needed: 100 frames × 512 hop = ~51200 samples = ~2.3 seconds

        // ── Output threshold ──
        // Output is a single float 0.0 to 1.0
        // Above this = threat detected
        private const val THREAT_THRESHOLD = 0.70f
    }

    private var interpreter: Interpreter? = null
    private var isLoaded = false

    // ── Load model from assets folder ──
    fun loadModel(): Boolean {
        return try {
            interpreter = Interpreter(loadModelFile())
            isLoaded = true
            Log.d(TAG, "✅ Model loaded: $MODEL_FILE")
            true
        } catch (e: Exception) {
            Log.e(TAG, "❌ Failed to load model: ${e.message}")
            false
        }
    }

    private fun loadModelFile(): MappedByteBuffer {
        val fd = context.assets.openFd(MODEL_FILE)
        val stream = FileInputStream(fd.fileDescriptor)
        return stream.channel.map(
            FileChannel.MapMode.READ_ONLY,
            fd.startOffset,
            fd.declaredLength
        )
    }

    // ── MAIN FUNCTION ──
    // Call this with raw audio from the microphone
    // Returns DetectionResult if threat found, null if safe
    fun analyse(rawAudio: ShortArray): DetectionResult? {
        if (!isLoaded || interpreter == null) return null

        return try {
            // Step 1: Convert Short PCM audio → normalized Float audio
            val floatAudio = normalizeAudio(rawAudio)

            // Step 2: Extract MFCC features
            // Your model expects a [40 × 100] MFCC matrix
            val mfccMatrix = extractMFCC(floatAudio)

            // Step 3: Pack into ByteBuffer for TFLite
            // Shape: [1, 40, 100, 1]
            val inputBuffer = ByteBuffer
                .allocateDirect(1 * NUM_MFCC * NUM_FRAMES * 1 * 4) // 4 = bytes per float
                .order(ByteOrder.nativeOrder())

            for (i in 0 until NUM_MFCC) {
                for (j in 0 until NUM_FRAMES) {
                    inputBuffer.putFloat(mfccMatrix[i][j])
                }
            }

            // Step 4: Prepare output buffer [1, 1]
            val outputBuffer = Array(1) { FloatArray(1) }

            // Step 5: Run the model
            interpreter?.run(inputBuffer, outputBuffer)

            // Step 6: Read the result
            val score = outputBuffer[0][0]
            Log.d(TAG, "Model output: $score (threshold: $THREAT_THRESHOLD)")

            // Step 7: Decide risk level based on score
            when {
                score >= THREAT_THRESHOLD -> {
                    val riskLevel = when {
                        score >= 0.90f -> "HIGH"
                        score >= 0.70f -> "MEDIUM"
                        else           -> "MEDIUM"
                    }
                    DetectionResult(
                        score     = score,
                        riskLevel = riskLevel,
                        label     = if (score >= 0.90f) "scream" else "cry"
                    )
                }
                else -> null  // safe — no alert
            }

        } catch (e: Exception) {
            Log.e(TAG, "Analysis failed: ${e.message}")
            null
        }
    }

    // ── Step A: Normalize raw PCM audio to -1.0 .. 1.0 ──
    private fun normalizeAudio(buffer: ShortArray): FloatArray {
        return FloatArray(buffer.size) { i ->
            buffer[i] / 32768.0f
        }
    }

    // ── Step B: Extract MFCC features ──
    // Produces a [40 × 100] matrix matching your model's expected input
    private fun extractMFCC(audio: FloatArray): Array<FloatArray> {
        val numMfcc   = NUM_MFCC
        val numFrames = NUM_FRAMES
        val frameSize = 2048  // FFT window size
        val hopSize   = HOP_LENGTH

        // Result matrix: [40 rows][100 cols]
        val mfcc = Array(numMfcc) { FloatArray(numFrames) }

        // Precompute DCT basis (for MFCC from mel filterbank)
        val dctBasis = precomputeDCT(numMfcc, 128)

        // Process each time frame
        for (frameIdx in 0 until numFrames) {
            val start = frameIdx * hopSize

            // Extract one frame of audio (with zero-padding if needed)
            val frame = FloatArray(frameSize) { i ->
                val sampleIdx = start + i
                if (sampleIdx < audio.size) audio[sampleIdx] else 0f
            }

            // Apply Hann window to reduce spectral leakage
            applyHannWindow(frame)

            // Compute power spectrum via FFT
            val powerSpectrum = computePowerSpectrum(frame)

            // Apply mel filterbank (128 filters)
            val melEnergies = applyMelFilterbank(powerSpectrum, 128, SAMPLE_RATE)

            // Log compression (prevents very large values)
            val logMel = FloatArray(128) { i -> ln(melEnergies[i].coerceAtLeast(1e-10f)) }

            // Apply DCT to get MFCC coefficients
            for (mfccIdx in 0 until numMfcc) {
                var sum = 0f
                for (melIdx in 0 until 128) {
                    sum += dctBasis[mfccIdx][melIdx] * logMel[melIdx]
                }
                mfcc[mfccIdx][frameIdx] = sum
            }
        }

        // Normalize each MFCC coefficient across time (zero mean, unit variance)
        for (i in 0 until numMfcc) {
            val mean = mfcc[i].average().toFloat()
            val std  = sqrt(mfcc[i].map { (it - mean).pow(2) }.average().toFloat())
                .coerceAtLeast(1e-8f)
            for (j in 0 until numFrames) {
                mfcc[i][j] = (mfcc[i][j] - mean) / std
            }
        }

        return mfcc
    }

    // Hann window function
    private fun applyHannWindow(frame: FloatArray) {
        val n = frame.size
        for (i in frame.indices) {
            frame[i] *= (0.5f * (1f - cos(2f * PI.toFloat() * i / (n - 1))))
        }
    }

    // Simple FFT power spectrum (magnitude squared)
    private fun computePowerSpectrum(frame: FloatArray): FloatArray {
        val n = frame.size
        val halfN = n / 2 + 1
        val power = FloatArray(halfN)

        // DFT (slow but correct — fine for 2048 samples on mobile)
        for (k in 0 until halfN) {
            var real = 0f
            var imag = 0f
            for (t in frame.indices) {
                val angle = -2.0 * PI * k * t / n
                real += frame[t] * cos(angle).toFloat()
                imag += frame[t] * sin(angle).toFloat()
            }
            power[k] = (real * real + imag * imag) / n
        }
        return power
    }

    // Mel filterbank — converts FFT bins to mel-scaled energies
    private fun applyMelFilterbank(
        powerSpectrum: FloatArray,
        numFilters: Int,
        sampleRate: Int
    ): FloatArray {
        val n = powerSpectrum.size
        val nyquist = sampleRate / 2.0

        // Convert Hz to Mel and back
        fun hzToMel(hz: Double) = 2595.0 * log10(1.0 + hz / 700.0)
        fun melToHz(mel: Double) = 700.0 * (10.0.pow(mel / 2595.0) - 1.0)

        val melMin = hzToMel(0.0)
        val melMax = hzToMel(nyquist)
        val melPoints = DoubleArray(numFilters + 2) { i ->
            melMin + i * (melMax - melMin) / (numFilters + 1)
        }
        val hzPoints = DoubleArray(numFilters + 2) { i -> melToHz(melPoints[i]) }
        val binPoints = IntArray(numFilters + 2) { i ->
            ((hzPoints[i] / nyquist) * (n - 1)).toInt().coerceIn(0, n - 1)
        }

        val filterbank = FloatArray(numFilters)
        for (m in 0 until numFilters) {
            val f0 = binPoints[m]
            val f1 = binPoints[m + 1]
            val f2 = binPoints[m + 2]

            var energy = 0f
            for (k in f0..f2) {
                val weight = when {
                    k in f0..f1 -> if (f1 > f0) (k - f0).toFloat() / (f1 - f0) else 0f
                    else         -> if (f2 > f1) (f2 - k).toFloat() / (f2 - f1) else 0f
                }
                if (k < powerSpectrum.size) energy += weight * powerSpectrum[k]
            }
            filterbank[m] = energy
        }
        return filterbank
    }

    // Precompute DCT-II basis matrix for MFCC
    private fun precomputeDCT(numCoeffs: Int, numFilters: Int): Array<FloatArray> {
        return Array(numCoeffs) { n ->
            FloatArray(numFilters) { k ->
                cos(PI * n * (2 * k + 1) / (2.0 * numFilters)).toFloat()
            }
        }
    }

    // Release model from memory
    fun close() {
        interpreter?.close()
        interpreter = null
        isLoaded    = false
    }
}

// Result returned when a threat is detected
data class DetectionResult(
    val score:     Float,   // raw model output 0.0–1.0
    val riskLevel: String,  // "MEDIUM" or "HIGH"
    val label:     String   // "cry" or "scream"
)