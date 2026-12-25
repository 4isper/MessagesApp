package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.model.ContactCard
import com.m4isper.messagesapp.domain.model.ContactPhone
import com.m4isper.messagesapp.domain.model.VCard
import com.m4isper.messagesapp.domain.repository.ContactCardRepository
import com.m4isper.messagesapp.domain.usecase.BuildContactVCardUseCase
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BuildContactVCardUseCaseTest {
    private class FakeCards : ContactCardRepository {
        val cards = mutableMapOf<String, ContactCard>()

        override suspend fun load(contactUri: String): ContactCard? = cards[contactUri]
    }

    @Test
    fun `picked contact becomes a vcard mms attachment`() =
        runTest {
            val cards = FakeCards()
            cards.cards["content://contacts/data/7"] =
                ContactCard(
                    displayName = "Анна",
                    phones = listOf(ContactPhone("+79990001122", "CELL")),
                )

            val attachment = BuildContactVCardUseCase(cards)("content://contacts/data/7")

            val loaded = requireNotNull(attachment)
            assertEquals(VCard.MIME_TYPE, loaded.contentType)
            assertEquals("Анна.vcf", loaded.fileName)
            val text = loaded.data.toString(Charsets.UTF_8)
            assertTrue(text.startsWith("BEGIN:VCARD\r\n"), text)
            assertTrue(text.contains("FN:Анна\r\n"), text)
            assertTrue(text.contains("TEL;TYPE=CELL:+79990001122\r\n"), text)
        }

    @Test
    fun `unknown contact yields no attachment`() =
        runTest {
            assertNull(BuildContactVCardUseCase(FakeCards())("content://contacts/data/404"))
        }
}
