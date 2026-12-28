package com.m4isper.messagesapp.data.forward

import android.content.Context
import android.util.Log
import com.m4isper.messagesapp.domain.model.ForwardRule
import com.m4isper.messagesapp.domain.model.ForwardRules
import com.m4isper.messagesapp.domain.model.ForwardSimChoice
import com.m4isper.messagesapp.domain.repository.ForwardRulesStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject

/** Правила пересылки входящих в приватных SharedPreferences (JSON-массив). */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class SharedPrefsForwardRulesStore(
    context: Context,
) : ForwardRulesStore {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())

    override fun observeRules(): Flow<ForwardRules> = state

    override suspend fun setRules(rules: ForwardRules) {
        if (rules == state.value) return
        val array =
            JSONArray().apply {
                rules.rules.forEach { rule ->
                    put(
                        JSONObject().apply {
                            put(FIELD_ID, rule.id)
                            put(FIELD_SOURCE, rule.sourcePattern)
                            put(FIELD_KEYWORD, rule.keyword)
                            put(FIELD_TARGET, rule.target)
                            put(FIELD_ENABLED, rule.enabled)
                            put(FIELD_SIM_CHOICE, rule.simChoice.name)
                        },
                    )
                }
            }
        prefs.edit().putString(KEY_RULES, array.toString()).apply()
        state.value = rules
    }

    private fun read(): ForwardRules {
        val raw = prefs.getString(KEY_RULES, null) ?: return ForwardRules()
        return runCatching {
            val array = JSONArray(raw)
            ForwardRules((0 until array.length()).mapNotNull { index -> ruleOf(array.optJSONObject(index)) })
        }.onFailure { error -> Log.w(TAG, "Ignoring corrupt forward rules", error) }
            .getOrDefault(ForwardRules())
    }

    private fun ruleOf(item: JSONObject?): ForwardRule? {
        val fields = item ?: return null
        val id = fields.optString(FIELD_ID).takeIf { it.isNotBlank() }
        val target = fields.optString(FIELD_TARGET).trim().takeIf { it.isNotEmpty() }
        return if (id != null && target != null) {
            ForwardRule(
                id = id,
                sourcePattern = fields.optString(FIELD_SOURCE).trim(),
                keyword = fields.optString(FIELD_KEYWORD).trim(),
                target = target,
                enabled = fields.optBoolean(FIELD_ENABLED, true),
                simChoice =
                    ForwardSimChoice.entries.firstOrNull { choice -> choice.name == fields.optString(FIELD_SIM_CHOICE) }
                        ?: ForwardSimChoice.INCOMING,
            )
        } else {
            null
        }
    }

    private companion object {
        const val TAG = "ForwardRules"
        const val PREFS_NAME = "forward_rules"
        const val KEY_RULES = "rules"
        const val FIELD_ID = "id"
        const val FIELD_SOURCE = "sourcePattern"
        const val FIELD_KEYWORD = "keyword"
        const val FIELD_TARGET = "target"
        const val FIELD_ENABLED = "enabled"
        const val FIELD_SIM_CHOICE = "simChoice"
    }
}
