package com.m4isper.messagesapp.presentation.settings

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.Locale

class LanguageCatalogTest {
    @Test
    fun `catalog lists system and every shipped language once`() {
        assertEquals("", APP_LANGUAGES.first())
        assertEquals(250, APP_LANGUAGES.size)
        assertEquals(APP_LANGUAGES.size, APP_LANGUAGES.toSet().size)
        assertTrue(APP_LANGUAGES.containsAll(listOf("ru", "en", "de", "ar", "zh-CN", "iw", "ji", "in")))
    }

    @Test
    fun `options are localized, sorted and never blank`() {
        val options = languageOptions(Locale.forLanguageTag("de"))

        assertEquals(APP_LANGUAGES.size - 1, options.size)
        assertTrue(options.all { it.tag.isNotEmpty() && it.title.isNotBlank() && it.nativeName.isNotBlank() })
        assertEquals("Deutsch", options.first { it.tag == "de" }.title)
        assertNotNull(options.firstOrNull { it.tag == "ru" })
        val collator = java.text.Collator.getInstance(Locale.forLanguageTag("de"))
        options.zipWithNext().forEach { (first, second) ->
            assertTrue(
                collator.compare(first.title, second.title) <= 0,
                "sort order: ${first.title} <= ${second.title}",
            )
        }
    }

    @Test
    fun `search matches interface name, native name and tag`() {
        val options = languageOptions(Locale.forLanguageTag("ru"))

        assertTrue(filterLanguageOptions(options, "немец").any { it.tag == "de" })
        assertTrue(filterLanguageOptions(options, "Deutsch").any { it.tag == "de" })
        assertTrue(filterLanguageOptions(options, "pt-BR").any { it.tag == "pt-BR" })
        assertTrue(filterLanguageOptions(options, "ru").any { it.tag == "ru" })
        assertEquals(options, filterLanguageOptions(options, "  "))
        assertTrue(filterLanguageOptions(options, "язык-которого-нет").isEmpty())
    }

    @Test
    fun `native names stay on their own language`() {
        assertEquals("Deutsch", languageNativeName("de"))
        assertFalse(languageNativeName("ru").isBlank())
        assertEquals("", languageNativeName(""))
    }
}
