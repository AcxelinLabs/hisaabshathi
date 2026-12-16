package com.acxelinlabs.hisaabsaathi.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acxelinlabs.hisaabsaathi.R
import com.acxelinlabs.hisaabsaathi.core.Lang

/*
 * Look: a wage slip ("parchi") kept in a green ledger book. Deep green carries structure
 * and text, marigold is reserved for the one thing to press (the mic), and red is used
 * only for money still owed, so colour always means something.
 */
val Ink = Color(0xFF14432A)          // deep ledger green: bars, headings, body text
val InkSoft = Color(0xFF4F6B5A)      // secondary text, 5.6:1 on Paper
val Chalk = Color(0xFFEFF4EE)        // screen background, a faint green-grey
val Paper = Color(0xFFFFFFFF)
val Marigold = Color(0xFFF2A900)
val Sindoor = Color(0xFFC62828)
val Leaf = Color(0xFF1E7B3C)         // money earned
val Rule = Color(0xFFC5D3C8)
val InkWash = Color(0xFFDCEADF)      // quoted speech, quiet surfaces
val InkRaised = Color(0xFF235C3B)    // a control sitting on the green background
val Notice = Color(0xFFFFF4D1)       // spoken answers and things to double-check
val NoticeInk = Color(0xFF6B5200)    // text on Notice; 7:1 contrast

// Names kept for the semantic roles used across the screens.
val Green = Leaf
val Red = Sindoor
val Amber = Marigold
val GreenLight = InkWash

val AppColors = lightColorScheme(
    primary = Ink, onPrimary = Color.White, primaryContainer = InkWash, onPrimaryContainer = Ink,
    secondary = Marigold, onSecondary = Ink, secondaryContainer = Marigold, onSecondaryContainer = Ink,
    error = Sindoor, background = Chalk, onBackground = Ink, surface = Paper, onSurface = Ink,
    surfaceVariant = Color(0xFFE2ECE4), onSurfaceVariant = InkSoft, outline = Color(0xFF93AC9A),
    // Menus, dialogs and sheets are paper, like the rest of the app (not Material's lavender).
    surfaceContainerLowest = Paper, surfaceContainerLow = Paper, surfaceContainer = Paper,
    surfaceContainerHigh = Paper, surfaceContainerHighest = Color(0xFFE2ECE4),
    surfaceBright = Paper, surfaceDim = Chalk, surfaceTint = Color.Transparent,
    inverseSurface = Ink, inverseOnSurface = Color.White, inversePrimary = Marigold,
)

/** Warm forest night palette for 9 PM dim-room logging (never harsh pure black). */
val DarkBg = Color(0xFF0E1C14)
val DarkBar = Color(0xFF0A150F)
val DarkSurface = Color(0xFF172B1F)
val DarkSurfaceHigh = Color(0xFF20392A)
val DarkInk = Color(0xFFEBF2EC)
val DarkInkSoft = Color(0xFFA6BCAE)
val DarkRule = Color(0xFF2E4B39)
val DarkWash = Color(0xFF1F3B2B)
val DarkNotice = Color(0xFF33290E)
val DarkNoticeInk = Color(0xFFFBE39E)
val DarkLeaf = Color(0xFF66D18B)
val DarkSindoor = Color(0xFFFF7A7A)
val DarkMarigold = Color(0xFFF5B318)
val DarkPrimaryBtn = Color(0xFF276341)
val SecondaryBtn = Color(0xFF245668)     // deep slate-teal: distinct secondary action (Type, PDF, Restore, Edit)
val DarkSecondaryBtn = Color(0xFF2F6E85)
// Distinct, accessible money-type colors across Talk (Home), Ledger, Review & Hisaab:
val AdvanceAmber = Color(0xFFB26A00)     // warm ochre/amber: Advances
val DarkAdvanceAmber = Color(0xFFFFB74D)
val LoanIndigo = Color(0xFF5E35B1)       // deep indigo/purple: Loan / Udhar
val DarkLoanIndigo = Color(0xFFB39DDB)
val ReceivedTeal = Color(0xFF00695C)     // deep teal: Wages received
val DarkReceivedTeal = Color(0xFF4DB6AC)

val AppDarkColors = darkColorScheme(
    primary = DarkLeaf, onPrimary = DarkBg, primaryContainer = DarkWash, onPrimaryContainer = DarkInk,
    secondary = DarkMarigold, onSecondary = DarkBg, secondaryContainer = DarkMarigold, onSecondaryContainer = DarkBg,
    error = DarkSindoor, background = DarkBg, onBackground = DarkInk, surface = DarkSurface, onSurface = DarkInk,
    surfaceVariant = DarkSurfaceHigh, onSurfaceVariant = DarkInkSoft, outline = Color(0xFF476B55),
    surfaceContainerLowest = DarkBg, surfaceContainerLow = DarkSurface, surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurfaceHigh, surfaceContainerHighest = Color(0xFF294836),
    surfaceBright = DarkSurfaceHigh, surfaceDim = DarkBg, surfaceTint = Color.Transparent,
    inverseSurface = DarkInk, inverseOnSurface = DarkBg, inversePrimary = DarkMarigold,
)

@Immutable
data class HisaabPalette(
    val dark: Boolean,
    val ink: Color,
    val inkSoft: Color,
    val chalk: Color,
    val paper: Color,
    val rule: Color,
    val inkWash: Color,
    val notice: Color,
    val noticeInk: Color,
    val leaf: Color,
    val sindoor: Color,
    val advanceTint: Color,
    val loanTint: Color,
    val receivedTint: Color,
    val bar: Color,
    val onBar: Color,
    val primaryBtn: Color,
    val secondaryBtn: Color,
    val marigold: Color,
    val onMarigold: Color,
)

val LightPalette = HisaabPalette(
    dark = false,
    ink = Ink,
    inkSoft = InkSoft,
    chalk = Chalk,
    paper = Paper,
    rule = Rule,
    inkWash = InkWash,
    notice = Notice,
    noticeInk = NoticeInk,
    leaf = Leaf,
    sindoor = Sindoor,
    advanceTint = AdvanceAmber,
    loanTint = LoanIndigo,
    receivedTint = ReceivedTeal,
    bar = Ink,
    onBar = Color.White,
    primaryBtn = Ink,
    secondaryBtn = SecondaryBtn,
    marigold = Marigold,
    onMarigold = Ink,
)

val DarkPalette = HisaabPalette(
    dark = true,
    ink = DarkInk,
    inkSoft = DarkInkSoft,
    chalk = DarkBg,
    paper = DarkSurface,
    rule = DarkRule,
    inkWash = DarkWash,
    notice = DarkNotice,
    noticeInk = DarkNoticeInk,
    leaf = DarkLeaf,
    sindoor = DarkSindoor,
    advanceTint = DarkAdvanceAmber,
    loanTint = DarkLoanIndigo,
    receivedTint = DarkReceivedTeal,
    bar = DarkBar,
    onBar = DarkInk,
    primaryBtn = DarkPrimaryBtn,
    secondaryBtn = DarkSecondaryBtn,
    marigold = DarkMarigold,
    onMarigold = DarkBg,
)

val LocalHisaabPalette = staticCompositionLocalOf { LightPalette }

/** Active adaptive palette (switches cleanly between warm daylight paper and warm forest night). */
val Pal: HisaabPalette
    @Composable get() = LocalHisaabPalette.current

/** Anek is one type family drawn for every script the app speaks, so all six languages look alike. */
private fun anek(regular: Int, semi: Int, extra: Int) = FontFamily(
    Font(regular, FontWeight.Normal), Font(semi, FontWeight.Medium),
    Font(semi, FontWeight.SemiBold), Font(extra, FontWeight.Bold), Font(extra, FontWeight.ExtraBold),
)

fun fontFor(lang: Lang): FontFamily = when (lang) {
    Lang.HI -> anek(R.font.anek_devanagari_400, R.font.anek_devanagari_600, R.font.anek_devanagari_800)
    Lang.OR -> anek(R.font.anek_odia_400, R.font.anek_odia_600, R.font.anek_odia_800)
    Lang.TE -> anek(R.font.anek_telugu_400, R.font.anek_telugu_600, R.font.anek_telugu_800)
    Lang.KN -> anek(R.font.anek_kannada_400, R.font.anek_kannada_600, R.font.anek_kannada_800)
    Lang.TA -> anek(R.font.anek_tamil_400, R.font.anek_tamil_600, R.font.anek_tamil_800)
    Lang.EN -> anek(R.font.anek_latin_400, R.font.anek_latin_600, R.font.anek_latin_800)
}

fun typographyFor(lang: Lang): Typography {
    val f = fontFor(lang)
    val base = Typography()
    // No colour here: text takes the colour of what it sits on (white on buttons, ink on paper).
    fun TextStyle.with() = copy(fontFamily = f)
    return Typography(
        displayLarge = base.displayLarge.with(), displayMedium = base.displayMedium.with(), displaySmall = base.displaySmall.with(),
        headlineLarge = base.headlineLarge.with(), headlineMedium = base.headlineMedium.with(), headlineSmall = base.headlineSmall.with(),
        titleLarge = base.titleLarge.with(), titleMedium = base.titleMedium.with(), titleSmall = base.titleSmall.with(),
        bodyLarge = base.bodyLarge.with().copy(fontSize = 17.sp, lineHeight = 26.sp), bodyMedium = base.bodyMedium.with(), bodySmall = base.bodySmall.with(),
        // Generous lineHeight so Anek descenders (p, g, y) are never clipped inside buttons on tall font scales.
        labelLarge = base.labelLarge.with().copy(fontSize = 16.sp, lineHeight = 24.sp), labelMedium = base.labelMedium.with().copy(fontSize = 13.sp, lineHeight = 18.sp), labelSmall = base.labelSmall.with(),
    )
}

@Composable
fun HisaabTheme(lang: Lang, darkTheme: Boolean = false, content: @Composable () -> Unit) {
    val palette = if (darkTheme) DarkPalette else LightPalette
    CompositionLocalProvider(
        LocalHisaabPalette provides palette,
        LocalContentColor provides palette.ink,
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) AppDarkColors else AppColors,
            typography = typographyFor(lang),
            content = content,
        )
    }
}

/** A paper slip torn off a pad: square top, zig-zag bottom. */
private fun tornEdge(tooth: Float) = GenericShape { size, _ ->
    moveTo(0f, 0f)
    lineTo(size.width, 0f)
    lineTo(size.width, size.height - tooth)
    val teeth = maxOf(1, (size.width / (tooth * 2)).toInt())
    val w = size.width / teeth
    for (i in 0 until teeth) {
        val right = size.width - i * w
        lineTo(right - w / 2, size.height)
        lineTo(right - w, size.height - tooth)
    }
    close()
}

/**
 * A paper wage slip ("parchi") with a torn zig-zag bottom edge.
 * When [dispenser] is true (Home screen), renders a refined matte ledger-green slot housing at the
 * top with a dark recessed slit and soft top overhang shadow so the receipt physically feeds out
 * of the slot, smoothly sliding downward inside a masked container whenever [feedKey] changes.
 */
@Composable
fun Slip(
    modifier: Modifier = Modifier,
    dispenser: Boolean = false,
    feedKey: Any? = null,
    content: @Composable () -> Unit,
) {
    val p = Pal
    if (!dispenser) {
        Column(
            modifier.fillMaxWidth()
                .clip(tornEdge(14f))
                .background(p.paper)
                .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy))
                .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 24.dp),
        ) { content() }
        return
    }

    // Masked paper-feed reveal whenever the selected day or saved totals change (not on initial mount).
    val slide = remember { Animatable(0f) }
    val seen = remember { arrayOf<Any?>(feedKey) }
    LaunchedEffect(feedKey) {
        if (seen[0] != feedKey) {
            seen[0] = feedKey
            slide.snapTo(-1f)
            slide.animateTo(0f, tween(durationMillis = 280, easing = FastOutSlowInEasing))
        }
    }

    val housingBg = if (p.dark) Color(0xFF223E2E) else Color(0xFF14432A)
    val housingLip = if (p.dark) Color(0xFF355C45) else Color(0xFF235C3B)
    val slitColor = if (p.dark) Color(0xFF050C08) else Color(0xFF071B10)
    val paperEdge = p.rule.copy(alpha = if (p.dark) 0.55f else 0.70f)

    Box(modifier.fillMaxWidth()) {
        // 1. Matte printer-slot housing sits across the top edge.
        Canvas(Modifier.fillMaxWidth().height(20.dp)) {
            val r = CornerRadius(size.height / 2f, size.height / 2f)
            // Outer matte ledger-green slot bar
            drawRoundRect(color = housingBg, cornerRadius = r, size = size)
            // Subtle crisp 1dp top metallic edge
            drawLine(
                color = Color.White.copy(alpha = if (p.dark) 0.14f else 0.16f),
                start = Offset(size.height / 2f, 1.5f),
                end = Offset(size.width - size.height / 2f, 1.5f),
                strokeWidth = 1.5f,
            )
            // Dark recessed slit where the paper emerges
            val slitInset = 9.dp.toPx()
            val slitH = 7.dp.toPx()
            val slitTop = size.height - slitH - 4.5.dp.toPx()
            drawRoundRect(
                color = slitColor,
                topLeft = Offset(slitInset, slitTop),
                size = Size(size.width - slitInset * 2f, slitH),
                cornerRadius = CornerRadius(slitH / 2f, slitH / 2f),
            )
            // Thin recessed inner lower edge for depth
            drawLine(
                color = housingLip,
                start = Offset(slitInset + 4.dp.toPx(), slitTop + slitH + 1f),
                end = Offset(size.width - slitInset - 4.dp.toPx(), slitTop + slitH + 1f),
                strokeWidth = 1.5f,
            )
        }

        // 2. Paper receipt emerging directly out of the slit, masked at the slit boundary.
        Box(
            Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, start = 10.dp, end = 10.dp)
                .clipToBounds(),
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        translationY = slide.value * 20.dp.toPx()
                        alpha = 1f + slide.value * 0.18f
                    }
                    .clip(tornEdge(13f))
                    .background(p.paper)
                    .drawWithContent {
                        drawContent()
                        // Subtle left/right paper edge lines so white paper stands out cleanly on Chalk
                        drawLine(paperEdge, Offset(0.75f, 0f), Offset(0.75f, size.height - 13f), strokeWidth = 1.5f)
                        drawLine(paperEdge, Offset(size.width - 0.75f, 0f), Offset(size.width - 0.75f, size.height - 13f), strokeWidth = 1.5f)
                        // Soft downward cast shadow from the slot lip onto the emerging receipt paper
                        val shadowH = 12.dp.toPx()
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color.Black.copy(alpha = if (p.dark) 0.40f else 0.15f), Color.Transparent),
                                startY = 0f,
                                endY = shadowH,
                            ),
                            size = Size(size.width, shadowH),
                        )
                    }
                    .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy))
                    .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 22.dp),
            ) { content() }
        }
    }
}

/** "Label ........ ₹600": the dotted leader of a hand-written bill. */
@Composable
fun LeaderRow(
    label: String,
    value: String,
    valueColor: Color = Color.Unspecified,
    big: Boolean = false,
    top: Dp = 6.dp,
    pulseOnChange: Boolean = false,
    /** A small picture before the label (the same one as on the entry type), or none. */
    icon: Int? = null,
    /** Tapping the line: e.g. hear what it means. */
    onClick: (() -> Unit)? = null,
) {
    val p = Pal
    val amountColor = if (valueColor == Color.Unspecified) p.ink else valueColor
    val pulse = remember { Animatable(1f) }
    val prevVal = remember { arrayOf(value) }
    LaunchedEffect(value, pulseOnChange) {
        if (pulseOnChange && prevVal[0] != value) {
            prevVal[0] = value
            pulse.snapTo(1f)
            pulse.animateTo(1.09f, tween(110, easing = FastOutSlowInEasing))
            pulse.animateTo(1f, spring(stiffness = Spring.StiffnessMedium, dampingRatio = Spring.DampingRatioNoBouncy))
        } else {
            prevVal[0] = value
        }
    }
    val tap = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().then(tap).padding(top = top)) {
        // A long label wraps within 60% of the row; the amount never wraps (never a column of digits).
        val labelMax = maxWidth * 0.6f
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            if (icon != null) {
                androidx.compose.material3.Icon(
                    androidx.compose.ui.res.painterResource(icon), null, tint = amountColor,
                    modifier = Modifier.padding(end = 6.dp, bottom = 3.dp).size(18.dp),
                )
            }
            Text(label, fontSize = if (big) 19.sp else 17.sp, fontWeight = if (big) FontWeight.SemiBold else FontWeight.Normal,
                color = p.ink, modifier = Modifier.widthIn(max = labelMax))
            Canvas(Modifier.weight(1f).height(if (big) 12.dp else 8.dp).padding(horizontal = 8.dp)) {
                drawLine(
                    p.rule, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), strokeWidth = 3f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 9f)),
                )
            }
            Text(
                value,
                fontSize = if (big) 32.sp else 20.sp,
                fontWeight = FontWeight.ExtraBold,
                color = amountColor,
                maxLines = 1,
                softWrap = false,
                modifier = if (pulseOnChange) Modifier.graphicsLayer { scaleX = pulse.value; scaleY = pulse.value } else Modifier,
            )
        }
    }
}

@Composable
fun DashedRule(modifier: Modifier = Modifier) {
    val lineColor = Pal.ink.copy(alpha = 0.65f)
    Canvas(modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp).height(2.dp)) {
        drawLine(lineColor, Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
    }
}

/** The speaker on every screen: shows a muted icon when muted; tap to mute or hear aloud. */
@Composable
fun SpeakerButton(
    description: String,
    tint: Color = Color.Unspecified,
    modifier: Modifier = Modifier,
    muted: Boolean = false,
    onClick: () -> Unit,
) {
    androidx.compose.material3.IconButton(onClick = onClick, modifier = modifier) {
        androidx.compose.material3.Icon(
            androidx.compose.ui.res.painterResource(
                if (muted) com.acxelinlabs.hisaabsaathi.R.drawable.ic_speaker_off
                else com.acxelinlabs.hisaabsaathi.R.drawable.ic_speaker,
            ),
            description,
            tint = if (tint == Color.Unspecified) Pal.ink else tint,
        )
    }
}

/** The one colour each kind of money line has on Talk, Hisaab and Ledger (green in, red out, indigo for loans taken). */
@Composable
fun financeColor(tone: com.acxelinlabs.hisaabsaathi.core.Tone): Color = when (tone) {
    com.acxelinlabs.hisaabsaathi.core.Tone.GREEN -> Pal.leaf
    com.acxelinlabs.hisaabsaathi.core.Tone.RED -> Pal.sindoor
    com.acxelinlabs.hisaabsaathi.core.Tone.INDIGO -> Pal.loanTint
}

/** Non-composable twin for places that only have palette constants (the round badge behind a ledger line). */
fun financeBadgeColor(tone: com.acxelinlabs.hisaabsaathi.core.Tone): Color = when (tone) {
    com.acxelinlabs.hisaabsaathi.core.Tone.GREEN -> Leaf
    com.acxelinlabs.hisaabsaathi.core.Tone.RED -> Sindoor
    com.acxelinlabs.hisaabsaathi.core.Tone.INDIGO -> LoanIndigo
}
