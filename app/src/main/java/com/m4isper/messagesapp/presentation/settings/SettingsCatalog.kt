package com.m4isper.messagesapp.presentation.settings

import androidx.compose.runtime.Composable

/** Вложенный экран настроек: открывается поверх списка, системный back возвращает к нему. */
internal enum class SettingsSubScreen {
    QUIET_HOURS,
    AUTO_REPLY,
    AUTO_BACKUP,
    LICENSES,
}

/** Действия строк вложенных экранов настроек. */
internal data class SettingsSubScreenHandlers(
    val onQuietHoursTarget: (QuietHoursTarget) -> Unit,
    val onAutoReplyTarget: (QuietHoursTarget) -> Unit,
    val onAutoReplyTextClick: () -> Unit,
    val onBackupIntervalClick: () -> Unit,
    val onBackupFolderClick: () -> Unit,
    val onBackupPasswordClick: () -> Unit,
    val onBackupNow: () -> Unit,
)

/**
 * Одна строка каталога настроек: метаданные для поиска и отрисовка.
 * [visible] — условные строки остаются в каталоге, чтобы анимировать раскрытие,
 * но поиск ищет только видимые; скрытые зависимые настройки находятся по [keywords] родителя.
 */
@Suppress("LongParameterList") // Осознанно: метаданные строки поиска и её отрисовка живут рядом.
internal class SettingsRowSpec(
    val key: String,
    val title: String,
    val testTag: String,
    val subtitle: String? = null,
    val keywords: String = "",
    val visible: Boolean = true,
    val searchable: Boolean = true,
    val render: @Composable () -> Unit,
)

internal class SettingsSectionSpec(
    val key: String,
    val title: String,
    val rows: List<SettingsRowSpec>,
)

/** Поиск по настройкам: все слова запроса должны встречаться в заголовке, подписи или ключевых словах. */
internal object SettingsSearch {
    private val WHITESPACE = Regex("\\s+")

    fun matches(
        title: String,
        subtitle: String?,
        keywords: String,
        query: String,
    ): Boolean {
        val terms =
            query
                .trim()
                .lowercase()
                .split(WHITESPACE)
                .filter(String::isNotEmpty)
        if (terms.isEmpty()) return true
        val haystack =
            buildString {
                append(title)
                if (!subtitle.isNullOrEmpty()) {
                    append(' ')
                    append(subtitle)
                }
                if (keywords.isNotEmpty()) {
                    append(' ')
                    append(keywords)
                }
            }.lowercase()
        return terms.all(haystack::contains)
    }

    fun filterSections(
        sections: List<SettingsSectionSpec>,
        query: String,
    ): List<SettingsSectionSpec> {
        if (query.isBlank()) return sections
        return sections.mapNotNull { section ->
            val matched =
                section.rows.filter { row ->
                    row.visible && row.searchable && matches(row.title, row.subtitle, row.keywords, query)
                }
            if (matched.isEmpty()) null else SettingsSectionSpec(section.key, section.title, matched)
        }
    }
}
