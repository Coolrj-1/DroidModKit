package com.livemic

import android.app.*
import android.content.Intent
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import java.net.ServerSocket
import java.security.SecureRandom
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

class MicStreamService : Service() {
    private val running = AtomicBoolean(false)
    private var server: ServerSocket? = null
    private val prefs by lazy { getSharedPreferences("livemic", MODE_PRIVATE) }

    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel("mic", "LiveMic microphone", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        val notification = Notification.Builder(this, "mic")
            .setContentTitle("LiveMic microphone is active")
            .setContentText("Local audio stream is available. Stop it in LiveMic.")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now).setOngoing(true).build()
        startForeground(1, notification)
        if (prefs.getString("pin", null) == null) prefs.edit()
            .putString("pin", (100000 + SecureRandom().nextInt(900000)).toString()).apply()
        running.set(true)
        thread(name = "LiveMicServer") {
            try {
                server = ServerSocket(38471)
                while (running.get()) {
                    val socket = server!!.accept()
                    thread {
                        socket.use { client ->
                            try {
                                val input = client.getInputStream()
                                val output = client.getOutputStream()
                                val code = ByteArray(6)
                                var offset = 0
                                while (offset < 6) {
                                    val n = input.read(code, offset, 6 - offset)
                                    if (n < 0) return@use
                                    offset += n
                                }
                                if (String(code, Charsets.US_ASCII) != (prefs.getString("pin", "") ?: "")) {
                                    output.write("NO".toByteArray()); output.flush(); return@use
                                }
                                output.write("OK".toByteArray()); output.flush()
                                val min = AudioRecord.getMinBufferSize(16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
                                val recorder = AudioRecord(MediaRecorder.AudioSource.MIC, 16000,
                                    AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(min, 4096))
                                try {
                                    recorder.startRecording()
                                    val buffer = ByteArray(2048)
                                    while (running.get() && !client.isClosed) {
                                        val count = recorder.read(buffer, 0, buffer.size)
                                        if (count <= 0) break
                                        output.write(buffer, 0, count); output.flush()
                                    }
                                } finally {
                                    try { recorder.stop() } catch (_: Exception) {}
                                    recorder.release()
                                }
                            } catch (_: Exception) {}
                        }
                    }
                }
            } catch (_: Exception) {}
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int) = START_NOT_STICKY
    override fun onDestroy() {
        running.set(false)
        try { server?.close() } catch (_: Exception) {}
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null
}
