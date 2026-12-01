package jp.hayashida.musecal

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlin.coroutines.CoroutineContext
import kotlin.math.abs

/**
 * DS-2: M3 のモーション体系（イージングと継続時間）。値は M3 の motion tokens に合わせる。
 *
 * 端末の「アニメーションを無効化」（Animator duration scale = 0）は、Compose が [MotionDurationScale] として
 * アニメーションのコルーチンに渡し、0 なら即時に終える。ここの継続時間はすべてその仕組みに乗せる。
 */
internal object Motion {
    // Easing（M3: easing.emphasized.* / easing.standard.*）。Emphasized は M3 では2区間の曲線で、
    // Compose Material 3 と同じく単一の 3 次ベジェで近似する。
    val Emphasized: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val EmphasizedDecelerate: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    val EmphasizedAccelerate: Easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
    val Standard: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    // Duration（ms。M3: short1..4 = 50..200、medium1..4 = 250..400、long1..4 = 450..600）
    const val Short2 = 100
    const val Short3 = 150
    const val Short4 = 200
    const val Medium1 = 250
    const val Medium2 = 300
    const val Medium4 = 400
    const val Long1 = 450

    /** 月送りの間に合成する週の上限。これより遠い移動は手前まで即時に飛んでから動かす（途中の週を組み立てない）。 */
    const val MaxAnimatedWeeks = 8
}

/** アニメーションのコルーチンに渡っている端末の duration scale が 0（アニメーション無効）か。 */
internal fun CoroutineContext.animationsDisabled(): Boolean =
    (this[MotionDurationScale]?.scaleFactor ?: 1f) == 0f

/**
 * 月送りのスクロール計画。[jumpTo] が非 null なら先にその週へ即時に移り、そこから [distancePx] だけ動かす。
 * 週の高さは [rowHeight]（端数の分配で ±1px 異なる）で正確に積み上げ、終点の週の上端にぴたりと止める。
 */
internal data class MonthScrollPlan(val jumpTo: Int?, val distancePx: Float)

internal fun planMonthScroll(
    firstIndex: Int,
    firstOffsetPx: Int,
    target: Int,
    rowHeight: (Int) -> Int,
    maxAnimatedWeeks: Int = Motion.MaxAnimatedWeeks,
): MonthScrollPlan {
    var from = firstIndex
    var offset = firstOffsetPx
    var jump: Int? = null
    if (abs(target - firstIndex) > maxAnimatedWeeks) {
        from = if (target > firstIndex) target - maxAnimatedWeeks else target + maxAnimatedWeeks
        offset = 0
        jump = from
    }
    var distance = -offset.toFloat()
    if (target >= from) for (i in from until target) distance += rowHeight(i)
    else for (i in target until from) distance -= rowHeight(i)
    return MonthScrollPlan(jump, distance)
}

// ---------- 再利用する小さな動き（すべて graphicsLayer で描画段だけを変え、計測・配置を揺らさない） ----------

/** 押している間だけ少し縮み、離すとばねで戻る。ボタンの押下フィードバック。 */
@Composable
internal fun rememberPressScale(source: InteractionSource, pressedScale: Float = 0.86f): State<Float> {
    val pressed by source.collectIsPressedAsState()
    return animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = if (pressed) tween(Motion.Short2, easing = Motion.Standard)
        else spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "pressScale",
    )
}

internal fun Modifier.scaled(scale: State<Float>): Modifier = graphicsLayer {
    scaleX = scale.value
    scaleY = scale.value
}

/** 初めて現れたときに 0→1 へ進む（静止状態は 1 = 従来の見た目）。 */
@Composable
internal fun rememberEntranceProgress(durationMs: Int = Motion.Medium2): State<Float> {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(durationMs, easing = Motion.EmphasizedDecelerate)) }
    return progress.asState()
}

/** 透明から、少し上（[fromDp] が負なら上、正なら下）から定位置へ。 */
internal fun Modifier.entrance(progress: State<Float>, fromDp: Float = -8f): Modifier = graphicsLayer {
    val p = progress.value
    alpha = p
    translationY = (1f - p) * fromDp.dp.toPx()
}

/**
 * 処理中の表示（同期中・保存中・再試行中）をゆっくり明滅させる。[active] でないときは 1（静止）。
 * テスト環境では無限アニメーションが止められ初期値 1 のまま描かれるので、スクリーンショット基準は変わらない。
 */
@Composable
internal fun rememberBusyAlpha(active: Boolean): State<Float> {
    if (!active) return remember { androidx.compose.runtime.mutableFloatStateOf(1f) }
    val transition = rememberInfiniteTransition(label = "busy")
    return transition.animateFloat(
        initialValue = 1f, targetValue = 0.6f,
        animationSpec = infiniteRepeatable(tween(Motion.Long1 * 2, easing = Motion.Standard), RepeatMode.Reverse),
        label = "busyAlpha",
    )
}

internal fun Modifier.alphaOf(alpha: State<Float>): Modifier = graphicsLayer { this.alpha = alpha.value }
