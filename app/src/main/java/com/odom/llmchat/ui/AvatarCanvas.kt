package com.odom.llmchat.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.odom.llmchat.model.AvatarState
import com.odom.llmchat.ui.theme.BrowColor
import com.odom.llmchat.ui.theme.IrisColor
import com.odom.llmchat.ui.theme.LipColor
import com.odom.llmchat.ui.theme.SkinColor
import com.odom.llmchat.ui.theme.SkinShadowColor
import kotlin.math.abs

@Composable
fun AvatarCanvas(state: AvatarState, modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "avatar")

    val breathScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.01f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breath"
    )

    val blinkProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 6000
                0f at 0
                0f at 2800
                1f at 3000
                0f at 3200
                0f at 6000
            },
            repeatMode = RepeatMode.Restart
        ),
        label = "blink"
    )

    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.65f,
        targetValue = 0.1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    val dotPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "dotPhase"
    )

    val eyebrowFurrow by animateFloatAsState(
        targetValue = if (state is AvatarState.Thinking) 1f else 0f,
        animationSpec = tween(400),
        label = "eyebrow"
    )

    val mouthOpen = if (state is AvatarState.Speaking) state.mouthOpenFraction else 0f
    val canvasScale = if (state is AvatarState.Idle) breathScale else 1f

    Canvas(modifier = modifier.scale(canvasScale)) {
        val cx = size.width / 2f
        val cy = size.height * 0.45f
        val faceR = minOf(size.width, size.height) * 0.32f

        if (state is AvatarState.Listening) {
            drawPulseRing(cx, cy, faceR, pulseScale, pulseAlpha)
        }
        drawFaceBase(cx, cy, faceR)
        drawEyes(cx, cy, faceR, blinkProgress, eyebrowFurrow)
        drawNose(cx, cy, faceR)
        drawMouth(cx, cy, faceR, mouthOpen)
        if (state is AvatarState.Thinking) {
            val d1 = dotAlpha(dotPhase, 150f)
            val d2 = dotAlpha(dotPhase, 450f)
            val d3 = dotAlpha(dotPhase, 750f)
            drawThinkingDots(cx, cy, faceR, listOf(d1, d2, d3))
        }
    }
}

private fun dotAlpha(phase: Float, peak: Float): Float {
    val dist = minOf(abs(phase - peak), abs(phase - peak + 900), abs(phase - peak - 900))
    return (1f - dist / 200f).coerceIn(0f, 1f)
}

private fun DrawScope.drawPulseRing(cx: Float, cy: Float, r: Float, scale: Float, alpha: Float) {
    drawCircle(
        color = Color(0xFF2196F3).copy(alpha = alpha),
        radius = r * 1.15f * scale,
        center = Offset(cx, cy),
        style = Stroke(width = 4.dp.toPx())
    )
    drawCircle(
        color = Color(0xFF2196F3).copy(alpha = alpha * 0.35f),
        radius = r * 1.35f * scale,
        center = Offset(cx, cy),
        style = Stroke(width = 2.dp.toPx())
    )
}

private fun DrawScope.drawFaceBase(cx: Float, cy: Float, r: Float) {
    val shadowOff = 5.dp.toPx()
    drawOval(
        color = Color.Black.copy(alpha = 0.12f),
        topLeft = Offset(cx - r + shadowOff, cy - r * 1.1f + shadowOff),
        size = Size(r * 2f, r * 2.2f)
    )
    drawOval(
        color = SkinColor,
        topLeft = Offset(cx - r, cy - r * 1.1f),
        size = Size(r * 2f, r * 2.2f)
    )
    drawOval(
        color = SkinShadowColor,
        topLeft = Offset(cx - r, cy - r * 1.1f),
        size = Size(r * 2f, r * 2.2f),
        style = Stroke(width = 2.dp.toPx())
    )
}

private fun DrawScope.drawEyes(
    cx: Float, cy: Float, r: Float,
    blinkProgress: Float,
    eyebrowFurrow: Float
) {
    val eyeY = cy - r * 0.25f
    val eyeOffsetX = r * 0.38f
    val eyeR = r * 0.13f

    listOf(-eyeOffsetX, eyeOffsetX).forEachIndexed { i, xOff ->
        val eyeCenter = Offset(cx + xOff, eyeY)
        val isLeft = i == 0

        drawCircle(Color.White, radius = eyeR, center = eyeCenter)
        drawCircle(IrisColor, radius = eyeR * 0.65f, center = eyeCenter)
        drawCircle(Color.Black, radius = eyeR * 0.32f, center = eyeCenter)
        drawCircle(
            Color.White,
            radius = eyeR * 0.12f,
            center = Offset(eyeCenter.x + eyeR * 0.2f, eyeCenter.y - eyeR * 0.22f)
        )

        if (blinkProgress > 0.04f) {
            val lidH = eyeR * 2f * blinkProgress
            drawRect(
                color = SkinColor,
                topLeft = Offset(eyeCenter.x - eyeR, eyeCenter.y - eyeR),
                size = Size(eyeR * 2f, lidH)
            )
        }

        val browBaseY = eyeY - eyeR * 1.85f
        val furrowDrop = eyebrowFurrow * 7.dp.toPx()
        val innerX = cx + xOff + (if (isLeft) eyeR * 0.85f else -eyeR * 0.85f)
        val outerX = cx + xOff + (if (isLeft) -eyeR * 0.85f else eyeR * 0.85f)
        val innerY = browBaseY + furrowDrop
        val outerY = browBaseY

        val browPath = Path().apply {
            moveTo(outerX, outerY)
            quadraticTo(cx + xOff, browBaseY - eyeR * 0.3f, innerX, innerY)
        }
        drawPath(browPath, color = BrowColor, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
    }
}

private fun DrawScope.drawNose(cx: Float, cy: Float, r: Float) {
    val noseBaseY = cy + r * 0.12f
    val noseW = r * 0.07f
    for (sign in listOf(-1f, 1f)) {
        val nostrilCx = cx + sign * noseW * 1.6f
        drawArc(
            color = SkinShadowColor,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(nostrilCx - noseW, noseBaseY - noseW * 0.8f),
            size = Size(noseW * 2f, noseW * 1.4f),
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

private fun DrawScope.drawMouth(cx: Float, cy: Float, r: Float, openFraction: Float) {
    val mouthCY = cy + r * 0.42f
    val mouthW = r * 0.5f
    val maxH = r * 0.28f

    if (openFraction < 0.05f) {
        drawArc(
            color = LipColor,
            startAngle = 10f,
            sweepAngle = 160f,
            useCenter = false,
            topLeft = Offset(cx - mouthW, mouthCY - mouthW * 0.22f),
            size = Size(mouthW * 2f, mouthW * 0.44f),
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
        )
    } else {
        val mouthH = maxH * openFraction
        val mouthRect = Rect(
            left = cx - mouthW,
            top = mouthCY - mouthH / 2f,
            right = cx + mouthW,
            bottom = mouthCY + mouthH / 2f
        )
        drawOval(color = Color(0xFF1A0A0A), topLeft = mouthRect.topLeft, size = mouthRect.size)
        if (openFraction > 0.3f) {
            val teethAlpha = ((openFraction - 0.3f) / 0.7f).coerceIn(0f, 1f)
            drawRect(
                color = Color.White.copy(alpha = teethAlpha * 0.85f),
                topLeft = Offset(cx - mouthW * 0.65f, mouthRect.top + 1.dp.toPx()),
                size = Size(mouthW * 1.3f, mouthH * 0.38f)
            )
        }
        drawArc(
            color = LipColor,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = mouthRect.topLeft,
            size = mouthRect.size,
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
        )
        drawArc(
            color = LipColor,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = mouthRect.topLeft,
            size = mouthRect.size,
            style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

private fun DrawScope.drawThinkingDots(cx: Float, cy: Float, r: Float, alphas: List<Float>) {
    val dotY = cy + r * 1.42f
    val spacing = r * 0.28f
    val dotR = r * 0.07f
    alphas.forEachIndexed { i, alpha ->
        drawCircle(
            color = Color.White.copy(alpha = (alpha * 0.75f).coerceIn(0f, 1f)),
            radius = dotR,
            center = Offset(cx + (i - 1) * spacing, dotY)
        )
    }
}

