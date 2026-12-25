package com.m4isper.messagesapp.domain.backup

import com.m4isper.messagesapp.domain.model.ChatFolder
import com.m4isper.messagesapp.domain.model.ChatFolders
import com.m4isper.messagesapp.domain.model.ForwardRule
import com.m4isper.messagesapp.domain.model.ForwardSimChoice
import com.m4isper.messagesapp.domain.model.MessageTemplate

internal fun templatesOf(fields: Map<String, JsonValue>): List<MessageTemplate> {
    val items = (fields["templates"] as? JsonValue.Arr)?.items ?: return emptyList()
    return items.mapNotNull { item ->
        val templateFields = (item as? JsonValue.Obj)?.fields ?: return@mapNotNull null
        val text = templateFields.text("text")?.trim().orEmpty()
        if (text.isEmpty()) return@mapNotNull null
        val id = templateFields.text("id")?.takeIf { it.isNotBlank() } ?: text
        MessageTemplate(id = id, text = text, category = templateFields.text("category").orEmpty())
    }
}

internal fun readForwardRules(fields: Map<String, JsonValue>): List<ForwardRule> =
    (fields["forwardRules"] as? JsonValue.Arr)?.items.orEmpty().mapNotNull { item ->
        val rule = (item as? JsonValue.Obj)?.fields ?: return@mapNotNull null
        val id = rule.text("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val target = rule.text("target")?.trim().orEmpty()
        if (target.isEmpty()) return@mapNotNull null
        ForwardRule(
            id = id,
            sourcePattern = rule.text("sourcePattern")?.trim().orEmpty(),
            keyword = rule.text("keyword")?.trim().orEmpty(),
            target = target,
            enabled = rule.flag("enabled") ?: true,
            simChoice = enumOr(rule.text("simChoice"), ForwardSimChoice.INCOMING),
        )
    }

internal fun readChatFolders(fields: Map<String, JsonValue>): List<ChatFolder> =
    (fields["chatFolders"] as? JsonValue.Arr)?.items.orEmpty().mapNotNull { item ->
        val folder = (item as? JsonValue.Obj)?.fields ?: return@mapNotNull null
        val id = folder.text("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val name = folder.text("name")?.trim().orEmpty()
        if (name.isEmpty()) null else ChatFolder(id = id, name = name.take(ChatFolders.MAX_NAME_LENGTH))
    }

internal fun readChatStyles(fields: Map<String, JsonValue>): List<BackupChatStyle> =
    (fields["chatStyles"] as? JsonValue.Arr)?.items.orEmpty().mapNotNull { item ->
        val style = (item as? JsonValue.Obj)?.fields ?: return@mapNotNull null
        val address = style.text("address")?.trim().orEmpty()
        if (address.isEmpty()) return@mapNotNull null
        BackupChatStyle(
            address = address,
            title = style.text("title").orEmpty(),
            note = style.text("note").orEmpty(),
            colorIndex = style.number("colorIndex"),
            pinned = style.flag("pinned") ?: false,
            muted = style.flag("muted") ?: false,
            soundUri = style.text("soundUri").orEmpty(),
            vibrationOff = style.flag("vibrationOff") ?: false,
            autoReplyOff = style.flag("autoReplyOff") ?: false,
            autoReplyText = style.text("autoReplyText").orEmpty(),
            hidePreview = style.flag("hidePreview") ?: false,
            folder = style.text("folder").orEmpty(),
        )
    }

internal fun Map<String, JsonValue>.text(key: String): String? = (this[key] as? JsonValue.Str)?.value

internal fun Map<String, JsonValue>.flag(key: String): Boolean? = (this[key] as? JsonValue.Bool)?.value

internal fun Map<String, JsonValue>.number(key: String): Int? = (this[key] as? JsonValue.Num)?.raw?.toIntOrNull()

internal fun Map<String, JsonValue>.stringSet(key: String): Set<String> =
    (this[key] as? JsonValue.Arr)
        ?.items
        .orEmpty()
        .mapNotNull { item -> (item as? JsonValue.Str)?.value?.trim()?.takeIf { it.isNotEmpty() } }
        .toSet()

internal inline fun <reified E : Enum<E>> enumOr(
    raw: String?,
    default: E,
): E = enumValues<E>().firstOrNull { it.name == raw } ?: default
