package com.m4isper.messagesapp.data.block

import android.content.Context
import com.m4isper.messagesapp.domain.conversations.sameAddress
import com.m4isper.messagesapp.domain.repository.BlockStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Заблокированные номера в приватных SharedPreferences. Дубликаты не копятся:
 * номер в другом форматировании считается тем же самым (см. [sameAddress]).
 */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class SharedPrefsBlockStore(
    context: Context,
) : BlockStore {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())
    private val keywordState = MutableStateFlow(prefs.getStringSet(KEY_KEYWORDS, emptySet()).orEmpty().toSet())
    private val keywords: Flow<Set<String>> = keywordState

    override fun observeBlockedAddresses(): Flow<Set<String>> = state

    override suspend fun block(address: String) {
        val trimmed = address.trim()
        if (trimmed.isEmpty() || state.value.any { sameAddress(it, trimmed) }) return
        update(state.value + trimmed)
    }

    override suspend fun unblock(address: String) {
        val next = state.value.filterNot { sameAddress(it, address) }.toSet()
        if (next.size != state.value.size) update(next)
    }

    override suspend fun isBlocked(address: String): Boolean = state.value.any { sameAddress(it, address) }

    override fun observeBlockedKeywords(): Flow<Set<String>> = keywords

    override suspend fun setBlockedKeywords(keywords: Set<String>) {
        val cleaned = keywords.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        if (cleaned == keywordState.value) return
        prefs.edit().putStringSet(KEY_KEYWORDS, cleaned).apply()
        keywordState.value = cleaned
    }

    override suspend fun isKeywordBlocked(body: String): Boolean =
        body.isNotBlank() && keywordState.value.any { keyword -> body.contains(keyword, ignoreCase = true) }

    private fun update(next: Set<String>) {
        prefs.edit().putStringSet(KEY, next).apply()
        state.value = next
    }

    private fun read(): Set<String> = prefs.getStringSet(KEY, emptySet()).orEmpty().toSet()

    private companion object {
        const val PREFS_NAME = "blocked"
        const val KEY = "addresses"
        const val KEY_KEYWORDS = "keywords"
    }
}
