package id.alfiansyah.bingoal.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import id.alfiansyah.bingoal.Mission
import kotlinx.coroutines.delay
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

private val scrim get() = Colors.page.tint(0xEE)

/** "Game starting in 5… GO!" over the lobby. */
@Composable
fun Countdown(n: Int) {
    Box(Modifier.fillMaxSize().background(scrim).tap {}, contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("GAME STARTING IN", color = Colors.muted, fontSize = 14.sp, letterSpacing = 0.1.em)
            Spacer(Modifier.height(8.dp))
            if (n > 0) {
                Text(
                    "$n",
                    style = TextStyle(
                        color = Colors.primary,
                        fontSize = 128.sp,
                        fontWeight = FontWeight.ExtraBold,
                        shadow = Shadow(Colors.primary.tint(0x80), Offset.Zero, 60f),
                    ),
                )
            } else {
                Pop { Text("🚀 GO!", fontSize = 48.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

/** The prototype's "Mission Done!" screen, shown briefly before returning to the board. */
@Composable
fun MissionDone(mission: Mission) {
    Box(Modifier.fillMaxSize().background(Colors.page).tap {}, contentAlignment = Alignment.Center) {
        Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(112.dp).glow(Colors.green.tint(0x40), 40.dp, CircleShape).clip(CircleShape)
                    .background(Colors.green.tint(0x20)).border(3.dp, Colors.green, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Text("✓", color = Colors.green, fontSize = 56.sp, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(24.dp))
            Text("Mission Done!", fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
            Hint("${mission.title} completed", Modifier.padding(top = 8.dp, bottom = 24.dp), align = TextAlign.Center)
            Column(
                Modifier.clip(RoundedCornerShape(16.dp)).background(Colors.amber.tint(0x20)).border(1.dp, Colors.amber.tint(0x40), RoundedCornerShape(16.dp))
                    .padding(horizontal = 32.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("+${mission.points}", color = Colors.amber, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
                Hint("points earned", size = 12.sp)
            }
            Hint("Returning to board…", Modifier.padding(top = 24.dp), color = Colors.dim, size = 12.sp)
        }
    }
}

/** Scales in with the prototype's springy `bingo-pop`. */
@Composable
private fun Pop(content: @Composable () -> Unit) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(700, easing = CubicBezierEasing(0.17f, 0.67f, 0.36f, 1.4f))) }
    val scale = remember { Animatable(0.2f) }
    val turn = remember { Animatable(-12f) }
    LaunchedEffect(Unit) {
        scale.animateTo(1f, keyframes {
            durationMillis = 700
            0.2f at 0
            1.18f at 420
            0.95f at 560
        })
    }
    LaunchedEffect(Unit) {
        turn.animateTo(0f, keyframes {
            durationMillis = 700
            -12f at 0
            4f at 420
            -2f at 560
        })
    }
    Box(
        Modifier.graphicsLayer {
            alpha = (progress.value * 1.6f).coerceAtMost(1f)
            scaleX = scale.value
            scaleY = scale.value
            rotationZ = turn.value
        },
    ) { content() }
}

private class Confetti(val x: Float, val delay: Float, val duration: Float, val size: Float, val color: Color, val char: String)

private val confettiColors = listOf(Colors.primary, Colors.amber, Colors.red, Colors.green, Colors.violet, Color(0xFF38BDF8), Color.White)
private val confettiChars = listOf("★", "✦", "◆", "●", "▲", "♦", "✿")

/** "You got BINGO" with falling confetti; dismissed by a tap or after a few seconds. */
@Composable
fun BingoCelebration(lines: Int, lineBonus: Int, onDismiss: () -> Unit) {
    LaunchedEffect(Unit) {
        delay(4_500.milliseconds)
        onDismiss()
    }
    val pieces = remember {
        List(60) { i ->
            Confetti(Random.nextFloat(), Random.nextFloat() * 1.8f, 2.5f + Random.nextFloat() * 2.5f, 5f + Random.nextFloat() * 10f, confettiColors[i % 7], confettiChars[i % 7])
        }
    }
    var seconds by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameMillis { it }
        while (true) withFrameMillis { seconds = (it - start) / 1000f }
    }
    val glow by rememberInfiniteTransition().animateFloat(0f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse))
    val measurer = rememberTextMeasurer()

    BackHandler(onBack = onDismiss)
    Box(Modifier.fillMaxSize().background(scrim).tap(onClick = onDismiss), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            pieces.forEachIndexed { i, p ->
                val falling = i % 3 != 0 // a third rise from the bottom, like the prototype's particles
                val t = ((seconds - p.delay * if (falling) 1f else 0.5f) / (p.duration * if (falling) 1f else 0.8f)).coerceIn(0f, 1f)
                if (t <= 0f || t >= 1f) return@forEachIndexed
                val x = (if (falling) p.x else (p.x + 0.3f) % 1f) * size.width
                val y = if (falling) -60f + t * (size.height * 1.1f + 60f) else size.height * 0.9f - t * 280.dp.toPx()
                val turn = t * if (falling) 720f else 540f
                val shrink = if (falling) 1f - 0.6f * t else 1f - t
                val style = TextStyle(color = p.color.copy(alpha = 1f - t), fontSize = (p.size * if (falling) 1f else 0.8f).sp, fontWeight = FontWeight.Bold)
                rotate(turn, Offset(x, y)) {
                    scale(shrink, Offset(x, y)) { drawText(measurer, p.char, Offset(x, y), style) }
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("YOU GOT", color = Colors.text.copy(alpha = 0.6f), fontSize = 14.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.3.em)
            Pop {
                Text(
                    "BINGO",
                    style = TextStyle(
                        brush = Brush.linearGradient(listOf(Colors.amber, Colors.orange, Colors.amber)),
                        fontSize = 88.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.02).em,
                        shadow = Shadow(if (glow < 0.5f) Colors.amber else Colors.primary, Offset.Zero, 40f + 60f * glow),
                    ),
                )
            }
            if (lines > 1) {
                Text(
                    "×$lines lines complete!",
                    Modifier.clip(CircleShape).background(Colors.primary.tint(0x20)).border(1.dp, Colors.primary.tint(0x40), CircleShape)
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    color = Colors.primary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("+${lineBonus * lines} bonus pts", color = Colors.amber, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
                Hint("awarded")
            }
            Text("Tap anywhere to continue", color = Colors.text.copy(alpha = 0.5f), fontSize = 12.sp)
        }
    }
}

/** Shown to a player when the Room Master ends the game. */
@Composable
fun PlayerRoomClosed(score: Int, waiting: Int, onHome: () -> Unit, onStandings: () -> Unit) {
    Box(Modifier.fillMaxSize().background(scrim).tap {}.padding(24.dp), contentAlignment = Alignment.Center) {
        Column(Modifier.widthIn(max = 360.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("🔒", fontSize = 48.sp)
            Spacer(Modifier.height(16.dp))
            Title("Room Closed")
            Hint("The room master has closed this room.", Modifier.padding(top = 8.dp, bottom = 24.dp), align = TextAlign.Center)
            Text("Your final score", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text("$score pts", color = Colors.amber, fontSize = 36.sp, fontWeight = FontWeight.ExtraBold)
            if (waiting > 0) {
                Hint(
                    "$waiting ${if (waiting == 1) "result is" else "results are"} still syncing; what you finished before the end counts.",
                    Modifier.padding(top = 8.dp),
                    color = Colors.dim,
                    size = 12.sp,
                    align = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(24.dp))
            PrimaryButton("Back to Home", onClick = onHome)
            Text("See final standings", Modifier.padding(top = 16.dp).tap(onClick = onStandings), color = Colors.primary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** A yes/no question before something that can't be undone. */
@Composable
fun ConfirmDialog(title: String, text: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit) =
    DialogCard(title, text, onDismiss) {
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SecondaryButton("Cancel", onClick = onDismiss, modifier = Modifier.weight(1f).fillMaxHeight())
            DangerButton(confirm, onClick = onConfirm, modifier = Modifier.weight(1f).fillMaxHeight())
        }
    }

/** A card over a dark scrim with [title], [text] and the [buttons]; tapping outside or going back dismisses it. */
@Composable
fun DialogCard(title: String, text: String, onDismiss: () -> Unit, buttons: @Composable ColumnScope.() -> Unit) {
    BackHandler(onBack = onDismiss)
    Box(Modifier.fillMaxSize().background(Color(0xCC0A0A18)).tap(onClick = onDismiss).padding(24.dp), contentAlignment = Alignment.Center) {
        Column(
            Modifier.widthIn(max = 400.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Colors.card)
                .border(1.dp, Colors.line, RoundedCornerShape(24.dp)).tap {}.padding(24.dp),
        ) {
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Hint(text, Modifier.padding(top = 8.dp, bottom = 24.dp))
            buttons()
        }
    }
}
