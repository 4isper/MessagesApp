package com.m4isper.messagesapp.data.spam

import android.content.Context
import com.m4isper.messagesapp.domain.conversations.normalizeSpamPattern
import com.m4isper.messagesapp.domain.conversations.sameAddress
import com.m4isper.messagesapp.domain.model.SpamRules
import com.m4isper.messagesapp.domain.repository.SpamStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Правила папки «Спам» и адреса отправителей в приватных SharedPreferences.
 * Адреса сравниваются по цифрам ([sameAddress]), маски нормализуются
 * (только цифры и `*`), поэтому дубли и мусор не копятся.
 */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class SharedPrefsSpamStore(
    context: Context,
) : SpamStore {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val rules = MutableStateFlow(readRules())
    private val addresses = MutableStateFlow(readAddresses())

    override fun observeSpamRules(): Flow<SpamRules> = rules

    override fun observeSpamAddresses(): Flow<Set<String>> = addresses

    override suspend fun setSpamRules(rules: SpamRules) {
        val cleaned = cleanRules(rules)
        if (cleaned == this.rules.value) return
        prefs
            .edit()
            .putBoolean(KEY_UNKNOWN, cleaned.filterUnknownSenders)
            .putStringSet(KEY_KEYWORDS, cleaned.keywords)
            .putStringSet(KEY_PATTERNS, cleaned.patterns)
            .apply()
        this.rules.value = cleaned
    }

    override suspend fun setSpam(
        address: String,
        spam: Boolean,
    ) {
        val trimmed = address.trim()
        if (trimmed.isEmpty() || trimmed == "*") return
        if (spam) {
            if (addresses.value.any { sameAddress(it, trimmed) }) return
            updateAddresses(addresses.value + trimmed)
        } else {
            val next = addresses.value.filterNot { sameAddress(it, trimmed) }.toSet()
            if (next.size != addresses.value.size) updateAddresses(next)
        }
    }

    override suspend fun isSpam(address: String): Boolean = addresses.value.any { spam -> sameAddress(spam, address) }

    private fun updateAddresses(next: Set<String>) {
        prefs.edit().putStringSet(KEY_ADDRESSES, next).apply()
        addresses.value = next
    }

    private fun readRules(): SpamRules =
        SpamRules(
            filterUnknownSenders = prefs.getBoolean(KEY_UNKNOWN, false),
            keywords = cleanKeywords(prefs.getStringSet(KEY_KEYWORDS, emptySet()).orEmpty()),
            patterns = cleanPatterns(prefs.getStringSet(KEY_PATTERNS, emptySet()).orEmpty()),
        )

    private fun readAddresses(): Set<String> =
        prefs
            .getStringSet(KEY_ADDRESSES, emptySet())
            .orEmpty()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()

    private fun cleanRules(rules: SpamRules): SpamRules =
        SpamRules(
            filterUnknownSenders = rules.filterUnknownSenders,
            keywords = cleanKeywords(rules.keywords),
            patterns = cleanPatterns(rules.patterns),
        )

    private fun cleanKeywords(keywords: Set<String>): Set<String> =
        keywords.map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    private fun cleanPatterns(patterns: Set<String>): Set<String> = patterns.mapNotNull(::normalizeSpamPattern).toSet()

    private companion object {
        const val PREFS_NAME = "spam"
        const val KEY_UNKNOWN = "unknown_senders"
        const val KEY_KEYWORDS = "keywords"
        const val KEY_PATTERNS = "patterns"
        const val KEY_ADDRESSES = "addresses"
    }
}
