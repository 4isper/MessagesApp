package com.m4isper.messagesapp.presentation.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.Scene
import com.m4isper.messagesapp.ui.theme.AppMotion

private const val EXIT_PARALLAX_DIVISOR = 3

private fun AnimatedContentTransitionScope<Scene<NavKey>>.isSameScene(): Boolean = initialState.key == targetState.key

private fun slideForward(): ContentTransform =
    (
        slideInHorizontally(AppMotion.navigation()) { it } +
            fadeIn(AppMotion.navigation())
    ) togetherWith
        (
            slideOutHorizontally(AppMotion.navigation()) {
                -it / EXIT_PARALLAX_DIVISOR
            } + fadeOut(AppMotion.navigation())
        )

private fun fadeInPlace(): ContentTransform =
    fadeIn(AppMotion.navigation()) togetherWith
        fadeOut(AppMotion.navigation())

/**
 * Вперёд: смена сцены — системный слайд справа, смена диалога внутри той же
 * двухпанельной сцены — мягкий фейд на месте.
 */
internal fun messagesTransitionSpec(): AnimatedContentTransitionScope<Scene<NavKey>>.() -> ContentTransform =
    {
        if (isSameScene()) fadeInPlace() else slideForward()
    }

/** Назад и предиктивный жест — зеркально вперёд. */
internal fun messagesPopTransitionSpec(): AnimatedContentTransitionScope<Scene<NavKey>>.() -> ContentTransform =
    {
        if (isSameScene()) {
            fadeInPlace()
        } else {
            (
                slideInHorizontally(AppMotion.navigation()) {
                    -it / EXIT_PARALLAX_DIVISOR
                } + fadeIn(AppMotion.navigation())
            ) togetherWith
                (
                    slideOutHorizontally(AppMotion.navigation()) { it } +
                        fadeOut(AppMotion.navigation())
                )
        }
    }

/**
 * Предиктивный жест «назад»: сам визуал (карточка, скругление, затемнение) рисует
 * PredictiveCardScene, а этот переход остаётся невидимым и лишь удерживает обе сцены
 * на длительность перехода (см. CARD_PREDICTIVE_DURATION_MILLIS), чтобы NavDisplay доиграл
 * жест после отпускания пальца.
 */
internal fun messagesPredictivePopTransitionSpec():
    AnimatedContentTransitionScope<Scene<NavKey>>.(Int) -> ContentTransform =
    {
        val spec = tween<Float>(CARD_PREDICTIVE_DURATION_MILLIS, easing = LinearEasing)
        // Альфа 0.999, а не 1.0: при одинаковых from/to Compose не создаёт анимацию,
        // totalDurationNanos = 0, и NavDisplay мгновенно убирает уходящую сцену.
        // Отличие в 0.1% незаметно, но удерживает карточку на время доигрывания.
        fadeIn(spec, initialAlpha = CARD_PREDICTIVE_ALPHA) togetherWith
            fadeOut(spec, targetAlpha = CARD_PREDICTIVE_ALPHA)
    }

/** Почти непрозрачная альфа, задающая ненулевую длительность невидимого перехода. */
private const val CARD_PREDICTIVE_ALPHA = 0.999f
