package com.Lia.assistant.voice

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import kotlin.math.max
import kotlin.math.sqrt

object PcmRms {
  fun rms(pcm16: ByteArray): Float {
    val sampleCount = pcm16.size / 2
    if (sampleCount <= 0) return 0f
    var sumSquares = 0.0
    var i = 0
    while (i + 1 < pcm16.size) {
      val low = pcm16[i].toInt() and 0xFF
      val high = pcm16[i + 1].toInt()
      val sample = (high shl 8) or low
      val normalized = sample / 32768.0
      sumSquares += normalized * normalized
      i += 2
    }
    val value = sqrt(sumSquares / sampleCount).toFloat()
    return value.coerceIn(0f, 1f)
  }
}

class LiveAudioIO(
  private val onMicChunk: (ByteArray) -> Unit,
  private val onMicAmplitude: (Float) -> Unit,
) {
  private var audioRecord: AudioRecord? = null
  private var aec: AcousticEchoCanceler? = null
  private var ns: NoiseSuppressor? = null
  private var agc: AutomaticGainControl? = null
  private var micThread: Thread? = null

  @Volatile
  private var capturing = false

  private val trackLock = Any()
  private var audioTrack: AudioTrack? = null

  @Volatile
  private var playbackVolume = 1.0f

  @SuppressLint("MissingPermission")
  fun startCapture(): Boolean {
    if (capturing) return true
    val minBuf = AudioRecord.getMinBufferSize(
      MIC_SAMPLE_RATE,
      AudioFormat.CHANNEL_IN_MONO,
      AudioFormat.ENCODING_PCM_16BIT,
    )
    val bufferSize = max(if (minBuf > 0) minBuf else CHUNK_BYTES * 2, 4096)

    val record = try {
      AudioRecord(
        MediaRecorder.AudioSource.VOICE_COMMUNICATION,
        MIC_SAMPLE_RATE,
        AudioFormat.CHANNEL_IN_MONO,
        AudioFormat.ENCODING_PCM_16BIT,
        bufferSize,
      )
    } catch (_: Throwable) {
      return false
    }

    if (record.state != AudioRecord.STATE_INITIALIZED) {
      try {
        record.release()
      } catch (_: Throwable) {
      }
      return false
    }

    val sessionId = record.audioSessionId
    try {
      if (AcousticEchoCanceler.isAvailable()) {
        aec = AcousticEchoCanceler.create(sessionId)?.apply { enabled = true }
      }
    } catch (_: Throwable) {
    }
    try {
      if (NoiseSuppressor.isAvailable()) {
        ns = NoiseSuppressor.create(sessionId)?.apply { enabled = true }
      }
    } catch (_: Throwable) {
    }
    try {
      if (AutomaticGainControl.isAvailable()) {
        agc = AutomaticGainControl.create(sessionId)?.apply { enabled = true }
      }
    } catch (_: Throwable) {
    }

    audioRecord = record
    capturing = true
    try {
      record.startRecording()
    } catch (_: Throwable) {
      capturing = false
      releaseMic()
      return false
    }

    val thread = Thread(
      {
        val buffer = ByteArray(CHUNK_BYTES)
        while (capturing) {
          val read = try {
            record.read(buffer, 0, buffer.size)
          } catch (_: Throwable) {
            -1
          }
          if (read > 0) {
            val chunk = if (read == buffer.size) buffer.copyOf() else buffer.copyOf(read)
            val amp = PcmRms.rms(chunk)
            onMicAmplitude(amp)
            onMicChunk(chunk)
          } else if (read < 0) {
            break
          }
        }
      },
      "lia-mic-capture",
    )
    micThread = thread
    thread.start()
    return true
  }

  fun playChunk(bytes: ByteArray): Float {
    if (bytes.isEmpty()) return 0f
    val track = ensureTrack() ?: return 0f
    try {
      if (track.playState != AudioTrack.PLAYSTATE_PLAYING) {
        track.play()
      }
      track.write(bytes, 0, bytes.size)
    } catch (_: Throwable) {
    }
    return PcmRms.rms(bytes)
  }

  fun flushPlayback() {
    synchronized(trackLock) {
      val track = audioTrack ?: return
      try {
        track.pause()
        track.flush()
        track.play()
      } catch (_: Throwable) {
      }
    }
  }

  fun setVolume(volume: Float) {
    val clamped = volume.coerceIn(0f, 1f)
    playbackVolume = clamped
    synchronized(trackLock) {
      try {
        audioTrack?.setVolume(clamped)
      } catch (_: Throwable) {
      }
    }
  }

  fun release() {
    capturing = false
    try {
      micThread?.join(250)
    } catch (_: InterruptedException) {
    }
    micThread = null
    releaseMic()
    synchronized(trackLock) {
      try {
        audioTrack?.pause()
        audioTrack?.flush()
        audioTrack?.release()
      } catch (_: Throwable) {
      }
      audioTrack = null
    }
  }

  private fun releaseMic() {
    try {
      aec?.release()
    } catch (_: Throwable) {
    }
    aec = null
    try {
      ns?.release()
    } catch (_: Throwable) {
    }
    ns = null
    try {
      agc?.release()
    } catch (_: Throwable) {
    }
    agc = null
    try {
      audioRecord?.stop()
    } catch (_: Throwable) {
    }
    try {
      audioRecord?.release()
    } catch (_: Throwable) {
    }
    audioRecord = null
  }

  private fun ensureTrack(): AudioTrack? = synchronized(trackLock) {
    audioTrack?.let { return it }
    val minBuf = AudioTrack.getMinBufferSize(
      SPEAKER_SAMPLE_RATE,
      AudioFormat.CHANNEL_OUT_MONO,
      AudioFormat.ENCODING_PCM_16BIT,
    )
    if (minBuf <= 0) return null
    val attrs = AudioAttributes.Builder()
      .setUsage(AudioAttributes.USAGE_ASSISTANT)
      .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
      .build()
    val format = AudioFormat.Builder()
      .setSampleRate(SPEAKER_SAMPLE_RATE)
      .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
      .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
      .build()
    return try {
      AudioTrack.Builder()
        .setAudioAttributes(attrs)
        .setAudioFormat(format)
        .setBufferSizeInBytes(minBuf * 4)
        .setTransferMode(AudioTrack.MODE_STREAM)
        .build()
        .apply {
          setVolume(playbackVolume)
          play()
          audioTrack = this
        }
    } catch (_: Throwable) {
      null
    }
  }

  companion object {
    const val MIC_SAMPLE_RATE = 16000
    const val SPEAKER_SAMPLE_RATE = 24000
    const val CHUNK_BYTES = 2048
  }
}
