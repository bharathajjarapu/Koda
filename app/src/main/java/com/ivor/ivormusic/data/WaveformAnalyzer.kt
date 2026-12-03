package com.ivor.ivormusic.data

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaCrypto
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import androidx.media3.common.util.UnstableApi
import com.ivor.ivormusic.service.isDeviceMediaUri
import com.ivor.ivormusic.util.KLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.coroutines.coroutineContext
import kotlin.math.sqrt

/**
 * Measures a whole song's loudness in one decode pass, so the seek bar can draw the parts of a
 * track nobody has reached yet.
 *
 * This is the difference between a waveform and a progress bar with texture. The bar exists so
 * somebody can see the quiet intro, the drop and the outro *before* arriving at them; an envelope
 * that only knows the part already played can show none of that, and grows and re-scales under
 * the eye for the whole of a first listen. So a song is decoded up front and drawn once, frozen.
 *
 * [com.ivor.ivormusic.service.WaveformTap]'s live sampling stays as the fallback for what this
 * cannot decode. [WaveformStore.record] leaves a completed envelope alone.
 */
@UnstableApi
object WaveformAnalyzer {

    private const val TAG = "Waveform"

    /**
     * The window each measurement covers.
     *
     * Matched to the live sampler's cadence on purpose: the two paths fill the same buckets for
     * songs that get some of each, and a much shorter window reports a higher RMS for identical
     * audio, which would draw the analysed half of a song louder than the listened half.
     */
    private const val WINDOW_MS = 100

    /** How long to wait on the codec before looking at cancellation again. */
    private const val CODEC_TIMEOUT_US = 10_000L

    /**
     * How many empty codec turns after the last input before the pass gives up.
     *
     * A decoder that has been told the stream ended and then never reports it leaves this loop
     * spinning on a thread for as long as the song stays queued, since nothing else would end
     * it. Roughly two seconds of waiting, which is far longer than draining ever takes.
     */
    private const val MAX_STALLED_TURNS = 200

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** One decode at a time: this is a whole track through a codec, not a background trickle. */
    private val gate = Mutex()

    private var running: Job? = null

    @Volatile
    private var lastRequest: String? = null

    /** How long to wait before each further attempt at a song whose pass failed. */
    private val RETRY_DELAYS_MS = longArrayOf(1_500L, 4_000L, 10_000L)

    private val failureLock = Any()
    private var failedKey: String? = null
    private var failedAttempts = 0

    /**
     * Measure [songId] unless it is already measured, replacing any pass still running.
     *
     * Safe to call from the player's own thread: nothing here blocks the caller.
     */
    fun request(
        context: Context,
        songId: String,
        uri: Uri,
        durationMs: Long?,
    ) {
        if (songId.isBlank() || !uri.isDeviceMediaUri()) return
        val key = "$songId@$uri"
        if (key == lastRequest) return
        lastRequest = key
        val app = context.applicationContext
        running?.cancel()
        running = scope.launch {
            val failed = gate.withLock {
                if (WaveformStore.isComplete(app, songId)) return@withLock false
                val job = coroutineContext[Job]
                val levels = try {
                    measure(app, uri, durationMs) {
                        job?.isActive != false
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    KLog.w(TAG, "Could not measure $songId", e)
                    null
                }
                // Abandoned for another song, which is not a failure of this one.
                if (job?.isActive == false) return@withLock false
                val envelope = levels?.let { WaveformEnvelope.measured(it) }
                    ?: return@withLock true
                WaveformStore.publish(app, songId, envelope)
                KLog.d(TAG, "Measured whole song $songId")
                false
            }
            if (failed) retryLater(key, songId)
        }
    }

    /**
     * Let the caller's next poll ask for [key] again, after a pause.
     *
     * A container no decoder can open fails
     * identically on every attempt, and must not decode in a loop for the length of the song.
     */
    private suspend fun retryLater(key: String, songId: String) {
        val attempt = synchronized(failureLock) {
            if (failedKey != key) {
                failedKey = key
                failedAttempts = 0
            }
            ++failedAttempts
        }
        if (attempt > RETRY_DELAYS_MS.size) {
            KLog.w(TAG, "Giving up on measuring $songId after $attempt attempts")
            return
        }
        delay(RETRY_DELAYS_MS[attempt - 1])
        if (lastRequest == key) lastRequest = null
    }

    /** Forget the last request, so the next one is taken even if it names the same song. */
    fun reset() {
        lastRequest = null
        running?.cancel()
        synchronized(failureLock) {
            failedKey = null
            failedAttempts = 0
        }
    }

    /**
     * Decode the track and return one RMS per bucket, `NaN` where no audio landed.
     *
     * Cancellation is cooperative: [isActive] is checked on every codec turn.
     */
    private fun measure(
        context: Context,
        uri: Uri,
        hintedDurationMs: Long?,
        isActive: () -> Boolean,
    ): FloatArray? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)

            var track = -1
            var format: MediaFormat? = null
            for (index in 0 until extractor.trackCount) {
                val candidate = extractor.getTrackFormat(index)
                if (candidate.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true) {
                    track = index
                    format = candidate
                    break
                }
            }
            val input = format ?: return null
            val mime = input.getString(MediaFormat.KEY_MIME) ?: return null
            extractor.selectTrack(track)

            // A container that does not declare its length still has the player's, which by the
            // time a song is playing is the decoded duration rather than a metadata guess.
            val durationUs = when {
                input.containsKey(MediaFormat.KEY_DURATION) -> input.getLong(MediaFormat.KEY_DURATION)
                hintedDurationMs != null && hintedDurationMs > 0L -> hintedDurationMs * 1000L
                else -> 0L
            }
            if (durationUs <= 0L) return null

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(input, null, null as MediaCrypto?, 0)
            codec.start()

            return decode(codec, extractor, input, durationUs, isActive)
        } finally {
            try {
                codec?.stop()
            } catch (_: IllegalStateException) {
                // A codec torn down mid-flush has nothing to stop; releasing it is what matters.
            }
            codec?.release()
            extractor.release()
        }
    }

    private fun decode(
        codec: MediaCodec,
        extractor: MediaExtractor,
        inputFormat: MediaFormat,
        durationUs: Long,
        isActive: () -> Boolean,
    ): FloatArray? {
        val buckets = WaveformEnvelope.BUCKETS
        val peaks = FloatArray(buckets) { Float.NaN }

        var sampleRate = inputFormat.optInt(MediaFormat.KEY_SAMPLE_RATE, 44_100)
        var channels = inputFormat.optInt(MediaFormat.KEY_CHANNEL_COUNT, 2)
        var pcmEncoding = AudioFormat.ENCODING_PCM_16BIT

        var scratch = FloatArray(0)
        var windowEnergy = 0.0
        var windowFrames = 0
        var windowStartUs = 0L
        var windowTarget = framesPerWindow(sampleRate)

        val info = MediaCodec.BufferInfo()
        var inputDone = false
        var outputDone = false
        var measured = false
        var stalledTurns = 0

        while (!outputDone) {
            if (!isActive()) return null
            if (stalledTurns > MAX_STALLED_TURNS) {
                KLog.w(TAG, "Decoder stopped producing before the end of the stream")
                break
            }

            if (!inputDone) {
                val index = codec.dequeueInputBuffer(CODEC_TIMEOUT_US)
                if (index >= 0) {
                    val buffer = codec.getInputBuffer(index)
                    val size = if (buffer == null) -1 else extractor.readSampleData(buffer, 0)
                    if (size < 0) {
                        codec.queueInputBuffer(
                            index, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM
                        )
                        inputDone = true
                    } else {
                        codec.queueInputBuffer(index, 0, size, extractor.sampleTime, 0)
                        extractor.advance()
                    }
                }
            }

            when (val index = codec.dequeueOutputBuffer(info, CODEC_TIMEOUT_US)) {
                MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    val output = codec.outputFormat
                    sampleRate = output.optInt(MediaFormat.KEY_SAMPLE_RATE, sampleRate)
                    channels = output.optInt(MediaFormat.KEY_CHANNEL_COUNT, channels)
                    pcmEncoding = output.optInt(MediaFormat.KEY_PCM_ENCODING, pcmEncoding)
                    windowTarget = framesPerWindow(sampleRate)
                }
                MediaCodec.INFO_TRY_AGAIN_LATER, MediaCodec.INFO_OUTPUT_BUFFERS_CHANGED ->
                    if (inputDone) stalledTurns++
                else -> {
                    if (index >= 0) {
                        stalledTurns = 0
                        if (info.size > 0) {
                            val buffer = codec.getOutputBuffer(index)
                            if (buffer != null) {
                                buffer.limit(info.offset + info.size)
                                buffer.position(info.offset)
                                val samples = readSamples(buffer, pcmEncoding, scratch)
                                    ?: return null
                                scratch = samples.first
                                val count = samples.second
                                var cursor = 0
                                while (cursor < count) {
                                    if (windowFrames == 0) {
                                        windowStartUs = info.presentationTimeUs +
                                            (cursor / channels) * 1_000_000L / sampleRate
                                    }
                                    var mono = 0f
                                    var lane = 0
                                    while (lane < channels && cursor < count) {
                                        mono += scratch[cursor]
                                        cursor++
                                        lane++
                                    }
                                    if (lane > 0) {
                                        mono /= lane
                                        windowEnergy += mono.toDouble() * mono
                                        windowFrames++
                                    }
                                    if (windowFrames >= windowTarget) {
                                        fold(peaks, windowStartUs, durationUs, windowEnergy, windowFrames)
                                        measured = true
                                        windowEnergy = 0.0
                                        windowFrames = 0
                                    }
                                }
                            }
                        }
                        codec.releaseOutputBuffer(index, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputDone = true
                    }
                }
            }
        }

        if (windowFrames > 0) {
            fold(peaks, windowStartUs, durationUs, windowEnergy, windowFrames)
            measured = true
        }
        return peaks.takeIf { measured }
    }

    private fun framesPerWindow(sampleRate: Int): Int =
        (sampleRate.toLong() * WINDOW_MS / 1000L).toInt().coerceAtLeast(1)

    /** Keep the loudest window in each bucket, as a listening sample does. */
    private fun fold(
        peaks: FloatArray,
        atUs: Long,
        durationUs: Long,
        energy: Double,
        frames: Int,
    ) {
        if (frames <= 0) return
        val bucket = (atUs.toDouble() / durationUs * peaks.size).toInt()
            .coerceIn(0, peaks.size - 1)
        val rms = sqrt(energy / frames).toFloat().coerceIn(0f, 1f)
        val existing = peaks[bucket]
        if (existing.isNaN() || rms > existing) peaks[bucket] = rms
    }

    /**
     * Copy one output buffer into a reusable float scratch, growing it as needed.
     *
     * In bulk rather than sample by sample: this runs over every frame of the track, and
     * [ByteBuffer.getShort] per sample is several million virtual calls where one array copy and
     * a primitive loop will do.
     */
    private fun readSamples(
        buffer: ByteBuffer,
        pcmEncoding: Int,
        scratch: FloatArray,
    ): Pair<FloatArray, Int>? {
        val ordered = buffer.order(ByteOrder.nativeOrder())
        return when (pcmEncoding) {
            AudioFormat.ENCODING_PCM_FLOAT -> {
                val floats = ordered.asFloatBuffer()
                val count = floats.remaining()
                val out = if (scratch.size >= count) scratch else FloatArray(count)
                floats.get(out, 0, count)
                out to count
            }
            AudioFormat.ENCODING_PCM_16BIT -> {
                val shorts = ordered.asShortBuffer()
                val count = shorts.remaining()
                val out = if (scratch.size >= count) scratch else FloatArray(count)
                for (i in 0 until count) out[i] = shorts.get(i) / 32_768f
                out to count
            }
            // 8-bit and 24/32-bit output exist in the platform but no decoder Koda plays
            // produces them. Measuring them wrongly would be worse than not measuring them.
            else -> null
        }
    }

    private fun MediaFormat.optInt(key: String, fallback: Int): Int =
        if (containsKey(key)) getInteger(key) else fallback
}
