package com.m4isper.messagesapp.presentation.scheduled

import android.content.Context
import com.m4isper.messagesapp.domain.model.MmsAttachmentDraft
import com.m4isper.messagesapp.domain.model.ScheduledAttachment
import com.m4isper.messagesapp.domain.util.ignoreFailure
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import java.io.File

/**
 * Файлы вложений отложенных MMS в приватном хранилище приложения:
 * `files/scheduled_mms/<id сообщения>/<порядок>_<имя>`. Store удаляет их при
 * отмене/замене записи, а получатель читает байты при отправке.
 */
@Inject
@SingleIn(AppScope::class)
class ScheduledAttachmentFiles(
    private val context: Context,
) {
    /** Сохраняет вложения и возвращает метаданные; при сбое — пустой список и чистит папку. */
    fun save(
        messageId: String,
        drafts: List<MmsAttachmentDraft>,
    ): List<ScheduledAttachment> {
        val dir = File(root(), messageId)
        val saved =
            if (drafts.isEmpty()) {
                emptyList()
            } else {
                runCatching {
                    check(dir.mkdirs() || dir.isDirectory) { "Cannot create attachment dir" }
                    drafts.mapIndexed { index, draft ->
                        val file = File(dir, "${index}_${safeName(draft.fileName, draft.contentType, index)}")
                        file.writeBytes(draft.data)
                        ScheduledAttachment(
                            contentType = draft.contentType,
                            fileName = draft.fileName,
                            filePath = file.absolutePath,
                            sizeBytes = draft.data.size.toLong(),
                        )
                    }
                }.getOrNull()
            }
        return saved ?: run {
            context.deleteDir(dir)
            emptyList()
        }
    }

    /** Досохраняет одно вложение с уникальным именем файла (для правки уже отложенной MMS). */
    fun saveOne(
        messageId: String,
        draft: MmsAttachmentDraft,
    ): ScheduledAttachment? {
        val dir = File(root(), messageId)
        return runCatching {
            check(dir.mkdirs() || dir.isDirectory) { "Cannot create attachment dir" }
            val file = File(dir, "${System.nanoTime()}_${safeName(draft.fileName, draft.contentType, 0)}")
            file.writeBytes(draft.data)
            ScheduledAttachment(
                contentType = draft.contentType,
                fileName = draft.fileName,
                filePath = file.absolutePath,
                sizeBytes = draft.data.size.toLong(),
            )
        }.getOrNull()
    }

    /**
     * Убирает файлы и папки, не принадлежащие действующим записям расписания:
     * [active] — id сообщения → множество путей его вложений.
     */
    fun pruneOrphans(active: Map<String, Set<String>>) {
        root().listFiles().orEmpty().forEach { dir ->
            val allowed = active[dir.name]
            if (!dir.isDirectory || allowed == null) {
                context.deleteDir(dir)
            } else {
                pruneFiles(dir, allowed)
            }
        }
    }

    private fun pruneFiles(
        dir: File,
        allowed: Set<String>,
    ) {
        dir
            .listFiles()
            .orEmpty()
            .filter { file -> file.absolutePath !in allowed }
            .forEach { file -> context.deleteDir(file) }
    }

    /** Читает байты вложения; `null`, если файл пропал или не читается. */
    fun load(attachment: ScheduledAttachment): ByteArray? =
        runCatching {
            val file = File(attachment.filePath)
            if (file.isFile && isInsideRoot(file)) file.readBytes() else null
        }.getOrNull()

    fun remove(messageId: String) {
        context.deleteDir(File(root(), messageId))
    }

    private fun root(): File = File(context.applicationContext.filesDir, ATTACHMENTS_DIR)

    private fun isInsideRoot(file: File): Boolean {
        val rootPath = runCatching { root().canonicalPath }.getOrDefault("")
        val path = runCatching { file.canonicalPath }.getOrDefault("")
        return rootPath.isNotEmpty() && path.startsWith(rootPath)
    }

    private fun safeName(
        fileName: String,
        contentType: String,
        index: Int,
    ): String {
        val cleaned =
            fileName
                .trim()
                .map { ch -> if (ch.isLetterOrDigit() || ch in "._-") ch else '_' }
                .joinToString("")
                .take(40)
        if (cleaned.isNotEmpty()) return cleaned
        val extension = contentType.substringAfter('/', "").filter { it.isLetterOrDigit() }.take(8)
        return if (extension.isEmpty()) "part_$index" else "part_$index.$extension"
    }

    private companion object {
        const val ATTACHMENTS_DIR = "scheduled_mms"
    }
}

private fun Context.deleteDir(dir: File) {
    ignoreFailure {
        val root = File(applicationContext.filesDir, "scheduled_mms").canonicalPath
        if (dir.canonicalPath.startsWith(root)) dir.deleteRecursively()
    }
}
