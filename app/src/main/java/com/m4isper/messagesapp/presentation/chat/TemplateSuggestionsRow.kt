package com.m4isper.messagesapp.presentation.chat

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import com.m4isper.messagesapp.domain.model.MessageTemplate
import com.m4isper.messagesapp.ui.theme.LocalSpacing

/** Подходящие к последнему входящему шаблоны над композером. */
@Composable
internal fun TemplateSuggestionsRow(
    suggestions: List<MessageTemplate>,
    onPick: (MessageTemplate) -> Unit,
) {
    val spacing = LocalSpacing.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = spacing.m, vertical = spacing.xs)
                .testTag("template_suggestions"),
        horizontalArrangement = Arrangement.spacedBy(spacing.s),
    ) {
        suggestions.forEachIndexed { index, template ->
            AssistChip(
                onClick = { onPick(template) },
                label = {
                    Text(
                        text = template.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                modifier = Modifier.testTag("template_suggestion_$index"),
            )
        }
    }
}
