package id.alfiansyah.bingoal.ui

import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import id.alfiansyah.bingoal.AppModel
import id.alfiansyah.bingoal.BoothAccess
import id.alfiansyah.bingoal.Leaderboard
import id.alfiansyah.bingoal.Mission
import id.alfiansyah.bingoal.MissionKind
import id.alfiansyah.bingoal.NewRoom
import id.alfiansyah.bingoal.imageDescriptor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.io.encoding.Base64
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

private const val POLL_MS = 3_000L

@Composable
fun CreateRoomScreen(draft: RoomDraft, nav: Nav, demoRooms: Boolean) {
    Page {
        BackLink("Home", nav::back)
        Eyebrow("Step 1 of 2")
        Title("Set Up Room")
        Spacer(Modifier.height(24.dp))
        Caption("Room name")
        Field(draft.name, { draft.name = it.take(30) }, "Enter room name…")
        Spacer(Modifier.height(20.dp))
        Caption("Board size")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(3, 4, 5).forEach { side ->
                val on = draft.side == side
                val shape = RoundedCornerShape(12.dp)
                Column(
                    Modifier.weight(1f)
                        .then(if (on) Modifier.glow(Colors.primary.tint(0x50), 12.dp, shape) else Modifier)
                        .clip(shape)
                        .background(if (on) Colors.primary else Colors.card)
                        .then(if (on) Modifier else Modifier.border(1.dp, Colors.line, shape))
                        .tap {
                            draft.side = side
                            draft.syncDefaults()
                        }
                        .padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("$side×$side", color = if (on) Color.White else Colors.muted, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text("${side * side - side % 2} missions", color = if (on) Color.White.copy(alpha = 0.8f) else Colors.dim, fontSize = 10.sp)
                }
            }
        }
        Hint(
            "Comes with ${draft.needed} default missions to try it out. Pick, edit or add your own next.",
            Modifier.padding(top = 8.dp),
            size = 12.sp,
        )
        Spacer(Modifier.height(20.dp))
        if (demoRooms) {
            Panel(Modifier.tap { draft.demo = !draft.demo }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Demo room", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Hint("Players may also pick photos from the gallery, so it can be tried on a simulator", size = 12.sp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Toggle(draft.demo)
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(48.dp).glow(Colors.primary.tint(0x40), 16.dp, CircleShape).clip(CircleShape).background(primaryBrush),
                    contentAlignment = Alignment.Center,
                ) { Text("👑", fontSize = 24.sp, lineHeight = 1.em) }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("You are the Room Master", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Hint("You control when to open, start, and close the room", size = 12.sp)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        PrimaryButton("Next: Choose Missions →", enabled = draft.name.isNotBlank(), onClick = { nav.go(Route.MISSIONS) })
    }
}

/** The prototype's on/off switch. */
@Composable
private fun Toggle(on: Boolean) {
    Box(Modifier.size(40.dp, 20.dp).clip(CircleShape).background(if (on) Colors.primary else Colors.line)) {
        Box(Modifier.offset(x = if (on) 22.dp else 2.dp, y = 2.dp).size(16.dp).clip(CircleShape).background(Color.White))
    }
}

@Composable
fun MissionsScreen(model: AppModel, draft: RoomDraft, nav: Nav) {
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Mission?>(null) }
    var confirmDefaults by remember { mutableStateOf(false) }
    val create = rememberAction()
    val chosen = draft.chosen
    val count = chosen.size
    val full = count == draft.needed
    val defaults = chosen.filter { it.isDefault() }
    val open = {
        create.run {
            model.createRoom(NewRoom(draft.name.trim(), chosen, demo = draft.demo))
            draft.clear()
            nav.reset(Route.HOME, Route.MASTER_LOBBY)
        }
    }
    Page(
        bottom = {
            Row {
                Hint("$count / ${draft.needed} missions selected", Modifier.weight(1f), size = 12.sp)
                when {
                    count < draft.needed -> Hint("${draft.needed - count} more needed", color = Colors.amber, size = 12.sp)
                    count > draft.needed -> Hint("${count - draft.needed} too many", color = Colors.red, size = 12.sp)
                }
            }
            ErrorBox(create.error)
            PrimaryButton(
                if (create.busy) "Opening room…" else "Open Room",
                enabled = full,
                busy = create.busy,
                onClick = { if (defaults.isEmpty()) open() else confirmDefaults = true },
            )
        },
        overlay = {
            if (adding || editing != null) {
                MissionSheet(
                    editing = editing,
                    newId = draft::newMissionId,
                    onSave = { mission ->
                        val at = draft.missions.indexOfFirst { it.id == mission.id }
                        if (at >= 0) {
                            draft.missions[at] = mission
                        } else {
                            draft.missions.add(0, mission)
                            draft.selected += mission.id
                        }
                        adding = false
                        editing = null
                    },
                    onClose = {
                        adding = false
                        editing = null
                    },
                )
            }
            if (confirmDefaults) {
                val names = defaults.take(3).joinToString { "\"${it.title}\"" } + if (defaults.size > 3) " and ${defaults.size - 3} more" else ""
                ConfirmDialog(
                    title = "Use default missions?",
                    text = if (defaults.size == 1) {
                        "1 of your missions is a default mission: $names. Open the room with it anyway?"
                    } else {
                        "${defaults.size} of your missions are default missions: $names. Open the room with them anyway?"
                    },
                    confirm = "Open Room",
                    onConfirm = {
                        confirmDefaults = false
                        open()
                    },
                    onDismiss = { confirmDefaults = false },
                )
            }
        },
    ) {
        BackLink("Room Setup", nav::back)
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Eyebrow("Step 2 of 2")
                Title("Choose Missions")
                Hint("Pick exactly ${draft.needed} missions for your ${draft.side}×${draft.side} board", Modifier.padding(top = 2.dp), size = 12.sp)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("$count/${draft.needed}", color = if (full) Colors.green else Colors.amber, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Hint("selected", size = 10.sp)
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(
            Modifier.fillMaxWidth().dashedBorder(Colors.primary.tint(0x60), 16.dp).clip(RoundedCornerShape(16.dp)).background(Colors.card)
                .tap { adding = true }.padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Create Mission", color = Colors.primary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(16.dp))
        val allOn = draft.missions.all { it.id in draft.selected }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Caption("Missions (${draft.missions.size})", Modifier.weight(1f))
            Text(
                if (allOn) "Clear selection" else "Select all",
                Modifier.padding(bottom = 8.dp).tap {
                    draft.selected.clear()
                    if (!allOn) draft.selected += draft.missions.map { it.id }
                },
                color = Colors.primary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            draft.missions.forEach { mission ->
                val on = mission.id in draft.selected
                MissionRow(
                    mission,
                    selected = on,
                    onToggle = { if (on) draft.selected.remove(mission.id) else draft.selected += mission.id },
                    onEdit = { editing = mission },
                    onRemove = { draft.remove(mission) },
                )
            }
        }
    }
}

/** Tapping the row picks it for the room. */
@Composable
private fun MissionRow(mission: Mission, selected: Boolean, onToggle: () -> Unit, onEdit: () -> Unit, onRemove: () -> Unit) {
    val style = mission.kind.style
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(if (selected) Colors.primary.tint(0x10) else Colors.card)
            .border(1.dp, if (selected) Colors.primary.tint(0x60) else Colors.line, shape).tap(onClick = onToggle).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(20.dp).clip(CircleShape).background(if (selected) Colors.primary else Colors.line), contentAlignment = Alignment.Center) {
            if (selected) Text("✓", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(10.dp))
        MissionIcon(mission, 36.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(mission.title, Modifier.weight(1f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("+${mission.points}", color = Colors.amber, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            val detail = when (val kind = mission.kind) {
                is MissionKind.Photo -> "Photo target · find it at the venue"
                is MissionKind.Booth -> "Booth · ${kind.boothName}"
                is MissionKind.Meet -> "Networking · meet ${kind.count} ${if (kind.count == 1) "player" else "players"}"
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (mission.isDefault()) {
                    Badge("Default", Colors.muted, 8.sp)
                    Spacer(Modifier.width(6.dp))
                }
                Text(detail, color = style.color, fontSize = 10.sp, maxLines = 1)
            }
        }
        Spacer(Modifier.width(8.dp))
        RowButton("✎", onEdit)
        Spacer(Modifier.width(6.dp))
        RowButton("✕", onRemove)
    }
}

@Composable
private fun RowButton(symbol: String, onClick: () -> Unit) {
    Box(Modifier.size(24.dp).clip(CircleShape).background(Colors.line).tap(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(symbol, color = Colors.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    }
}

/** A mission's tinted icon box; photo missions show their target, booths their logo, instead of the icon. */
@Composable
fun MissionIcon(mission: Mission, size: Dp) {
    val style = mission.kind.style
    val shape = RoundedCornerShape(12.dp)
    val kind = mission.kind
    when {
        kind is MissionKind.Booth && kind.logo.isNotEmpty() -> BoothLogo(kind.logo, Modifier.size(size), shape, zoom = true)
        else -> Box(Modifier.size(size).clip(shape).background(style.color.tint(0x18)), contentAlignment = Alignment.Center) {
            if (kind is MissionKind.Photo && kind.preview.isNotEmpty()) {
                TargetPreview(kind.preview, Modifier.fillMaxSize(), zoom = true)
            } else {
                Text(style.icon, fontSize = (size.value * 0.45f).sp, lineHeight = 1.em)
            }
        }
    }
}

/**
 * A booth's logo on a white tile, as printed logos usually are; transparent logos arrive on white.
 * With [zoom], a tap opens it full screen.
 */
@Composable
fun BoothLogo(base64Jpeg: String, modifier: Modifier, shape: Shape = RoundedCornerShape(16.dp), zoom: Boolean = false) {
    var open by remember { mutableStateOf(false) }
    Box(modifier.clip(shape).background(Color.White).then(if (zoom) Modifier.tap { open = true } else Modifier), contentAlignment = Alignment.Center) {
        TargetPreview(base64Jpeg, Modifier.fillMaxSize(0.84f), ContentScale.Fit, description = "Booth logo")
    }
    if (open) PhotoViewer(base64Jpeg, "Booth logo") { open = false }
}

private fun Modifier.dashedBorder(color: Color, radius: Dp): Modifier = drawBehind {
    val r = radius.toPx()
    drawRoundRect(
        color = color,
        cornerRadius = CornerRadius(r, r),
        style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))),
    )
}

/** The kinds of mission the sheet makes; [sample] gives each its look, [titleHint] its example title. */
private enum class NewKind(val label: String, val sample: MissionKind, val titleHint: String) {
    PHOTO("Photo target", MissionKind.Photo(emptyList(), ""), "e.g. Find the giant mascot…"),
    BOOTH("Booth QR", MissionKind.Booth("", ""), "e.g. Taste a brew at Kopi Nusantara…"),
    MEET("Meet players", MissionKind.Meet(1), "e.g. Meet someone who codes…"),
}

/** The prototype's "Custom Mission" bottom sheet, for our kinds of mission; given [editing], it changes that one. */
@Composable
private fun MissionSheet(editing: Mission?, newId: () -> String, onSave: (Mission) -> Unit, onClose: () -> Unit) {
    val old = editing?.kind
    var title by remember { mutableStateOf(editing?.title.orEmpty()) }
    var type by remember {
        mutableStateOf(
            when (old) {
                is MissionKind.Booth -> NewKind.BOOTH
                is MissionKind.Meet -> NewKind.MEET
                else -> NewKind.PHOTO
            },
        )
    }
    var boothName by remember { mutableStateOf((old as? MissionKind.Booth)?.boothName.orEmpty()) }
    var points by remember { mutableIntStateOf(editing?.points ?: 10) }
    var meetCount by remember { mutableIntStateOf((old as? MissionKind.Meet)?.count ?: 3) }
    var target by remember { mutableStateOf(old as? MissionKind.Photo) }
    var logo by remember { mutableStateOf((old as? MissionKind.Booth)?.logo.orEmpty()) }
    val pick = rememberPhotoPicker { picture ->
        when {
            picture == null -> {}
            type == NewKind.PHOTO -> {
                val reference = imageDescriptor(picture.argb, picture.width, picture.height, focus = picture.aimedAt)
                target = MissionKind.Photo(reference.toList(), Base64.encode(picture.jpeg))
            }
            else -> logo = Base64.encode(picture.jpeg)
        }
    }
    val kind: MissionKind? = when (type) {
        NewKind.PHOTO -> target
        NewKind.BOOTH -> boothName.trim().takeIf { it.isNotEmpty() }?.let { MissionKind.Booth("", it, logo) }
        NewKind.MEET -> MissionKind.Meet(meetCount)
    }
    val ready = title.isNotBlank() && kind != null
    BackHandler(onBack = onClose)

    Box(
        Modifier.fillMaxSize().background(Color(0x900A0A1A)).tap(onClick = onClose)
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars)), // stays above the keyboard
        contentAlignment = Alignment.BottomCenter,
    ) {
        val shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        // Pulling the header down drags the sheet; let go far or fast enough and it closes, else it springs back.
        var dragY by remember { mutableFloatStateOf(0f) }
        val closeAt = with(LocalDensity.current) { 120.dp.toPx() }
        val pull = Modifier.draggable(
            rememberDraggableState { dragY = (dragY + it).coerceAtLeast(0f) },
            Orientation.Vertical,
            onDragStopped = { velocity ->
                if (dragY > closeAt || velocity > 1500f) onClose() else animate(dragY, 0f) { v, _ -> dragY = v }
            },
        )
        Column(
            Modifier.offset { IntOffset(0, dragY.roundToInt()) }
                .fillMaxWidth().heightIn(max = 640.dp).clip(shape).background(Colors.card).tap {},
        ) {
            Column(pull.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 12.dp)) {
                Box(Modifier.align(Alignment.CenterHorizontally).size(40.dp, 4.dp).clip(CircleShape).background(Colors.line))
                Spacer(Modifier.height(16.dp))
                Text(if (editing == null) "New Mission" else "Edit Mission", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Colors.line))
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp)) {
                Caption("Mission title")
                Field(title, { title = it.take(30) }, type.titleHint, background = Colors.page)
                Spacer(Modifier.height(16.dp))
                Caption("Mission type")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NewKind.entries.forEach { option ->
                        val style = option.sample.style
                        val on = type == option
                        val box = RoundedCornerShape(12.dp)
                        Column(
                            Modifier.weight(1f).clip(box).background(if (on) style.color.tint(0x18) else Colors.page)
                                .border(1.dp, if (on) style.color.tint(0x50) else Colors.line, box)
                                .tap { type = option }.padding(vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(style.icon, fontSize = 20.sp)
                            Text(
                                option.label,
                                color = if (on) style.color else Colors.muted,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                if (type == NewKind.MEET) {
                    NumberRow("Players to meet", meetCount) { meetCount = it.coerceIn(1, 10) }
                    Hint(
                        "Each player opens My QR on their board, and the others take a photo of it. Good for networking.",
                        Modifier.padding(top = 8.dp),
                        size = 12.sp,
                    )
                } else if (type == NewKind.PHOTO) {
                    Caption("Target photo")
                    val picked = target
                    if (picked != null) {
                        TargetPreview(picked.preview, Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(12.dp)), zoom = true)
                        Text("Retake", Modifier.padding(top = 8.dp).tap { pick(PhotoSource.CAMERA) }, color = Colors.primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SheetOption("📷", "Take photo", Modifier.weight(1f)) { pick(PhotoSource.CAMERA) }
                            SheetOption("🖼️", "Gallery", Modifier.weight(1f)) { pick(PhotoSource.GALLERY) }
                        }
                    }
                    Hint("Players find this object at the venue and photograph it.", Modifier.padding(top = 8.dp), size = 12.sp)
                } else {
                    Caption("Booth name")
                    Field(boothName, { boothName = it.take(30) }, "e.g. Kopi Nusantara", background = Colors.page)
                    Hint("The booth keeper shows a single-use QR to each player who finishes their challenge.", Modifier.padding(top = 8.dp), size = 12.sp)
                    Spacer(Modifier.height(16.dp))
                    Caption("Booth logo (optional)")
                    if (logo.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            BoothLogo(logo, Modifier.size(72.dp), zoom = true)
                            Spacer(Modifier.width(16.dp))
                            Text("Change", Modifier.tap { pick(PhotoSource.GALLERY) }, color = Colors.primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.width(16.dp))
                            Text("Remove", Modifier.tap { logo = "" }, color = Colors.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SheetOption("📷", "Take photo", Modifier.weight(1f)) { pick(PhotoSource.CAMERA) }
                            SheetOption("🖼️", "Gallery", Modifier.weight(1f)) { pick(PhotoSource.GALLERY) }
                        }
                    }
                    Hint("Players see it on the booth's mission.", Modifier.padding(top = 8.dp), size = 12.sp)
                }
                Spacer(Modifier.height(16.dp))
                NumberRow("Points", points, step = 5) { points = it.coerceIn(5, 100) }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Colors.line))
            Box(Modifier.padding(horizontal = 24.dp, vertical = 16.dp)) {
                PrimaryButton(if (editing == null) "Add to Room" else "Save Changes", enabled = ready, onClick = {
                    val id = editing?.id ?: newId()
                    val finalKind = when (kind) {
                        is MissionKind.Booth -> kind.copy(boothId = "booth-$id")
                        else -> checkNotNull(kind)
                    }
                    onSave(Mission(id, title.trim(), points, finalKind))
                })
            }
        }
    }
}

@Composable
private fun SheetOption(icon: String, label: String, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier.clip(shape).background(Colors.page).border(1.dp, Colors.line, shape).tap(onClick = onClick).padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(icon, fontSize = 20.sp)
        Text(label, color = Colors.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** A label with − and + buttons; [onChange] gets the value one [step] away, to clamp as it likes. */
@Composable
private fun NumberRow(label: String, value: Int, step: Int = 1, onChange: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Colors.page).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), fontSize = 12.sp, fontWeight = FontWeight.Medium)
        Stepper("−") { onChange(value - step) }
        Text("$value", Modifier.width(56.dp), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Stepper("+") { onChange(value + step) }
    }
}

@Composable
private fun Stepper(symbol: String, onClick: () -> Unit) {
    Box(Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).background(Colors.line).tap(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(symbol, fontWeight = FontWeight.Bold)
    }
}

/** Polls the hosted room's leaderboard (also the lobby list) while the screen is visible. */
@Composable
private fun rememberHostedBoard(model: AppModel): Pair<Leaderboard?, Boolean> {
    var board by remember { mutableStateOf<Leaderboard?>(null) }
    var offline by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            offline = try {
                board = model.hostedLeaderboard()
                false
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                true
            }
            delay(POLL_MS.milliseconds)
        }
    }
    return board to offline
}

@Composable
fun MasterLobbyScreen(model: AppModel, nav: Nav) {
    val hosted = model.saved.hosted ?: return
    val (board, offline) = rememberHostedBoard(model)
    val start = rememberAction()
    val close = rememberAction()
    var confirmClose by remember { mutableStateOf(false) }
    LaunchedEffect(board?.started) {
        if (board?.started == true) {
            model.markHostedStarted()
            nav.replace(Route.DASHBOARD)
        }
    }
    val players = board?.standings.orEmpty()
    val readyCount = players.count { it.ready }

    Page(
        bottom = {
            ErrorBox(start.error ?: close.error)
            PrimaryButton(
                when {
                    start.busy -> "Starting…"
                    players.isEmpty() -> "Waiting for players…"
                    else -> "🚀 Start Game Now"
                },
                enabled = players.isNotEmpty(),
                busy = start.busy,
                onClick = {
                    start.run {
                        model.startHostedRoom()
                        nav.replace(Route.DASHBOARD)
                    }
                },
            )
            DangerButton(if (close.busy) "Closing…" else "🔒 Close Room", busy = close.busy, onClick = { confirmClose = true })
            Hint("Players can join even after you start the game", Modifier.fillMaxWidth(), color = Colors.dim, size = 10.sp, align = TextAlign.Center)
        },
        overlay = {
            if (confirmClose) {
                ConfirmDialog(
                    title = "Close this room?",
                    text = "Nobody has played yet. Players in the lobby are sent home and the code stops working.",
                    confirm = "Close Room",
                    onConfirm = {
                        confirmClose = false
                        close.run {
                            model.closeHostedRoom()
                            model.forgetHostedRoom()
                            nav.reset(Route.HOME)
                        }
                    },
                    onDismiss = { confirmClose = false },
                )
            }
        },
    ) {
        BackLink("Home", nav::back)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Title(hosted.name, 20.sp)
                Hint("Room open · players can join now", size = 12.sp)
            }
            StatusPill("OPEN", Colors.green)
        }
        Spacer(Modifier.height(16.dp))
        RoomCodeCard(hosted.room.code)
        if (offline) Hint("⚠ Offline · the player list may be out of date", Modifier.padding(top = 8.dp), color = Colors.red, size = 12.sp)
        BoothCodes(hosted.room.booths)
        Spacer(Modifier.height(16.dp))
        Row(Modifier.padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Players in room", Modifier.weight(1f), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Spinner(size = 14.dp)
            Spacer(Modifier.width(6.dp))
            Hint("${players.size} joined", size = 12.sp)
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (players.isEmpty()) {
                Hint("Share the code above. Players appear here as they join.", Modifier.fillMaxWidth().padding(vertical = 16.dp), color = Colors.dim, size = 12.sp, align = TextAlign.Center)
            }
            players.take(50).forEach { LobbyRow(it, mine = false) }
            if (players.size > 50) Hint("+${players.size - 50} more players", Modifier.fillMaxWidth(), size = 12.sp, align = TextAlign.Center)
        }
        Spacer(Modifier.height(16.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Colors.page).border(1.dp, Colors.line, RoundedCornerShape(12.dp)).padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(Modifier.padding(bottom = 6.dp)) {
                Hint("Ready", Modifier.weight(1f), size = 12.sp)
                val allReady = players.isNotEmpty() && readyCount == players.size
                Text("$readyCount / ${players.size}", color = if (allReady) Colors.green else Colors.amber, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            ProgressBar(if (players.isEmpty()) 0f else readyCount.toFloat() / players.size, Colors.green)
        }
    }
}

@Composable
private fun RoomCodeCard(code: String) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(2_000.milliseconds)
            copied = false
        }
    }
    Panel(border = Colors.primary.tint(0x30)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("ROOM CODE", color = Colors.muted, fontSize = 10.sp, letterSpacing = 0.05.em)
                Text(code, color = Colors.primary, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.3.em)
            }
            Text(
                if (copied) "✓ Copied!" else "Copy",
                Modifier.clip(RoundedCornerShape(12.dp)).background(if (copied) Colors.green.tint(0x20) else Colors.primary.tint(0x20))
                    .tap {
                        scope.launch { clipboard.setClipEntry(plainText(code)) }
                        copied = true
                    }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                color = if (copied) Colors.green else Colors.primary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

/** Each booth's code, for the Room Master to hand to that booth's keeper. */
@Composable
private fun BoothCodes(booths: List<BoothAccess>) {
    if (booths.isEmpty()) return
    Spacer(Modifier.height(12.dp))
    Panel {
        Caption("Booth codes · give each to its keeper")
        booths.forEach { booth ->
            Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("🏪", fontSize = 14.sp)
                Spacer(Modifier.width(8.dp))
                Text(booth.boothName, Modifier.weight(1f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(booth.code, color = Colors.primary, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.15.em)
            }
        }
    }
}

@Composable
fun DashboardScreen(model: AppModel, nav: Nav) {
    val hosted = model.saved.hosted ?: return
    val (board, offline) = rememberHostedBoard(model)
    val close = rememberAction()
    var confirmClose by remember { mutableStateOf(false) }

    if (board?.closed == true) {
        RoomClosedView(board, nav) {
            model.forgetHostedRoom()
            nav.reset(Route.HOME)
        }
        return
    }
    val standings = board?.standings.orEmpty()
    Page(
        bottom = {
            ErrorBox(close.error)
            DangerButton(if (close.busy) "Closing…" else "🔒 Close Room & End Game", busy = close.busy, onClick = { confirmClose = true })
        },
        overlay = {
            if (confirmClose) {
                ConfirmDialog(
                    title = "End the game?",
                    text = "Players can't complete missions after this. Results they completed before now still count if they sync within 30 minutes.",
                    confirm = "End Game",
                    onConfirm = {
                        confirmClose = false
                        close.run { model.closeHostedRoom() }
                    },
                    onDismiss = { confirmClose = false },
                )
            }
        },
    ) {
        BackLink("Home", nav::back)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Hint("${hosted.name} · ${hosted.room.code}", size = 10.sp)
                Title("👑 Room Master View", 20.sp)
            }
            StatusPill("LIVE", Colors.green, background = Colors.green.tint(0x20))
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Stat("${standings.size}", "Players", Modifier.weight(1f))
            Stat("${standings.count { it.completed > 0 }}", "Active", Modifier.weight(1f))
        }
        Spacer(Modifier.height(16.dp))
        ScoringLegend(hosted.missions, hosted.lineBonus)
        if (offline) Hint("⚠ Offline · showing the last standings", Modifier.padding(top = 8.dp), color = Colors.red, size = 12.sp)
        Row(Modifier.padding(top = 16.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Caption("Live leaderboard", Modifier.weight(1f).padding(top = 8.dp))
            Spinner(size = 12.dp)
            Spacer(Modifier.width(4.dp))
            Hint("auto-refresh", color = Colors.dim, size = 10.sp)
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (standings.isEmpty()) Hint("Waiting for players to start…", Modifier.fillMaxWidth().padding(vertical = 32.dp), color = Colors.dim, align = TextAlign.Center)
            val missionCount = board?.missionCounts?.size ?: hosted.missions.size // rooms saved by older versions kept no missions
            standings.forEachIndexed { i, s -> StandingRow(i, s, missionCount, mine = false, scoreColor = Colors.amber) }
        }
        if (board != null && hosted.missions.isNotEmpty()) {
            Caption("Completions per mission", Modifier.padding(top = 24.dp))
            Panel(padding = 12.dp) {
                hosted.missions.forEach { mission ->
                    Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        MissionIcon(mission, 28.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(mission.title, Modifier.weight(1f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${board.missionCounts[mission.id] ?: 0}", color = mission.kind.style.color, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        BoothCodes(hosted.room.booths)
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(Colors.card).padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        Hint(label, size = 12.sp)
    }
}

/** The prototype's end screen: a lock, the top three, and the way home. */
@Composable
private fun RoomClosedView(board: Leaderboard, nav: Nav, onForget: () -> Unit) {
    Page(arrangement = Arrangement.Center) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("🔒", fontSize = 48.sp)
            Spacer(Modifier.height(16.dp))
            Title("Room Closed")
            Hint("The game has ended. Final standings:", Modifier.padding(top = 8.dp), align = TextAlign.Center)
            Hint(
                "Results completed before the end still count if they sync within 30 minutes.",
                Modifier.padding(top = 4.dp, bottom = 32.dp),
                color = Colors.dim,
                size = 12.sp,
                align = TextAlign.Center,
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (board.standings.isEmpty()) Hint("Nobody played.", color = Colors.dim)
                board.standings.take(3).forEachIndexed { i, s ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Colors.card).padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(listOf("🥇", "🥈", "🥉")[i], fontSize = 24.sp)
                        Spacer(Modifier.width(12.dp))
                        Avatar(s.avatar)
                        Spacer(Modifier.width(12.dp))
                        Text(s.name, Modifier.weight(1f), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text("${s.score} pts", color = Colors.amber, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
            Spacer(Modifier.height(32.dp))
            PrimaryButton("Back to Home", onClick = { nav.reset(Route.HOME) })
            Text("Forget this room", Modifier.padding(top = 16.dp).tap(onClick = onForget), color = Colors.dim, fontSize = 12.sp)
        }
    }
}
