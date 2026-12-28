package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.model.AppSettings
import com.m4isper.messagesapp.domain.model.AutoBackup
import com.m4isper.messagesapp.domain.model.AutoBackupState
import com.m4isper.messagesapp.domain.model.autoBackupStatus
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class AutoBackupHealthTest {
    private val day = 24L * 60L * 60L * 1000L
    private val now = 1_800_000_000_000L
    private val folder = "content://docs/tree/primary%3ADownload"

    private fun settings(
        intervalDays: Int = AutoBackup.DAILY,
        folderUri: String = folder,
        lastAt: Long = 0L,
        failedAt: Long = 0L,
        bytes: Long = 0L,
    ) = AppSettings(
        autoBackupIntervalDays = intervalDays,
        autoBackupFolderUri = folderUri,
        autoBackupLastAtMillis = lastAt,
        autoBackupLastFailedAtMillis = failedAt,
        autoBackupLastBytes = bytes,
    )

    @Test
    fun `off or missing folder reports off even with old failures`() {
        assertEquals(
            AutoBackupState.OFF,
            autoBackupStatus(settings(intervalDays = AutoBackup.OFF, lastAt = now - day), now).state,
        )
        assertEquals(AutoBackupState.OFF, autoBackupStatus(settings(folderUri = "", failedAt = now), now).state)
    }

    @Test
    fun `configured backup without a copy yet is never`() {
        assertEquals(AutoBackupState.NEVER, autoBackupStatus(settings(), now).state)
    }

    @Test
    fun `fresh copy is ok and carries time and size`() {
        val status = autoBackupStatus(settings(lastAt = now - day / 2, bytes = 4096L), now)
        assertEquals(AutoBackupState.OK, status.state)
        assertEquals(now - day / 2, status.lastSuccessAtMillis)
        assertEquals(4096L, status.lastBytes)
        assertEquals(AutoBackup.DAILY, status.intervalDays)
    }

    @Test
    fun `failure after the last success wins and overdue is reported separately`() {
        assertEquals(
            AutoBackupState.FAILED,
            autoBackupStatus(settings(lastAt = now - day / 2, failedAt = now - 1000L), now).state,
        )
        assertEquals(
            AutoBackupState.FAILED,
            autoBackupStatus(settings(failedAt = now - 1000L), now).state,
        )
        val overdue = autoBackupStatus(settings(lastAt = now - day, bytes = 10L), now)
        assertEquals(AutoBackupState.OVERDUE, overdue.state)
        assertEquals(now - day, overdue.lastSuccessAtMillis)
    }
}
