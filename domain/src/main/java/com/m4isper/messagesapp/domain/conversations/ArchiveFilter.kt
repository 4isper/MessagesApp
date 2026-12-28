package com.m4isper.messagesapp.domain.conversations

import com.m4isper.messagesapp.domain.model.ArchiveRules

/** Входящее подпадает под правило архивации по маске номера или слову в тексте. */
fun shouldArchiveByRules(
    address: String,
    body: String,
    rules: ArchiveRules,
): Boolean = matchesSpamPatterns(address, rules.patterns) || hasSpamKeyword(body, rules.keywords)
