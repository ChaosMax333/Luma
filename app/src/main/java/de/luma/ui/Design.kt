package de.luma.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import de.luma.domain.Appearance

val Navy = Color(0xFF142D42)
val Sun = Color(0xFFFFCF68)
val Mint = Color(0xFFB8F4D8)
val Sea = Color(0xFF006958)
val colors @Composable get() = MaterialTheme.colorScheme
val type @Composable get() = MaterialTheme.typography
val round = RoundedCornerShape(24.dp)

@Composable
fun LumaTheme(mode: Appearance, content: @Composable () -> Unit) {
    val dark = when (mode) {
        Appearance.SYSTEM -> isSystemInDarkTheme()
        Appearance.LIGHT -> false
        Appearance.DARK -> true
    }
    val palette = if (dark) darkColorScheme(
        primary = Mint, onPrimary = Navy, primaryContainer = Color(0xFF12483F), onPrimaryContainer = Mint,
        background = Color(0xFF0F1D27), surface = Color(0xFF1A2C38), surfaceVariant = Color(0xFF293F49),
        onBackground = Color(0xFFF4F6F5), onSurface = Color(0xFFF4F6F5), onSurfaceVariant = Color(0xFFC1D2D3),
        secondaryContainer = Color(0xFF594420), onSecondaryContainer = Sun, outlineVariant = Color(0xFF405562)
    ) else lightColorScheme(
        primary = Sea, onPrimary = Color.White, primaryContainer = Color(0xFFD8F6E9), onPrimaryContainer = Color(0xFF005342),
        background = Color(0xFFF6F8F5), surface = Color.White, surfaceVariant = Color(0xFFE9EFEC),
        onBackground = Navy, onSurface = Navy, onSurfaceVariant = Color(0xFF506470),
        secondaryContainer = Color(0xFFFFEDC1), onSecondaryContainer = Color(0xFF694500),
        outlineVariant = Color(0xFFDCE6E2)
    )
    val view = LocalView.current
    val window = (view.context as? android.app.Activity)?.window
    SideEffect {
        if (window != null) {
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    MaterialTheme(colorScheme = palette, content = content)
}

@Composable
fun PageColumn(scroll: ScrollState = rememberScrollState(), content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp), content = content)
}

@Composable
fun Title(title: String, back: (() -> Unit)? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (back != null) IconButton(onClick = back) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zurück")
        }
        Text(title, style = type.headlineMedium, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.7).sp)
    }
}

@Composable
fun Panel(modifier: Modifier = Modifier, color: Color = colors.surface, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxWidth(), shape = round, color = color) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
fun Label(text: String, color: Color = colors.primary) {
    Text(text.uppercase(), style = type.labelMedium, color = color, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
}

@Composable
fun Heading(text: String) = Text(text, style = type.titleLarge, fontWeight = FontWeight.Bold)

@Composable
fun Hint(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = type.bodyMedium, color = colors.onSurfaceVariant)
}

@Composable
fun Action(text: String, enabled: Boolean = true, click: () -> Unit) {
    Button(onClick = click, enabled = enabled, shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
        Text(text, style = type.titleMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun Meter(fraction: Float, color: Color = colors.primary, track: Color = colors.surfaceVariant, motion: Boolean = true) {
    val animated by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(450), label = "Fortschritt")
    LinearProgressIndicator(progress = { if (motion) animated else fraction.coerceIn(0f, 1f) }, color = color, trackColor = track,
        modifier = Modifier.fillMaxWidth().height(9.dp).clip(round), gapSize = 0.dp, drawStopIndicator = {})
}

@Composable
fun Choice(text: String, active: Boolean, modifier: Modifier = Modifier, enabled: Boolean = true, click: () -> Unit) {
    Surface(onClick = click, enabled = enabled, modifier = modifier.heightIn(min = 54.dp),
        shape = RoundedCornerShape(16.dp),
        color = if (active) colors.primaryContainer else colors.surface,
        border = BorderStroke(if (active) 2.dp else 1.dp, if (active) colors.primary else colors.outlineVariant)) {
        Box(Modifier.padding(12.dp), contentAlignment = Alignment.Center) {
            Text(text, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Layered landscape drawn in normalized coordinates, with a folded paper glider. */
@Composable
fun Landscape(height: Dp = 184.dp) {
    val transition = rememberInfiniteTransition(label = "Flug")
    val drift by transition.animateFloat(-5f, 5f,
        infiniteRepeatable(tween(2700, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "Gleiten")
    Canvas(Modifier.fillMaxWidth().height(height).clip(round)) {
        val w = size.width
        val h = size.height
        drawRect(Brush.verticalGradient(listOf(Color(0xFF94E3D8), Color(0xFFFFE9AE))))
        drawCircle(Sun, h * 0.31f, Offset(w * .72f, h * .53f))
        fun hills(color: Long, a: Float, b: Float, c: Float, d: Float) {
            drawPath(Path().apply {
                moveTo(0f, h * a)
                cubicTo(w * .32f, h * b, w * .68f, h * c, w, h * d)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }, Color(color))
        }
        hills(0xFF5EBDA4, .45f, .29f, 1.14f, .58f)
        hills(0xFF248877, .92f, .88f, .36f, .55f)
        hills(0xFF14555A, .66f, .58f, 1.12f, .78f)
        val unit = minOf(w / 350f, h / 180f)
        translate(w * .46f, h * .37f + drift * unit) {
            scale(unit, unit, Offset.Zero) {
                val trail = Path().apply {
                    moveTo(-200f, 9f)
                    cubicTo(-88f, 99f, -63f, -53f, -114f, 6f)
                    cubicTo(-139f, 48f, -77f, 47f, -32f, 17f)
                }
                drawPath(trail, Color.White, style = Stroke(2.5f, cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 8f))))
                fun triangle(color: Color, x: Float, y: Float, x2: Float, y2: Float) {
                    drawPath(Path().apply { moveTo(48f, -32f); lineTo(x, y); lineTo(x2, y2); close() }, color)
                }
                triangle(Navy, -21f, 6f, -18f, 32f)
                triangle(Color(0xFF589CBE), -18f, 32f, 1f, 11f)
                triangle(Color.White, -52f, -5f, -21f, 8f)
                triangle(Color.White, -10f, 12f, 17f, 36f)
            }
        }
    }
}
