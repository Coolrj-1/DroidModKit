package com.livemic

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.net.Socket
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

object AudioReceiver {
    private val active = AtomicBoolean(false)
    @Volatile private var socket: Socket? = null
    @Volatile private var player: AudioTrack? = null

    fun connect(host: String, port: Int, pin: String): Boolean {
        stop()
        return try {
            val s = Socket(host, port)
            socket = s
            s.soTimeout = 10000
            s.getOutputStream().write(pin.toByteArray(Charsets.US_ASCII))
            s.getOutputStream().flush()
            val reply = ByteArray(2)
            var offset = 0
            while (offset < 2) {
                val n = s.getInputStream().read(reply, offset, 2 - offset)
                if (n < 0) throw IllegalStateException("Sender disconnected")
                offset += n
            }
            if (String(reply, Charsets.US_ASCII) != "OK") { stop(); return false }
            val min = AudioTrack.getMinBufferSize(16000, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
            val track = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(16000)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
                .setBufferSizeInBytes(maxOf(min, 8192)).build()
            player = track
            track.play()
            active.set(true)
            thread(name = "LiveMicPlayer") {
                val buffer = ByteArray(2048)
                try {
                    while (active.get()) {
                        val n = s.getInputStream().read(buffer)
                        if (n <= 0) break
                        track.write(buffer, 0, n)
                    }
                } catch (_: Exception) {} finally { stop() }
            }
            true
        } catch (_: Exception) { stop(); false }
    }

    fun stop() {
        active.set(false)
        try { socket?.close() } catch (_: Exception) {}
        socket = null
        try { player?.stop() } catch (_: Exception) {}
        player?.release()
        player = null
    }
}
