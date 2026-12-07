package id.alfiansyah.bingoal.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import id.alfiansyah.bingoal.AppModel
import id.alfiansyah.bingoal.Board
import id.alfiansyah.bingoal.Game
import id.alfiansyah.bingoal.Mission
import id.alfiansyah.bingoal.MissionKind
import id.alfiansyah.bingoal.Player
import id.alfiansyah.bingoal.Proof
import id.alfiansyah.bingoal.Rejection
import id.alfiansyah.bingoal.Standing
import id.alfiansyah.bingoal.board
import id.alfiansyah.bingoal.checkPhoto
import id.alfiansyah.bingoal.closed
import id.alfiansyah.bingoal.completedLines
import id.alfiansyah.bingoal.lines
import id.alfiansyah.bingoal.score
import id.alfiansyah.bingoal.started
import io.github.alexzhirkevich.qrose.rememberQrCodePainter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.decodeToImageBitmap
import kotlin.io.encoding.Base64
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

/** Keeps sending results and fetching the leaderboard (also the lobby) while a game screen is visible. */
@Composable
private fun KeepSyncing(model: AppModel, roomCode: String, everyMs: Long) {
    LaunchedEffect(roomCode) {
        while (true) {
            model.sync()
            delay(everyMs.milliseconds)
        }
    }
}

@Composable
fun LobbyScreen(model: AppModel, nav: Nav) {
    val game = model.saved.game ?: return
    val me = model.saved.me ?: return
    val ready = rememberAction()
    var countdown by remember { mutableStateOf<Int?>(null) }
    KeepSyncing(model, game.room.code, everyMs = 3_000)
    LaunchedEffect(game.started) {
        if (!game.started) return@LaunchedEffect
        for (n in 5 downTo 0) {
            countdown = n
            delay((if (n == 0) 700 else 1_000).milliseconds)
        }
        nav.replace(Route.BOARD)
    }
    val players = game.leaderboard?.standings.orEmpty()
    val iAmReady = players.any { it.playerId == me.id && it.ready }

    Page(
        bottom = {
            ErrorBox(ready.error)
            if (game.started) {
                Text(
                    "Game is live! Starting…",
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Colors.green.tint(0x20))
                        .border(1.dp, Colors.green.tint(0x40), RoundedCornerShape(16.dp)).padding(vertical = 16.dp),
                    color = Colors.green,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
            } else if (iAmReady) {
                Text(
                    "✓ You're Ready!",
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Colors.green.tint(0x20))
                        .border(1.dp, Colors.green.tint(0x40), RoundedCornerShape(16.dp)).padding(vertical = 16.dp),
                    color = Colors.green,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
            } else {
                PrimaryButton("✅ Mark as Ready", busy = ready.busy, onClick = { ready.run { model.ready() } })
            }
        },
        overlay = { countdown?.let { Countdown(it) } },
    ) {
        BackLink("Leave Room") {
            model.leaveGame()
            nav.reset(Route.HOME)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Title(game.room.name, 20.sp)
                Text(
                    buildAnnotatedString {
                        append("Code · ")
                        withStyle(SpanStyle(color = Colors.primary)) { append(game.room.code) }
                    },
                    color = Colors.muted,
                    fontSize = 12.sp,
                )
            }
            if (game.started) StatusPill("LIVE", Colors.green) else StatusPill("WAITING", Colors.amber)
        }
        Spacer(Modifier.height(16.dp))
        Panel(border = Colors.primary.tint(0x30)) {
            Text("ROOM CODE", color = Colors.muted, fontSize = 10.sp, letterSpacing = 0.05.em)
            Text(game.room.code, color = Colors.primary, fontSize = 36.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.35.em)
        }
        Hint(
            "Wait here until the Room Master starts the game. Once it starts, you can play without internet.",
            Modifier.padding(top = 12.dp),
            color = Colors.dim,
            size = 12.sp,
        )
        Row(Modifier.padding(top = 16.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Players", Modifier.weight(1f), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Spinner(size = 14.dp)
            Spacer(Modifier.width(6.dp))
            Hint("${players.size} joined", size = 12.sp)
        }
        if (!model.online) Hint("⚠ Offline · reconnecting…", Modifier.padding(bottom = 8.dp), color = Colors.red, size = 12.sp)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            players.take(50).forEach { LobbyRow(it, mine = it.playerId == me.id) }
            if (players.size > 50) Hint("+${players.size - 50} more players", Modifier.fillMaxWidth(), size = 12.sp, align = TextAlign.Center)
        }
    }
}

/** A player in a lobby list, with whether they're ready. */
@Composable
fun LobbyRow(player: Standing, mine: Boolean) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(if (mine) Colors.primary.tint(0x18) else Colors.card)
            .border(1.dp, Colors.line, shape).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(player.avatar, 32.dp)
        Spacer(Modifier.width(12.dp))
        Text(player.name + if (mine) " (you)" else "", Modifier.weight(1f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        if (player.ready) Badge("✓ Ready", Colors.green) else Badge("Waiting", Colors.amber)
    }
}

private enum class Tab { BOARD, PLAYERS }

@Composable
fun BoardScreen(model: AppModel, nav: Nav) {
    val game = model.saved.game ?: return
    val me = model.saved.me ?: return
    val board = remember(game.room, me.id) { game.board(me.id) }
    val missions = remember(game.room) { game.room.missions.associateBy { it.id } }
    var tab by remember { mutableStateOf(Tab.BOARD) }
    var open by remember { mutableStateOf<Mission?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var finished by remember { mutableStateOf<Mission?>(null) }
    var bingo by remember { mutableStateOf(0) } // lines to celebrate; 0 = none
    var closedSeen by remember { mutableStateOf(false) }
    var showMyQr by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    KeepSyncing(model, game.room.code, everyMs = 5_000)

    val lines = board.completedLines(game.done.keys)
    val winning = lines.flatten().toSet()
    val rank = game.leaderboard?.standings?.indexOfFirst { it.playerId == me.id }?.takeIf { it >= 0 }?.plus(1)

    /** Runs [play] on [mission]; celebrates if it completed (a meet mission may still need more players). */
    fun submit(mission: Mission, play: () -> Rejection?) {
        val linesBefore = lines.size
        val rejection = play()
        message = rejection?.message
        if (mission.id !in model.saved.game?.done.orEmpty()) return
        open = null
        finished = mission
        val linesAfter = model.saved.game?.lines(me.id) ?: linesBefore
        scope.launch {
            delay(1_600.milliseconds)
            finished = null
            if (linesAfter > linesBefore) bingo = linesAfter - linesBefore
        }
        scope.launch { model.sync() }
    }

    fun judge(mission: Mission, picture: Picture) = when (val kind = mission.kind) {
        is MissionKind.Photo -> {
            val check = checkPhoto(picture.argb, picture.width, picture.height, kind.reference.toFloatArray(), picture.objects)
            if (check.isMatch) {
                submit(mission) { model.complete(mission.id, Proof.Photo(check.descriptor.toList())) }
            } else {
                message = "${Rejection.PHOTO_MISMATCH.message} (match ${(check.similarity.coerceAtLeast(0f) * 100).roundToInt()}%)"
            }
        }
        is MissionKind.Booth ->
            picture.qr?.let { submit(mission) { model.complete(mission.id, Proof.Booth(it)) } }
                ?: run { message = "No QR code found. Fill the photo with the booth's QR." }
        is MissionKind.Meet ->
            picture.qr?.let { submit(mission) { model.meet(mission.id, it) } }
                ?: run { message = "No QR code found. Fill the photo with their QR." }
    }

    Page(
        overlay = {
            open?.let { mission ->
                MissionDetail(
                    mission = mission,
                    closed = game.closed,
                    allowGallery = game.room.demo,
                    message = message,
                    met = game.met[mission.id].orEmpty().size,
                    onShowMyQr = { showMyQr = true },
                    onPicture = { judge(mission, it) },
                    onDismiss = { open = null },
                )
            }
            if (showMyQr) MyQr(me, model::myQr) { showMyQr = false }
            finished?.let { MissionDone(it) }
            if (bingo > 0) BingoCelebration(bingo, game.room.lineBonus) { bingo = 0 }
            if (game.closed && !closedSeen && finished == null && bingo == 0) {
                PlayerRoomClosed(game.score(me.id), waiting = game.outbox.size, onHome = { nav.reset(Route.HOME) }) {
                    closedSeen = true
                    tab = Tab.PLAYERS
                }
            }
        },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(game.room.name, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(game.room.code, color = Colors.primary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.15.em)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    buildAnnotatedString {
                        append("${game.done.size}")
                        withStyle(SpanStyle(color = Colors.muted, fontWeight = FontWeight.Normal)) { append("/${missions.size}") }
                    },
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
                Hint("missions", size = 10.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    buildAnnotatedString {
                        append("${game.score(me.id)}")
                        withStyle(SpanStyle(color = Colors.muted, fontWeight = FontWeight.Normal, fontSize = 12.sp)) { append(" pts") }
                    },
                    color = Colors.amber,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
                Hint("rank #${rank ?: "?"}", size = 10.sp)
            }
            Spacer(Modifier.width(8.dp))
            Box(Modifier.size(32.dp).clip(CircleShape).background(Colors.card).tap(onClick = nav::back), contentAlignment = Alignment.Center) {
                Text("✕", color = Colors.muted, fontSize = 14.sp)
            }
        }
        Row(Modifier.padding(top = 12.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TabPill("🎯 Board", tab == Tab.BOARD) { tab = Tab.BOARD }
            Spacer(Modifier.width(8.dp))
            TabPill("👥 Leaderboard", tab == Tab.PLAYERS) { tab = Tab.PLAYERS }
            if (!game.closed && game.room.missions.any { it.kind is MissionKind.Meet }) {
                Spacer(Modifier.width(8.dp))
                TabPill("🤝 My QR", false) { showMyQr = true }
            }
            Spacer(Modifier.weight(1f))
            if (lines.isNotEmpty()) {
                val shape = CircleShape
                Text(
                    "⚡ ×${lines.size}",
                    Modifier.clip(shape).background(Colors.amber.tint(0x20)).border(1.dp, Colors.amber.tint(0x40), shape)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    color = Colors.amber,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        SyncStatus(game, model.online)
        game.reopened.forEach { (id, why) ->
            Spacer(Modifier.height(6.dp))
            ErrorBox("“${missions[id]?.title}” reopened: ${why.message}")
        }
        Spacer(Modifier.height(8.dp))
        when (tab) {
            Tab.BOARD -> BoardGrid(board, missions, game.done.keys, winning) { mission ->
                message = null
                open = mission
            }
            Tab.PLAYERS -> {
                ScoringLegend(game.room.missions, game.room.lineBonus)
                Caption(
                    if (game.closed) "Final standings · ${game.leaderboard?.standings?.size ?: 0} players" else "Top players · ${game.leaderboard?.standings?.size ?: 0} in room",
                    Modifier.padding(top = 12.dp),
                )
                val standings = game.leaderboard?.standings
                if (standings == null) Hint("Waiting for the server…", color = Colors.dim, size = 12.sp)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    standings?.forEachIndexed { i, s -> StandingRow(i, s, missions.size, mine = s.playerId == me.id) }
                }
                Hint("Sorted by score · ties broken by completion speed", Modifier.fillMaxWidth().padding(top = 8.dp), color = Colors.dim, size = 10.sp, align = TextAlign.Center)
                Text(
                    "Leave this room",
                    Modifier.fillMaxWidth().padding(top = 24.dp).tap {
                        model.leaveGame()
                        nav.reset(Route.HOME)
                    },
                    color = Colors.dim,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun TabPill(text: String, on: Boolean, onClick: () -> Unit) {
    Text(
        text,
        Modifier.clip(CircleShape).background(if (on) Colors.primary else Colors.card).tap(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        color = if (on) Color.White else Colors.muted,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
    )
}

@Composable
private fun SyncStatus(game: Game, online: Boolean) {
    val waiting = game.outbox.size
    val (text, color) = when {
        game.closed -> "Room closed · final standings" to Colors.amber
        !online -> "⚠ Offline · ${if (waiting == 1) "1 mission" else "$waiting missions"} waiting to sync" to Colors.red
        waiting > 0 -> "Syncing $waiting…" to Colors.muted
        else -> "✓ Up to date" to Colors.dim
    }
    Text(text, Modifier.padding(top = 4.dp), color = color, fontSize = 10.sp)
}

@Composable
private fun BoardGrid(board: Board, missions: Map<String, Mission>, done: Set<String>, winning: Set<Int>, onOpen: (Mission) -> Unit) {
    val iconSize = when (board.side) { 3 -> 28.sp; 4 -> 20.sp; else -> 16.sp }
    val titleSize = when (board.side) { 3 -> 11.sp; 4 -> 9.sp; else -> 7.sp }
    val logoSize = when (board.side) { 3 -> 40.dp; 4 -> 28.dp; else -> 22.dp }
    val pulse by rememberInfiniteTransition().animateFloat(18f, 36f, infiniteRepeatable(tween(500), RepeatMode.Reverse))
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (board.side == 5) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                "BINGO".forEach {
                    Text("$it", Modifier.weight(1f), color = Colors.primary, fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                }
            }
        }
        board.cells.withIndex().chunked(board.side).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { (index, id) ->
                    val mission = id?.let(missions::getValue)
                    val complete = id != null && id in done
                    val shape = RoundedCornerShape(12.dp)
                    val (fill, halo) = when {
                        mission == null -> amberBrush to Modifier.glow(Colors.amber.tint(0x40), 18.dp, shape)
                        index in winning -> amberBrush to Modifier.glow(Colors.amber.tint(0x99), pulse.dp, shape)
                        complete -> primaryBrush to Modifier.glow(Colors.primary.tint(0x40), 14.dp, shape)
                        else -> SolidColor(Colors.card) to Modifier.border(1.dp, Colors.line, shape)
                    }
                    Column(
                        Modifier.weight(1f).aspectRatio(1f).then(halo).clip(shape).background(fill)
                            .tap(enabled = mission != null && !complete) { mission?.let(onOpen) }
                            .padding(4.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (mission == null) {
                            Text("⭐", fontSize = iconSize, lineHeight = 1.em)
                            Text("FREE", color = Color.White.copy(alpha = 0.9f), fontSize = titleSize, fontWeight = FontWeight.Bold)
                        } else {
                            val kind = mission.kind
                            if (kind is MissionKind.Booth && kind.logo.isNotEmpty()) {
                                BoothLogo(kind.logo, Modifier.size(logoSize), RoundedCornerShape(logoSize / 5))
                            } else {
                                Text(kind.style.icon, fontSize = iconSize, lineHeight = 1.em)
                            }
                            Text(
                                mission.title,
                                color = if (complete) Color.White else Colors.muted,
                                fontSize = titleSize,
                                lineHeight = 1.15.em,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                            if (complete) Text("✓", color = Color.White, fontSize = titleSize, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

/** The prototype's mission detail card, with the camera or QR scan as its call to action. */
@Composable
private fun MissionDetail(
    mission: Mission,
    closed: Boolean,
    allowGallery: Boolean,
    message: String?,
    met: Int,
    onShowMyQr: () -> Unit,
    onPicture: (Picture) -> Unit,
    onDismiss: () -> Unit,
) {
    val style = mission.kind.style
    val pick = rememberPhotoPicker { it?.let(onPicture) }
    BackHandler(onBack = onDismiss)
    Box(Modifier.fillMaxSize().background(Color(0xCC0A0A18)).tap(onClick = onDismiss).padding(20.dp), contentAlignment = Alignment.Center) {
        val shape = RoundedCornerShape(24.dp)
        Column(Modifier.widthIn(max = 400.dp).fillMaxWidth().clip(shape).background(Colors.card).border(1.dp, style.color.tint(0x30), shape).tap {}) {
            Box(Modifier.fillMaxWidth().height(4.dp).background(Brush.horizontalGradient(listOf(style.color, style.color.tint(0x60)))))
            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth().padding(bottom = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        Modifier.clip(CircleShape).background(style.color.tint(0x18)).padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(style.icon, fontSize = 16.sp)
                        Spacer(Modifier.width(8.dp))
                        Text(style.label, color = style.color, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.weight(1f))
                    Box(Modifier.size(32.dp).clip(CircleShape).background(Colors.line).tap(onClick = onDismiss), contentAlignment = Alignment.Center) {
                        Text("✕", color = Colors.muted, fontSize = 14.sp)
                    }
                }
                val kind = mission.kind
                if (kind is MissionKind.Photo && kind.preview.isNotEmpty()) {
                    TargetPreview(
                        kind.preview,
                        Modifier.fillMaxWidth().heightIn(max = 200.dp).clip(RoundedCornerShape(16.dp)).border(1.dp, style.color.tint(0x30), RoundedCornerShape(16.dp)),
                        ContentScale.Fit,
                        zoom = true,
                    )
                } else if (kind is MissionKind.Booth && kind.logo.isNotEmpty()) {
                    val box = RoundedCornerShape(20.dp)
                    BoothLogo(kind.logo, Modifier.size(120.dp).glow(style.color.tint(0x30), 32.dp, box).border(1.dp, style.color.tint(0x50), box), box, zoom = true)
                } else {
                    val box = RoundedCornerShape(16.dp)
                    Box(
                        Modifier.size(80.dp).glow(style.color.tint(0x20), 32.dp, box).clip(box).background(style.color.tint(0x18))
                            .border(1.dp, style.color.tint(0x30), box),
                        contentAlignment = Alignment.Center,
                    ) { Text(style.icon, fontSize = 36.sp, lineHeight = 1.em) }
                }
                Spacer(Modifier.height(16.dp))
                Text(mission.title, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
                val description = when (kind) {
                    is MissionKind.Photo -> "Find this at the venue and take a photo of it."
                    is MissionKind.Booth -> "Visit ${kind.boothName}. Finish their challenge and they'll show you a QR: take a photo of it."
                    is MissionKind.Meet -> "Meet ${kind.count} other ${if (kind.count == 1) "player" else "players"}. Ask each one to open My QR, then take a photo of it."
                }
                Hint(description, Modifier.padding(top = 8.dp, bottom = 20.dp), align = TextAlign.Center)
                if (kind is MissionKind.Meet) {
                    Row(Modifier.padding(bottom = 6.dp)) {
                        Hint("Players met", Modifier.weight(1f), size = 12.sp)
                        Text("$met / ${kind.count}", color = style.color, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                    ProgressBar(met / kind.count.toFloat(), style.color)
                    Spacer(Modifier.height(20.dp))
                }
                Row(
                    Modifier.clip(CircleShape).background(Colors.amber.tint(0x18)).border(1.dp, Colors.amber.tint(0x40), CircleShape)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("+${mission.points}", color = Colors.amber, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.width(8.dp))
                    Hint("points", size = 12.sp)
                }
                Spacer(Modifier.height(24.dp))
                if (closed) {
                    Hint("The room has ended.", color = Colors.amber)
                } else {
                    if (message != null) {
                        ErrorBox(message)
                        Spacer(Modifier.height(12.dp))
                    }
                    PrimaryButton(
                        "${style.icon} ${style.action}",
                        onClick = { pick(PhotoSource.CAMERA) },
                        brush = Brush.linearGradient(listOf(style.color, style.color.tint(0xCC))),
                        glowColor = style.color,
                    )
                    if (allowGallery) {
                        Spacer(Modifier.height(10.dp))
                        SecondaryButton("🖼️ Choose from gallery (demo room)", onClick = { pick(PhotoSource.GALLERY) })
                    }
                    if (kind is MissionKind.Meet) {
                        Spacer(Modifier.height(10.dp))
                        SecondaryButton("🤝 Show my QR", onClick = onShowMyQr)
                    }
                }
                Hint("Tap outside to close", Modifier.padding(top = 12.dp), color = Colors.dim, size = 10.sp)
            }
        }
    }
}

/**
 * This player's own QR for other players' meet missions. The phone signs it offline and renews it
 * well before it expires, so a screenshot shared around soon stops counting.
 */
@Composable
private fun MyQr(me: Player, issue: () -> String, onDismiss: () -> Unit) {
    var qr by remember { mutableStateOf(issue()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(10_000.milliseconds)
            qr = issue()
        }
    }
    BackHandler(onBack = onDismiss)
    Box(Modifier.fillMaxSize().background(Color(0xCC0A0A18)).tap(onClick = onDismiss).padding(20.dp), contentAlignment = Alignment.Center) {
        val shape = RoundedCornerShape(24.dp)
        Column(
            Modifier.widthIn(max = 400.dp).fillMaxWidth().clip(shape).background(Colors.card).border(1.dp, Colors.green.tint(0x30), shape).tap {}
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Avatar(me.avatar, 48.dp)
            Text(me.name, Modifier.padding(top = 8.dp), fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            Hint("Let another player take a photo of this QR to count meeting you.", Modifier.padding(top = 4.dp, bottom = 16.dp), size = 12.sp, align = TextAlign.Center)
            val box = RoundedCornerShape(20.dp)
            Box(Modifier.fillMaxWidth().aspectRatio(1f).glow(Colors.green.tint(0x40), 32.dp, box).clip(box).background(Color.White)) {
                Image(rememberQrCodePainter(qr), "My QR for meet missions", Modifier.fillMaxSize().padding(20.dp))
            }
            Hint("Renews itself every few seconds · works offline", Modifier.padding(top = 12.dp), color = Colors.dim, size = 10.sp)
        }
    }
}

/** A picture sent as base64 JPEG; with [zoom], a tap opens it full screen in a [PhotoViewer]. */
@Composable
fun TargetPreview(
    base64Jpeg: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    description: String = "Target to find",
    zoom: Boolean = false,
) {
    val image = remember(base64Jpeg) { runCatching { Base64.decode(base64Jpeg).decodeToImageBitmap() }.getOrNull() } ?: return
    var open by remember { mutableStateOf(false) }
    Image(image, contentDescription = description, modifier.then(if (zoom) Modifier.tap { open = true } else Modifier), contentScale = contentScale)
    if (open) PhotoViewer(base64Jpeg, description) { open = false }
}

/** How far [PhotoViewer] is zoomed: [scale] about the centre, then moved by [offset] pixels. */
data class Zoom(val scale: Float = 1f, val offset: Offset = Offset.Zero) {
    /**
     * After pinching by [factor] around [centroid] and moving by [pan], in a picture of [size]:
     * the spot under the fingers stays under them, and the picture's edges never leave the frame.
     */
    fun transformed(centroid: Offset, pan: Offset, factor: Float, size: Size): Zoom {
        val newScale = (scale * factor).coerceIn(1f, MAX_ZOOM)
        val fingers = centroid - size.center
        val moved = (offset - fingers) * (newScale / scale) + fingers + pan
        val maxX = size.width * (newScale - 1) / 2
        val maxY = size.height * (newScale - 1) / 2
        return Zoom(newScale, Offset(moved.x.coerceIn(-maxX, maxX), moved.y.coerceIn(-maxY, maxY)))
    }

    /** A double tap zooms in on [at], or back out if already zoomed. */
    fun toggled(at: Offset, size: Size): Zoom = if (scale > 1f) Zoom() else transformed(at, Offset.Zero, DOUBLE_TAP_ZOOM, size)
}

private const val MAX_ZOOM = 5f
private const val DOUBLE_TAP_ZOOM = 2.5f

/** A picture as big as the screen allows: pinch or double-tap to zoom, drag to look around, tap or back to close. */
@Composable
fun PhotoViewer(base64Jpeg: String, description: String, onDismiss: () -> Unit) {
    var zoom by remember { mutableStateOf(Zoom()) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color(0xF00A0A18)).tap(onClick = onDismiss).padding(16.dp)) {
            TargetPreview(
                base64Jpeg,
                Modifier.fillMaxSize().padding(vertical = 48.dp)
                    // Gestures before graphicsLayer, so they see the screen, not the zoomed picture.
                    .pointerInput(Unit) {
                        detectTapGestures(onDoubleTap = { zoom = zoom.toggled(it, size.toSize()) }, onTap = { onDismiss() })
                    }
                    .pointerInput(Unit) {
                        detectTransformGestures { centroid, pan, factor, _ -> zoom = zoom.transformed(centroid, pan, factor, size.toSize()) }
                    }
                    .graphicsLayer {
                        scaleX = zoom.scale
                        scaleY = zoom.scale
                        translationX = zoom.offset.x
                        translationY = zoom.offset.y
                    },
                ContentScale.Fit,
                description,
            )
            Box(
                Modifier.align(Alignment.TopEnd).size(40.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.15f)).tap(onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) { Text("✕", color = Color.White, fontSize = 16.sp) }
            Text("Pinch or double-tap to zoom · tap to close", Modifier.align(Alignment.BottomCenter), color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
        }
    }
}

/** "+10 pts / Mission" and "+50 pts / Bingo line", as in the prototype. */
@Composable
fun ScoringLegend(missions: List<Mission>, lineBonus: Int) {
    val points = missions.map { it.points }.distinct().sorted()
    val missionPoints = if (points.size <= 1) "+${points.firstOrNull() ?: 10}" else "+${points.first()}–${points.last()}"
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(Triple(missionPoints, "Mission", Colors.primary), Triple("+$lineBonus", "Bingo line", Colors.amber)).forEach { (value, label, color) ->
            Row(
                Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(Colors.card).padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("$value pts", color = color, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(6.dp))
                Hint("/ $label", size = 10.sp)
            }
        }
    }
}

/**
 * One leaderboard row. Players see their own row in blue; the Room Master's view ([scoreColor]
 * set) shows every score in amber.
 */
@Composable
fun StandingRow(index: Int, standing: Standing, missionCount: Int, mine: Boolean, scoreColor: Color? = null) {
    val (rankLabel, rankColor) = when (index) {
        0 -> "🥇" to Colors.amber
        1 -> "🥈" to Colors.silver
        2 -> "🥉" to Colors.bronze
        else -> "#${index + 1}" to Colors.muted
    }
    val shape = RoundedCornerShape(16.dp)
    val fraction = if (missionCount == 0) 0f else standing.completed.toFloat() / missionCount
    val allDone = standing.completed == missionCount
    Row(
        Modifier.fillMaxWidth().clip(shape).background(if (mine) Colors.primary.tint(0x18) else Colors.card)
            .border(1.dp, if (mine) Colors.primary.tint(0x40) else Colors.line, shape).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(rankLabel, Modifier.width(28.dp), color = rankColor, fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.width(8.dp))
        Avatar(standing.avatar, 36.dp, if (scoreColor != null) Colors.line else if (mine) Colors.primary.tint(0x20) else Color(0x20888888))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(Modifier.padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(standing.name + if (mine) " (you)" else "", Modifier.weight(1f), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (standing.lines > 0) {
                    Badge("⚡×${standing.lines}", Colors.amber)
                    Spacer(Modifier.width(6.dp))
                }
                Text("${standing.score}", color = scoreColor ?: if (mine) Colors.primary else Color(0xFF888888), fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.width(4.dp))
                Hint("pts", size = 10.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                val bar = when {
                    scoreColor != null -> if (allDone) Colors.green else Colors.primary
                    mine -> Colors.primary
                    else -> Color(0xFF555577)
                }
                ProgressBar(fraction, bar, Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                Text("${standing.completed}/$missionCount", color = if (allDone) Colors.green else Colors.muted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
