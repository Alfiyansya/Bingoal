package id.alfiansyah.bingoal.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.alfiansyah.bingoal.AppModel
import id.alfiansyah.bingoal.TOKEN_LIFETIME_SECONDS
import io.github.alexzhirkevich.qrose.rememberQrCodePainter
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

/**
 * The QR stays hidden until the keeper shows it to a player who finished the challenge. Each QR
 * works once; it hides itself when it expires, and "Next player" retires it early.
 */
@Composable
fun BoothScreen(model: AppModel, nav: Nav) {
    val booth = model.saved.booth ?: return
    var qr by remember { mutableStateOf<String?>(null) }
    var secondsLeft by remember { mutableIntStateOf(0) }
    LaunchedEffect(qr) {
        if (qr == null) return@LaunchedEffect
        secondsLeft = TOKEN_LIFETIME_SECONDS.toInt()
        while (secondsLeft > 0) {
            delay(1_000.milliseconds)
            secondsLeft--
        }
        qr = null
    }

    Page(
        bottom = {
            if (qr != null) {
                PrimaryButton("Next player →", onClick = { qr = model.nextQr() })
                SecondaryButton("Hide QR", onClick = { qr = null })
            } else {
                PrimaryButton("🎟️ Show QR", onClick = { qr = model.nextQr() })
            }
        },
    ) {
        BackLink("Home", nav::back)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Title(booth.boothName, 20.sp)
                Hint("Booth · room ${booth.roomCode}", size = 12.sp)
            }
            StatusPill("BOOTH", Colors.violet)
        }
        Spacer(Modifier.height(20.dp))
        val shape = RoundedCornerShape(24.dp)
        val shown = qr
        if (shown != null) {
            Box(
                Modifier.fillMaxWidth().aspectRatio(1f).glow(Colors.violet.tint(0x40), 32.dp, shape).clip(shape).background(Color.White),
                contentAlignment = Alignment.Center,
            ) {
                Image(rememberQrCodePainter(shown), "Single-use booth QR", Modifier.fillMaxSize().padding(20.dp))
            }
            Row(Modifier.padding(top = 16.dp, bottom = 6.dp)) {
                Hint("Single-use QR · expires in", Modifier.weight(1f), size = 12.sp)
                Text("$secondsLeft s", color = Colors.violet, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            ProgressBar(secondsLeft / TOKEN_LIFETIME_SECONDS.toFloat(), Colors.violet)
        } else {
            Column(
                Modifier.fillMaxWidth().aspectRatio(1f).clip(shape).background(Colors.card).border(1.dp, Colors.line, shape).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text("🔒", fontSize = 48.sp)
                Spacer(Modifier.height(12.dp))
                Text("QR hidden", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Hint("Show it only to a player who finished your challenge. Each QR works for one player.", Modifier.padding(top = 8.dp), size = 12.sp, align = TextAlign.Center)
            }
        }
        Spacer(Modifier.height(16.dp))
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("QRs shown", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Hint("Works offline: this phone signs each QR itself", size = 12.sp)
                }
                Text("${model.saved.qrsShown}", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
        Text(
            "Leave booth",
            Modifier.fillMaxWidth().padding(top = 24.dp).tap {
                model.leaveBooth()
                nav.reset(Route.HOME)
            },
            color = Colors.dim,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
        )
    }
}
