package com.m4isper.messagesapp.data.archive

import android.content.Context
import com.m4isper.messagesapp.domain.conversations.normalizeSpamPattern
import com.m4isper.messagesapp.domain.model.ArchiveRules
import com.m4isper.messagesapp.domain.repository.ArchiveRulesStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** Правила архивации в SharedPreferences: ключевые слова и нормализованные маски номеров. */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class SharedPrefsArchiveRulesStore(
    context: Context,
) : ArchiveRulesStore {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())

    override fun observeRules(): Flow<ArchiveRules> = state

    override suspend fun setRules(rules: ArchiveRules) {
        val cleaned =
            ArchiveRules(
                keywords =
                    rules.keywords
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .toSet(),
                patterns = rules.patterns.mapNotNull(::normalizeSpamPattern).toSet(),
            )
        if (cleaned == state.value) return
        prefs
            .edit()
            .putStringSet(KEY_KEYWORDS, cleaned.keywords)
            .putStringSet(KEY_PATTERNS, cleaned.patterns)
            .apply()
        state.value = cleaned
    }

    private fun read(): ArchiveRules =
        ArchiveRules(
            keywords =
                prefs
                    .getStringSet(KEY_KEYWORDS, emptySet())
                    .orEmpty()
                    .filter { it.isNotBlank() }
                    .toSet(),
            patterns =
                prefs
                    .getStringSet(
                        KEY_PATTERNS,
                        emptySet(),
                    ).orEmpty()
                    .mapNotNull(::normalizeSpamPattern)
                    .toSet(),
        )

    private companion object {
        const val PREFS_NAME = "archive_rules"
        const val KEY_KEYWORDS = "keywords"
        const val KEY_PATTERNS = "patterns"
    }
}
