package com.m4isper.messagesapp.testing

import android.app.PendingIntent
import org.robolectric.shadows.ShadowAlarmManager

/**
 * PendingIntent запланированного будильника. В Robolectric 4.18 поле `operation`
 * помечено deprecated, но замены у него нет, поэтому читаем его здесь.
 */
@Suppress("DEPRECATION")
internal fun ShadowAlarmManager.ScheduledAlarm.operationIntent(): PendingIntent? = operation
