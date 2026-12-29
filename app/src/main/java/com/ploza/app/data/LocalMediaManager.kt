package com.ploza.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * V2/V3 — Gestionnaire 100 % local des pièces jointes (reçus photo compressés & mémos vocaux .m4a).
 * Stocké exclusivement dans le répertoire privé de l'application (filesDir/media/), zéro réseau,
 * avec lecture de durée et nettoyage sécurisé des fichiers non référencés.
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

    fun readAudioDurationMs(path: String?): Int {
        if (path.isNullOrBlank()) return 0
        val file = File(path)
        if (!file.exists() || file.length() == 0L) return 0
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toIntOrNull()
                ?.coerceAtLeast(0) ?: 0
        } catch (_: Exception) {
            0
        } finally {
            runCatching { retriever.release() }
        }
    }

    /**
     * Supprime physiquement un fichier média brouillon ou détaché s'il n'est référencé par aucune écriture.
     */
    fun deleteDraftMediaFile(path: String?, protectedPath: String? = null) {
        if (path.isNullOrBlank() || path == protectedPath) return
        runCatching {
            val file = File(path)
            if (file.exists() && file.parentFile?.name == "media") {
                file.delete()
            }
        }
    }
}

class VoiceMemoRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var currentFile: File? = null

    var recordingStartedAtMillis: Long = 0L
        private set

    val isRecording: Boolean get() = recorder != null

    fun startRecording(onMaxDurationReached: ((String?) -> Unit)? = null): Result<String> = runCatching {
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
        mr.setMaxDuration(MAX_DURATION_MS)
        mr.setOutputFile(outFile.absolutePath)
        mr.setOnInfoListener { _, what, _ ->
            if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) {
                val savedPath = stopRecording()
                onMaxDurationReached?.invoke(savedPath)
            }
        }
        mr.prepare()
        mr.start()
        recorder = mr
        currentFile = outFile
        recordingStartedAtMillis = System.currentTimeMillis()
        outFile.absolutePath
    }

    fun stopRecording(): String? {
        val file = currentFile
        val mr = recorder
        recorder = null
        currentFile = null
        recordingStartedAtMillis = 0L
        if (mr != null) {
            val stoppedCleanly = runCatching { mr.stop() }.isSuccess
            runCatching { mr.release() }
            if (!stoppedCleanly) {
                runCatching { file?.delete() }
                return null
            }
        }
        return file?.takeIf { it.exists() && it.length() > 0L }?.absolutePath
    }

    companion object {
        const val MAX_DURATION_MS = 30_000
    }
}

/**
 * V3 — Lecteur audio léger complet : Play / Pause / Reprise / Seek / Position & Durée.
 */
class VoiceMemoPlayer {
    private var player: MediaPlayer? = null

    var activePath: String? = null
        private set

    var isPaused: Boolean = false
        private set

    val playingPath: String?
        get() = activePath?.takeIf { player?.isPlaying == true }

    val isPlaying: Boolean
        get() = player?.isPlaying == true

    val durationMs: Int
        get() = runCatching { player?.duration?.coerceAtLeast(0) ?: 0 }.getOrDefault(0)

    val currentPositionMs: Int
        get() = runCatching { player?.currentPosition?.coerceAtLeast(0) ?: 0 }.getOrDefault(0)

    /**
     * Bascule Play / Pause sur `path`. Retourne `true` si la lecture est en cours après l'appel.
     */
    fun togglePlayPause(path: String, onFinished: () -> Unit): Boolean {
        val currentMp = player
        if (activePath == path && currentMp != null) {
            return if (currentMp.isPlaying) {
                runCatching { currentMp.pause() }
                isPaused = true
                false
            } else {
                runCatching { currentMp.start() }
                isPaused = false
                true
            }
        }

        stop()
        val file = File(path)
        if (!file.exists() || file.length() == 0L) {
            onFinished()
            return false
        }
        return runCatching {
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
            activePath = path
            isPaused = false
            true
        }.getOrElse {
            stop()
            onFinished()
            false
        }
    }

    fun togglePlay(path: String, onFinished: () -> Unit) {
        togglePlayPause(path, onFinished)
    }

    fun seekTo(positionMs: Int) {
        val mp = player ?: return
        val dur = durationMs
        if (dur <= 0) return
        runCatching {
            mp.seekTo(positionMs.coerceIn(0, dur))
        }
    }

    fun stop() {
        activePath = null
        isPaused = false
        player?.let {
            runCatching { if (it.isPlaying) it.stop() }
            runCatching { it.release() }
        }
        player = null
    }
}
