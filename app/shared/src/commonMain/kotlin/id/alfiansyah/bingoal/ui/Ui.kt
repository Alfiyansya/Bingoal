package id.alfiansyah.bingoal.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import id.alfiansyah.bingoal.Appearance
import id.alfiansyah.bingoal.MissionKind
import id.alfiansyah.bingoal.data.ApiException
import id.alfiansyah.bingoal.resources.Res
import id.alfiansyah.bingoal.resources.poppins_bold
import id.alfiansyah.bingoal.resources.poppins_medium
import id.alfiansyah.bingoal.resources.poppins_regular
import id.alfiansyah.bingoal.resources.poppins_semibold
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.Font
import kotlin.coroutines.cancellation.CancellationException

// The look of the Figma Make prototype "Bingoal": deep indigo, electric blue, amber highlights.
// The light look keeps the brand colours and darkens the accents so text on white stays readable.
object Colors {
    /** Set by [BingoalTheme]; every colour below follows it, so screens recompose when it changes. */
    var dark by mutableStateOf(true)
        internal set

    val page get() = if (dark) Color(0xFF0F0E1E) else Color(0xFFF4F5FB)
    val card get() = if (dark) Color(0xFF1F1F39) else Color(0xFFFFFFFF)
    val line get() = if (dark) Color(0xFF2A2A4A) else Color(0xFFE1E3EF)
    val text get() = if (dark) Color.White else Color(0xFF16162B)
    val muted get() = if (dark) Color(0xFF858597) else Color(0xFF6E6E85)
    val dim get() = if (dark) Color(0xFF4A4A6A) else Color(0xFFA3A3BA)
    val primary = Color(0xFF3D5CFF)
    val primaryEnd = Color(0xFF6B7FFF)
    val amber get() = if (dark) Color(0xFFFFD166) else Color(0xFFE09A00)
    val orange = Color(0xFFFF9F1C)
    val green get() = if (dark) Color(0xFF06D6A0) else Color(0xFF079E77)
    val red get() = if (dark) Color(0xFFFF6B6B) else Color(0xFFE5484D)
    val violet get() = if (dark) Color(0xFFA78BFA) else Color(0xFF7B5CE6)
    val silver get() = if (dark) Color(0xFFC0C0C0) else Color(0xFF8E96A0)
    val bronze = Color(0xFFCD7F32)
}

/** The prototype's `#rrggbbaa` colours: [alpha] is the last two hex digits, e.g. `0x18`. */
fun Color.tint(alpha: Int): Color = copy(alpha = alpha / 255f)

val primaryBrush = Brush.linearGradient(listOf(Colors.primary, Colors.primaryEnd))
val amberBrush get() = Brush.linearGradient(listOf(Colors.amber, Colors.orange))

/** A coloured halo around the element, like CSS `box-shadow: 0 0 <radius> <color>`. */
fun Modifier.glow(color: Color, radius: Dp, shape: Shape): Modifier = dropShadow(shape, Shadow(radius = radius, color = color))

/** Clickable with the prototype's press feedback (shrinks a little) instead of a ripple. */
fun Modifier.tap(enabled: Boolean = true, onClick: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    graphicsLayer {
        val scale = if (pressed) 0.95f else 1f
        scaleX = scale
        scaleY = scale
    }.clickable(source, indication = null, enabled = enabled, onClick = onClick)
}

/** Light, dark, or [Appearance.SYSTEM] to follow the phone's own setting. */
@Composable
fun BingoalTheme(appearance: Appearance, content: @Composable () -> Unit) {
    val dark = when (appearance) {
        Appearance.SYSTEM -> isSystemInDarkTheme()
        Appearance.LIGHT -> false
        Appearance.DARK -> true
    }
    if (Colors.dark != dark) Colors.dark = dark // before the screens below read the colours
    SystemBars(appearance, dark)
    val poppins = FontFamily(
        Font(Res.font.poppins_regular, FontWeight.Normal),
        Font(Res.font.poppins_medium, FontWeight.Medium),
        Font(Res.font.poppins_semibold, FontWeight.SemiBold),
        Font(Res.font.poppins_bold, FontWeight.Bold),
        Font(Res.font.poppins_bold, FontWeight.ExtraBold),
    )
    val base = Typography()
    val typography = Typography(
        displayLarge = base.displayLarge.copy(fontFamily = poppins),
        displayMedium = base.displayMedium.copy(fontFamily = poppins),
        displaySmall = base.displaySmall.copy(fontFamily = poppins),
        headlineLarge = base.headlineLarge.copy(fontFamily = poppins),
        headlineMedium = base.headlineMedium.copy(fontFamily = poppins),
        headlineSmall = base.headlineSmall.copy(fontFamily = poppins),
        titleLarge = base.titleLarge.copy(fontFamily = poppins),
        titleMedium = base.titleMedium.copy(fontFamily = poppins),
        titleSmall = base.titleSmall.copy(fontFamily = poppins),
        // Every Text starts from bodyLarge; sizes are set per use, like the prototype's Tailwind classes.
        bodyLarge = TextStyle(fontFamily = poppins, fontSize = 14.sp, lineHeight = 1.4.em, color = Colors.text),
        bodyMedium = base.bodyMedium.copy(fontFamily = poppins),
        bodySmall = base.bodySmall.copy(fontFamily = poppins),
        labelLarge = base.labelLarge.copy(fontFamily = poppins),
        labelMedium = base.labelMedium.copy(fontFamily = poppins),
        labelSmall = base.labelSmall.copy(fontFamily = poppins),
    )
    val colors = (if (dark) darkColorScheme() else lightColorScheme()).copy(
        primary = Colors.primary,
        onPrimary = Color.White,
        background = Colors.page,
        onBackground = Colors.text,
        surface = Colors.card,
        onSurface = Colors.text,
        surfaceContainerHigh = Colors.card,
        onSurfaceVariant = Colors.muted,
        outline = Colors.line,
        error = Colors.red,
    )
    MaterialTheme(colorScheme = colors, typography = typography, content = content)
}

@Composable
expect fun SystemBars(appearance: Appearance, dark: Boolean)

/**
 * A screen of the prototype: dark page, 24 dp side margins, scrolling [content], and an optional
 * [bottom] bar that stays put (the prototype's fixed buttons). [overlay] draws above everything.
 */
@Composable
fun Page(
    bottom: (@Composable ColumnScope.() -> Unit)? = null,
    overlay: @Composable BoxScope.() -> Unit = {},
    arrangement: Arrangement.Vertical = Arrangement.Top,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(Modifier.fillMaxSize().background(Colors.page)) {
        Column(Modifier.align(Alignment.TopCenter).widthIn(max = 480.dp).fillMaxHeight().safeDrawingPadding()) {
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                Column(
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight)
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    verticalArrangement = arrangement,
                    content = content,
                )
            }
            if (bottom != null) {
                Column(
                    Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    content = bottom,
                )
            }
        }
        overlay()
    }
}

/** Lets an overlay (sheet, dialog) close on the system back gesture before the screen does. */
@Composable
fun BackHandler(enabled: Boolean = true, onBack: () -> Unit) {
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = enabled,
        onBackCompleted = onBack,
    )
}

@Composable
fun BackLink(label: String = "Back", onBack: () -> Unit) {
    Row(Modifier.padding(bottom = 16.dp).tap(onClick = onBack), verticalAlignment = Alignment.CenterVertically) {
        Text("‹", color = Colors.muted, fontSize = 20.sp, lineHeight = 1.em)
        Spacer(Modifier.width(8.dp))
        Text(label, color = Colors.muted, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun Title(text: String, size: TextUnit = 24.sp) = Text(text, fontSize = size, fontWeight = FontWeight.Bold)

@Composable
fun Hint(text: String, modifier: Modifier = Modifier, color: Color = Colors.muted, size: TextUnit = 14.sp, align: TextAlign? = null) =
    Text(text, modifier, color = color, fontSize = size, textAlign = align)

/** The small uppercase captions above fields and sections ("YOUR NAME"). */
@Composable
fun Caption(text: String, modifier: Modifier = Modifier, color: Color = Colors.muted) =
    Text(text.uppercase(), modifier.padding(bottom = 8.dp), color = color, fontSize = 12.sp, letterSpacing = 0.05.em)

/** "STEP 1 OF 2" above a title. */
@Composable
fun Eyebrow(text: String) =
    Text(text.uppercase(), color = Colors.primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.1.em)

private val buttonShape = RoundedCornerShape(16.dp)

/** The main call to action: blue gradient with a glow; greyed out while not [enabled]. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    busy: Boolean = false,
    brush: Brush = primaryBrush,
    glowColor: Color = Colors.primary,
) {
    Row(
        modifier
            .fillMaxWidth()
            .then(if (enabled) Modifier.glow(glowColor.tint(0x50), 20.dp, buttonShape) else Modifier)
            .clip(buttonShape)
            .background(if (enabled) brush else SolidColor(Colors.line))
            .tap(enabled = enabled && !busy, onClick = onClick)
            .padding(vertical = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (busy) {
            Spinner(Color.White)
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = if (enabled) Color.White else Colors.dim, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(buttonShape)
            .background(Colors.card)
            .border(1.dp, Colors.line, buttonShape)
            .tap(enabled = enabled, onClick = onClick)
            .padding(vertical = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, color = if (enabled) Colors.text else Colors.dim, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun DangerButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, busy: Boolean = false) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(buttonShape)
            .background(Colors.red.tint(0x18))
            .border(1.dp, Colors.red.tint(0x30), buttonShape)
            .tap(enabled = !busy, onClick = onClick)
            .padding(vertical = 14.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (busy) {
            Spinner(Colors.red)
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = Colors.red, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

/** A rounded card: the prototype's `#1f1f39` panel with a hairline border. */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    border: Color = Colors.line,
    background: Color = Colors.card,
    padding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier.fillMaxWidth().clip(shape).background(background).border(1.dp, border, shape).padding(padding),
        content = content,
    )
}

/** A text field in the prototype's style. */
@Composable
fun Field(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    background: Color = Colors.card,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.Sentences,
) {
    val shape = RoundedCornerShape(16.dp)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = TextStyle(color = Colors.text, fontSize = 14.sp, fontWeight = FontWeight.Medium, fontFamily = MaterialTheme.typography.bodyLarge.fontFamily),
        cursorBrush = SolidColor(Colors.primary),
        keyboardOptions = KeyboardOptions(capitalization = capitalization),
        modifier = modifier.fillMaxWidth(),
        decorationBox = { field ->
            Box(Modifier.clip(shape).background(background).border(1.dp, Colors.line, shape).padding(horizontal = 16.dp, vertical = 14.dp)) {
                if (value.isEmpty()) Text(placeholder, color = Colors.dim, fontSize = 14.sp)
                field()
            }
        },
    )
}

/** The big centred room/booth code input ("XXXXXX"). */
@Composable
fun CodeInput(code: String, error: Boolean, onChange: (String) -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    val style = TextStyle(
        color = Colors.text,
        fontSize = 34.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 0.3.em,
        textAlign = TextAlign.Center,
        fontFamily = MaterialTheme.typography.bodyLarge.fontFamily,
    )
    BasicTextField(
        value = code,
        onValueChange = { onChange(cleanCode(it)) },
        singleLine = true,
        textStyle = style,
        cursorBrush = SolidColor(Colors.primary),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
        modifier = Modifier.fillMaxWidth(),
        decorationBox = { field ->
            Box(
                Modifier
                    .clip(shape)
                    .background(Colors.card)
                    .border(if (error) 2.dp else 1.dp, if (error) Colors.red.tint(0x50) else Colors.line, shape)
                    .padding(horizontal = 16.dp, vertical = 18.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (code.isEmpty()) Text("XXXXXX", style = style.copy(color = Colors.dim))
                field()
            }
        },
    )
}

/** A status pill with a pulsing dot, e.g. OPEN, LIVE, WAITING. */
@Composable
fun StatusPill(text: String, color: Color, background: Color = Colors.card) {
    val pulse by rememberInfiniteTransition().animateFloat(
        initialValue = 1f,
        targetValue = 0.4f,
        animationSpec = infiniteRepeatable(tween(1000), RepeatMode.Reverse),
    )
    Row(
        Modifier.clip(CircleShape).background(background).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).alpha(pulse).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(text, color = color, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** A small tinted badge ("Ready", "⚡×2"). */
@Composable
fun Badge(text: String, color: Color, size: TextUnit = 9.sp) {
    Text(
        text,
        Modifier.clip(CircleShape).background(color.tint(0x20)).padding(horizontal = 8.dp, vertical = 2.dp),
        color = color,
        fontSize = size,
        fontWeight = FontWeight.Bold,
    )
}

@Composable
fun Avatar(emoji: String, size: Dp = 36.dp, background: Color = Colors.line) {
    Box(Modifier.size(size).clip(CircleShape).background(background), contentAlignment = Alignment.Center) {
        Text(emoji, fontSize = (size.value * 0.5f).sp, lineHeight = 1.em)
    }
}

@Composable
fun Spinner(color: Color = Colors.primary, size: Dp = 16.dp) =
    CircularProgressIndicator(Modifier.size(size), color = color, strokeWidth = 2.dp, trackColor = Color.Transparent)

@Composable
fun ProgressBar(fraction: Float, color: Color, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(Colors.line)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().clip(CircleShape).background(color))
    }
}

/** A red notice box; nothing when [message] is null. */
@Composable
fun ErrorBox(message: String?) {
    if (message == null) return
    val shape = RoundedCornerShape(12.dp)
    Text(
        message,
        Modifier.fillMaxWidth().clip(shape).background(Colors.red.tint(0x18)).border(1.dp, Colors.red.tint(0x30), shape)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        color = Colors.red,
        fontSize = 12.sp,
        textAlign = TextAlign.Center,
    )
}

/** How a mission type looks everywhere: icon, name and accent colour. */
class KindStyle(val icon: String, val label: String, val color: Color, val action: String)

val MissionKind.style: KindStyle
    get() = when (this) {
        is MissionKind.Photo -> KindStyle("📷", "Photo", Colors.red, "Take Photo")
        is MissionKind.Booth -> KindStyle("🏪", "Booth", Colors.violet, "Scan Booth QR")
        is MissionKind.Meet -> KindStyle("🤝", "Meet", Colors.green, "Scan Their QR")
    }

/** Runs a server call from a button, tracking whether it's busy and what went wrong. */
class Action(private val scope: CoroutineScope) {
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    fun run(block: suspend () -> Unit) {
        if (busy) return
        scope.launch {
            busy = true
            error = null
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiException) {
                error = e.message
            } catch (_: Exception) {
                error = "Couldn't reach the server. Check your connection and try again."
            } finally {
                busy = false
            }
        }
    }
}

@Composable
fun rememberAction(): Action {
    val scope = rememberCoroutineScope()
    return remember { Action(scope) }
}

/** Room and booth codes use this alphabet, so typing anything else is ignored. */
fun cleanCode(text: String): String = text.uppercase().filter { it in "ABCDEFGHJKLMNPQRSTUVWXYZ23456789" }.take(6)
