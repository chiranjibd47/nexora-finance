package com.nexora.finance.presentation.components.mascot

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nexora.finance.ai.lifecycle.AssistantMascotState
import com.nexora.finance.presentation.theme.FinanceAccent
import com.nexora.finance.presentation.theme.FinanceExpense
import com.nexora.finance.presentation.theme.FinanceIncome
import com.nexora.finance.presentation.theme.FinanceWarning
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun NexiMascot(
    state: AssistantMascotState,
    modifier: Modifier = Modifier,
    size: Dp = 100.dp
) {
    // 1. Floating vertical bob animation
    val infiniteTransition = rememberInfiniteTransition(label = "NexiMotion")
    val floatOffset by infiniteTransition.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "FloatOffset"
    )

    // 2. Thinking rotation angle
    val thinkingAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing)
        ),
        label = "ThinkingAngle"
    )

    // 3. Speaking / Pulsing wave
    val speakingPulse by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(350, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "SpeakingPulse"
    )

    // 4. Periodic eye blinking
    val eyeScaleY = remember { Animatable(1f) }
    LaunchedEffect(state) {
        if (state == AssistantMascotState.IDLE || state == AssistantMascotState.LISTENING) {
            while (true) {
                delay(3200L)
                eyeScaleY.animateTo(0.1f, tween(100))
                eyeScaleY.animateTo(1f, tween(120))
            }
        } else {
            eyeScaleY.snapTo(1f)
        }
    }

    val glowColor = when (state) {
        AssistantMascotState.HAPPY -> FinanceIncome
        AssistantMascotState.CONCERNED -> FinanceWarning
        AssistantMascotState.DISCONNECTED -> Color(0xFF64748B)
        AssistantMascotState.THINKING -> Color(0xFF818CF8)
        else -> FinanceAccent
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val width = this.size.width
            val height = this.size.height
            val center = Offset(width / 2f, (height / 2f) + floatOffset)

            // Mascot dimensions
            val bodyWidth = width * 0.72f
            val bodyHeight = height * 0.64f
            val bodyTopLeft = Offset(center.x - (bodyWidth / 2f), center.y - (bodyHeight / 2f))
            val bodyCornerRadius = CornerRadius(bodyWidth * 0.42f, bodyHeight * 0.42f)

            // A. Outer Glow / Aura
            val glowRadius = if (state == AssistantMascotState.SPEAKING) {
                (width * 0.46f) * speakingPulse
            } else {
                width * 0.44f
            }
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        glowColor.copy(alpha = if (state == AssistantMascotState.DISCONNECTED) 0.15f else 0.4f),
                        glowColor.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = glowRadius
                ),
                center = center,
                radius = glowRadius
            )

            // B. Orbital Particle Ring when Thinking
            if (state == AssistantMascotState.THINKING) {
                val orbitRadiusX = bodyWidth * 0.65f
                val orbitRadiusY = bodyHeight * 0.32f
                val rad = Math.toRadians(thinkingAngle.toDouble())
                val orbitX = center.x + (orbitRadiusX * cos(rad)).toFloat()
                val orbitY = center.y + (orbitRadiusY * sin(rad)).toFloat()

                drawCircle(
                    color = Color.White.copy(alpha = 0.9f),
                    center = Offset(orbitX, orbitY),
                    radius = width * 0.035f
                )
                drawCircle(
                    color = glowColor.copy(alpha = 0.5f),
                    center = Offset(orbitX, orbitY),
                    radius = width * 0.065f
                )
            }

            // C. Robot Companion Body (Sleek Gradient Pill)
            val bodyBrush = Brush.linearGradient(
                colors = if (state == AssistantMascotState.DISCONNECTED) {
                    listOf(Color(0xFF334155), Color(0xFF1E293B))
                } else {
                    listOf(Color(0xFF0284C7), Color(0xFF0F172A), Color(0xFF1E1B4B))
                },
                start = bodyTopLeft,
                end = Offset(bodyTopLeft.x + bodyWidth, bodyTopLeft.y + bodyHeight)
            )

            drawRoundRect(
                brush = bodyBrush,
                topLeft = bodyTopLeft,
                size = Size(bodyWidth, bodyHeight),
                cornerRadius = bodyCornerRadius
            )

            // Body Highlight Border
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        glowColor.copy(alpha = 0.8f),
                        glowColor.copy(alpha = 0.2f),
                        Color.Transparent
                    )
                ),
                topLeft = bodyTopLeft,
                size = Size(bodyWidth, bodyHeight),
                cornerRadius = bodyCornerRadius,
                style = Stroke(width = width * 0.024f)
            )

            // D. Visor / Face Screen
            val visorWidth = bodyWidth * 0.78f
            val visorHeight = bodyHeight * 0.62f
            val visorTopLeft = Offset(center.x - (visorWidth / 2f), center.y - (visorHeight / 2f) + (bodyHeight * 0.02f))
            val visorCornerRadius = CornerRadius(visorWidth * 0.32f, visorHeight * 0.32f)

            drawRoundRect(
                color = Color(0xFF0A0F1D),
                topLeft = visorTopLeft,
                size = Size(visorWidth, visorHeight),
                cornerRadius = visorCornerRadius
            )

            // Subtle visor shine
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color.White.copy(alpha = 0.15f), Color.Transparent),
                    start = visorTopLeft,
                    end = Offset(visorTopLeft.x + (visorWidth * 0.5f), visorTopLeft.y + (visorHeight * 0.5f))
                ),
                topLeft = visorTopLeft,
                size = Size(visorWidth, visorHeight),
                cornerRadius = visorCornerRadius
            )

            // E. Expressive Eyes & Face
            val eyeSpacing = visorWidth * 0.26f
            val eyeY = visorTopLeft.y + (visorHeight * 0.44f)
            val leftEyeX = center.x - eyeSpacing
            val rightEyeX = center.x + eyeSpacing
            val eyeBaseRadius = width * 0.055f

            when (state) {
                AssistantMascotState.DISCONNECTED -> {
                    // Closed sleeping lines: - -
                    val lineWidth = width * 0.07f
                    drawLine(
                        color = Color(0xFF64748B),
                        start = Offset(leftEyeX - (lineWidth / 2f), eyeY),
                        end = Offset(leftEyeX + (lineWidth / 2f), eyeY),
                        strokeWidth = width * 0.025f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color(0xFF64748B),
                        start = Offset(rightEyeX - (lineWidth / 2f), eyeY),
                        end = Offset(rightEyeX + (lineWidth / 2f), eyeY),
                        strokeWidth = width * 0.025f,
                        cap = StrokeCap.Round
                    )
                }

                AssistantMascotState.HAPPY -> {
                    // Joyful curved crescent eyes: ^ ^
                    val arcSize = Size(width * 0.09f, width * 0.07f)
                    drawArc(
                        color = FinanceIncome,
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(leftEyeX - (arcSize.width / 2f), eyeY - (arcSize.height / 2f)),
                        size = arcSize,
                        style = Stroke(width = width * 0.028f, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = FinanceIncome,
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(rightEyeX - (arcSize.width / 2f), eyeY - (arcSize.height / 2f)),
                        size = arcSize,
                        style = Stroke(width = width * 0.028f, cap = StrokeCap.Round)
                    )
                }

                AssistantMascotState.CONCERNED -> {
                    // Slightly slanted sympathetic eyes
                    drawOval(
                        color = FinanceWarning,
                        topLeft = Offset(leftEyeX - eyeBaseRadius, eyeY - (eyeBaseRadius * 0.85f)),
                        size = Size(eyeBaseRadius * 2f, eyeBaseRadius * 1.7f)
                    )
                    drawOval(
                        color = FinanceWarning,
                        topLeft = Offset(rightEyeX - eyeBaseRadius, eyeY - (eyeBaseRadius * 0.85f)),
                        size = Size(eyeBaseRadius * 2f, eyeBaseRadius * 1.7f)
                    )
                }

                else -> {
                    // Normal / Listening / Speaking / Thinking Eyes with blinking
                    val currentEyeHeight = (eyeBaseRadius * 2f) * eyeScaleY.value
                    val currentEyeWidth = eyeBaseRadius * 1.8f
                    val eyeColor = if (state == AssistantMascotState.THINKING) Color(0xFFA5B4FC) else Color(0xFF38BDF8)

                    // Left Eye
                    drawOval(
                        color = eyeColor,
                        topLeft = Offset(leftEyeX - (currentEyeWidth / 2f), eyeY - (currentEyeHeight / 2f)),
                        size = Size(currentEyeWidth, currentEyeHeight)
                    )
                    // Right Eye
                    drawOval(
                        color = eyeColor,
                        topLeft = Offset(rightEyeX - (currentEyeWidth / 2f), eyeY - (currentEyeHeight / 2f)),
                        size = Size(currentEyeWidth, currentEyeHeight)
                    )

                    // Cute eye reflection highlight
                    if (eyeScaleY.value > 0.5f) {
                        drawCircle(
                            color = Color.White,
                            center = Offset(leftEyeX + (eyeBaseRadius * 0.25f), eyeY - (eyeBaseRadius * 0.25f)),
                            radius = eyeBaseRadius * 0.32f
                        )
                        drawCircle(
                            color = Color.White,
                            center = Offset(rightEyeX + (eyeBaseRadius * 0.25f), eyeY - (eyeBaseRadius * 0.25f)),
                            radius = eyeBaseRadius * 0.32f
                        )
                    }
                }
            }

            // F. Animated Mouth / Audio Bar when Speaking or Happy
            if (state == AssistantMascotState.SPEAKING) {
                val mouthWidth = width * 0.12f * speakingPulse
                val mouthY = visorTopLeft.y + (visorHeight * 0.78f)
                drawLine(
                    color = Color.White,
                    start = Offset(center.x - (mouthWidth / 2f), mouthY),
                    end = Offset(center.x + (mouthWidth / 2f), mouthY),
                    strokeWidth = width * 0.022f,
                    cap = StrokeCap.Round
                )
            } else if (state == AssistantMascotState.HAPPY) {
                val mouthArcSize = Size(width * 0.08f, width * 0.05f)
                val mouthY = visorTopLeft.y + (visorHeight * 0.74f)
                drawArc(
                    color = Color.White,
                    startAngle = 0f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(center.x - (mouthArcSize.width / 2f), mouthY),
                    size = mouthArcSize,
                    style = Stroke(width = width * 0.02f, cap = StrokeCap.Round)
                )
            }
        }
    }
}

