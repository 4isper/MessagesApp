package com.m4isper.messagesapp.domain.conversations

import com.m4isper.messagesapp.domain.model.ForwardRule
import com.m4isper.messagesapp.domain.model.ForwardRules

/**
 * Включённые правила, подходящие под входящее: маска номера (как у спама, с `*`)
 * и слово в тексте без учёта регистра. Если заданы оба условия, нужны оба.
 */
fun matchingForwardRules(
    address: String,
    body: String,
    rules: ForwardRules,
): List<ForwardRule> =
    rules.rules.filter { rule ->
        val pattern = rule.sourcePattern.trim()
        val keyword = rule.keyword.trim()
        val hasPattern = pattern.isNotEmpty()
        val hasKeyword = keyword.isNotEmpty()
        val maskMatches = !hasPattern || matchesSpamPattern(address, pattern)
        val keywordMatches = !hasKeyword || body.contains(keyword, ignoreCase = true)
        rule.enabled && (hasPattern || hasKeyword) && rule.target.trim().isNotEmpty() && maskMatches && keywordMatches
    }
