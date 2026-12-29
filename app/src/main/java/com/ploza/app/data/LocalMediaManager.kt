package com.ploza.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * V2 (P3) — Gestionnaire 100 % local des pièces jointes (reçus photo compressés & mémos vocaux .m4a).
 * Stocké exclusivement dans le répertoire privé de l'application (filesDir/media/), zéro réseau.
 */
object LocalMediaManager {

    private fun ensureMediaDir(context: Context): File =
        File(context.applicationContext.filesDir, "media").apply {
            if (!exists()) mkdirs()
        }

    fun saveReceiptBitmap(context: Context, bitmap: Bitmap): String? = runCatching {
        val dir = ensureMediaDir(context)
        val outFile = File(dir, "receipt_${UUID.randomUUID()}.jpg")
        val scaled = scaleDownIfNeeded(bitmap, 1280)
        FileOutputStream(outFile).use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
            out.flush()
        }
        outFile.absolutePath
    }.getOrNull()

    fun saveReceiptFromUri(context: Context, uri: Uri): String? = runCatching {
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
        } ?: return null
        saveReceiptBitmap(context, decoded)
    }.getOrNull()

    fun loadBitmapThumbnail(path: String?, maxDim: Int = 512): Bitmap? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.exists()) return null
        return runCatching {
            val raw = BitmapFactory.decodeFile(file.absolutePath) ?: return null
            scaleDownIfNeeded(raw, maxDim)
        }.getOrNull()
    }

    private fun scaleDownIfNeeded(src: Bitmap, maxDim: Int): Bitmap {
        val w = src.width
        val h = src.height
        if (w <= maxDim && h <= maxDim) return src
        val ratio = maxDim.toFloat() / maxOf(w, h).toFloat()
        val nw = (w * ratio).toInt().coerceAtLeast(1)
        val nh = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, nw, nh, true)
    }

    fun createVoiceMemoFile(context: Context): File =
        File(ensureMediaDir(context), "voice_${UUID.randomUUID()}.m4a")
}

class VoiceMemoRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var currentFile: File? = null

    val isRecording: Boolean get() = recorder != null

    fun startRecording(): Result<String> = runCatching {
        stopRecording()
        val outFile = LocalMediaManager.createVoiceMemoFile(context)
        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context.applicationContext)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        mr.setAudioSource(MediaRecorder.AudioSource.MIC)
        mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        mr.setAudioEncodingBitRate(64_000)
        mr.setAudioSamplingRate(22_050)
        mr.setMaxDuration(30_000) // Max 30s pour rester léger
        mr.setOutputFile(outFile.absolutePath)
        mr.prepare()
        mr.start()
        recorder = mr
        currentFile = outFile
        outFile.absolutePath
    }

    fun stopRecording(): String? {
        val file = currentFile
        val mr = recorder
        recorder = null
        currentFile = null
        if (mr != null) {
            runCatching { mr.stop() }
            runCatching { mr.release() }
        }
        return file?.takeIf { it.exists() && it.length() > 0L }?.absolutePath
    }
}

class VoiceMemoPlayer {
    private var player: MediaPlayer? = null
    var playingPath: String? = null
        private set

    fun togglePlay(path: String, onFinished: () -> Unit) {
        if (playingPath == path && player?.isPlaying == true) {
            stop()
            onFinished()
            return
        }
        stop()
        val file = File(path)
        if (!file.exists()) {
            onFinished()
            return
        }
        runCatching {
            val mp = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    stop()
                    onFinished()
                }
                prepare()
                start()
            }
            player = mp
            playingPath = path
        }.onFailure {
            stop()
            onFinished()
        }
    }

    fun stop() {
        playingPath = null
        player?.let {
            runCatching { if (it.isPlaying) it.stop() }
            runCatching { it.release() }
        }
        player = null
    }
}
