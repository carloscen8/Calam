
package com.example.calma

import android.Manifest
import android.content.pm.PackageManager
import android.media.*
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel
import kotlin.concurrent.thread
import kotlin.math.*

class MainActivity : FlutterActivity() {
    @Volatile private var running = false
    @Volatile private var level = 0.0
    @Volatile private var type = "Midiendo"
    private var worker: Thread? = null

    override fun configureFlutterEngine(engine: FlutterEngine) {
        super.configureFlutterEngine(engine)
        MethodChannel(engine.dartExecutor.binaryMessenger, "calma/audio")
            .setMethodCallHandler { call, result ->
                when (call.method) {
                    "start" ->
                        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1)
                            result.error("permiso", "Permite el micrófono y toca Empezar otra vez", null)
                        } else { startAudio(); result.success(null) }
                    "stop" -> { stopAudio(); result.success(null) }
                    "status" -> result.success(mapOf("type" to type, "level" to level))
                    else -> result.notImplemented()
                }
            }
    }

    private fun startAudio() {
        if (running) return
        running = true
        worker = thread {
            val rate = 44100
            val mono = AudioFormat.ENCODING_PCM_16BIT
            val rec = AudioRecord(MediaRecorder.AudioSource.MIC, rate, AudioFormat.CHANNEL_IN_MONO, mono,
                maxOf(8192, AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, mono)))
            val out = AudioTrack.Builder()
                .setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setEncoding(mono)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(maxOf(8192, AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, mono)))
                .build()
            val input = ShortArray(2048)
            val output = ShortArray(2048)
            var brown = 0.0; var low = 0.0; var gain = 0.0; var target = 0.0; var kind = 0
            rec.startRecording(); out.play()
            while (running) {
                val n = rec.read(input, 0, input.size)
                if (n <= 1) continue
                var sum = 0.0; var cross = 0
                for (i in 0 until n) {
                    val x = input[i] / 32768.0
                    sum += x * x
                    if (i > 0 && (input[i] >= 0) != (input[i - 1] >= 0)) cross++
                }
                val rms = sqrt(sum / n)
                val hz = cross * rate / (2.0 * n)
                kind = if (hz < 400) 0 else if (hz < 2000) 1 else 2
                type = listOf("Graves (motores)", "Voces", "Agudos")[kind]
                level = min(1.0, rms * 8)
                target = min(0.25, rms * 2)
                for (i in output.indices) {
                    val white = Math.random() * 2 - 1
                    brown = (brown + 0.02 * white) / 1.02
                    low += 0.2 * (white - low)
                    val s = when (kind) { 0 -> brown * 3.5; 1 -> low * 1.5; else -> white * 0.5 }
                    gain += (target - gain) * 0.00005
                    output[i] = (s.coerceIn(-1.0, 1.0) * gain * 32767).toInt().toShort()
                }
                out.write(output, 0, output.size)
            }
            rec.release(); out.release()
        }
    }

    private fun stopAudio() { running = false; worker?.join(500) }
    override fun onStop() { stopAudio(); super.onStop() }
}
