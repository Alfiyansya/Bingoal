package id.alfiansyah.bingoal.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import id.alfiansyah.bingoal.AppModel
import id.alfiansyah.bingoal.Appearance
import id.alfiansyah.bingoal.DEFAULT_AVATAR
import id.alfiansyah.bingoal.Role
import id.alfiansyah.bingoal.Saved
import id.alfiansyah.bingoal.started

/** The prototype's avatar choices. */
val AVATARS = listOf("⭐", "🦊", "🐯", "🦋", "🦅", "🐬", "🦁", "🐸", "🦄", "🐺", "🐻", "🦝")

@Composable
fun NameScreen(model: AppModel, nav: Nav) {
    var name by remember { mutableStateOf(model.saved.me?.name.orEmpty()) }
    var avatar by remember { mutableStateOf(model.saved.me?.avatar ?: DEFAULT_AVATAR) }
    Page(
        arrangement = Arrangement.Center,
        bottom = {
            PrimaryButton("Let's Play →", enabled = name.isNotBlank(), onClick = {
                model.setProfile(name, avatar)
                nav.reset(Route.HOME)
            })
        },
    ) {
        Column(Modifier.fillMaxWidth().padding(bottom = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val tile = RoundedCornerShape(24.dp)
            Box(
                Modifier.size(96.dp).glow(Colors.primary.tint(0x50), 32.dp, tile).clip(tile).background(primaryBrush),
                contentAlignment = Alignment.Center,
            ) { Text(avatar, fontSize = 48.sp, lineHeight = 1.em) }
            Spacer(Modifier.height(16.dp))
            Title("Who are you?")
            Hint("Set your name and avatar before playing", Modifier.padding(top = 4.dp), align = TextAlign.Center)
        }
        Caption("Your name")
        Field(name, { name = it.take(20) }, "Enter your name…", capitalization = KeyboardCapitalization.Words)
        Spacer(Modifier.height(20.dp))
        Caption("Pick avatar")
        AVATARS.chunked(6).forEach { row ->
            Row(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { a ->
                    val picked = a == avatar
                    val shape = RoundedCornerShape(12.dp)
                    Box(
                        Modifier.weight(1f).aspectRatio(1f).clip(shape)
                            .background(if (picked) Colors.primary.tint(0x20) else Colors.card)
                            .border(if (picked) 2.dp else 1.dp, if (picked) Colors.primary else Colors.line, shape)
                            .tap { avatar = a },
                        contentAlignment = Alignment.Center,
                    ) { Text(a, fontSize = 24.sp, lineHeight = 1.em) }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(model: AppModel, nav: Nav) {
    val saved = model.saved
    val me = saved.me ?: return
    // Where the user is headed while this phone's one role is in the way; the dialog asks what to do with it.
    var headedTo by remember { mutableStateOf<Route?>(null) }
    fun start(route: Route) {
        if (model.roleInTheWay == null) nav.go(route) else headedTo = route
    }
    Page(
        arrangement = Arrangement.Center,
        overlay = {
            AppearancePicker(saved.appearance, model::setAppearance, Modifier.align(Alignment.TopEnd).safeDrawingPadding().padding(16.dp))
            val role = model.roleInTheWay
            val target = headedTo
            if (role != null && target != null) RoleInTheWayDialog(model, role, target, nav) { headedTo = null }
        },
        bottom = {
            saved.game?.let { game ->
                ResumeCard("🎯", "Continue playing", "${game.room.name} · ${game.room.code}") { nav.go(saved.screenOf(Role.PLAYER)) }
            }
            saved.hosted?.let { hosted ->
                ResumeCard("👑", "Your room", "${hosted.name} · ${hosted.room.code}") { nav.go(saved.screenOf(Role.MASTER)) }
            }
            saved.booth?.let { booth -> ResumeCard("🏪", "Your booth", "${booth.boothName} · room ${booth.roomCode}") { nav.go(saved.screenOf(Role.BOOTH)) } }
            PrimaryButton("Create a Room", onClick = { start(Route.CREATE) }, glowColor = Colors.primary)
            SecondaryButton("Join a Room", onClick = { start(Route.JOIN) })
            SecondaryButton("Booth Mode", onClick = { start(Route.BOOTH_ENTRY) })
        },
    ) {
        Column(Modifier.fillMaxWidth().padding(top = 56.dp), horizontalAlignment = Alignment.CenterHorizontally) { // room for the picker
            Logo()
            Spacer(Modifier.height(24.dp))
            Text(
                buildAnnotatedString {
                    append("Bin")
                    withStyle(SpanStyle(color = Colors.primary)) { append("goal") }
                },
                fontSize = 36.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.025).em,
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Welcome back!")
                Row(Modifier.padding(top = 4.dp).tap { nav.go(Route.NAME) }, verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        buildAnnotatedString {

                            withStyle(SpanStyle(color = Colors.text, fontWeight = FontWeight.SemiBold)) { append("${me.avatar} ${me.name}") }
                        },
                        color = Colors.muted,
                        fontSize = 14.sp,
                    )
                    Text("  ✎", color = Colors.dim, fontSize = 14.sp)
                }
            }

            Hint(
                "Event bingo: find photo targets, visit sponsor booths and meet other players. Keeps working when the venue Wi-Fi doesn't.",
                Modifier.padding(top = 8.dp, start = 16.dp, end = 16.dp),
                size = 12.sp,
                align = TextAlign.Center,
            )
            FlowRow(
                Modifier.padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("📷 Photo targets", "🏪 Booth QR", "🤝 Meet players", "📶 Works offline", "🏆 Live leaderboard").forEach { Chip(it) }
            }
        }
    }
}

/** The screen that picks [role] back up where it was. */
private fun Saved.screenOf(role: Role): Route = when (role) {
    Role.PLAYER -> if (game?.started == true) Route.BOARD else Route.LOBBY
    Role.MASTER -> if (hosted?.started == true) Route.DASHBOARD else Route.MASTER_LOBBY
    Role.BOOTH -> Route.BOOTH
}

/**
 * One role per phone: before heading to [target] (create, join or booth mode), the phone either goes back to its
 * current [role] or ends it. Ending a hosted room closes it for its players too, so that needs the network.
 */
@Composable
private fun RoleInTheWayDialog(model: AppModel, role: Role, target: Route, nav: Nav, onDismiss: () -> Unit) {
    val saved = model.saved
    val end = rememberAction()
    val (title, text, back, quit) = when (role) {
        Role.MASTER -> listOf(
            "You're hosting a room",
            "${saved.hosted?.name} · ${saved.hosted?.room?.code} is still open. Closing it ends the game for its players.",
            "Go to My Room",
            "Close Room",
        )
        Role.PLAYER -> listOf("You're in a room", "You joined ${saved.game?.room?.name} · ${saved.game?.room?.code}.", "Back to the Room", "Leave Room")
        Role.BOOTH -> listOf(
            "Your booth is open",
            "${saved.booth?.boothName} · room ${saved.booth?.roomCode}. You can open it again later with its booth code.",
            "Back to My Booth",
            "Leave Booth",
        )
    }
    val next = when (target) {
        Route.CREATE -> "Create a New Room"
        Route.JOIN -> "Join Another Room"
        else -> if (role == Role.BOOTH) "Open Another Booth" else "Go to Booth Mode"
    }
    DialogCard(title, "$text\n\nThis phone takes one role at a time.", onDismiss) {
        ErrorBox(end.error)
        if (end.error != null) Spacer(Modifier.height(12.dp))
        PrimaryButton(back, onClick = { nav.go(saved.screenOf(role)) })
        Spacer(Modifier.height(12.dp))
        DangerButton(
            if (end.busy) "Closing…" else "$quit & $next",
            busy = end.busy,
            onClick = {
                end.run {
                    model.end(role)
                    nav.go(target)
                }
            },
        )
    }
}

/** The app mark: a little bingo card with a starred centre. */
@Composable
private fun Logo() {
    val shape = RoundedCornerShape(32.dp)
    Box(
        Modifier.size(112.dp)
            .glow(Colors.primary.tint(0x20), 96.dp, shape)
            .glow(Colors.primary.tint(0x60), 48.dp, shape)
            .clip(shape)
            .background(primaryBrush)
            .padding(12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            (0 until 3).forEach { r ->
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    (0 until 3).forEach { c ->
                        val i = r * 3 + c
                        val fill = when {
                            i == 4 -> Colors.amber
                            i % 2 == 0 -> Color.White.copy(alpha = 0.3f)
                            else -> Color.White.copy(alpha = 0.1f)
                        }
                        Box(Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(6.dp)).background(fill), contentAlignment = Alignment.Center) {
                            Text(if (i == 4) "★" else if (i % 3 == 0) "✓" else "", color = Color.White, fontSize = 14.sp, lineHeight = 1.em)
                        }
                    }
                }
            }
        }
    }
}

/** Auto follows the phone's light or dark setting; Light and Dark override it. */
@Composable
private fun AppearancePicker(current: Appearance, onPick: (Appearance) -> Unit, modifier: Modifier) {
    Row(modifier.clip(CircleShape).background(Colors.card).border(1.dp, Colors.line, CircleShape).padding(3.dp)) {
        listOf(Appearance.SYSTEM to "Auto", Appearance.LIGHT to "Light", Appearance.DARK to "Dark").forEach { (option, label) ->
            val on = option == current
            Text(
                label,
                Modifier.clip(CircleShape).background(if (on) Colors.primary else Color.Transparent).tap { onPick(option) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                color = if (on) Color.White else Colors.muted,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun Chip(text: String) {
    Text(
        text,
        Modifier.clip(CircleShape).background(Colors.card).border(1.dp, Colors.line, CircleShape).padding(horizontal = 12.dp, vertical = 6.dp),
        color = Colors.muted,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
    )
}

@Composable
private fun ResumeCard(icon: String, title: String, detail: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(Colors.primary.tint(0x18)).border(1.dp, Colors.primary.tint(0x40), shape)
            .tap(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(icon, fontSize = 20.sp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(detail, color = Colors.muted, fontSize = 12.sp, maxLines = 1)
        }
        Text("›", color = Colors.primary, fontSize = 24.sp)
    }
}

@Composable
fun JoinScreen(model: AppModel, nav: Nav) {
    var code by remember { mutableStateOf("") }
    val join = rememberAction()
    CodeEntryScreen(
        title = "Join a Room",
        subtitle = "Enter the 6-character room code",
        hint = model.saved.game?.let { "Joining leaves ${it.room.name}." } ?: "You can join rooms that are waiting OR already active",
        button = "Join Room",
        busyLabel = "Finding room…",
        code = code,
        onCode = { code = it },
        action = join,
        onBack = nav::back,
    ) {
        model.join(code)
        nav.reset(Route.HOME, if (model.saved.game?.started == true) Route.BOARD else Route.LOBBY)
    }
}

@Composable
fun BoothEntryScreen(model: AppModel, nav: Nav) {
    var code by remember { mutableStateOf("") }
    val enter = rememberAction()
    CodeEntryScreen(
        title = "Booth Mode",
        subtitle = "Enter the booth code from the organizer",
        hint = "After this, your booth's QRs work without internet",
        button = "Open Booth",
        busyLabel = "Checking…",
        code = code,
        onCode = { code = it },
        action = enter,
        onBack = nav::back,
    ) {
        model.enterBooth(code)
        nav.reset(Route.HOME, Route.BOOTH)
    }
}

@Composable
private fun CodeEntryScreen(
    title: String,
    subtitle: String,
    hint: String,
    button: String,
    busyLabel: String,
    code: String,
    onCode: (String) -> Unit,
    action: Action,
    onBack: () -> Unit,
    submit: suspend () -> Unit,
) {
    Page {
        BackLink(onBack = onBack)
        Title(title)
        Hint(subtitle, Modifier.padding(top = 4.dp, bottom = 32.dp))
        CodeInput(code, error = action.error != null, onChange = onCode)
        action.error?.let { Hint(it, Modifier.fillMaxWidth().padding(top = 8.dp), color = Colors.red, size = 12.sp, align = TextAlign.Center) }
        Hint(hint, Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 32.dp), color = Colors.dim, size = 12.sp, align = TextAlign.Center)
        PrimaryButton(
            if (action.busy) busyLabel else button,
            enabled = code.length == 6,
            busy = action.busy,
            onClick = { action.run(submit) },
        )
    }
}
