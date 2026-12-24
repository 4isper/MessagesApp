package com.m4isper.messagesapp.presentation.chat

import androidx.annotation.StringRes
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.RepeatRule

/** Подпись правила повтора отложенного SMS. */
@StringRes
internal fun RepeatRule.labelRes(): Int =
    when (this) {
        RepeatRule.NONE -> R.string.repeat_none
        RepeatRule.DAILY -> R.string.repeat_daily
        RepeatRule.WEEKDAYS -> R.string.repeat_weekdays
        RepeatRule.WEEKLY -> R.string.repeat_weekly
        RepeatRule.MONTHLY -> R.string.repeat_monthly
        RepeatRule.YEARLY -> R.string.repeat_yearly
    }
