package com.cafesmart.app.ui.screens

import android.animation.ValueAnimator
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cafesmart.app.R
import com.cafesmart.app.data.session.DestinoInicial
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val Poppins = FontFamily(
    Font(R.font.poppins_regular),
    Font(R.font.poppins_bold, FontWeight.Bold),
)
private val Cyan = Color(0xFF00E5FF)

/** Resuelve la sesión mientras se presenta Splash y entrega el destino cuando ambos terminan. */
@Composable
internal fun SplashRoute(
    resolverDestino: () -> DestinoInicial,
    onDestino: (DestinoInicial) -> Unit,
    motion: Boolean? = null,
) {
    var destino by remember { mutableStateOf<DestinoInicial?>(null) }
    var presentacionCompleta by remember { mutableStateOf(false) }
    val navegar by rememberUpdatedState(onDestino)

    LaunchedEffect(Unit) { destino = resolverDestino() }
    LaunchedEffect(destino, presentacionCompleta) {
        if (presentacionCompleta) destino?.let(navegar)
    }
    SplashScreen(
        onSplashFinished = { presentacionCompleta = true },
        motion = motion,
    )
}

@Composable
fun SplashScreen(onSplashFinished: () -> Unit = {},
                 motion: Boolean? = null) {
    val motionEnabled = motion ?: startupMotionEnabled()
    val latestFinish by rememberUpdatedState(onSplashFinished)
    val progress = remember { Animatable(if (motionEnabled) 0f else 1f) }
    var showCopy by remember { mutableStateOf(!motionEnabled) }
    LaunchedEffect(motion) {
        if (motionEnabled) {
            coroutineScope {
                launch { progress.animateTo(1f, tween(1400)) }
                showCopy = true
            }
        }
        latestFinish()
    }
    StartupArtwork(
        title = "Café Smart",
        subtitle = "Compra, almacena y vende con claridad",
        motion = motionEnabled,
        showCopy = showCopy,
        logoAlpha = { progress.value },
        gathering = if (motionEnabled) {{ progress.value * 1400f }} else null,
    )
}

@Composable
internal fun startupMotionEnabled(): Boolean {
    val context = LocalContext.current
    return if (Build.VERSION.SDK_INT >= 26) ValueAnimator.areAnimatorsEnabled()
    else Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
}

@Composable
internal fun StartupArtwork(
    title: String,
    subtitle: String,
    motion: Boolean,
    showCopy: Boolean = true,
    logoAlpha: () -> Float = { 1f },
    indicator: (@Composable () -> Unit)? = null,
    gathering: (() -> Float)? = null,
) {
    val loading = indicator != null
    val flow = if (motion) rememberInfiniteTransition(label = "arranque") else null
    val float = flow.phase(4000, "levitación")
    val waves = flow.phase(6000, "ondas")
    val outer = flow.phase(if (loading) 9000 else 8000, "anillo exterior")
    val inner = flow.phase(5000, "anillo interior")
    val circuit = if (loading) flow.phase(3600, "circuitos") else null
    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF03143B))) {
        Canvas(Modifier.matchParentSize()) {
            val origin = Offset(center.x, size.height * .40f)
            val radius = size.minDimension * .70f
            drawRect(Brush.radialGradient(
                listOf(Color(0xFF08265F), Color(0xFF03143B)), origin, radius,
            ))
            for (index in 0 until if (loading) 3 else 4) {
                val phase = ((waves?.value ?: .24f) + index.toFloat() / (if (loading) 3 else 4)) % 1f
                drawCircle(
                    Color(0xFF008CFF).copy(alpha = .32f * (1f - phase)),
                    size.minDimension * (.12f + .84f * phase), origin, style = Stroke(.8.dp.toPx()),
                )
            }
        }

        val viewportHeight = maxHeight
        val compact = viewportHeight < 620.dp
        val artworkSize = (minOf(maxWidth, viewportHeight) * if (compact) .65f else .78f).coerceAtMost(316.dp)
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState())
                .heightIn(min = (viewportHeight - 64.dp).coerceAtLeast(0.dp))
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(artworkSize), contentAlignment = Alignment.Center) {
                Canvas(Modifier.matchParentSize()) {
                    val turn = outer?.value ?: 0f
                    val angle = 2 * PI * (float?.value ?: 0f)
                    val radius = size.minDimension * .46f
                    val pulse = ((sin(angle) + 1) / 2).toFloat()
                    drawCircle(
                        Brush.radialGradient(
                            listOf(Cyan.copy(alpha = .18f + pulse * .08f), Color.Transparent),
                            center, radius,
                        ),
                        radius = radius,
                    )
                    val ringCenter = center + Offset(0f, radius * .13f)
                    val ringColor = Color(0xFF006AC6)
                    drawCircle(ringColor.copy(alpha = .48f), radius * .93f, ringCenter, style = Stroke(.75.dp.toPx()))
                    drawCircle(ringColor.copy(alpha = .30f), radius * 1.74f, ringCenter, style = Stroke(1.dp.toPx()))
                    if (loading) {
                        val gridStep = size.width / 9f
                        for (index in 1..8) {
                            val position = index * gridStep
                            val line = ringColor.copy(alpha = .10f)
                            drawLine(line, Offset(position, 0f), Offset(position, size.height))
                            drawLine(line, Offset(0f, position), Offset(size.width, position))
                        }
                    }
                    val orbitCenter = center + Offset(0f, radius * if (loading) .54f else .88f)
                    repeat(2) { index ->
                        val width = radius * (1.76f - index * .34f)
                        val height = radius * if (loading) .35f else .23f
                        val offset = orbitCenter - Offset(width / 2, height / 2) +
                            Offset(index * radius * .15f, index * radius * .10f)
                        drawOval(Cyan.copy(alpha = .13f), offset, Size(width, height), style = Stroke(4.dp.toPx()))
                        drawOval(
                            Cyan.copy(alpha = .70f), offset, Size(width, height),
                            style = Stroke(
                                width = .8.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx()), ((if (index == 0) turn else -(inner?.value ?: 0f)) * 98f).dp.toPx()),
                            ),
                        )
                    }
                    repeat(if (loading) 18 else 8) { index ->
                        val orbit = radius * (.55f + (index % 5) * .10f)
                        val point = angle * (if (index % 2 == 0) 1 else -1) + index * 2.39996
                        val position = center + Offset(cos(point).toFloat() * orbit, sin(point).toFloat() * orbit)
                        val dot = if (index % 4 == 0) 3.dp.toPx() else 1.5.dp.toPx()
                        drawCircle(
                            Brush.radialGradient(listOf(Cyan.copy(alpha = .46f), Color.Transparent), position, dot * 4),
                            dot * 4, position,
                        )
                        drawCircle(Cyan.copy(alpha = .65f + (index % 3) * .16f), dot, position)
                    }
                    gathering?.let { time ->
                        repeat(36) { index ->
                            val t = ((time() - (index % 9) * 12) / 1300f).coerceIn(0f, 1f)
                            val opacity = minOf(t / .3f, 1f - t)
                            val theta = index * (2 * PI / 36)
                            val distance = radius * (1.05f + (index % 5) * .14f) * (1f - t * t)
                            val point = center + Offset(cos(theta).toFloat() * distance, sin(theta).toFloat() * distance)
                            drawCircle(Cyan.copy(alpha = opacity * .40f), 5.dp.toPx() * (1f - t), point)
                            drawCircle(Cyan.copy(alpha = opacity), 2.8.dp.toPx() * (1f - t), point)
                        }
                    }
                }
                val bean = painterResource(R.drawable.arranque_grano_tecnologico)
                Box(Modifier.size(artworkSize * if (loading) .64f else .75f).graphicsLayer {
                    val offset = float?.value ?: 0f
                    translationY = (-18f - (1f - cos(2 * PI * offset).toFloat()) * 6f).dp.toPx()
                    val reveal = logoAlpha()
                    alpha = reveal
                    scaleX = .8f + .2f * reveal
                    scaleY = scaleX
                }) {
                    Image(bean, contentDescription = null, modifier = Modifier.matchParentSize())
                    if (circuit != null) {
                        repeat(3) { band ->
                            Image(bean, contentDescription = null, modifier = Modifier.matchParentSize()
                                .graphicsLayer {
                                    val t = (circuit.value + 1f - band * (700f / 3600f)) % 1f
                                    alpha = (.42f - kotlin.math.abs(t - .40f) * 3f).coerceAtLeast(0f)
                                    compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen
                                    blendMode = androidx.compose.ui.graphics.BlendMode.Screen
                                }
                                .drawWithContent {
                                    clipRect(top = size.height * band / 3f, bottom = size.height * (band + 1) / 3f) {
                                        this@drawWithContent.drawContent()
                                    }
                                })
                        }
                    }
                }
            }
            Spacer(Modifier.height(if (loading) 4.dp else 14.dp))
            AnimatedVisibility(visible = showCopy, enter = fadeIn(tween(if (motion) 1200 else 0))) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(title, color = Color.White, fontFamily = Poppins, fontWeight = FontWeight.Bold,
                        fontSize = if (loading) 24.sp else 36.sp, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(8.dp))
                    Text(subtitle, color = Cyan, fontFamily = Poppins,
                        fontSize = 14.sp, textAlign = TextAlign.Center)
                }
            }
            if (indicator != null) {
                Spacer(Modifier.height(28.dp))
                indicator()
            }
        }
    }
}

@Composable
private fun androidx.compose.animation.core.InfiniteTransition?.phase(duration: Int, label: String) =
    this?.animateFloat(0f, 1f, infiniteRepeatable(tween(duration, easing = LinearEasing)), label = label)

@Preview(name = "320 dp", widthDp = 320, heightDp = 580)
@Preview(name = "360 × 800", widthDp = 360, heightDp = 800)
@Preview(name = "390 × 844", widthDp = 390, heightDp = 844)
@Preview(name = "430 dp", widthDp = 430, heightDp = 920)
@Preview(name = "Fuente 130 %, sin movimiento", widthDp = 320, heightDp = 580, fontScale = 1.3f)
internal annotation class StartupPreviews

@StartupPreviews
@Composable
private fun SplashPreview() {
    StartupArtwork("Café Smart", "Compra, almacena y vende con claridad", motion = false)
}
