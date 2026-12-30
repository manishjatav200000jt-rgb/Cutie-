package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.SentimentVeryDissatisfied
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.CutieMood
import com.example.ui.theme.CardNavy
import com.example.ui.theme.CyberViolet
import com.example.ui.theme.DeepSpace
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPink
import com.example.ui.theme.SafeMint
import com.example.ui.theme.TearBlue
import com.example.ui.theme.VoidNavy

fun moodColor(mood: CutieMood): Color = when (mood) {
    CutieMood.HAPPY -> NeonCyan
    CutieMood.CARING -> NeonPink
    CutieMood.EXCITED -> GoldAccent
    CutieMood.SAD -> CyberViolet
    CutieMood.CRYING -> TearBlue
    CutieMood.PROTECTIVE -> SafeMint
    CutieMood.STUDY -> NeonCyan
}

@Composable
fun CutieCosmicBackground(
    mood: CutieMood = CutieMood.CARING,
    content: @Composable () -> Unit
) {
    val glowColor by animateColorAsState(
        targetValue = moodColor(mood).copy(alpha = 0.22f),
        animationSpec = tween(700),
        label = "bgGlow"
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidNavy)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glowColor, Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.12f),
                        radius = size.maxDimension * 0.55f
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(CyberViolet.copy(alpha = 0.18f), Color.Transparent),
                        center = Offset(size.width * 0.15f, size.height * 0.88f),
                        radius = size.maxDimension * 0.52f
                    )
                )
            }
    ) {
        content()
    }
}

@Composable
fun CutieGlassCard(
    modifier: Modifier = Modifier,
    borderColor: Color = NeonCyan.copy(alpha = 0.30f),
    cornerRadius: Dp = 20.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(
                Brush.linearGradient(
                    listOf(
                        CardNavy.copy(alpha = 0.88f),
                        DeepSpace.copy(alpha = 0.92f)
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(borderColor, CyberViolet.copy(alpha = 0.28f))
                ),
                shape = RoundedCornerShape(cornerRadius)
            )
            .padding(16.dp),
        content = content
    )
}

@Composable
fun CutieAvatar(
    mood: CutieMood,
    size: Dp = 52.dp,
    isActive: Boolean = false,
    modifier: Modifier = Modifier
) {
    val ringColor by animateColorAsState(moodColor(mood), label = "avatarRing")
    val infinite = rememberInfiniteTransition(label = "pulse")
    val pulseAlpha by infinite.animateFloat(
        initialValue = if (isActive) 0.55f else 0.75f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulseAlpha"
    )
    val isSadOrCrying = mood == CutieMood.SAD || mood == CutieMood.CRYING
    val resId = if (isSadOrCrying) R.drawable.img_cutie_sad else R.drawable.img_cutie_avatar
    val previewPainter = if (LocalInspectionMode.current) painterResource(resId) else null

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        AsyncImage(
            model = resId,
            contentDescription = "Cutie AI Avatar (${mood.label})",
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .border(
                    width = if (isActive) 2.5.dp else 1.8.dp,
                    brush = Brush.sweepGradient(
                        listOf(
                            ringColor.copy(alpha = pulseAlpha),
                            CyberViolet.copy(alpha = pulseAlpha),
                            NeonPink.copy(alpha = pulseAlpha),
                            ringColor.copy(alpha = pulseAlpha)
                        )
                    ),
                    shape = CircleShape
                )
        )
    }
}

@Composable
fun CutieMoodPill(mood: CutieMood, modifier: Modifier = Modifier) {
    val color = moodColor(mood)
    val icon = when (mood) {
        CutieMood.CRYING -> Icons.Default.WaterDrop
        CutieMood.SAD -> Icons.Default.SentimentVeryDissatisfied
        CutieMood.PROTECTIVE -> Icons.Default.Shield
        CutieMood.STUDY -> Icons.Default.MenuBook
        CutieMood.HAPPY, CutieMood.EXCITED -> Icons.Default.AutoAwesome
        CutieMood.CARING -> Icons.Default.Favorite
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.16f))
            .border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
        Text(
            text = "${mood.label} • ${mood.hindiLabel}",
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun GradientTitleText(
    text: String,
    style: TextStyle,
    colors: List<Color> = listOf(NeonCyan, CyberViolet, NeonPink),
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        style = style.copy(brush = Brush.linearGradient(colors)),
        modifier = modifier
    )
}

@Composable
fun VoiceWaveformBars(
    active: Boolean,
    accent: Color = NeonCyan,
    barCount: Int = 7,
    maxHeight: Dp = 26.dp,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "wave")
    Row(
        modifier = modifier.height(maxHeight),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(barCount) { idx ->
            val phase by infinite.animateFloat(
                initialValue = 0.25f,
                targetValue = if (active) (0.65f + (idx % 3) * 0.17f).coerceAtMost(1f) else 0.22f,
                animationSpec = infiniteRepeatable(
                    animation = tween(380 + idx * 75, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "bar$idx"
            )
            val h = if (active) maxHeight * phase else 5.dp
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(h)
                    .clip(RoundedCornerShape(50))
                    .background(
                        Brush.verticalGradient(listOf(accent, NeonPink))
                    )
            )
        }
    }
}
