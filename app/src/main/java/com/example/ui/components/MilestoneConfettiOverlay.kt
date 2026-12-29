package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.CelebrationEvent
import com.example.ui.theme.StatusAmberText
import com.example.ui.theme.StatusPurpleText
import com.example.ui.theme.TidyCardWhite
import com.example.ui.theme.TidyCobalt
import com.example.ui.theme.TidyEmerald
import com.example.ui.theme.TidyBonusGold
import com.example.ui.theme.TidyTextPrimary
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import androidx.compose.foundation.shape.CircleShape

private data class ConfettiParticle(
    val startXFraction: Float,
    val startYFraction: Float,
    val vx: Float,
    val vy: Float,
    val gravity: Float,
    val sizeDp: Float,
    val spinDeg: Float,
    val colorIndex: Int,
    val isCircle: Boolean
)

/**
 * Lightweight milestone confetti burst + celebratory toast banner for Payday, Goal Hit,
 * Gift Logging, and Evening Bulk Sign-Off. Respects system reduced-motion settings cleanly.
 */
@Composable
fun MilestoneConfettiOverlay(
    event: CelebrationEvent?,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (event == null) return

    val reducedMotion = rememberReducedMotion()
    val progress = remember(event.id) { Animatable(0f) }

    val particles = remember(event.id) {
        val rng = Random(event.id)
        List(52) {
            ConfettiParticle(
                startXFraction = 0.15f + rng.nextFloat() * 0.70f,
                startYFraction = 0.08f + rng.nextFloat() * 0.16f,
                vx = (rng.nextFloat() - 0.5f) * 2.2f,
                vy = -0.6f - rng.nextFloat() * 0.8f,
                gravity = 1.9f + rng.nextFloat() * 1.1f,
                sizeDp = 6f + rng.nextFloat() * 6f,
                spinDeg = (rng.nextFloat() - 0.5f) * 540f,
                colorIndex = rng.nextInt(5),
                isCircle = rng.nextBoolean()
            )
        }
    }

    val palette = if (event.isGold) {
        listOf(TidyBonusGold, StatusAmberText, TidyCobalt, TidyEmerald, Color(0xFFF97316))
    } else {
        listOf(TidyCobalt, TidyEmerald, StatusAmberText, StatusPurpleText, Color(0xFFEC4899))
    }

    LaunchedEffect(event.id, reducedMotion) {
        if (reducedMotion) {
            delay(1800L)
        } else {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 2100, easing = LinearEasing)
            )
        }
        onFinished()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .semantics(mergeDescendants = false) {}
    ) {
        if (!reducedMotion) {
            val t = progress.value
            Canvas(modifier = Modifier.fillMaxSize()) {
                val alpha = when {
                    t < 0.75f -> 1f
                    else -> ((1f - t) / 0.25f).coerceIn(0f, 1f)
                }
                particles.forEach { p ->
                    val px = size.width * (p.startXFraction + p.vx * t * 0.35f)
                    val py = size.height * (p.startYFraction + p.vy * t * 0.25f + 0.5f * p.gravity * t * t * 0.65f)
                    if (py in -30f..(size.height + 30f)) {
                        val color = palette[p.colorIndex].copy(alpha = alpha)
                        val s = p.sizeDp.dp.toPx()
                        if (p.isCircle) {
                            drawCircle(
                                color = color,
                                radius = s * 0.5f,
                                center = Offset(px, py)
                            )
                        } else {
                            rotate(degrees = p.spinDeg * t, pivot = Offset(px, py)) {
                                drawRect(
                                    color = color,
                                    topLeft = Offset(px - s * 0.5f, py - s * 0.3f),
                                    size = Size(s, s * 0.6f)
                                )
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = true,
            enter = slideInVertically { -it } + fadeIn(tween(180)),
            exit = slideOutVertically { -it } + fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 12.dp, start = 20.dp, end = 20.dp)
        ) {
            val accent = if (event.isGold) StatusAmberText else TidyCobalt
            Surface(
                color = TidyCardWhite,
                shape = CircleShape,
                shadowElevation = 8.dp,
                border = BorderStroke(1.5.dp, accent.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = event.title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = TidyTextPrimary
                    )
                }
            }
        }
    }
}
