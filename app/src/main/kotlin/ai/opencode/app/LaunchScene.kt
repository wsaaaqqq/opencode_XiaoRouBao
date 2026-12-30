package ai.opencode.app

import ai.opencode.core.motion.rememberReduceMotion
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private const val MIN_SCENE_MILLIS = 1_650L
private const val MAX_SCENE_MILLIS = 2_500L
private const val STATIC_SCENE_SECONDS = 0.9f

/**
 * Cold-launch scene: the little bun snuggles up to its mother, their expressions changing as
 * hearts drift up, then fades into the app once content is ready (or after [MAX_SCENE_MILLIS]).
 */
@Composable
fun LaunchScene(
    contentReady: Boolean,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = rememberReduceMotion()
    val latestContentReady by rememberUpdatedState(contentReady)
    val latestOnFinished by rememberUpdatedState(onFinished)
    var elapsed by remember { mutableFloatStateOf(if (reduceMotion) STATIC_SCENE_SECONDS else 0f) }
    val art = remember { LaunchSceneArt() }

    LaunchedEffect(Unit) {
        var startNanos = 0L
        var done = false
        while (!done) {
            withFrameNanos { now ->
                if (startNanos == 0L) startNanos = now
                val millis = (now - startNanos) / 1_000_000f
                if (!reduceMotion) elapsed = millis / 1000f
                if (millis >= MIN_SCENE_MILLIS && (latestContentReady || millis >= MAX_SCENE_MILLIS)) {
                    done = true
                }
            }
        }
        latestOnFinished()
    }

    val appName = stringResource(R.string.app_name)
    val time = if (reduceMotion) STATIC_SCENE_SECONDS else elapsed

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(LaunchColors.BackgroundFallback)
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
            .clearAndSetSemantics { contentDescription = appName },
    ) {
        val unit = min(maxWidth.value, maxHeight.value) / DESIGN_SIZE * SCENE_FIT
        val centerY = maxHeight.value * SCENE_CENTER_FRACTION
        val labelTop = centerY + (ART_BOTTOM - DESIGN_CENTER_Y) * unit + 18f
        val labelAlpha = if (reduceMotion) 1f else smoothStep(0.25f, 0.65f, time).coerceIn(0f, 1f)

        Canvas(Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = LaunchColors.BackgroundGradient,
                    center = Offset(size.width * 0.5f, size.height * 0.36f),
                    radius = max(size.width, size.height) * 0.84f,
                ),
            )
            val field = min(size.width, size.height) / DESIGN_SIZE * SCENE_FIT
            withTransform({
                translate(left = size.width / 2f, top = size.height * SCENE_CENTER_FRACTION)
                scale(scaleX = field, scaleY = field, pivot = Offset.Zero)
                translate(left = -DESIGN_CENTER_X, top = -DESIGN_CENTER_Y)
            }) {
                drawScene(art = art, time = time)
            }
        }

        Text(
            text = appName,
            color = LaunchColors.Label.copy(alpha = labelAlpha),
            fontSize = 28.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 6.sp,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = labelTop.dp),
        )
    }
}

private const val DESIGN_SIZE = 512f
private const val SCENE_FIT = 1.08f
private const val DESIGN_CENTER_X = 256f
private const val DESIGN_CENTER_Y = 255f
private const val SCENE_CENTER_FRACTION = 0.45f
private const val ART_BOTTOM = 460f

private object LaunchColors {
    val BackgroundFallback = Color(0xFFFFBDCB)
    val BackgroundGradient = listOf(Color(0xFFFFE3E6), Color(0xFFFFBDCB), Color(0xFFFF9CB4))
    val Label = Color(0xFF5A3325)
    val BunBody = listOf(Color(0xFFFFFFFF), Color(0xFFFFF5E6), Color(0xFFF3D8B4))
    val BabyBody = listOf(Color(0xFFFFFFFF), Color(0xFFF6E1C4))
    val Face = Color(0xFF4A2C1B)
    val Knot = Color(0xFFDFB98A)
    val Blush = Color(0xFFFFB0A0)
    val HeartPink = Color(0xFFFF7E97)
}

private class LaunchSceneArt {
    val mamaBody = path("M212 196 C124 196 82 262 82 326 C82 386 142 418 212 418 C282 418 342 386 342 326 C342 262 300 196 212 196 Z")
    val mamaKnot = path("M212 176 C194 182 184 198 188 214 C192 232 210 240 226 234 C238 228 242 214 232 206 C224 198 212 202 210 212 C208 220 217 226 224 220")
    val mamaSmile = path("M198 356 Q218 378 238 354")
    val steamLeft = path("M162 158 q-13 -19 0 -38 q10 -17 0 -28")
    val steamRight = path("M286 150 q13 -19 0 -38 q-10 -17 0 -28")
    val babyBody = path("M368 316 C322 316 300 350 300 382 C300 412 330 430 368 430 C406 430 436 412 436 382 C436 350 414 316 368 316 Z")
    val babyKnot = path("M368 304 C358 308 352 316 354 326 C356 336 366 340 375 336 C382 332 384 324 378 319 C373 315 366 318 365 323 C364 328 369 331 373 328")
    val babyEyeLeft = path("M341 380 Q350 370 359 380")
    val babyEyeRight = path("M379 380 Q388 370 397 380")
    val babyMouth = path("M358 394 Q368 406 378 394")
    val heart = path("M0 34 C-14 22 -38 2 -38 -16 C-38 -32 -22 -40 -10 -34 C-4 -31 -1 -26 0 -22 C1 -26 4 -31 10 -34 C22 -40 38 -32 38 -16 C38 2 14 22 0 34 Z")
}

private fun path(data: String): Path = PathParser().parsePathString(data).toPath()

private fun DrawScope.drawScene(art: LaunchSceneArt, time: Float) {
    val period = 2f * PI.toFloat()
    val enter = easeOutCubic((time / 0.4f).coerceIn(0f, 1f))
    val breath = sin(period * time / 3.2f)
    val rock = sin(period * time / 3.4f) * 1.6f
    val bob = sin(period * time / 3.4f + 0.6f) * 2.2f

    drawCircle(
        color = Color(0x73FFD3DC),
        radius = 170f,
        center = Offset(240f, 300f),
    )

    withTransform({
        translate(left = 0f, top = (1f - enter) * 26f + bob)
        rotate(degrees = rock, pivot = Offset(256f, 440f))
        val introScale = 0.94f + 0.06f * enter
        scale(scaleX = introScale, scaleY = introScale, pivot = Offset(256f, 300f))
    }) {
        drawOval(
            color = Color(0xFFB23A55).copy(alpha = 0.17f * enter),
            topLeft = Offset(112f, 440f),
            size = Size(288f, 32f),
        )

        val steamShift = sin(period * time / 2.8f) * 3f
        withTransform({ translate(left = steamShift, top = 0f) }) {
            drawPath(
                path = art.steamLeft,
                color = Color.White.copy(alpha = 0.85f * enter),
                style = Stroke(width = 10f, cap = StrokeCap.Round),
            )
            drawPath(
                path = art.steamRight,
                color = Color.White.copy(alpha = 0.85f * enter),
                style = Stroke(width = 10f, cap = StrokeCap.Round),
            )
        }

        val nuzzle = sin(period * time / 2.6f)
        val bunBrush = Brush.radialGradient(
            colors = LaunchColors.BunBody,
            center = Offset(150f, 260f),
            radius = 200f,
        )
        scale(scaleX = 1f + 0.006f * breath, scaleY = 1f + 0.010f * breath, pivot = Offset(212f, 410f)) {
            drawPath(art.mamaBody, brush = bunBrush)
            drawPath(
                path = art.mamaKnot,
                color = LaunchColors.Knot,
                style = Stroke(width = 10f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            withTransform({ rotate(degrees = -30f, pivot = Offset(142f, 266f)) }) {
                drawOval(
                    color = Color.White.copy(alpha = 0.62f),
                    topLeft = Offset(106f, 248f),
                    size = Size(72f, 36f),
                )
            }
            val cheekPulse = 0.80f + 0.12f * (0.5f + 0.5f * sin(period * time / 2.6f))
            oval(LaunchColors.Blush.copy(alpha = cheekPulse), cx = 136f, cy = 352f, rx = 22f, ry = 13f)
            oval(LaunchColors.Blush.copy(alpha = cheekPulse), cx = 296f, cy = 344f, rx = 18f, ry = 11f)

            val eyeOpen = blinkOpenness(time)
            mamaEye(174f, 328f, eyeOpen)
            mamaEye(256f, 332f, eyeOpen)
            withTransform({
                scale(scaleX = 1f, scaleY = 1f + 0.16f * nuzzle, pivot = Offset(218f, 360f))
            }) {
                drawPath(
                    path = art.mamaSmile,
                    color = LaunchColors.Face,
                    style = Stroke(width = 9f, cap = StrokeCap.Round),
                )
            }
        }

        val expressionPhase = ((time % 4.4f) + 4.4f) % 4.4f
        val openEyes = (
            smoothStep(0.55f, 0.75f, expressionPhase) *
                (1f - smoothStep(1.15f, 1.35f, expressionPhase))
            ).coerceIn(0f, 1f)
        val closedEyes = 1f - openEyes
        val babyX = sin(period * time / 2.6f + 0.4f) * 1.8f
        val babyY = sin(period * time / 1.3f) * 1.2f
        val babyBrush = Brush.radialGradient(
            colors = LaunchColors.BabyBody,
            center = Offset(334f, 338f),
            radius = 130f,
        )
        withTransform({
            translate(left = -10f + babyX, top = -6f + babyY)
            rotate(degrees = -6f + nuzzle * 3.5f, pivot = Offset(368f, 373f))
        }) {
            drawPath(art.babyBody, brush = babyBrush)
            drawPath(
                path = art.babyKnot,
                color = LaunchColors.Knot,
                style = Stroke(width = 8f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            if (closedEyes > 0.01f) {
                drawPath(
                    path = art.babyEyeLeft,
                    color = LaunchColors.Face.copy(alpha = closedEyes),
                    style = Stroke(width = 6f, cap = StrokeCap.Round),
                )
                drawPath(
                    path = art.babyEyeRight,
                    color = LaunchColors.Face.copy(alpha = closedEyes),
                    style = Stroke(width = 6f, cap = StrokeCap.Round),
                )
            }
            if (openEyes > 0.01f) {
                babyOpenEye(350f, 376f, openEyes)
                babyOpenEye(386f, 376f, openEyes)
            }
            val pulse = (0.84f + 0.10f * sin(period * time / 1.4f) + 0.06f * openEyes).coerceIn(0f, 1f)
            oval(LaunchColors.Blush.copy(alpha = pulse), cx = 333f, cy = 394f, rx = 12f, ry = 8f)
            oval(LaunchColors.Blush.copy(alpha = pulse), cx = 403f, cy = 394f, rx = 12f, ry = 8f)
            if (closedEyes > 0.01f) {
                withTransform({
                    scale(scaleX = 1f, scaleY = 1f + 0.22f * nuzzle, pivot = Offset(368f, 398f))
                }) {
                    drawPath(
                        path = art.babyMouth,
                        color = LaunchColors.Face.copy(alpha = closedEyes),
                        style = Stroke(width = 7f, cap = StrokeCap.Round),
                    )
                }
            }
            if (openEyes > 0.01f) {
                drawOval(
                    color = LaunchColors.Face.copy(alpha = openEyes),
                    topLeft = Offset(362f, 393f),
                    size = Size(12f, 14f),
                )
                drawOval(
                    color = Color(0xFFFF9A9A).copy(alpha = openEyes),
                    topLeft = Offset(364.5f, 400f),
                    size = Size(7f, 5f),
                )
            }
        }

    }

    val heartSpecs = arrayOf(
        HeartSpec(340f, 236f, 1f, LaunchColors.HeartPink, 0f),
        HeartSpec(432f, 196f, 0.68f, Color.White, 0.36f),
        HeartSpec(110f, 220f, 0.62f, Color.White, 0.68f),
    )
    for (heart in heartSpecs) {
        val progress = ((time / 3.6f + heart.offset) % 1f + 1f) % 1f
        val fadeIn = (progress / 0.15f).coerceIn(0f, 1f)
        val fadeOut = ((1f - progress) / 0.35f).coerceIn(0f, 1f)
        val alpha = min(fadeIn, fadeOut) * enter
        if (alpha <= 0.01f) continue
        val rise = progress * 54f
        val sway = sin(progress * period * 1.4f + heart.offset * 6f) * 8f
        val beat = 1f + 0.06f * sin(progress * period * 3f)
        val scaleFactor = heart.size * (0.75f + 0.25f * easeOutCubic(progress)) * beat
        withTransform({
            translate(
                left = heart.x + sway,
                top = heart.y - rise - (1f - enter) * 18f,
            )
            rotate(
                degrees = sin(progress * period + heart.offset * 5f) * 6f,
                pivot = Offset.Zero,
            )
            scale(scaleX = scaleFactor, scaleY = scaleFactor, pivot = Offset.Zero)
        }) {
            drawPath(art.heart, color = heart.color.copy(alpha = heart.alpha * alpha))
        }
    }
}

private data class HeartSpec(
    val x: Float,
    val y: Float,
    val size: Float,
    val color: Color,
    val offset: Float,
    val alpha: Float = 0.9f,
)

private fun DrawScope.oval(color: Color, cx: Float, cy: Float, rx: Float, ry: Float) {
    drawOval(
        color = color,
        topLeft = Offset(cx - rx, cy - ry),
        size = Size(rx * 2f, ry * 2f),
    )
}

private fun DrawScope.mamaEye(cx: Float, cy: Float, openness: Float) {
    val open = openness.coerceIn(0.12f, 1f)
    drawOval(
        color = LaunchColors.Face,
        topLeft = Offset(cx - 12f, cy - 12f * open),
        size = Size(24f, 24f * open),
    )
    if (open > 0.55f) {
        val highlightAlpha = ((open - 0.55f) / 0.45f).coerceIn(0f, 1f)
        drawCircle(
            color = Color.White.copy(alpha = highlightAlpha),
            radius = 4f,
            center = Offset(cx + 4f, cy - 4f * open),
        )
    }
}

private fun DrawScope.babyOpenEye(cx: Float, cy: Float, alpha: Float) {
    val radius = 8.5f * (0.72f + 0.28f * alpha)
    drawCircle(LaunchColors.Face.copy(alpha = alpha), radius = radius, center = Offset(cx, cy))
    drawCircle(
        color = Color.White.copy(alpha = alpha),
        radius = 2.6f,
        center = Offset(cx - 2.5f, cy - 2.8f),
    )
    drawCircle(
        color = Color.White.copy(alpha = alpha * 0.9f),
        radius = 1.2f,
        center = Offset(cx + 2.2f, cy + 1.8f),
    )
}

private fun blinkOpenness(time: Float): Float {
    val period = 3.8f
    val closedAt = 0.95f
    val halfWidth = 0.09f
    val phase = ((time - closedAt) % period + period) % period
    val distance = min(phase, period - phase)
    if (distance >= halfWidth) return 1f
    return 0.12f + 0.88f * (distance / halfWidth)
}

private fun easeOutCubic(value: Float): Float {
    val inverted = 1f - value.coerceIn(0f, 1f)
    return 1f - inverted * inverted * inverted
}

private fun smoothStep(edge0: Float, edge1: Float, value: Float): Float {
    val t = ((value - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}
