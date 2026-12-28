package com.m4isper.messagesapp.presentation.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsSearchTest {
    private fun row(
        key: String,
        title: String,
        subtitle: String? = null,
        keywords: String = "",
        visible: Boolean = true,
        searchable: Boolean = true,
    ) = SettingsRowSpec(
        key = key,
        title = title,
        testTag = key,
        subtitle = subtitle,
        keywords = keywords,
        visible = visible,
        searchable = searchable,
        render = {},
    )

    @Test
    fun `matches is case insensitive and requires every word`() {
        assertTrue(
            SettingsSearch.matches(
                title = "Quiet hours",
                subtitle = "Incoming messages arrive without sound",
                keywords = "schedule weekend",
                query = "QUIET weekend",
            ),
        )
        assertFalse(
            SettingsSearch.matches(
                title = "Quiet hours",
                subtitle = "Incoming messages arrive without sound",
                keywords = "schedule weekend",
                query = "quiet backup",
            ),
        )
    }

    @Test
    fun `matches works for cyrillic and matches subtitle and keywords`() {
        assertTrue(
            SettingsSearch.matches(
                title = "Автоответ",
                subtitle = "Отвечать автоматически",
                keywords = "auto reply text contacts",
                query = "АВТООТВЕТ автоматически",
            ),
        )
        assertTrue(
            SettingsSearch.matches(
                title = "Автоответ",
                subtitle = null,
                keywords = "auto reply text contacts",
                query = "contacts",
            ),
        )
        assertFalse(SettingsSearch.matches("Тема", "Системная", "", "звук"))
    }

    @Test
    fun `empty query matches everything`() {
        assertTrue(SettingsSearch.matches("Theme", "System", "", ""))
        assertTrue(SettingsSearch.matches("Theme", "System", "", "   "))
    }

    @Test
    fun `filter keeps only visible searchable matches and drops empty sections`() {
        val sections =
            listOf(
                SettingsSectionSpec(
                    key = "chats",
                    title = "Chats",
                    rows =
                        listOf(
                            row("signature", "Signature", "Add your signature"),
                            row("signature_text", "Signature text", keywords = "signature", visible = false),
                            row("folder", "Folder", searchable = false),
                        ),
                ),
                SettingsSectionSpec(
                    key = "backup",
                    title = "Backup",
                    rows = listOf(row("backup", "Automatic backup", keywords = "signature backup")),
                ),
            )

        val filtered = SettingsSearch.filterSections(sections, "signature")

        assertEquals(listOf("signature", "backup"), filtered.flatMap { section -> section.rows.map { it.key } })
        assertTrue(SettingsSearch.filterSections(sections, "nothing").isEmpty())
        assertEquals(sections, SettingsSearch.filterSections(sections, " "))
    }
}
