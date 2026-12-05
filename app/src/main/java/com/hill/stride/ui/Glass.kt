package com.hill.stride.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin

/** Frosted glass surface: translucent fill, soft top highlight and a light hairline border. */
fun Modifier.glass(
    shape: Shape = RoundedCornerShape(24.dp),
    tint: Color = Color.White,
    fillAlpha: Float = 0.08f,
    borderWidth: Dp = 1.dp,
): Modifier = this
    .clip(shape)
    .background(
        Brush.verticalGradient(
            listOf(tint.copy(alpha = fillAlpha * 1.8f), tint.copy(alpha = fillAlpha * 0.6f))
        )
    )
    .border(
        borderWidth,
        Brush.linearGradient(
            listOf(Color.White.copy(alpha = 0.32f), Color.White.copy(alpha = 0.04f), Color.White.copy(alpha = 0.14f)),
        ),
        shape,
    )

/** Darker glass for panels that sit on top of the map, so text stays readable. */
fun Modifier.darkGlass(shape: Shape = RoundedCornerShape(28.dp)): Modifier = this
    .clip(shape)
    .background(
        Brush.verticalGradient(listOf(Color(0xE6161B27), Color(0xF00B0E16)))
    )
    .border(
        1.dp,
        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0.04f))),
        shape,
    )

/** Springy shrink while pressed, used on every tappable glass element. */
fun Modifier.pressable(onClick: () -> Unit, enabled: Boolean = true): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.95f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "press",
    )
    this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(interactionSource = source, indication = null, enabled = enabled, onClick = onClick)
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    shape: Shape = RoundedCornerShape(24.dp),
    padding: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val base = if (onClick != null) modifier.pressable(onClick) else modifier
    Column(base.glass(shape).padding(padding), content = content)
}

/**
 * Deep background with slowly drifting colour glows. Everything sits on top of
 * this, so the translucent cards pick up the colours and read as frosted glass.
 */
@Composable
fun GlassBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val t = rememberInfiniteTransition(label = "bg")
    val phase by t.animateFloat(
        0f, (2 * Math.PI).toFloat(),
        infiniteRepeatable(tween(28_000, easing = LinearEasing)),
        label = "phase",
    )
    Box(modifier.fillMaxSize().background(Ink)) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            fun glow(color: Color, cx: Float, cy: Float, r: Float) {
                drawCircle(
                    Brush.radialGradient(listOf(color, Color.Transparent), center = Offset(cx, cy), radius = r),
                    radius = r,
                    center = Offset(cx, cy),
                )
            }
            glow(Brand.copy(alpha = 0.45f), w * (0.15f + 0.12f * cos(phase)), h * (0.12f + 0.06f * sin(phase)), w * 0.9f)
            glow(Violet.copy(alpha = 0.40f), w * (0.95f + 0.10f * sin(phase)), h * (0.45f + 0.08f * cos(phase)), w * 0.95f)
            glow(Cyan.copy(alpha = 0.22f), w * (0.25f + 0.15f * sin(phase + 1f)), h * (0.92f + 0.05f * cos(phase)), w * 0.85f)
            glow(BrandPink.copy(alpha = 0.18f), w * (0.6f + 0.1f * cos(phase + 2f)), h * (0.7f + 0.06f * sin(phase + 2f)), w * 0.6f)
        }
        content()
    }
}

/** Text whose characters roll vertically when they change, like an odometer. */
@Composable
fun RollingText(text: String, style: TextStyle, modifier: Modifier = Modifier) {
    Row(modifier) {
        // Key by position from the right so digits keep their slot as the string grows.
        text.forEachIndexed { index, ch ->
            androidx.compose.runtime.key(text.length - index) {
                AnimatedContent(
                    targetState = ch,
                    transitionSpec = {
                        (slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(200)))
                            .togetherWith(slideOutVertically(tween(260, easing = FastOutSlowInEasing)) { -it } + fadeOut(tween(160)))
                    },
                    label = "digit",
                ) { c -> Text(c.toString(), style = style) }
            }
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        modifier = modifier.padding(start = 4.dp, bottom = 10.dp),
        style = TextStyle(color = TextSecondary, fontSize = 12.sp, letterSpacing = 1.6.sp),
    )
}

@Composable
fun Pill(text: String, modifier: Modifier = Modifier, dot: Color? = null) {
    Row(
        modifier.glass(RoundedCornerShape(50), fillAlpha = 0.10f).padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dot != null) {
            val t = rememberInfiniteTransition(label = "dot")
            val a by t.animateFloat(0.35f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "a")
            Box(Modifier.padding(end = 7.dp).graphicsLayer { alpha = a }.clip(RoundedCornerShape(50)).background(dot).padding(4.dp))
        }
        Text(text, style = TextStyle(color = TextPrimary, fontSize = 13.sp))
    }
}
