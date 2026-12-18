package com.acxelinlabs.hisaabsaathi.speech

import ai.onnxruntime.OrtEnvironment
import android.app.Service
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Message
import android.os.Messenger
import com.acxelinlabs.hisaabsaathi.core.Lang
import com.acxelinlabs.hisaabsaathi.core.TinyTts
import java.io.File
import java.io.RandomAccessFile

/**
 * Speaks with the Indic Tiny TTS voices in a separate process (":voice" in the manifest), so
 * a native crash or memory pressure there can never close the app; it then falls back to the
 * phone's own voice. Writes the audio as a WAV file in the app's private cache.
 */
class VoiceService : Service() {
    private lateinit var thread: HandlerThread
    private lateinit var messenger: Messenger
    private var tts: TinyTts? = null
    private var loadedDir: String? = null
    private var faces: com.acxelinlabs.hisaabsaathi.core.FaceEmbedder? = null
    private var loadedFacePath: String? = null
    private var loadedFaceStamp: Long = 0L

    override fun onCreate() {
        super.onCreate()
        thread = HandlerThread("voice").apply { start() }
        messenger = Messenger(Handler(thread.looper) { msg -> handle(msg); true })
    }

    private fun handle(msg: Message) {
        if (msg.what == MSG_FACE) return face(msg)
        if (msg.what == MSG_RELEASE_FACE) {
            faces?.close(); faces = null; loadedFacePath = null; loadedFaceStamp = 0L
            return
        }
        if (msg.what != MSG_SPEAK) return
        val d = msg.data
        val reply = Message.obtain(null, MSG_DONE)
        reply.data = Bundle().apply {
            try {
                val dir = d.getString(KEY_DIR)!!
                if (tts == null || loadedDir != dir) {
                    tts?.close()
                    // Never send anything anywhere: switch the runtime's telemetry off before use.
                    runCatching { OrtEnvironment.getEnvironment().setTelemetry(false) }
                    tts = TinyTts(File(dir), threads = 2); loadedDir = dir
                }
                val t = tts!!
                val wav = t.synthesize(
                    d.getString(KEY_TEXT).orEmpty(),
                    Lang.fromCode(d.getString(KEY_LANG)),
                    d.getString(KEY_VOICE) ?: "female",
                    pace = 1.12f,
                    pauseSeconds = 0.42f,
                )
                val out = File(d.getString(KEY_OUT)!!)
                writeWav(out, wav, t.sampleRate)
                putString(KEY_OUT, out.path)
            } catch (e: Throwable) {
                putString(KEY_ERROR, e.message ?: e.javaClass.simpleName)
            }
        }
        runCatching { msg.replyTo?.send(reply) }
    }

    /**
     * A face crop and its mirror image (bytes, 3 x 112 x 112) to its 128 numbers. Runs here, beside
     * the voices, so the face model's runtime never meets the speech engine's in the app's process.
     * Nothing is written to disk.
     */
    private fun face(msg: Message) {
        val d = msg.data
        val reply = Message.obtain(null, MSG_DONE)
        reply.data = Bundle().apply {
            try {
                val modelFile = File(d.getString(KEY_MODEL)!!)
                val stamp = modelFile.lastModified()
                if (faces == null || loadedFacePath != modelFile.path || loadedFaceStamp != stamp) {
                    faces?.close(); faces = null
                    runCatching { OrtEnvironment.getEnvironment().setTelemetry(false) }
                    faces = com.acxelinlabs.hisaabsaathi.core.FaceEmbedder(modelFile, threads = 2)
                    loadedFacePath = modelFile.path; loadedFaceStamp = stamp
                }
                val f = com.acxelinlabs.hisaabsaathi.core.Faces
                val v = faces!!.embedCrops(f.cropFloats(d.getByteArray(KEY_CROP)!!), f.cropFloats(d.getByteArray(KEY_MIRROR)!!))
                putFloatArray(KEY_FACE, v)
            } catch (e: Throwable) {
                putString(KEY_ERROR, e.message ?: e.javaClass.simpleName)
            }
        }
        runCatching { msg.replyTo?.send(reply) }
    }

    override fun onBind(intent: Intent?): IBinder = messenger.binder

    override fun onDestroy() {
        tts?.close(); faces?.close(); thread.quitSafely(); super.onDestroy()
    }

    companion object {
        const val MSG_SPEAK = 1
        const val MSG_DONE = 2
        const val KEY_DIR = "dir"; const val KEY_TEXT = "text"; const val KEY_LANG = "lang"
        const val KEY_VOICE = "voice"; const val KEY_OUT = "out"; const val KEY_ERROR = "error"
        const val MSG_FACE = 3
        const val MSG_RELEASE_FACE = 4
        const val KEY_MODEL = "model"; const val KEY_CROP = "crop"; const val KEY_MIRROR = "mirror"; const val KEY_FACE = "face"

        /** 16-bit mono PCM WAV. */
        fun writeWav(file: File, samples: FloatArray, rate: Int) {
            file.parentFile?.mkdirs()
            RandomAccessFile(file, "rw").use { f ->
                f.setLength(0)
                val data = samples.size * 2
                fun le32(v: Int) = byteArrayOf(v.toByte(), (v shr 8).toByte(), (v shr 16).toByte(), (v shr 24).toByte())
                fun le16(v: Int) = byteArrayOf(v.toByte(), (v shr 8).toByte())
                f.write("RIFF".toByteArray()); f.write(le32(36 + data)); f.write("WAVE".toByteArray())
                f.write("fmt ".toByteArray()); f.write(le32(16)); f.write(le16(1)); f.write(le16(1))
                f.write(le32(rate)); f.write(le32(rate * 2)); f.write(le16(2)); f.write(le16(16))
                f.write("data".toByteArray()); f.write(le32(data))
                val buf = ByteArray(data)
                for (i in samples.indices) {
                    val v = (samples[i].coerceIn(-1f, 1f) * 32767).toInt()
                    buf[2 * i] = v.toByte(); buf[2 * i + 1] = (v shr 8).toByte()
                }
                f.write(buf)
            }
        }
    }
}
