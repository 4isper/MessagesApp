package com.m4isper.messagesapp.presentation.chat

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import androidx.core.content.FileProvider
import com.m4isper.messagesapp.domain.util.ignoreFailure
import java.io.File

/**
 * Запись голосовой заметки в `files/mms/voice_*.m4a`. Готовый файл отдаётся
 * через FileProvider как обычное MMS-вложение; отмена удаляет файл.
 */
internal class VoiceNoteRecorder(
    private val context: Context,
) {
    private var recorder: MediaRecorder? = null
    private var currentFile: File? = null

    fun start(): Boolean {
        val file = File(File(context.filesDir, MMS_DIR).apply { mkdirs() }, "voice_${System.currentTimeMillis()}.m4a")
        return runCatching {
            val created = createRecorder()
            created.setAudioSource(MediaRecorder.AudioSource.MIC)
            created.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            created.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            created.setAudioEncodingBitRate(BIT_RATE)
            created.setAudioSamplingRate(SAMPLE_RATE)
            created.setOutputFile(file.absolutePath)
            created.prepare()
            created.start()
            recorder = created
            currentFile = file
            true
        }.getOrElse { error ->
            Log.w(TAG, "Unable to start voice recording", error)
            release()
            file.delete()
            false
        }
    }

    /** Останавливает запись и возвращает content:// URI готового файла, либо `null` при сбое. */
    fun stop(): String? {
        val active = recorder ?: return null
        val file = currentFile
        recorder = null
        currentFile = null
        val stopped = runCatching { active.stop() }.isSuccess
        ignoreFailure { active.release() }
        return if (stopped && isRecorded(file)) {
            runCatching {
                FileProvider.getUriForFile(context, "${context.packageName}.$FILE_PROVIDER_SUFFIX", file!!).toString()
            }.getOrNull()
        } else {
            file?.delete()
            null
        }
    }

    private fun isRecorded(file: File?): Boolean = file != null && file.exists() && file.length() > 0L

    /** Прерывает запись и удаляет недописанный файл. */
    fun cancel() {
        val active = recorder
        val file = currentFile
        recorder = null
        currentFile = null
        if (active != null) {
            ignoreFailure { active.stop() }
            ignoreFailure { active.release() }
        }
        file?.delete()
    }

    private fun release() {
        recorder?.let { active -> ignoreFailure { active.release() } }
        recorder = null
        currentFile = null
    }

    private fun createRecorder(): MediaRecorder =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

    private companion object {
        const val TAG = "VoiceNoteRecorder"
        const val MMS_DIR = "mms"
        const val FILE_PROVIDER_SUFFIX = "mmsfiles"
        const val BIT_RATE = 64_000
        const val SAMPLE_RATE = 44_100
    }
}

private const val SECONDS_PER_MINUTE = 60

/** Длительность записи в формате «м:сс» для строки записи над композером. */
internal fun formatRecordingElapsed(totalSeconds: Int): String {
    val seconds = totalSeconds.coerceAtLeast(0)
    return "${seconds / SECONDS_PER_MINUTE}:${(seconds % SECONDS_PER_MINUTE).toString().padStart(2, '0')}"
}
