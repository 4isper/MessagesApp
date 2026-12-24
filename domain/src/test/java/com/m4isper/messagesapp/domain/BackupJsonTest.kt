package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.model.BackupAttachment
import com.m4isper.messagesapp.domain.model.BackupMessage
import com.m4isper.messagesapp.domain.usecase.buildBackupJson
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BackupJsonTest {
    @Test
    fun `json backup escapes quotes newlines and unicode breaks`() {
        val json =
            buildBackupJson(
                messages =
                    listOf(
                        BackupMessage(
                            address = "+79990001122",
                            body = "Привет \"мир\"\nстрока\\путь",
                            timestampMillis = 1_700_000_000_000L,
                            outgoing = true,
                            read = false,
                        ),
                        BackupMessage(
                            address = "+79990003344",
                            body = "Фото",
                            timestampMillis = 1_700_000_000_500L,
                            outgoing = false,
                            read = true,
                            isMms = true,
                        ),
                    ),
                exportedAtMillis = 42L,
            )

        assertEquals(
            "{\"version\":1,\"exportedAtMillis\":42,\"messages\":[" +
                "{\"address\":\"+79990001122\",\"body\":\"Привет \\\"мир\\\"\\nстрока\\\\путь\"," +
                "\"timestampMillis\":1700000000000,\"outgoing\":true,\"read\":false,\"mms\":false}," +
                "{\"address\":\"+79990003344\",\"body\":\"Фото\",\"timestampMillis\":1700000000500," +
                "\"outgoing\":false,\"read\":true,\"mms\":true}]}",
            json,
        )
        assertTrue(json.startsWith("{\"version\":1"))
    }

    @Test
    fun `empty backup has empty messages array`() {
        assertEquals(
            "{\"version\":1,\"exportedAtMillis\":7,\"messages\":[]}",
            buildBackupJson(emptyList(), exportedAtMillis = 7L),
        )
    }

    @Test
    fun `mms attachments are exported with content type and file name`() {
        val json =
            buildBackupJson(
                messages =
                    listOf(
                        BackupMessage(
                            address = "+79990003344",
                            body = "Фото",
                            timestampMillis = 100L,
                            outgoing = false,
                            read = true,
                            isMms = true,
                            attachments = listOf(BackupAttachment("image/jpeg", "photo.jpg")),
                        ),
                    ),
                exportedAtMillis = 7L,
            )

        assertTrue(json.contains("\"attachments\":[{\"contentType\":\"image/jpeg\",\"name\":\"photo.jpg\"}]"))
    }

    @Test
    fun `mms attachment bytes are exported as base64 data`() {
        val json =
            buildBackupJson(
                messages =
                    listOf(
                        BackupMessage(
                            address = "+79990003344",
                            body = "Фото",
                            timestampMillis = 100L,
                            outgoing = false,
                            read = true,
                            isMms = true,
                            attachments =
                                listOf(
                                    BackupAttachment("image/jpeg", "photo.jpg", dataBase64 = "AQID"),
                                    BackupAttachment("video/mp4", "clip.mp4", dataBase64 = null),
                                ),
                        ),
                    ),
                exportedAtMillis = 7L,
            )

        assertTrue(
            json.contains(
                "\"attachments\":[" +
                    "{\"contentType\":\"image/jpeg\",\"name\":\"photo.jpg\",\"data\":\"AQID\"}," +
                    "{\"contentType\":\"video/mp4\",\"name\":\"clip.mp4\"}]",
            ),
        )
    }
}
