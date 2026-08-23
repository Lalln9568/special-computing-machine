package com.example.presentation.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.ripple.rememberRipple
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.live.ZoyaState
import kotlin.math.sin

@Composable
fun ZoyaOrb(
    state: ZoyaState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "orb_anim")

    // Slow breathing core scale (IDLE)
    val breathingScale by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathing"
    )

    // Pulsing Neon Aura Glow
    val glowIntensity by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = EaseInOutQuad),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow"
    )

    // Rotation angle for thinking double rings
    val rotationAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )

    // Sine wave offset for active waveforms (LISTENING/SPEAKING)
    val sineOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 2 * Math.PI.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sine"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(240.dp)
            .testTag("zoya_central_orb")
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2, size.height / 2)
            val baseRadius = size.width * 0.3f

            // 1. SELECT STYLISH COLORS ACCORDING TO STATE
            val (coreColors, auraColor, strokeColor) = when (state) {
                ZoyaState.IDLE -> Triple(
                    listOf(Color(0xFF00152B), Color(0xFF003C75)),
                    Color(0xFF00529C),
                    Color(0xFF00D2FF)
                )
                ZoyaState.LISTENING -> Triple(
                    listOf(Color(0xFF00223E), Color(0xFF005B94)),
                    Color(0xFF00A2E8),
                    Color(0xFF00F2FE)
                )
                ZoyaState.THINKING -> Triple(
                    listOf(Color(0xFF1D0933), Color(0xFF4C1185)),
                    Color(0xFF7A22E0),
                    Color(0xFFB026FF)
                )
                ZoyaState.SPEAKING -> Triple(
                    listOf(Color(0xFF330022), Color(0xFF7C0055)),
                    Color(0xFFBC0080),
                    Color(0xFFFF00D4)
                )
                ZoyaState.EXECUTING -> Triple(
                    listOf(Color(0xFF00261C), Color(0xFF00664B)),
                    Color(0xFF009971),
                    Color(0xFF00FFBD)
                )
                ZoyaState.ERROR -> Triple(
                    listOf(Color(0xFF2B0000), Color(0xFF6B0000)),
                    Color(0xFF990000),
                    Color(0xFFFF3B30)
                )
                ZoyaState.RECONNECTING -> Triple(
                    listOf(Color(0xFF211401), Color(0xFF5E3C00)),
                    Color(0xFF9E6500),
                    Color(0xFFFFAC1C)
                )
            }

            // 2. DRAW OUTER GLOW / AURA LAYER
            val auraRadius = baseRadius * 1.5f * (if (state == ZoyaState.IDLE) breathingScale else 1.05f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(auraColor.copy(alpha = 0.5f * glowIntensity), Color.Transparent),
                    center = center,
                    radius = auraRadius
                ),
                radius = auraRadius,
                center = center
            )

            // 3. DRAW INNER INTENSE SOLID ORB CORE
            val coreRadius = baseRadius * (if (state == ZoyaState.IDLE) breathingScale else 0.95f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = coreColors,
                    center = center,
                    radius = coreRadius
                ),
                radius = coreRadius,
                center = center
            )

            // 4. DRAW STATE-SPECIFIC HIGH-FIDELITY OVERLAYS
            when (state) {
                ZoyaState.THINKING, ZoyaState.RECONNECTING -> {
                    // Draw outer dual rotating dashes representing logic cycles
                    rotate(rotationAngle, center) {
                        drawCircle(
                            color = strokeColor.copy(alpha = 0.9f),
                            radius = coreRadius + 12.dp.toPx(),
                            center = center,
                            style = Stroke(
                                width = 3.dp.toPx(),
                                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(
                                    floatArrayOf(60f, 30f, 15f, 30f),
                                    phase = 0f
                                )
                            )
                        )
                    }
                    rotate(-rotationAngle * 1.5f, center) {
                        drawCircle(
                            color = strokeColor.copy(alpha = 0.5f),
                            radius = coreRadius + 24.dp.toPx(),
                            center = center,
                            style = Stroke(
                                width = 1.5.dp.toPx(),
                                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(
                                    floatArrayOf(40f, 40f),
                                    phase = 0f
                                )
                            )
                        )
                    }
                }
                ZoyaState.LISTENING, ZoyaState.SPEAKING -> {
                    // Draw sinusoidal waveforms cutting across the center of the orb
                    val pathWidth = coreRadius * 2.1f
                    val waveHeight = if (state == ZoyaState.SPEAKING) 32f else 18f
                    val pointsCount = 60
                    val startX = center.x - (pathWidth / 2)

                    val p1 = androidx.compose.ui.graphics.Path()
                    val p2 = androidx.compose.ui.graphics.Path()

                    for (i in 0..pointsCount) {
                        val fraction = i.toFloat() / pointsCount
                        val x = startX + (fraction * pathWidth)
                        
                        // Clip the sine wave to the circular boundary using an envelope
                        val envelope = sin(fraction * Math.PI.toFloat())
                        
                        // First sine wave
                        val angle1 = (fraction * 4 * Math.PI.toFloat()) + sineOffset
                        val y1 = center.y + (sin(angle1) * waveHeight * envelope)
                        
                        // Second sine wave out of phase
                        val angle2 = (fraction * 3 * Math.PI.toFloat()) - sineOffset
                        val y2 = center.y + (sin(angle2) * (waveHeight * 0.7f) * envelope)

                        if (i == 0) {
                            p1.moveTo(x, y1)
                            p2.moveTo(x, y2)
                        } else {
                            p1.lineTo(x, y1)
                            p2.lineTo(x, y2)
                        }
                    }

                    drawPath(
                        path = p1,
                        color = strokeColor,
                        style = Stroke(width = 3.5.dp.toPx())
                    )
                    drawPath(
                        path = p2,
                        color = strokeColor.copy(alpha = 0.5f),
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
                ZoyaState.EXECUTING -> {
                    // Draw rapid rings moving outward (Radar wave style)
                    val r1 = coreRadius + (sineOffset / (2 * Math.PI.toFloat()) * 30.dp.toPx())
                    drawCircle(
                        color = strokeColor.copy(alpha = 1f - (r1 - coreRadius) / 30.dp.toPx()),
                        radius = r1,
                        center = center,
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
                ZoyaState.ERROR -> {
                    // Rapid emergency flashing aura
                    val flashRadius = coreRadius + 16.dp.toPx() * (1f - glowIntensity)
                    drawCircle(
                        color = strokeColor.copy(alpha = 0.4f * glowIntensity),
                        radius = flashRadius,
                        center = center,
                        style = Stroke(width = 4.dp.toPx())
                    )
                }
                else -> {
                    // Draw clean solid ring for IDLE
                    drawCircle(
                        color = strokeColor.copy(alpha = 0.8f),
                        radius = coreRadius + 2.dp.toPx(),
                        center = center,
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                }
            }
        }
    }
}
