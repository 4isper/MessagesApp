package com.m4isper.messagesapp.presentation.navigation

import android.os.Build
import android.view.RoundedCorner
import android.view.View
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneDecoratorStrategy
import androidx.navigation3.scene.SceneInfo
import androidx.navigation3.scene.SceneState
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.NavigationEventState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterIsInstance
import kotlin.math.roundToInt

/** Масштаб карточки в максимальном превью — как у системного cross-activity перехода. */
private const val CARD_SCALE = 0.86f

/** Точка масштабирования по X у противоположного края: карточка «отъезжает» от пальца. */
private const val CARD_PIVOT_X_LEFT_SWIPE = 0.90f
private const val CARD_PIVOT_X_RIGHT_SWIPE = 0.10f

/** Точка масштабирования по Y чуть выше центра — совпадает с замерами системной карточки. */
private const val CARD_PIVOT_Y = 0.47f

/** Запасной радиус скругления, если экран не сообщает радиус своих углов. */
private val CARD_FALLBACK_RADIUS = 24.dp

/** Тень карточки в максимальном превью. */
private val CARD_SHADOW_ELEVATION = 14.dp

/** Затемнение предыдущего экрана: на светлой теме легче, на тёмной глубже. */
private const val CARD_SCRIM_ALPHA_LIGHT = 0.28f
private const val CARD_SCRIM_ALPHA_DARK = 0.55f

/**
 * Длительность невидимого перехода NavDisplay; задаёт, сколько он держит уходящую сцену
 * после отпускания: (1 - progress) × 600 мс. Взято с запасом, чтобы фиксированный уезд
 * карточки (150 мс) успевал завершиться при обычном свайпе (до ~75% пути); на более
 * длинных свайпах остаток сцены меньше, и уезд ускоряется под него.
 */
internal const val CARD_PREDICTIVE_DURATION_MILLIS = 600

/** Фиксированная длительность уезда карточки вбок после отпускания, мс. */
private const val CARD_COMMIT_DURATION_MILLIS = 150

/** Возврат карточки при отмене жеста (короче перехода, чтобы не отставать от snapTo). */
private const val CARD_CANCEL_DURATION_MILLIS = 250

/** Страховка на случай, если жест завершился без вызова onBackCancelled. */
private const val CARD_IDLE_FALLBACK_MILLIS = 48L

/** Системный BackGestureInterpolator (0.1, 0.1, 0, 1): лёгкий разгон в начале и торможение. */
private val CardBackGestureEasing = CubicBezierEasing(0.1f, 0.1f, 0f, 1f)

/**
 * Длительность уезда после отпускания: фиксированные 150 мс, но не дольше, чем NavDisplay
 * держит уходящую сцену при почти полном свайпе.
 */
internal fun cardCommitDurationMillis(progress: Float): Int {
    val sceneRemaining = ((1f - progress.coerceIn(0f, 1f)) * CARD_PREDICTIVE_DURATION_MILLIS).roundToInt()
    return minOf(sceneRemaining, CARD_COMMIT_DURATION_MILLIS).coerceAtLeast(1)
}

/** Плавный уезд карточки вбок после отпускания: мягкий старт и мягкое завершение. */
private val CardSlideEasing = CubicBezierEasing(0.3f, 0f, 0.7f, 1f)

internal enum class CardRelease {
    COMMIT,
    CANCEL,
}

/**
 * Состояние имитации системного «карточного» возврата.
 *
 * Прогресс пальца приходит из [NavigationEventState]: во время жеста [visual] следует за ним
 * (через BackGestureInterpolator), после отпускания уезжает вбок (commit) или возвращается назад (cancel).
 * Ссылки на сцены нужны, чтобы отличить уходящий экран (карточка) от предыдущего (затемнение).
 */
@Stable
internal class PredictiveCardState {
    var visual by mutableFloatStateOf(0f)
        private set
    var dismiss by mutableFloatStateOf(0f)
        private set
    var outgoing by mutableStateOf<Scene<*>?>(null)
        private set
    var incoming by mutableStateOf<Scene<*>?>(null)
        private set
    var pivotX by mutableFloatStateOf(CARD_PIVOT_X_LEFT_SWIPE)
        private set
    var rawProgress by mutableFloatStateOf(0f)
        private set
    var release by mutableStateOf<CardRelease?>(null)
        private set

    val isActive: Boolean
        get() = outgoing != null

    fun start(
        outgoingScene: Scene<*>,
        incomingScene: Scene<*>?,
        fromLeftEdge: Boolean,
    ) {
        if (outgoing != null) return
        outgoing = outgoingScene
        incoming = incomingScene
        pivotX = if (fromLeftEdge) CARD_PIVOT_X_LEFT_SWIPE else CARD_PIVOT_X_RIGHT_SWIPE
        visual = 0f
        dismiss = 0f
        rawProgress = 0f
        release = null
    }

    fun onProgress(progress: Float) {
        val clamped = progress.coerceIn(0f, 1f)
        rawProgress = clamped
        visual = CardBackGestureEasing.transform(clamped)
    }

    fun requestRelease(kind: CardRelease) {
        if (outgoing == null || release != null) return
        release = kind
    }

    fun releaseOnIdleIfNeeded() {
        if (!isActive || release != null) return
        requestRelease(CardRelease.CANCEL)
    }

    fun updateVisual(value: Float) {
        visual = value
    }

    fun updateDismiss(value: Float) {
        dismiss = value
    }

    /** Уходящая сцена ушла из композиции после commit — сбрасываем состояние карточки. */
    fun onSceneDisposed(scene: Scene<*>) {
        if (outgoing === scene) reset()
    }

    fun reset() {
        outgoing = null
        incoming = null
        visual = 0f
        dismiss = 0f
        rawProgress = 0f
        release = null
    }
}

/**
 * Оборачивает сцену Nav3, чтобы рисовать её как карточку во время предиктивного жеста.
 * В обычном состоянии (вне жеста) пропускает контент без изменений.
 */
internal class PredictiveCardScene<T : Any>(
    private val delegate: Scene<T>,
    private val card: PredictiveCardState,
) : Scene<T> by delegate {
    override val content: @Composable () -> Unit = {
        DisposableEffect(this) {
            onDispose { card.onSceneDisposed(this@PredictiveCardScene) }
        }
        CardSceneFrame(
            isOutgoing = card.outgoing === this,
            isIncoming = card.incoming === this,
            card = card,
        ) {
            delegate.content()
        }
    }

    private val entryKeys: List<Any> = delegate.entries.map { it.contentKey }

    // После pop Nav3 пересоздаёт сцену с новыми decorated entries, поэтому сравнивать
    // delegate.entries целиком нельзя (иначе SeekableTransitionState считает цель
    // изменившейся и сразу выбрасывает уходящую сцену). Сравниваем класс, ключ и
    // contentKey записей: разные состояния одной сцены (список vs список+деталь) всё
    // ещё различимы анимацией, а логически та же сцена после pop — равна прежней.
    override fun equals(other: Any?): Boolean =
        other is PredictiveCardScene<*> &&
            other.delegate::class == delegate::class &&
            other.key == key &&
            other.entryKeys == entryKeys

    override fun hashCode(): Int {
        var result = delegate::class.hashCode()
        result = 31 * result + key.hashCode()
        result = 31 * result + entryKeys.hashCode()
        return result
    }

    override fun toString(): String = "PredictiveCardScene($delegate)"
}

internal fun predictiveCardSceneDecorator(card: PredictiveCardState): SceneDecoratorStrategy<NavKey> =
    SceneDecoratorStrategy { scene -> PredictiveCardScene(scene, card) }

/**
 * Связывает жест системного back с [PredictiveCardState]:
 * ведёт прогресс во время свайпа и доигрывает карточку после отпускания пальца.
 */
@Composable
internal fun PredictiveCardEffect(
    sceneState: SceneState<NavKey>,
    navigationEventState: NavigationEventState<SceneInfo<NavKey>>,
    card: PredictiveCardState,
) {
    LaunchedEffect(sceneState, navigationEventState, card) {
        snapshotFlow { navigationEventState.transitionState }
            .filterIsInstance<NavigationEventTransitionState.InProgress>()
            .collect { gesture ->
                val event = gesture.latestEvent
                card.start(
                    outgoingScene = sceneState.currentScene,
                    incomingScene = sceneState.previousScenes.lastOrNull(),
                    fromLeftEdge = event.swipeEdge != NavigationEvent.EDGE_RIGHT,
                )
                card.onProgress(event.progress)
            }
    }

    LaunchedEffect(card, card.release) {
        when (card.release) {
            CardRelease.COMMIT -> {
                val remaining = cardCommitDurationMillis(card.rawProgress)
                animate(0f, 1f, animationSpec = tween(remaining, easing = CardSlideEasing)) { value, _ ->
                    card.updateDismiss(value)
                }
                // Сцену убирает NavDisplay после доигрывания своего перехода;
                // onSceneDisposed сбросит состояние, пока карточка уже за экраном.
            }
            CardRelease.CANCEL -> {
                animate(
                    card.visual,
                    0f,
                    animationSpec = tween(CARD_CANCEL_DURATION_MILLIS, easing = FastOutSlowInEasing),
                ) { value, _ ->
                    card.updateVisual(value)
                }
                card.reset()
            }
            null -> Unit
        }
    }

    LaunchedEffect(navigationEventState, card) {
        snapshotFlow { navigationEventState.transitionState }
            .filterIsInstance<NavigationEventTransitionState.Idle>()
            .collect {
                delay(CARD_IDLE_FALLBACK_MILLIS)
                card.releaseOnIdleIfNeeded()
            }
    }
}

@Composable
private fun CardSceneFrame(
    isOutgoing: Boolean,
    isIncoming: Boolean,
    card: PredictiveCardState,
    content: @Composable () -> Unit,
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val cornerRadius = rememberCornerRadius(view)
    val scrimColor =
        if (isSystemInDarkTheme()) {
            Color.Black.copy(alpha = CARD_SCRIM_ALPHA_DARK)
        } else {
            Color.Black.copy(alpha = CARD_SCRIM_ALPHA_LIGHT)
        }
    val visual = card.visual
    val dismiss = card.dismiss
    val peek = visual.coerceIn(0f, 1f)
    val cardShape = RoundedCornerShape(cornerRadius)
    // Свайп от левого края (pivotX 0.90) — карточка уезжает вправо; от правого — влево.
    val slideDirection = if (card.pivotX >= 0.5f) 1f else -1f
    val transform =
        if (isOutgoing && (visual > 0f || dismiss > 0f)) {
            Modifier.graphicsLayer {
                val scale = lerp(1f, CARD_SCALE, peek)
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(card.pivotX, CARD_PIVOT_Y)
                translationX = slideDirection * size.width * dismiss
                shape = cardShape
                clip = true
                shadowElevation = with(density) { CARD_SHADOW_ELEVATION.toPx() } * peek
            }
        } else {
            Modifier
        }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .then(transform)
                    .background(MaterialTheme.colorScheme.surface),
        ) {
            content()
        }
        if (isIncoming && peek > 0f && dismiss < 1f) {
            Box(
                modifier =
                    Modifier
                        .matchParentSize()
                        .background(scrimColor.copy(alpha = scrimColor.alpha * peek * (1f - dismiss))),
            )
        }
    }
}

@Composable
private fun rememberCornerRadius(view: View): Dp {
    val density = LocalDensity.current
    return remember(view, density) {
        val fallback = with(density) { CARD_FALLBACK_RADIUS.toPx() }
        val radiusPx: Float =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                view.rootWindowInsets
                    ?.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)
                    ?.radius
                    ?.toFloat()
                    ?.takeIf { it > 0f }
                    ?: fallback
            } else {
                fallback
            }
        with(density) { radiusPx.toDp() }
    }
}
