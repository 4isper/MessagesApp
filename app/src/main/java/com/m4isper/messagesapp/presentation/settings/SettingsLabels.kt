package com.m4isper.messagesapp.presentation.settings

import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.AccentColor
import com.m4isper.messagesapp.domain.model.ThemeMode

internal fun ThemeMode.labelRes(): Int =
    when (this) {
        ThemeMode.SYSTEM -> R.string.settings_theme_system
        ThemeMode.LIGHT -> R.string.settings_theme_light
        ThemeMode.DARK -> R.string.settings_theme_dark
    }

internal fun AccentColor.labelRes(): Int =
    when (this) {
        AccentColor.TEAL -> R.string.accent_teal
        AccentColor.BLUE -> R.string.accent_blue
        AccentColor.GREEN -> R.string.accent_green
        AccentColor.VIOLET -> R.string.accent_violet
        AccentColor.ROSE -> R.string.accent_rose
    }
