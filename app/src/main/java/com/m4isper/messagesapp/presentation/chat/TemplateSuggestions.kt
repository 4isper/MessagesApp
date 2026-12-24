package com.m4isper.messagesapp.presentation.chat

import com.m4isper.messagesapp.domain.model.MessageTemplate

private val WORD = Regex("[\\p{L}\\p{N}]+")
private const val MIN_TOKEN_LENGTH = 3
private const val DEFAULT_LIMIT = 3
private const val INCOMING_CONTEXT_CHARS = 24

private val STOP_WORDS =
    setOf(
        "что",
        "это",
        "как",
        "ты",
        "вы",
        "мне",
        "тебя",
        "тебе",
        "уже",
        "или",
        "для",
        "пожалуйста",
        "the",
        "you",
        "and",
    )

/** Фразы входящего, для которых стоит искать шаблоны по смыслу, а не только по точному слову. */
private val PHRASE_HINTS: List<Pair<List<String>, List<String>>> =
    listOf(
        listOf("во сколько", "когда", "который час", "when", "what time") to
            listOf("время", "когда", "во сколько", "буду", "приду", "встрет", "опазд"),
        listOf("адрес", "где", "куда", "address", "where") to
            listOf("адрес", "место", "где", "куда", "встрет", "подъезд", "дом"),
        listOf("позвони", "позвонить", "набери", "call") to
            listOf("позвон", "наберу", "звон", "call"),
        listOf("привет", "здравствуй", "hello") to listOf("привет", "здравств", "hello"),
        listOf("спасибо", "thanks") to listOf("пожалуйст", "спасибо", "не за что"),
        listOf("опазд", "пробк", "traffic") to listOf("опазд", "пробк", "задерж", "буду через", "минут"),
    )

private data class ScoredTemplate(
    val template: MessageTemplate,
    val score: Int,
    val index: Int,
)

/**
 * Подбирает до [limit] шаблонов быстрых ответов, подходящих к последнему входящему:
 * совпадение слов шаблона/категории с текстом или известные фразы-подсказки
 * («во сколько», «адрес», «позвони» и т. п.). Пустой результат — подсказок нет.
 */
internal fun suggestTemplates(
    templates: List<MessageTemplate>,
    incomingBody: String?,
    limit: Int = DEFAULT_LIMIT,
): List<MessageTemplate> {
    val incoming = incomingBody?.lowercase()?.trim().orEmpty()
    if (incoming.isEmpty() || templates.isEmpty()) return emptyList()
    val keywords =
        buildList {
            WORD.findAll(incoming).forEach { match ->
                val token = match.value
                if (token.length >= MIN_TOKEN_LENGTH && token !in STOP_WORDS) add(token.take(INCOMING_CONTEXT_CHARS))
            }
            PHRASE_HINTS.forEach { (phrases, hints) ->
                if (phrases.any(incoming::contains)) addAll(hints)
            }
        }.distinct()
    return templates
        .mapIndexedNotNull { index, template ->
            val haystack = (template.category + " " + template.text).lowercase()
            val score = keywords.count { keyword -> haystack.contains(keyword) }
            if (score == 0) null else ScoredTemplate(template, score, index)
        }.sortedWith(compareByDescending<ScoredTemplate> { it.score }.thenBy { it.index })
        .take(limit.coerceAtLeast(1))
        .map { scored -> scored.template }
}
