package com.m4isper.messagesapp.domain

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
                    ),
                exportedAtMillis = 42L,
            )

        assertEquals(
            "{\"version\":1,\"exportedAtMillis\":42,\"messages\":[" +
                "{\"address\":\"+79990001122\",\"body\":\"Привет \\\"мир\\\"\\nстрока\\\\путь\"," +
                "\"timestampMillis\":1700000000000,\"outgoing\":true,\"read\":false}]}",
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
}
