package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.FloatingReactionParticle
import com.example.data.model.LiveGiftEvent
import com.example.data.model.LiveReactionPalette
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

/**
 * Renders physics-inspired floating heart / emoji particles rising along the edge of the video.
 */
@Composable
fun LiveFloatingReactionsOverlay(
    particles: List<FloatingReactionParticle>,
    onParticleFinished: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .width(120.dp)
            .fillMaxHeight()
            .testTag("live_floating_reactions_overlay")
    ) {
        val density = LocalDensity.current
        val maxWidthPx = with(density) { maxWidth.toPx() }
        val maxHeightPx = with(density) { maxHeight.toPx() }

        particles.forEach { particle ->
            key(particle.id) {
                FloatingEmojiItem(
                    particle = particle,
                    maxWidthPx = maxWidthPx,
                    maxHeightPx = maxHeightPx,
                    onFinished = { onParticleFinished(particle.id) }
                )
            }
        }
    }
}

@Composable
private fun FloatingEmojiItem(
    particle: FloatingReactionParticle,
    maxWidthPx: Float,
    maxHeightPx: Float,
    onFinished: () -> Unit
) {
    val progress = remember(particle.id) { Animatable(0f) }

    LaunchedEffect(particle.id) {
        if (particle.delayMillis > 0) {
            delay(particle.delayMillis.toLong())
        }
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = particle.durationMillis,
                easing = LinearEasing
            )
        )
        onFinished()
    }

    val p = progress.value
    val travelPx = (maxHeightPx * 0.92f).coerceAtLeast(180f)
    val baseX = (maxWidthPx - 96f).coerceAtLeast(0f) * particle.horizontalBias
    val swayX = sin(p * 2.5 * PI).toFloat() * particle.driftAmplitude
    val yOffset = (maxHeightPx - 48f) - (p * travelPx)

    // Pop-in scale with slight overshoot, then gentle fade shrink near top.
    val computedScale = when {
        p < 0.14f -> 0.35f + (p / 0.14f) * 0.9f
        p < 0.24f -> 1.25f - ((p - 0.14f) / 0.10f) * 0.25f
        p > 0.78f -> 1f - ((p - 0.78f) / 0.22f) * 0.28f
        else -> 1f
    } * particle.scale

    val computedAlpha = when {
        p <= 0f -> 0f
        p < 0.10f -> (p / 0.10f).coerceIn(0f, 1f)
        p > 0.68f -> (1f - (p - 0.68f) / 0.32f).coerceIn(0f, 1f)
        else -> 1f
    }

    Text(
        text = particle.emoji,
        fontSize = 28.sp,
        modifier = Modifier.graphicsLayer {
            translationX = baseX + swayX
            translationY = yOffset
            scaleX = computedScale
            scaleY = computedScale
            rotationZ = sin(p * 2.0 * PI).toFloat() * particle.rotationDegrees
            alpha = computedAlpha
        }
    )
}

@Composable
fun LiveReactionPickerBar(
    onEmojiSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = Color.Black.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
        modifier = modifier.testTag("live_reaction_picker_bar")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            LiveReactionPalette.quickEmojis.forEach { emoji ->
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { onEmojiSelected(emoji) }
                        .testTag("live_quick_emoji_$emoji")
                ) {
                    Text(
                        text = emoji,
                        fontSize = 22.sp
                    )
                }
            }
        }
    }
}

@Composable
fun LiveGiftBannerToast(
    giftEvent: LiveGiftEvent?,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = giftEvent != null,
        enter = slideInHorizontally(
            initialOffsetX = { -it },
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioMediumBouncy)
        ) + fadeIn(tween(180)),
        exit = slideOutHorizontally(targetOffsetX = { -it }) + fadeOut(tween(220)),
        modifier = modifier
    ) {
        val event = giftEvent ?: return@AnimatedVisibility
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color.Transparent,
            border = BorderStroke(1.dp, Color(0xFFFFC107).copy(alpha = 0.55f)),
            modifier = Modifier
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xFF3E1F47).copy(alpha = 0.90f),
                            Color(0xFF6A1B4D).copy(alpha = 0.88f),
                            Color(0xFF8C2D19).copy(alpha = 0.86f)
                        )
                    )
                )
                .testTag("live_gift_banner")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 8.dp, end = 14.dp, top = 8.dp, bottom = 8.dp)
            ) {
                if (event.senderAvatarUrl.isNotBlank()) {
                    AsyncImage(
                        model = event.senderAvatarUrl,
                        contentDescription = event.senderUsername,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                    )
                } else {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .background(Color.White.copy(alpha = 0.16f), CircleShape)
                    ) {
                        Text(
                            text = event.senderUsername.take(1).uppercase(),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "@${event.senderUsername}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (event.isDemoShoutout) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color.White.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    text = stringResource(R.string.live_gift_demo_tag),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    color = Color(0xFFFFE082),
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = stringResource(R.string.live_gift_banner_fmt, event.quantity, event.giftName),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.90f),
                        maxLines = 1
                    )
                    if (event.message.isNotBlank()) {
                        Text(
                            text = "\"${event.message}\"",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFFFECB3),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = event.giftEmoji,
                    fontSize = 30.sp
                )
                if (event.comboCount >= 2) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFFFC107),
                        modifier = Modifier.testTag("live_gift_combo_badge")
                    ) {
                        Text(
                            text = stringResource(R.string.live_gift_combo_fmt, event.comboCount),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 11.sp
                            ),
                            color = Color(0xFF211200),
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }
    }
}
