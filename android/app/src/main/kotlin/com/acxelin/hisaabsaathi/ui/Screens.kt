package com.acxelin.hisaabsaathi.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.acxelin.hisaabsaathi.R
import com.acxelin.hisaabsaathi.core.Detail
import com.acxelin.hisaabsaathi.core.DraftEntry
import com.acxelin.hisaabsaathi.core.Lang
import com.acxelin.hisaabsaathi.core.Ledger
import com.acxelin.hisaabsaathi.core.Entry
import com.acxelin.hisaabsaathi.core.FinanceKind
import com.acxelin.hisaabsaathi.core.FinanceSummary
import com.acxelin.hisaabsaathi.core.SummaryRow
import com.acxelin.hisaabsaathi.core.EntryType
import com.acxelin.hisaabsaathi.core.ExpenseCategory
import com.acxelin.hisaabsaathi.core.Money
import com.acxelin.hisaabsaathi.core.QueryPeriod
import com.acxelin.hisaabsaathi.core.Strings
import com.acxelin.hisaabsaathi.core.Totals
import com.acxelin.hisaabsaathi.core.Wages
import com.acxelin.hisaabsaathi.data.Settings
import java.time.LocalDate
import java.time.format.DateTimeFormatter

// ---------------------------------------------------------------- shared pieces

@Composable
private fun Section(modifier: Modifier = Modifier, color: Color = Color.Unspecified, content: @Composable () -> Unit) {
    val bg = if (color == Color.Unspecified) Pal.paper else color
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(bg).padding(16.dp)) { content() }
}

/** The little picture before each kind of line, the same on every tab. */
private fun financeIcon(kind: FinanceKind): Int? = when (kind) {
    FinanceKind.INCOME, FinanceKind.EARNED, FinanceKind.SALE -> R.drawable.ic_work
    FinanceKind.RECEIVED, FinanceKind.LOAN_GIVEN -> R.drawable.ic_payment
    FinanceKind.ADVANCE, FinanceKind.LOAN_TAKEN -> R.drawable.ic_advance
    FinanceKind.EXPENSE, FinanceKind.LOAN_DUE -> R.drawable.ic_expense
    FinanceKind.CASH_IN_HAND -> null
}

/** The summary rows of [FinanceSummary]; cash in hand is the big last line. Tapping a row says what it means. */
@Composable
private fun FinanceRows(rows: List<SummaryRow>, s: Strings, onExplain: ((String) -> Unit)?) {
    fun explain(k: FinanceKind): String? = when (k) {
        FinanceKind.INCOME, FinanceKind.EARNED -> s.explainEarned
        FinanceKind.RECEIVED -> s.explainReceived
        FinanceKind.ADVANCE -> s.explainAdvance
        FinanceKind.EXPENSE -> s.explainExpenses
        FinanceKind.LOAN_TAKEN, FinanceKind.LOAN_GIVEN -> s.explainLoan
        else -> null
    }
    for (row in rows) {
        val last = row.kind == FinanceKind.CASH_IN_HAND
        if (last) DashedRule()
        val text = explain(row.kind)
        LeaderRow(
            s.kindLabel(row.kind),
            row.sign + s.rupees(kotlin.math.abs(row.paise)),
            financeColor(row.tone),
            big = last,
            top = if (last) 2.dp else 4.dp,
            icon = financeIcon(row.kind),
            onClick = if (text != null && onExplain != null) ({ onExplain(text) }) else null,
        )
    }
}

/**
 * "Pay today" banner: the loan or udhar parts due today, and any overdue ones, in red. Shown on Talk, Hisaab and Ledger.
 * Tapping it says them aloud. Nothing is drawn when nothing is due.
 */
@Composable
private fun LoanDueBanner(vm: AppViewModel, entries: List<Entry>, s: Strings, modifier: Modifier = Modifier) {
    val today = LocalDate.now().toEpochDay()
    val dues = remember(entries, today) { com.acxelin.hisaabsaathi.core.Loans.dues(entries, today..today) }
    if (dues.isEmpty()) return
    val pal = Pal
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(pal.sindoor.copy(alpha = 0.12f))
            .clickable(onClickLabel = s.readAloud) {
                vm.toggleReadAloud(dues.joinToString(" ") { s.loanDueSpoken(it.amountPaise, it.person) })
            }
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(s.loanDueLabel, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = pal.sindoor)
        for (d in dues) {
            val who = if (d.person.isBlank()) "" else s.localizeName(d.person) + " · "
            val tag = if (d.overdue) s.overdueLabel else s.dueToday
            Text("$who$tag  – ${s.rupees(d.amountPaise)}", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = pal.sindoor)
        }
    }
}

/** The slip every screen shares: earnings & advances (green), spending (red), and net balance. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TotalsCard(
    title: String,
    t: Totals,
    s: Strings,
    compact: Boolean = false,
    dispenser: Boolean = false,
    feedKey: Any? = null,
    modifier: Modifier = Modifier,
    header: (@Composable () -> Unit)? = null,
    /** Tapping earned / advance / received says what that word means (they are easy to mix up). */
    onExplain: ((String) -> Unit)? = null,
) {
    val p = Pal
    Slip(modifier = modifier, dispenser = dispenser, feedKey = feedKey) {
        if (header != null) header()
        else if (title.isNotEmpty()) Text(title, fontSize = 15.sp, color = p.inkSoft)
        // One strip for every tab: the same kinds, labels, signs and colours on Talk, Hisaab and Ledger.
        FinanceRows(FinanceSummary.rows(t, combineIncome = compact), s, onExplain = onExplain)
        if (!compact) {
            // Work done but not paid yet: red, because it is not in the pocket yet.
            if (t.owedPaise > 0L) {
                Text("${s.stillOwed} ${s.rupees(t.owedPaise)}", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = p.sindoor, modifier = Modifier.padding(top = 4.dp))
            }
            Text("${s.daysWorked}: ${t.daysWorked}", fontSize = 15.sp, color = p.inkSoft, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

@Composable
private fun BigButton(text: String, color: Color, modifier: Modifier = Modifier, forward: Boolean = false, onClick: () -> Unit) {
    val p = Pal
    val bg = when (color) {
        Marigold -> p.marigold
        Ink -> p.primaryBtn
        else -> color
    }
    val fg = if (color == Marigold || bg == p.marigold) p.onMarigold else Color.White
    Button(
        onClick = onClick, modifier = modifier.heightIn(min = 52.dp), shape = RoundedCornerShape(10.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = bg, contentColor = fg),
    ) {
        Text(text, fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f, fill = false))
        // Going on to the next step: an arrow, as everywhere.
        if (forward) { Spacer(Modifier.width(8.dp)); Icon(Icons.AutoMirrored.Filled.ArrowForward, null, modifier = Modifier.size(20.dp)) }
    }
}

// ---------------------------------------------------------------- home

/** The big mic, reading the live sound level itself so only the mic redraws as the worker speaks. */
@Composable
private fun LevelMic(
    vm: AppViewModel,
    size: androidx.compose.ui.unit.Dp,
    listening: Boolean,
    thinking: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val level by vm.level.collectAsStateWithLifecycle()
    LiveMicButton(size = size, listening = listening, thinking = thinking, level = level, contentDescription = contentDescription, onClick = onClick)
}

@Composable
fun HomeScreen(vm: AppViewModel, settings: Settings, s: Strings, capture: Capture, onMic: () -> Unit, onScan: () -> Unit, onType: () -> Unit, homeVisit: Int = 0) {
    val entries by vm.entries.collectAsStateWithLifecycle()
    // The mic level is read inside the mic button only: reading it here redrew all of Home many times a second.
    val packStates by vm.packStates.collectAsStateWithLifecycle()
    val sttState = packStates[vm.sttPack().id]
    // Announce "Voice ready" once if the worker watched the speech pack finish downloading on Home.
    var sawSttDownloading by rememberSaveable { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(sttState) {
        if (sttState is com.acxelin.hisaabsaathi.models.PackState.Downloading) sawSttDownloading = true
        else if (sawSttDownloading && sttState is com.acxelin.hisaabsaathi.models.PackState.Ready) {
            sawSttDownloading = false
            vm.readAloud(s.voiceReady)
        }
    }

    val pal = Pal
    // Everything fits between the top bar and the bottom bar: on shorter screens the mic and the
    // gaps get smaller instead of the buttons slipping under the bottom bar.
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().background(pal.chalk)) {
    val tight = maxHeight < 700.dp
    val micBig = (maxHeight - 500.dp).coerceIn(92.dp, 156.dp)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = if (tight) 6.dp else 12.dp).widthIn(max = 560.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (tight) 6.dp else 10.dp),
    ) {
        val todayDate = LocalDate.now()
        val todayEpoch = todayDate.toEpochDay()
        var selectedDay by rememberSaveable { mutableLongStateOf(todayEpoch) }
        var pickingHomeDate by remember { mutableStateOf(false) }
        val chosenDate = LocalDate.ofEpochDay(selectedDay.coerceAtMost(todayEpoch))
        val shortDate = chosenDate.format(
            DateTimeFormatter.ofPattern(
                if (chosenDate.year == todayDate.year) "d MMM" else "d MMM yyyy",
                com.acxelin.hisaabsaathi.speech.locale(s.lang),
            ),
        )
        val dayHeading = when (selectedDay) {
            todayEpoch -> "${s.today}, $shortDate"
            todayEpoch - 1L -> "${s.yesterday}, $shortDate"
            else -> shortDate
        }
        val dayTotals = remember(selectedDay, entries) { vm.totalsForDay(selectedDay, entries) }
        // Stage the focus: gently soften the receipt while the mic is actively listening or thinking.
        val slipAlpha by animateFloatAsState(
            targetValue = if (capture == Capture.Listening || capture == Capture.Thinking) 0.58f else 1f,
            animationSpec = tween(220),
            label = "slipFocusAlpha",
        )
        val largeFont = androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.25f
        LoanDueBanner(vm, entries, s)
        TotalsCard(
            title = "",
            t = dayTotals,
            s = s,
            compact = true,
            dispenser = true,
            onExplain = { vm.toggleReadAloud(it) },
            feedKey = Triple(selectedDay, dayTotals.balancePaise, entries.size),
            modifier = Modifier.graphicsLayer { alpha = slipAlpha },
            header = {
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = {
                            selectedDay -= 1L
                            vm.speakDaySummary(selectedDay, entries)
                        },
                        modifier = Modifier.size(38.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, s.earlierDay, tint = pal.ink)
                    }
                    Row(
                        Modifier.weight(1f).heightIn(min = 40.dp).clip(RoundedCornerShape(8.dp))
                            .clickable(onClickLabel = s.pickDate) { vm.stopSpeaking(); pickingHomeDate = true }
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!largeFont) {
                            Icon(Icons.Default.DateRange, null, tint = pal.ink, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                        }
                        Text(
                            dayHeading,
                            fontSize = if (largeFont) 14.sp else 15.sp,
                            lineHeight = 19.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = pal.ink,
                            maxLines = 2,
                            textAlign = TextAlign.Center,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(
                        onClick = { vm.speakDaySummary(selectedDay, entries) },
                        modifier = Modifier.size(38.dp),
                    ) {
                        Icon(painterResource(R.drawable.ic_speaker), s.readAloud, tint = pal.ink, modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = {
                            if (selectedDay < todayEpoch) {
                                selectedDay += 1L
                                vm.speakDaySummary(selectedDay, entries)
                            }
                        },
                        enabled = selectedDay < todayEpoch,
                        modifier = Modifier.size(38.dp),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            s.laterDay,
                            tint = if (selectedDay < todayEpoch) pal.ink else pal.inkSoft.copy(alpha = 0.35f),
                        )
                    }
                }
            },
        )
        if (pickingHomeDate) {
            CalendarDateDialog(
                selectedDate = chosenDate,
                s = s,
                onDismiss = { pickingHomeDate = false },
                onPicked = { picked ->
                    pickingHomeDate = false
                    selectedDay = picked.toEpochDay().coerceAtMost(todayEpoch)
                    vm.speakDaySummary(selectedDay, entries)
                },
            )
        }

        (capture as? Capture.Message)?.let {
            // A short "saved" goes by itself; an answer stays until it is put away.
            if (it.text == s.saved || it.text == s.photoKept) androidx.compose.runtime.LaunchedEffect(it) { kotlinx.coroutines.delay(3_000); vm.dismiss() }
            // The spoken answer, also in writing. Tap anywhere on it to put it away.
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(pal.notice).clickable(onClickLabel = s.done, onClick = vm::dismiss).padding(14.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(Modifier.weight(1f)) {
                    it.asked?.let { q -> Text("“$q”", fontSize = 16.sp, color = pal.noticeInk, modifier = Modifier.padding(bottom = 4.dp)) }
                    Text(it.text, fontSize = 18.sp, color = pal.noticeInk, fontWeight = FontWeight.SemiBold)
                }
                Icon(Icons.Default.Close, s.done, tint = pal.noticeInk, modifier = Modifier.padding(start = 8.dp).size(26.dp))
            }
        }

        // "Help improve" is on: said once, on the first Home, with an easy way to turn it off.
        val notice by vm.showShareNotice.collectAsStateWithLifecycle()
        val showShare = notice && capture == Capture.Idle
        if (showShare) ShareCard(vm, s)

        // One-time off-Wi-Fi card when optional reply voice / smart model are waiting for Wi-Fi on mobile data.
        val waitingWifiMb = remember(packStates, settings.lang, settings.wifiPromptSeen) { vm.waitingWifiPacksMb() }
        val showWifiCard = !showShare && waitingWifiMb > 0 && capture == Capture.Idle
        if (showWifiCard) WifiPacksCard(vm, s, waitingWifiMb)

        // Signed newer APK version notice (checked weekly on Wi-Fi for sideloaded pilot builds).
        val update by vm.availableUpdate.collectAsStateWithLifecycle()
        val showUpdate = !showShare && !showWifiCard && update != null && capture == Capture.Idle
        if (showUpdate) UpdateBanner(update!!, vm, s)

        // Live speech-pack download progress bar so workers see it actively downloading before tapping the mic.
        if (sttState is com.acxelin.hisaabsaathi.models.PackState.Downloading) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(pal.notice).padding(horizontal = 14.dp, vertical = 10.dp)) {
                Text(s.gettingVoiceReady((sttState.fraction * 100).toInt()), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = pal.noticeInk)
                LinearProgressIndicator(
                    progress = { sttState.fraction },
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp).height(6.dp).clip(RoundedCornerShape(3.dp)),
                    color = pal.ink,
                )
            }
        }

        val answering by vm.answering.collectAsStateWithLifecycle()
        val cardYesNo: ((Boolean) -> Unit)? = when {
            showShare -> { yes -> if (yes) vm.shareNoticeOk() else vm.setShare(false) }
            showWifiCard -> { yes -> if (yes) vm.downloadWifiPacksNow() else vm.keepWaitingForWifi() }
            else -> null
        }
        val context = androidx.compose.ui.platform.LocalContext.current
        val cardMicPerm = androidx.activity.compose.rememberLauncherForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
        ) { granted -> if (granted) cardYesNo?.let { vm.listenHomeCardYesNo(it) } }

        val listening = capture == Capture.Listening || (cardYesNo != null && answering)
        val thinking = capture == Capture.Thinking
        val compact = capture is Capture.Message || showShare || showWifiCard || showUpdate
        val mic = if (compact) minOf(96.dp, micBig) else micBig
        val haptic = LocalHapticFeedback.current
        LevelMic(
            vm = vm,
            size = mic,
            listening = listening,
            thinking = thinking,
            contentDescription = if (cardYesNo != null) s.sayYesNo else s.tapAndSpeak,
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                when {
                    thinking -> vm.cancelThinking()
                    cardYesNo != null -> {
                        val granted = androidx.core.content.ContextCompat.checkSelfPermission(
                            context, android.Manifest.permission.RECORD_AUDIO,
                        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                        if (granted) vm.listenHomeCardYesNo(cardYesNo)
                        else cardMicPerm.launch(android.Manifest.permission.RECORD_AUDIO)
                    }
                    else -> onMic()
                }
            },
        )
        Text(
            when {
                listening -> "${s.listening}\n${s.tapToStop}"
                thinking -> s.thinking
                cardYesNo != null -> s.sayYesNo
                else -> s.tapAndSpeak
            },
            fontSize = if (compact) 16.sp else 18.sp, textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold,
            color = if (listening) pal.sindoor else pal.ink,
            lineHeight = if (compact) 23.sp else 26.sp,
        )
        if (thinking) TextButton(onClick = vm::cancelThinking, modifier = Modifier.heightIn(min = 48.dp)) { Text(s.cancel, fontSize = 17.sp, color = pal.ink) }

        // One-tap "Same as yesterday" pill when today has no work line yet and a recent work day exists.
        val repeatWork = remember(entries) { vm.repeatWorkSuggestion(entries) }

        // Rotating spoken example bubble: picks a fresh example each time the worker switches back to Home.
        val examples = remember(s.lang) { s.trySayingExamples }
        var tipIdx by rememberSaveable(s.lang.code) { mutableIntStateOf(kotlin.random.Random.nextInt(examples.size)) }
        LaunchedEffect(homeVisit) {
            if (homeVisit > 0 && examples.size > 1) {
                var next = kotlin.random.Random.nextInt(examples.size - 1)
                if (next >= tipIdx) next++
                tipIdx = next
            }
        }
        val tipText = examples[tipIdx.coerceIn(examples.indices)]
        if (!listening && !thinking && !compact && !(tight && repeatWork != null)) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(pal.inkWash)
                    .clickable(onClickLabel = s.trySayingTitle) { vm.toggleReadAloud(tipText) }
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(R.drawable.ic_speaker), s.trySayingTitle, tint = pal.ink, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    "“$tipText”",
                    fontSize = 14.sp, lineHeight = 19.sp, color = pal.inkSoft,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        if (!listening && !thinking && !compact && repeatWork != null) {
            val who = remember(repeatWork.detail, s.lang) { s.localizeName(Detail.decode(repeatWork.detail).contractor) }
            val label = buildString {
                append("+ ")
                append(s.sameAsYesterday)
                append(": ")
                append(s.rupees(repeatWork.amountPaise))
                if (who.isNotBlank()) { append(" · "); append(who) }
            }
            OutlinedButton(
                shape = RoundedCornerShape(24.dp),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    vm.startRepeatWork(repeatWork)
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = pal.paper, contentColor = pal.ink),
            ) {
                Text(label, fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold, color = pal.ink, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }

        // While an answer is showing, the answer takes this space; the buttons return when it is closed.
        if (!compact) {
            // Speaking is the main way; photo and typing sit cleanly side-by-side so Home never feels tall or crowded.
            val secondaryAlpha by animateFloatAsState(
                targetValue = if (listening || thinking) 0.45f else 1f,
                animationSpec = tween(220),
                label = "secondaryFocusAlpha",
            )
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).graphicsLayer { alpha = secondaryAlpha }, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    shape = RoundedCornerShape(10.dp), onClick = onScan,
                    modifier = Modifier.weight(1.2f).fillMaxHeight().heightIn(min = 48.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = pal.primaryBtn, contentColor = Color.White),
                ) {
                    Icon(painterResource(R.drawable.ic_camera), null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(s.scanBill, fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.weight(1f, fill = false))
                }
                Button(
                    shape = RoundedCornerShape(10.dp), onClick = onType,
                    modifier = Modifier.weight(0.9f).fillMaxHeight().heightIn(min = 48.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = pal.secondaryBtn, contentColor = Color.White),
                ) {
                    Icon(Icons.Default.Edit, null, tint = Color.White, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(s.typeInstead, fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.weight(1f, fill = false))
                }
            }
        }
    }
    val celebrate by vm.celebrateEarning.collectAsStateWithLifecycle()
    EarningConfettiBurst(celebrate, onFinished = vm::consumeEarningCelebration)
}
}

/** Subtle, non-dominating dual side confetti poppers triggered ONCE when an earning is saved. */
@Composable
private fun EarningConfettiBurst(trigger: Int, onFinished: () -> Unit) {
    if (trigger <= 0) return
    val progress = remember(trigger) { androidx.compose.animation.core.Animatable(0f) }
    val particles = remember(trigger) {
        val rng = kotlin.random.Random(trigger * 7919 + 17)
        val palette = listOf(Color(0xFFF2A900), Color(0xFF1E7B3C), Color(0xFFFFD54F), Color(0xFFFF8A65), Color(0xFF66BB6A))
        List(24) { idx ->
            val fromLeft = idx % 2 == 0
            val angleDeg = if (fromLeft) rng.nextFloat() * 58f + 18f else 180f - (rng.nextFloat() * 58f + 18f)
            val rad = Math.toRadians(angleDeg.toDouble())
            val speed = 170f + rng.nextFloat() * 210f
            floatArrayOf(
                if (fromLeft) 0.08f else 0.92f, // origin x fraction
                0.24f + rng.nextFloat() * 0.08f, // origin y fraction
                (kotlin.math.cos(rad) * speed).toFloat(), // vx
                -(kotlin.math.sin(rad) * speed).toFloat(), // vy (upward)
                3.5f + rng.nextFloat() * 3.5f, // radius dp
                (idx % palette.size).toFloat(), // color index
                if (idx % 3 == 0) 1f else 0f, // 1 = small ribbon, 0 = circle
            )
        }
    }
    DisposableEffect(trigger) {
        onDispose { onFinished() }
    }
    LaunchedEffect(trigger) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = androidx.compose.animation.core.tween(
                durationMillis = 1350,
                easing = androidx.compose.animation.core.LinearEasing,
            ),
        )
        onFinished()
    }
    val t = progress.value
    if (t <= 0f || t >= 1f) return
    val palette = remember { listOf(Color(0xFFF2A900), Color(0xFF1E7B3C), Color(0xFFFFD54F), Color(0xFFFF8A65), Color(0xFF66BB6A)) }
    val alpha = (1f - ((t - 0.55f).coerceAtLeast(0f) / 0.45f)).coerceIn(0f, 0.85f)
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
        val gravity = 460f
        for (p in particles) {
            val x = size.width * p[0] + p[2] * t
            val y = size.height * p[1] + p[3] * t + 0.5f * gravity * t * t
            val r = p[4].dp.toPx()
            val color = palette[p[5].toInt()].copy(alpha = alpha)
            if (p[6] > 0.5f) {
                drawRoundRect(
                    color = color,
                    topLeft = androidx.compose.ui.geometry.Offset(x - r, y - r * 0.5f),
                    size = androidx.compose.ui.geometry.Size(r * 2.1f, r * 0.95f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(r * 0.3f),
                )
            } else {
                drawCircle(color = color, radius = r, center = androidx.compose.ui.geometry.Offset(x, y))
            }
        }
    }
}

/**
 * "Your voice helps improve the app": once, on the first Home, read aloud and listens for yes/no.
 * What is sent, what never is, and how to stop. "Turn off" and "OK" are equally easy.
 */
@Composable
private fun ShareCard(vm: AppViewModel, s: Strings) {
    val spoken = s.noticeTitle + ". " + s.noticeLine + " " + s.sayYesNoShort
    val onAnswer: (Boolean) -> Unit = { yes -> if (yes) vm.shareNoticeOk() else vm.setShare(false) }
    androidx.compose.runtime.LaunchedEffect(Unit) { vm.askHomeCardYesNo(spoken, onAnswer) }
    DisposableEffect(Unit) { onDispose { vm.stopSpeaking() } }
    val pal = Pal
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(pal.paper).padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 14.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(s.noticeTitle, fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold, color = pal.ink, modifier = Modifier.weight(1f))
            IconButton(onClick = { vm.toggleReadAloud(spoken) }) { Icon(painterResource(R.drawable.ic_speaker), s.listen, tint = pal.ink) }
        }
        Text(s.noticeLine, fontSize = 15.sp, color = pal.inkSoft, lineHeight = 21.sp, modifier = Modifier.padding(top = 4.dp, end = 4.dp))
        Row(Modifier.fillMaxWidth().padding(top = 12.dp, end = 4.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                shape = RoundedCornerShape(10.dp), onClick = { vm.stopSpeaking(); vm.setShare(false) },
                modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            ) { Text(s.noticeOff, color = pal.ink, fontSize = 16.sp, lineHeight = 22.sp, textAlign = TextAlign.Center) }
            Button(
                shape = RoundedCornerShape(10.dp), onClick = { vm.stopSpeaking(); vm.shareNoticeOk() },
                modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = pal.primaryBtn, contentColor = Color.White),
            ) { Text(s.noticeOk, fontSize = 16.sp, lineHeight = 22.sp, textAlign = TextAlign.Center) }
        }
    }
}

/**
 * Off-Wi-Fi prompt (asked once when on mobile data): optional reply voice and smart model wait
 * for Wi-Fi by default, or the worker can start them on mobile data right away (tap or say yes/no).
 */
@Composable
private fun WifiPacksCard(vm: AppViewModel, s: Strings, mb: Long) {
    val body = s.wifiPacksBody(mb)
    val spoken = body + " " + s.sayYesNoShort
    val onAnswer: (Boolean) -> Unit = { yes -> if (yes) vm.downloadWifiPacksNow() else vm.keepWaitingForWifi() }
    androidx.compose.runtime.LaunchedEffect(mb) { vm.askHomeCardYesNo(spoken, onAnswer) }
    DisposableEffect(Unit) { onDispose { vm.stopSpeaking() } }
    val pal = Pal
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(pal.paper).padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 14.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(s.wifiPacksTitle, fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold, color = pal.ink, modifier = Modifier.weight(1f))
            IconButton(onClick = { vm.toggleReadAloud(spoken) }) { Icon(painterResource(R.drawable.ic_speaker), s.listen, tint = pal.ink) }
        }
        Text(body, fontSize = 15.sp, color = pal.inkSoft, lineHeight = 21.sp, modifier = Modifier.padding(top = 4.dp, end = 4.dp))
        Row(Modifier.fillMaxWidth().padding(top = 12.dp, end = 4.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                shape = RoundedCornerShape(10.dp), onClick = { vm.stopSpeaking(); vm.keepWaitingForWifi() },
                modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
            ) {
                Text(s.waitForWifi, color = pal.ink, fontSize = 15.sp, lineHeight = 21.sp, textAlign = TextAlign.Center)
            }
            Button(
                shape = RoundedCornerShape(10.dp), onClick = { vm.stopSpeaking(); vm.downloadWifiPacksNow() },
                modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = pal.marigold, contentColor = pal.onMarigold),
            ) { Text(s.downloadNow, fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center) }
        }
    }
}

/** Polite notice when a signed newer APK version is published for sideloaded / pilot phones. */
@Composable
internal fun UpdateBanner(release: com.acxelin.hisaabsaathi.core.AppRelease, vm: AppViewModel, s: Strings, allowDismiss: Boolean = true) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val body = s.updateAvailableBody(release.versionName)
    val pal = Pal
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(pal.notice).padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(s.updateAvailableTitle, fontSize = 17.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold, color = pal.noticeInk, modifier = Modifier.weight(1f))
            IconButton(onClick = { vm.toggleReadAloud(body) }) { Icon(painterResource(R.drawable.ic_speaker), s.listen, tint = pal.noticeInk) }
            if (allowDismiss) IconButton(onClick = { vm.dismissUpdate() }) { Icon(Icons.Default.Close, s.cancel, tint = pal.noticeInk) }
        }
        Text(body, fontSize = 15.sp, color = pal.noticeInk, lineHeight = 21.sp, modifier = Modifier.padding(end = 8.dp))
        Row(Modifier.fillMaxWidth().padding(top = 10.dp, end = 8.dp), horizontalArrangement = Arrangement.End) {
            Button(
                shape = RoundedCornerShape(10.dp),
                onClick = {
                    vm.suppressRelockOnce()
                    runCatching {
                        context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(release.url)))
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = pal.primaryBtn, contentColor = Color.White),
            ) { Text(s.updateNow, fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center) }
        }
    }
}

/**
 * Typing gets a screen of its own: the box sits at the top where the keyboard cannot cover
 * it, the letters are large, and the button stays just above the keyboard.
 */
@Composable
fun TypeScreen(
    s: Strings,
    onBack: () -> Unit,
    initial: String = "",
    onChange: (String) -> Unit = {},
    onSubmit: (String) -> Unit,
    frequentExpenses: List<Entry> = emptyList(),
    onQuickExpense: (Entry) -> Unit = {},
    onSpeak: ((String) -> Unit)? = null,
) {
    var text by rememberSaveable { mutableStateOf(initial) }
    androidx.compose.runtime.LaunchedEffect(text) { onChange(text) }
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    androidx.compose.runtime.LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val pal = Pal
    Column(
        Modifier.fillMaxSize().background(pal.chalk).systemBarsPadding().imePadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.Close, s.cancel, tint = pal.ink) }
            Text(s.typeInstead, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = pal.ink, modifier = Modifier.weight(1f))
            if (onSpeak != null) SpeakerButton(s.listen) { onSpeak("${s.typeInstead}. ${s.typeHint}") }
        }
        OutlinedTextField(
            value = text, onValueChange = { text = it },
            modifier = Modifier.fillMaxWidth().weight(1f, fill = false).focusRequester(focus),
            textStyle = MaterialTheme.typography.headlineSmall.copy(color = pal.ink, fontWeight = FontWeight.SemiBold),
            minLines = 3,
            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                focusedContainerColor = pal.paper, unfocusedContainerColor = pal.paper, focusedTextColor = pal.ink, unfocusedTextColor = pal.ink,
                focusedBorderColor = pal.ink, cursorColor = pal.ink,
            ),
        )
        Text(s.typeHint, fontSize = 16.sp, color = pal.inkSoft)
        if (frequentExpenses.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(s.quickRepeatTitle, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = pal.inkSoft)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    frequentExpenses.forEach { e ->
                        val title = s.describe(e.detail).ifBlank { s.categoryName(e.category ?: ExpenseCategory.OTHER) }
                        OutlinedButton(
                            onClick = { onQuickExpense(e) },
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.heightIn(min = 44.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = pal.paper, contentColor = pal.ink),
                        ) {
                            Text("$title · ${s.rupees(e.amountPaise)}", fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.weight(1f))
        BigButton(s.next, Marigold, Modifier.fillMaxWidth(), forward = true) { if (text.isNotBlank()) onSubmit(text) }
    }
}

// ---------------------------------------------------------------- review (voice confirmation)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReviewScreen(vm: AppViewModel, r: Capture.Review, s: Strings, onSpeakAnswer: () -> Unit) {
    val pal = Pal
    Column(Modifier.fillMaxSize().background(pal.chalk).systemBarsPadding().imePadding().padding(16.dp)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(s.isThisRight, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, color = pal.ink, modifier = Modifier.weight(1f))
                FilledTonalIconButton(onClick = vm::replay, modifier = Modifier.size(52.dp)) {
                    Icon(painterResource(R.drawable.ic_speaker), s.playAgain, modifier = Modifier.size(26.dp))
                }
            }
            // For voice/typed entries show what was heard. For bill photos, never dump raw OCR text
            // on screen (which can be noisy or long) — show a clean bill-photo label instead.
            if (r.source.startsWith("photo:")) {
                val photoLabel = com.acxelin.hisaabsaathi.core.PhotoKind.fromSource(r.source)?.let { s.photoKindName(it) } ?: s.fromBillPhoto
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(painterResource(R.drawable.ic_camera), null, tint = pal.inkSoft, modifier = Modifier.size(18.dp))
                    Text(photoLabel, fontSize = 16.sp, color = pal.inkSoft, fontWeight = FontWeight.Medium)
                }
            } else if (r.transcript.isNotBlank()) {
                Text("“${r.transcript}”", fontSize = 17.sp, color = pal.inkSoft, lineHeight = 23.sp)
            }
            if (r.lowConfidence) {
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(pal.notice).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Warning, null, tint = pal.noticeInk)
                    Spacer(Modifier.width(10.dp))
                    Text(s.pleaseCheck, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = pal.noticeInk)
                }
            }
            r.drafts.forEachIndexed { i, d ->
                // Each line is a short summary; the choices open only when the worker taps "Change"
                // (or when the amount must be typed), so the screen stays calm.
                val mustFix = i in r.invalid || d.amountPaise == 0L
                var open by remember(i, r.drafts.size) { mutableStateOf(mustFix) }
                // Stays open once opened for a fix, so it never folds away while the worker types.
                LaunchedEffect(mustFix) { if (mustFix) open = true }
                // Expand the same element smoothly in place when toggling between summary and editor.
                Box(Modifier.fillMaxWidth().animateContentSize(spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy))) {
                if (open || mustFix) Section {
                    DraftEditor(vm, r, i, d, s)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                        // A line the app heard wrongly can be taken out, as long as one line is left.
                        if (r.drafts.size > 1) TextButton(onClick = { vm.removeDraft(i) }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Icon(Icons.Default.Delete, null, tint = pal.inkSoft, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(4.dp)); Text(s.delete, fontSize = 16.sp, color = pal.inkSoft)
                        }
                        if (!mustFix) TextButton(onClick = { open = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text(s.done, fontSize = 17.sp, fontWeight = FontWeight.Bold) }
                    }
                } else {
                    // The whole line is the button: tap to change it.
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(pal.paper)
                            .clickable(onClickLabel = s.change) { vm.stopSpeaking(); open = true }.padding(start = 16.dp, top = 14.dp, bottom = 14.dp, end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.weight(1f)) { DraftSummary(d, s) }
                        Icon(Icons.Default.Edit, null, tint = pal.inkSoft, modifier = Modifier.padding(start = 8.dp).size(20.dp))
                    }
                }
                }
            }
            val confirmListening by vm.confirmListening.collectAsStateWithLifecycle()
            val level by vm.level.collectAsStateWithLifecycle()
            val reviewMicHaptic = LocalHapticFeedback.current
            Column(
                Modifier.fillMaxWidth().padding(top = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                LiveMicButton(
                    size = 96.dp,
                    listening = confirmListening,
                    thinking = false,
                    level = level,
                    contentDescription = s.sayYesNo,
                    onClick = {
                        reviewMicHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSpeakAnswer()
                    },
                )
                Text(
                    if (confirmListening) "${s.listening}\n${s.tapToStop}" else s.sayYesNo,
                    fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold,
                    color = if (confirmListening) pal.sindoor else pal.ink,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 6.dp).clickable {
                        reviewMicHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSpeakAnswer()
                    },
                )
            }
        }
        val reviewHaptic = LocalHapticFeedback.current
        Row(Modifier.fillMaxWidth().padding(top = 12.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = vm::retry, modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 60.dp), shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Sindoor, contentColor = Color.White),
            ) {
                Icon(Icons.Default.Close, null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text(s.fixByVoice, fontSize = 15.sp, lineHeight = 21.sp, textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            }
            Button(
                onClick = { reviewHaptic.performHapticFeedback(HapticFeedbackType.LongPress); vm.confirmSave() }, enabled = r.canSave, modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 60.dp), shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Leaf, contentColor = Color.White),
            ) {
                Icon(Icons.Default.Check, null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text(s.save, fontSize = 15.sp, lineHeight = 21.sp, textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            }
        }
    }
}

/** One understood line in a few words and a big amount: what the worker checks at a glance. */
@Composable
private fun DraftSummary(d: DraftEntry, s: Strings) {
    val pal = Pal
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(24.dp)).background(typeColor(d.type)), contentAlignment = Alignment.Center) {
            Icon(painterResource(typeIcon(d.type)), null, tint = if (d.type == EntryType.LOAN_TAKEN) Ink else Color.White, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            val kind = s.typeName(d.type) + if (d.type == EntryType.EXPENSE) " · " + s.categoryName(d.category ?: ExpenseCategory.OTHER) else ""
            Text(kind, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = pal.ink)
            val day = when (d.dayOffset) {
                0 -> s.today
                -1 -> s.yesterday
                -2 -> s.dayBefore
                else -> LocalDate.now().plusDays(d.dayOffset.toLong()).format(dayFormat(s.lang))
            }
            // What was said with it: "समोसा, चाय · नाश्ता", "बाइक लोन", "राजू".
            val detail = (if (d.type == EntryType.WORK) s.workSummaryDetail(d.hours, d.pieces, d.ratePaise, d.detail) else s.describe(d.detail)) +
                listOf(s.shiftLine(d.detail), s.repayLine(d.detail)).filter { it.isNotBlank() }.joinToString(" · ").let { if (it.isEmpty()) "" else " · $it" }
            Text(listOf(day, detail).filter { it.isNotEmpty() }.joinToString(" · "), fontSize = 15.sp, color = pal.inkSoft)
        }
        Spacer(Modifier.width(8.dp))
        val amtColor = financeColor(FinanceKind.of(d.type).tone)
        val sign = FinanceKind.of(d.type).sign
        Text("${sign}₹" + Money.formatGrouped(d.amountPaise), fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = amtColor)
    }
}

/**
 * One choice shown as a single button with what is chosen now; tapping it lists the others.
 * Keeps the screen to a few big buttons instead of a wall of options.
 */
@Composable
private fun <T> Choice(current: T, options: List<T>, name: (T) -> String, onPick: (T) -> Unit, modifier: Modifier = Modifier, icon: ((T) -> Int)? = null) {
    var open by remember { mutableStateOf(false) }
    val pal = Pal
    Box(modifier) {
        OutlinedButton(
            onClick = { open = true },
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        ) {
            icon?.let { Icon(painterResource(it(current)), null, tint = pal.ink, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(8.dp)) }
            Text(name(current), fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, color = pal.ink, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
            Icon(Icons.Default.ArrowDropDown, null, tint = pal.ink)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { o ->
                DropdownMenuItem(
                    text = { Text(name(o), fontSize = 17.sp, lineHeight = 24.sp, color = pal.ink, fontWeight = if (o == current) FontWeight.Bold else FontWeight.Normal) },
                    leadingIcon = icon?.let { f -> { Icon(painterResource(f(o)), null, tint = pal.ink, modifier = Modifier.size(22.dp)) } },
                    trailingIcon = if (o == current) ({ Icon(Icons.Default.Check, null, tint = pal.leaf) }) else null,
                    onClick = { open = false; onPick(o) },
                    modifier = Modifier.heightIn(min = 56.dp),
                )
            }
        }
    }
}

/** Every choice for one line: kind, category, day and the amount box. */
@Composable
private fun DraftEditor(vm: AppViewModel, r: Capture.Review, i: Int, d: DraftEntry, s: Strings) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Choice(
                d.type, EntryType.entries, s::typeName, icon = ::typeIcon, modifier = Modifier.weight(1f),
                onPick = { type -> vm.updateDraft(i, d.copy(type = type, category = if (type == EntryType.EXPENSE) d.category ?: ExpenseCategory.OTHER else null)) },
            )
            // A line the app heard wrongly can be taken out, as long as one line is left.
            if (r.drafts.size > 1) IconButton(onClick = { vm.removeDraft(i) }) { Icon(Icons.Default.Delete, s.delete, tint = Pal.inkSoft) }
        }
        val detail = if (d.type == EntryType.WORK) s.workDetail(d.hours, d.pieces, d.ratePaise) else ""
        if (detail.isNotEmpty()) Text(detail, fontSize = 18.sp)
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (d.type == EntryType.EXPENSE) {
                Choice(d.category ?: ExpenseCategory.OTHER, ExpenseCategory.entries, s::categoryName, onPick = { vm.updateDraft(i, d.copy(category = it)) }, modifier = Modifier.weight(1f).fillMaxHeight())
            }
            // Which day: tap to open the calendar picker for any date (today or earlier).
            var pickingDate by remember { mutableStateOf(false) }
            val today = remember { LocalDate.now() }
            val chosenDate = today.plusDays(d.dayOffset.toLong())
            val dayLabel = when (d.dayOffset) {
                0 -> s.today
                -1 -> s.yesterday
                -2 -> s.dayBefore
                else -> chosenDate.format(dayFormat(s.lang))
            }
            OutlinedButton(
                onClick = { vm.stopSpeaking(); pickingDate = true },
                modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 56.dp),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Icon(Icons.Default.DateRange, null, tint = Pal.ink, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(dayLabel, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, color = Pal.ink, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                Icon(Icons.Default.ArrowDropDown, null, tint = Pal.ink)
            }
            if (pickingDate) {
                CalendarDateDialog(
                    selectedDate = chosenDate,
                    s = s,
                    onDismiss = { pickingDate = false },
                    onPicked = { picked ->
                        pickingDate = false
                        val off = java.time.temporal.ChronoUnit.DAYS.between(today, picked).toInt().coerceAtMost(0)
                        vm.updateDraft(i, d.copy(dayOffset = off))
                    },
                )
            }
        }
    }
    Spacer(Modifier.height(6.dp))
    // Kept as typed; the view model reads it (empty box = 0, a slip blocks saving).
    var amount by remember(i, r.drafts.size) { mutableStateOf(if (d.amountPaise == 0L) "" else Money.format(d.amountPaise)) }
    val bad = i in r.invalid
    OutlinedTextField(
        value = amount,
        onValueChange = { v -> amount = v; vm.updateAmount(i, v) },
        label = { Text(s.amountLabel) },
        isError = bad,
        supportingText = if (bad) ({ Text(s.amountInvalid) }) else null,
        textStyle = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true, modifier = Modifier.fillMaxWidth(),
    )
    if (d.type == EntryType.EXPENSE) {
        val currentItem = remember(d.detail, s.lang) { s.localizeItem(Detail.decode(d.detail).item) }
        val recentItems = remember(vm.entries.collectAsStateWithLifecycle().value, s.lang) {
            vm.recentExpenseItems().map(s::localizeItem).filter(String::isNotBlank).distinctBy { it.lowercase() }
        }
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = currentItem,
            onValueChange = { v -> vm.updateDraft(i, d.copy(detail = Detail.withItem(d.detail, v))) },
            label = { Text(s.itemLabel) },
            singleLine = true, modifier = Modifier.fillMaxWidth(),
        )
        if (recentItems.isNotEmpty()) {
            RecentContractorChips(recentItems, currentItem) { picked ->
                vm.updateDraft(i, d.copy(detail = Detail.withItem(d.detail, picked)))
            }
        }
    } else {
        if (d.type == EntryType.WORK) {
            val currentSource = remember(d.detail, s.lang) { s.localizeItem(Detail.decode(d.detail).item) }
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = currentSource,
                onValueChange = { v -> vm.updateDraft(i, d.copy(detail = Detail.withItem(d.detail, v))) },
                label = { Text(s.workSourceLabel) },
                singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
        }
        val currentWho = remember(d.detail, s.lang) { s.localizeName(Detail.decode(d.detail).contractor) }
        val recent = remember(vm.entries.collectAsStateWithLifecycle().value, s.lang) {
            vm.recentContractors().map(s::localizeName).filter(String::isNotBlank).distinctBy { it.lowercase() }
        }
        val whoLabel = if (d.type == EntryType.LOAN_TAKEN || d.type == EntryType.LOAN_GIVEN) s.loanPersonLabel else s.contractorLabel
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = currentWho,
            onValueChange = { v -> vm.updateDraft(i, d.copy(detail = Detail.withContractor(d.detail, v))) },
            label = { Text(whoLabel) },
            singleLine = true, modifier = Modifier.fillMaxWidth(),
        )
        if (recent.isNotEmpty()) {
            RecentContractorChips(recent, currentWho) { picked ->
                vm.updateDraft(i, d.copy(detail = Detail.withContractor(d.detail, picked)))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecentContractorChips(names: List<String>, selected: String, onPick: (String) -> Unit) {
    val pal = Pal
    FlowRow(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        names.forEach { name ->
            val on = name.equals(selected.trim(), ignoreCase = true)
            OutlinedButton(
                onClick = { onPick(name) },
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.heightIn(min = 48.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (on) pal.inkWash else Color.Transparent,
                    contentColor = pal.ink,
                ),
            ) { Text(name, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium) }
        }
    }
}

// ---------------------------------------------------------------- ledger

private fun dayFormat(lang: Lang): DateTimeFormatter =
    DateTimeFormatter.ofPattern("d MMM yyyy", com.acxelin.hisaabsaathi.speech.locale(lang))

private fun timeOfEntry(createdAtMs: Long, lang: Lang): String {
    if (createdAtMs < 86_400_000L) return ""
    return runCatching {
        java.time.Instant.ofEpochMilli(createdAtMs)
            .atZone(java.time.ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("h:mm a", com.acxelin.hisaabsaathi.speech.locale(lang)))
    }.getOrDefault("")
}

/** A drawn picture for each kind of line, for workers who do not read easily. */
private fun typeIcon(type: EntryType): Int = when (type) {
    EntryType.WORK -> R.drawable.ic_work
    EntryType.ADVANCE -> R.drawable.ic_advance
    EntryType.PAYMENT -> R.drawable.ic_payment
    EntryType.EXPENSE -> R.drawable.ic_expense
    EntryType.LOAN_TAKEN -> R.drawable.ic_advance
    EntryType.LOAN_GIVEN -> R.drawable.ic_payment
    EntryType.SALE -> R.drawable.ic_work
}

private fun typeColor(type: EntryType): Color = financeBadgeColor(FinanceKind.of(type).tone)

/** A day's heading: "Today", "Yesterday" or the weekday and date, with spoken readout button and totals. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DayCard(day: Long, today: Long, list: List<Entry>, open: Boolean, s: Strings, onSpeak: () -> Unit, onClick: () -> Unit, loanDuePaise: Long = 0L) {
    val t = Ledger.totals(list)
    val date = LocalDate.ofEpochDay(day)
    val loc = com.acxelin.hisaabsaathi.speech.locale(s.lang)
    val pal = Pal
    val name = when (day) {
        today -> s.today
        today - 1 -> s.yesterday
        else -> date.format(DateTimeFormatter.ofPattern("EEEE", loc))
    }
    Column(
        Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(10.dp)).background(pal.inkWash)
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(name, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, color = pal.ink)
            Spacer(Modifier.width(8.dp))
            Text(date.format(DateTimeFormatter.ofPattern("d MMM", loc)), fontSize = 15.sp, color = pal.inkSoft, modifier = Modifier.weight(1f))
            IconButton(onClick = onSpeak, modifier = Modifier.size(44.dp)) {
                Icon(painterResource(R.drawable.ic_speaker), s.readAloud, tint = pal.ink, modifier = Modifier.size(18.dp))
            }
            val chevronDeg by animateFloatAsState(targetValue = if (open) 180f else 0f, animationSpec = tween(180), label = "dayChevron")
            Icon(Icons.Default.KeyboardArrowDown, null, tint = pal.ink, modifier = Modifier.graphicsLayer { rotationZ = chevronDeg })
        }
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            for (row in FinanceSummary.rows(t.copy(loanDuePaise = loanDuePaise))) {
                if (row.kind == FinanceKind.CASH_IN_HAND && row.paise == 0L && list.isEmpty()) continue
                Text("${s.kindLabel(row.kind)} ${row.sign}${s.rupees(kotlin.math.abs(row.paise))}", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = financeColor(row.tone))
            }
        }
    }
}

@Composable
private fun FilterPill(label: String, selected: Boolean, onClick: () -> Unit) {
    val pal = Pal
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.heightIn(min = 44.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (selected) pal.marigold else pal.paper,
            contentColor = if (selected) pal.onMarigold else pal.ink,
        ),
    ) {
        Text(label, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
    }
}

@Composable
fun LedgerScreen(vm: AppViewModel, s: Strings, onTakePhoto: () -> Unit = {}, onAddEntry: () -> Unit = {}) {
    val entries by vm.entries.collectAsStateWithLifecycle()
    val photos by vm.photos.collectAsStateWithLifecycle()
    val deleted by vm.lastDeleted.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    val pal = Pal
    var toDelete by remember { mutableStateOf<Entry?>(null) }
    var editing by remember { mutableStateOf<Entry?>(null) }
    var showPhotos by rememberSaveable { mutableStateOf(false) }
    var viewing by remember { mutableStateOf<AppViewModel.Photo?>(null) }
    val vmTypeFilter by vm.ledgerFilter.collectAsStateWithLifecycle()
    var typeFilterName by rememberSaveable { mutableStateOf<String?>(vmTypeFilter?.name) }
    LaunchedEffect(vmTypeFilter) {
        typeFilterName = vmTypeFilter?.name
    }
    var contractorFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedDateEpoch by rememberSaveable { mutableStateOf<Long?>(null) }
    var pickingLedgerDate by remember { mutableStateOf(false) }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val typeFilter = typeFilterName?.let { runCatching { EntryType.valueOf(it) }.getOrNull() }
    if (showPhotos) {
        PhotosScreen(vm, s, onBack = { showPhotos = false }, onTakePhoto = onTakePhoto)
        return
    }
    Box(Modifier.fillMaxSize().background(pal.chalk)) {
    if (entries.isEmpty() && photos.isEmpty()) {
        Column(
            Modifier.fillMaxSize().padding(28.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(72.dp).clip(CircleShape).background(pal.inkWash), contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_mic), null, tint = pal.ink, modifier = Modifier.size(34.dp))
            }
            Spacer(Modifier.height(16.dp))
            Text(s.noEntries, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold, color = pal.ink, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text(s.typeHint, fontSize = 15.sp, lineHeight = 22.sp, color = pal.inkSoft, textAlign = TextAlign.Center)
            Spacer(Modifier.height(20.dp))
            BigButton(s.recordFirstEntry, Marigold, Modifier.fillMaxWidth()) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onAddEntry()
            }
        }
    } else {
    val contractors = remember(entries, s.lang) {
        entries.mapNotNull { Detail.decode(it.detail).contractor.takeIf(String::isNotBlank)?.let(s::localizeName) }
            .distinctBy { it.lowercase() }
    }
    val filtered = remember(entries, typeFilter, contractorFilter, selectedDateEpoch, searchQuery, s.lang) {
        val q = searchQuery.trim().lowercase()
        entries.filter { e ->
            val dateOk = selectedDateEpoch == null || e.epochDay == selectedDateEpoch
            val typeOk = typeFilter == null || e.type == typeFilter
            val rawWho = Detail.decode(e.detail).contractor
            val whoOk = contractorFilter == null ||
                rawWho.equals(contractorFilter, ignoreCase = true) ||
                s.localizeName(rawWho).equals(contractorFilter, ignoreCase = true)
            val searchOk = q.isEmpty() ||
                s.typeName(e.type).lowercase().contains(q) ||
                (e.type == EntryType.EXPENSE && s.categoryName(e.category ?: ExpenseCategory.OTHER).lowercase().contains(q)) ||
                s.describe(e.detail).lowercase().contains(q) ||
                e.note.lowercase().contains(q) ||
                Money.format(e.amountPaise).contains(q)
            dateOk && typeOk && whoOk && searchOk
        }
    }
    val byDay = remember(filtered) { filtered.groupBy { it.epochDay } }
    val open = remember { androidx.compose.runtime.mutableStateMapOf<Long, Boolean>() }
    val hasActiveFilter = selectedDateEpoch != null || typeFilter != null || contractorFilter != null || searchQuery.isNotBlank()
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = if (deleted != null) 88.dp else 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val today = LocalDate.now().toEpochDay()
        item(key = "loanDue") { LoanDueBanner(vm, entries, s) }
        if (entries.isNotEmpty()) item(key = "filters") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                // Calendar date picker bar: pick any date to inspect its totals and hear them read aloud.
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val dateLabel = selectedDateEpoch?.let { d ->
                        when (d) {
                            today -> s.today
                            today - 1L -> s.yesterday
                            else -> LocalDate.ofEpochDay(d).format(dayFormat(s.lang))
                        }
                    } ?: s.pickDate
                    OutlinedButton(
                        onClick = { vm.stopSpeaking(); pickingLedgerDate = true },
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.heightIn(min = 44.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (selectedDateEpoch != null) pal.marigold else pal.paper,
                            contentColor = if (selectedDateEpoch != null) pal.onMarigold else pal.ink,
                        ),
                    ) {
                        Icon(Icons.Default.DateRange, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(dateLabel, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                    if (selectedDateEpoch != null) {
                        IconButton(onClick = { vm.speakDaySummary(selectedDateEpoch!!, entries) }, modifier = Modifier.size(40.dp)) {
                            Icon(painterResource(R.drawable.ic_speaker), s.readAloud, tint = pal.ink, modifier = Modifier.size(20.dp))
                        }
                        OutlinedButton(
                            onClick = { vm.stopSpeaking(); selectedDateEpoch = null },
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.heightIn(min = 44.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = pal.paper, contentColor = pal.ink),
                        ) {
                            Text(s.allDates, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterPill(s.filterAll, typeFilter == null) { vm.stopSpeaking(); typeFilterName = null; vm.setLedgerFilter(null) }
                        EntryType.entries.forEach { et ->
                            FilterPill(s.typeName(et), typeFilter == et) {
                                vm.stopSpeaking()
                                val next = if (typeFilter == et) null else et
                                typeFilterName = next?.name
                                vm.setLedgerFilter(next)
                            }
                        }
                    }
                    if (entries.size >= 5) {
                        IconButton(onClick = { vm.stopSpeaking(); searchOpen = !searchOpen; if (!searchOpen) searchQuery = "" }) {
                            Icon(
                                if (searchOpen) Icons.Default.Close else Icons.Default.Search,
                                s.searchLedgerHint,
                                tint = if (searchQuery.isNotBlank()) pal.marigold else pal.ink,
                            )
                        }
                    }
                }
                if (searchOpen) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it.take(40) },
                        placeholder = { Text(s.searchLedgerHint, fontSize = 15.sp, color = pal.inkSoft) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        trailingIcon = if (searchQuery.isNotEmpty()) ({
                            IconButton(onClick = { searchQuery = "" }) { Icon(Icons.Default.Close, s.cancel, tint = pal.inkSoft) }
                        }) else null,
                        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = pal.paper, unfocusedContainerColor = pal.paper,
                            focusedTextColor = pal.ink, unfocusedTextColor = pal.ink,
                        ),
                    )
                }
                if (contractors.isNotEmpty()) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        contractors.forEach { who ->
                            val on = contractorFilter.equals(who, ignoreCase = true)
                            FilterPill(who, on) { contractorFilter = if (on) null else who }
                        }
                    }
                }
            }
        }
        // Photos of bills, slips and papers: one row that opens them all.
        if (photos.isNotEmpty() && !hasActiveFilter) item(key = "photos") {
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp).clip(RoundedCornerShape(10.dp)).background(pal.paper)
                    .clickable { vm.stopSpeaking(); showPhotos = true }.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)).background(pal.inkWash), contentAlignment = Alignment.Center) {
                    Icon(painterResource(R.drawable.ic_camera), null, tint = pal.ink, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(12.dp))
                Text(s.photosTitle, fontSize = 17.sp, fontWeight = FontWeight.Medium, color = pal.ink, modifier = Modifier.weight(1f))
                Text("${photos.size}", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = pal.inkSoft)
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = pal.inkSoft)
            }
        }
        if (byDay.isEmpty() && hasActiveFilter) {
            item(key = "emptyFilter") {
                Column(Modifier.fillMaxWidth().padding(vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(s.noMatchingEntries, fontSize = 17.sp, color = pal.inkSoft, textAlign = TextAlign.Center)
                    OutlinedButton(onClick = { selectedDateEpoch = null; typeFilterName = null; contractorFilter = null; searchQuery = "" }, shape = RoundedCornerShape(10.dp), modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(s.filterAll, color = pal.ink, fontSize = 15.sp)
                    }
                }
            }
        }
        byDay.forEach { (day, list) ->
            // One card per day: its name and totals. Tap to see that day's lines (today or filtered results start open).
            val isOpen = open[day] ?: (day == today || hasActiveFilter)
            item(key = "d$day") {
                DayCard(
                    day = day,
                    today = today,
                    list = list,
                    open = isOpen,
                    s = s,
                    onSpeak = { vm.speakDaySummary(day, entries) },
                    onClick = { open[day] = !isOpen },
                    loanDuePaise = com.acxelin.hisaabsaathi.core.Loans.duePaise(entries, day..day),
                )
            }
            if (isOpen) items(list, key = { it.id }) { e ->
                // Tap a line to change it.
                val badgeColor = typeColor(e.type)
                val amtColor = financeColor(FinanceKind.of(e.type).tone)
                val sign = FinanceKind.of(e.type).sign
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(pal.paper).clickable(onClickLabel = s.editEntry) { vm.stopSpeaking(); editing = e }) {
                    Row(Modifier.padding(start = 12.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)).background(badgeColor.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                            Icon(painterResource(typeIcon(e.type)), null, tint = if (e.type == EntryType.LOAN_TAKEN) pal.ink else badgeColor, modifier = Modifier.size(22.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (e.type == EntryType.EXPENSE) "${s.typeName(e.type)}, ${s.categoryName(e.category ?: ExpenseCategory.OTHER)}"
                                else s.typeName(e.type),
                                fontSize = 17.sp, fontWeight = FontWeight.Medium, color = pal.ink,
                            )
                            val detail = if (e.type == EntryType.WORK) s.workSummaryDetail(e.hours, e.pieces, e.ratePaise, e.detail) else s.describe(e.detail)
                            val whenTime = remember(e.createdAtMs, s.lang) { timeOfEntry(e.createdAtMs, s.lang) }
                            val subLine = listOf(detail, whenTime).filter { it.isNotEmpty() }.joinToString(" · ")
                            if (subLine.isNotEmpty()) Text(subLine, color = pal.inkSoft, fontSize = 14.sp)
                            // From a photo: what it was of (a loan paper is an advance with its paper).
                            com.acxelin.hisaabsaathi.core.PhotoKind.fromSource(e.source)?.let { Text(s.photoKindName(it), color = pal.inkSoft, fontSize = 14.sp) }
                        }
                        photos.firstOrNull { it.entry?.id == e.id }?.let { p ->
                            IconButton(onClick = { viewing = p }) { Icon(painterResource(R.drawable.ic_camera), s.viewPhoto, tint = pal.ink, modifier = Modifier.size(22.dp)) }
                        }
                        Text(
                            "$sign${s.rupees(e.amountPaise)}", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold,
                            color = amtColor,
                        )
                        IconButton(onClick = { vm.stopSpeaking(); toDelete = e }) { Icon(Icons.Default.Delete, s.delete, tint = pal.inkSoft) }
                    }
                }
            }
        }
    }
    }
    // Undo a delete for a few seconds: a wrong tap must not cost the worker a day's record.
    deleted?.let { d ->
        androidx.compose.runtime.LaunchedEffect(d) { kotlinx.coroutines.delay(8_000); vm.forgetDeleted() }
        Row(
            Modifier.align(Alignment.BottomCenter).padding(12.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(pal.bar).padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("${s.entryRemoved}: ${s.typeName(d.type)} ${s.rupees(d.amountPaise)}", color = pal.onBar, fontSize = 16.sp, lineHeight = 22.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); vm.undoDelete() }, modifier = Modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                Text(s.undo, color = pal.marigold, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
    }
    if (pickingLedgerDate) {
        CalendarDateDialog(
            selectedDate = selectedDateEpoch?.let(LocalDate::ofEpochDay) ?: LocalDate.now(),
            s = s,
            onDismiss = { pickingLedgerDate = false },
            onPicked = { picked ->
                pickingLedgerDate = false
                val ep = picked.toEpochDay().coerceAtMost(LocalDate.now().toEpochDay())
                selectedDateEpoch = ep
                vm.speakDaySummary(ep, entries)
            },
        )
    }
    editing?.let { e -> EditEntryDialog(vm, e, s) { editing = null } }
    viewing?.let { p -> PhotoViewer(p, s, onClose = { viewing = null }, onDelete = null) }
    toDelete?.let { e ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(s.deleteEntryQ, modifier = Modifier.weight(1f))
                    SpeakerButton(s.listen) { vm.toggleReadAloud("${s.deleteEntryQ} ${s.typeName(e.type)} ${s.rupees(e.amountPaise)}") }
                }
            },
            text = { Text("${s.typeName(e.type)} ${s.rupees(e.amountPaise)}") },
            confirmButton = { TextButton(onClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); vm.delete(e.id); toDelete = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text(s.delete, color = pal.sindoor) } },
            dismissButton = { TextButton(onClick = { toDelete = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text(s.cancel) } },
        )
    }
}

// ---------------------------------------------------------------- summary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SummaryScreen(vm: AppViewModel, settings: Settings, s: Strings) {
    val entries by vm.entries.collectAsStateWithLifecycle()
    val capture by vm.capture.collectAsStateWithLifecycle()
    val exporting by vm.exporting.collectAsStateWithLifecycle()
    var period by rememberSaveable { mutableStateOf(QueryPeriod.WEEK) }
    val t = remember(period, entries) { vm.totals(period, entries) }
    val pal = Pal
    val haptic = LocalHapticFeedback.current

    Column(Modifier.fillMaxSize().background(pal.chalk).verticalScroll(rememberScrollState()).padding(16.dp).widthIn(max = 560.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Today / week / month / year, like the index tabs of a ledger book: the chosen one underlined.
        // On large system font scales (>1.2x), allow horizontal scroll so long Indic tab names never break mid-word.
        val largeFont = androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.2f
        val tabRowModifier = if (largeFont) {
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).height(IntrinsicSize.Min)
        } else {
            Modifier.fillMaxWidth().height(IntrinsicSize.Min)
        }
        Row(tabRowModifier) {
            QueryPeriod.tabs.forEach { p ->
                val on = period == p
                Column(
                    (if (largeFont) Modifier.widthIn(min = 76.dp) else Modifier.weight(1f))
                        .fillMaxHeight()
                        .selectable(selected = on, role = androidx.compose.ui.semantics.Role.Tab) { vm.stopSpeaking(); period = p },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        s.periodName(p),
                        fontSize = 15.sp,
                        lineHeight = 20.sp,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                        color = if (on) pal.ink else pal.inkSoft,
                        maxLines = if (largeFont) 1 else 2,
                        softWrap = !largeFont,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = if (largeFont) 10.dp else 4.dp, vertical = 12.dp),
                    )
                    Box(Modifier.fillMaxWidth().height(if (on) 3.dp else 1.dp).background(if (on) pal.marigold else pal.rule))
                }
            }
        }
        LoanDueBanner(vm, entries, s)
        TotalsCard("", t, s, onExplain = { vm.toggleReadAloud(it) }) // the tab above already names the period

        // Each item of each kind for this period, in the same colour as everywhere else.
        val grouped = remember(entries, period) { FinanceSummary.groups(vm.inPeriod(period, entries)) }
        for ((kind, list) in grouped) {
            Section {
                Text(s.kindLabel(kind), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = financeColor(kind.tone))
                for (e in list.take(20)) {
                    val line = listOf(
                        LocalDate.ofEpochDay(e.epochDay).format(dayFormat(s.lang)),
                        s.describe(e.detail).ifBlank { Detail.decode(e.detail).contractor.let { n -> if (n.isBlank()) "" else s.localizeName(n) } },
                        s.shiftLine(e.detail),
                        s.repayLine(e.detail),
                    ).filter { it.isNotBlank() }.joinToString(" · ")
                    LeaderRow(line, kind.sign + s.rupees(e.amountPaise), financeColor(kind.tone), top = 4.dp)
                }
            }
        }

        // Informational "Earnings breakdown" by spoken source (e.g. Selling vegetables, Driving auto) — does not alter totals.
        val byEarningSource = remember(entries, period, s.lang) {
            vm.inPeriod(period, entries)
                .filter { it.type == EntryType.WORK && it.amountPaise > 0 }
                .mapNotNull { e -> Detail.decode(e.detail).item.takeIf(String::isNotBlank)?.let { s.localizeItem(it) to e.amountPaise } }
                .groupBy({ it.first }, { it.second })
                .map { (src, amts) -> src to amts.sum() }
                .sortedByDescending { it.second }
                .take(6)
        }
        if (byEarningSource.isNotEmpty() && t.earnedPaise > 0) {
            Section {
                Text(s.earningsBreakdown, fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.ExtraBold, color = pal.ink)
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    byEarningSource.forEach { (src, amt) ->
                        val frac = (amt.toFloat() / t.earnedPaise.toFloat()).coerceIn(0.05f, 1f)
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                                .clickable { vm.toggleReadAloud("$src: ${s.rupees(amt)}") }
                                .padding(vertical = 2.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(src, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = pal.ink, modifier = Modifier.weight(1f))
                                Text(s.rupees(amt), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = pal.leaf)
                            }
                            if (byEarningSource.size > 1) {
                                LinearProgressIndicator(
                                    progress = { frac },
                                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                                    color = pal.leaf,
                                    trackColor = pal.inkWash,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Compact "Where money went" expense breakdown whenever the selected period has spending.
        val byCategory = remember(entries, period) {
            val raw = vm.inPeriod(period, entries)
                .filter { it.type == EntryType.EXPENSE && it.amountPaise > 0 }
                .groupBy { it.category ?: ExpenseCategory.OTHER }
                .map { (cat, list) -> cat to list.sumOf { it.amountPaise } }
                .sortedByDescending { it.second }
            if (raw.size <= 5) raw
            else raw.take(4) + (ExpenseCategory.OTHER to raw.drop(4).sumOf { it.second })
        }
        if (byCategory.isNotEmpty() && t.expensePaise > 0) {
            Section {
                Text(s.spendingBreakdown, fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.ExtraBold, color = pal.ink)
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    byCategory.forEach { (cat, amt) ->
                        val frac = (amt.toFloat() / t.expensePaise.toFloat()).coerceIn(0.05f, 1f)
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                                .clickable { vm.speakCategoryExpense(period, cat, amt) }
                                .padding(vertical = 2.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(s.categoryName(cat), fontSize = 15.sp, fontWeight = FontWeight.Medium, color = pal.ink, modifier = Modifier.weight(1f))
                                Text(s.rupees(amt), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = pal.sindoor)
                            }
                            if (byCategory.size > 1) {
                                LinearProgressIndicator(
                                    progress = { frac },
                                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                                    color = pal.sindoor, // spending is red everywhere
                                    trackColor = pal.inkWash,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Per-contractor / site breakdown card whenever employer entries carry contractor names.
        val byContractor = remember(entries, period, s.lang) {
            vm.inPeriod(period, entries)
                .filter { it.type == EntryType.WORK || it.type == EntryType.ADVANCE || it.type == EntryType.PAYMENT }
                .mapNotNull { e -> Detail.decode(e.detail).contractor.takeIf(String::isNotBlank)?.let { s.localizeName(it) to e } }
                .groupBy({ it.first }, { it.second })
                .map { (who, list) -> who to Ledger.totals(list) }
                .sortedByDescending { it.second.contractorDuePaise }
        }
        // Personal / friend loans card whenever the period has loans taken or given.
        if (t.loanTakenPaise > 0 || t.loanGivenPaise > 0) {
            val byLoanPerson = remember(entries, period, s.lang) {
                vm.inPeriod(period, entries)
                    .filter { it.type == EntryType.LOAN_TAKEN || it.type == EntryType.LOAN_GIVEN }
                    .mapNotNull { e -> Detail.decode(e.detail).contractor.takeIf(String::isNotBlank)?.let { s.localizeName(it) to e } }
                    .groupBy({ it.first }, { it.second })
                    .map { (who, list) -> who to Ledger.totals(list) }
            }
            Section {
                Text(s.loansSectionTitle, fontSize = 19.sp, lineHeight = 25.sp, fontWeight = FontWeight.ExtraBold, color = pal.ink)
                Spacer(Modifier.height(6.dp))
                if (t.loanTakenPaise > 0) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(s.loanTakenLabel, fontSize = 16.sp, color = pal.ink, modifier = Modifier.weight(1f))
                        Text(s.rupees(t.loanTakenPaise), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = pal.ink)
                    }
                }
                if (t.loanGivenPaise > 0) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(s.loanGivenLabel, fontSize = 16.sp, color = pal.ink, modifier = Modifier.weight(1f))
                        Text(s.rupees(t.loanGivenPaise), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = pal.sindoor)
                    }
                }
                byLoanPerson.forEach { (who, lt) ->
                    Box(Modifier.fillMaxWidth().padding(vertical = 6.dp).height(1.dp).background(pal.rule))
                    val line = listOfNotNull(
                        lt.loanTakenPaise.takeIf { it > 0 }?.let { "${s.loanTakenLabel} ${s.rupees(it)}" },
                        lt.loanGivenPaise.takeIf { it > 0 }?.let { "${s.loanGivenLabel} ${s.rupees(it)}" },
                    ).joinToString(" · ")
                    Column(Modifier.fillMaxWidth()) {
                        Text(who, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = pal.ink)
                        if (line.isNotEmpty()) Text(line, fontSize = 14.sp, color = pal.inkSoft)
                    }
                }
            }
        }
        if (byContractor.isNotEmpty()) {
            Section {
                Text(s.byContractor, fontSize = 19.sp, lineHeight = 25.sp, fontWeight = FontWeight.ExtraBold, color = pal.ink)
                Spacer(Modifier.height(6.dp))
                byContractor.forEachIndexed { idx, (who, ct) ->
                    if (idx > 0) Box(Modifier.fillMaxWidth().padding(vertical = 10.dp).height(1.dp).background(pal.rule))
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(who, fontSize = 17.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold, color = pal.ink)
                                val sub = listOfNotNull(
                                    ct.earnedPaise.takeIf { it > 0 }?.let { "${s.earned} ${s.rupees(it)}" },
                                    ct.advancePaise.takeIf { it > 0 }?.let { "${s.advance} ${s.rupees(it)}" },
                                ).joinToString(" · ")
                                if (sub.isNotEmpty()) Text(sub, fontSize = 14.sp, lineHeight = 20.sp, color = pal.inkSoft)
                            }
                            Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(start = 8.dp)) {
                                Text(s.stillOwed, fontSize = 12.sp, color = pal.inkSoft)
                                Text(
                                    s.rupees(ct.owedPaise),
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (ct.owedPaise > 0) pal.sindoor else pal.leaf,
                                )
                            }
                        }
                        FlowRow(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (ct.owedPaise > 0) {
                                OutlinedButton(
                                    onClick = {
                                        vm.stopSpeaking()
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        vm.startMarkPaid(who, ct.owedPaise)
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.heightIn(min = 44.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(containerColor = pal.inkWash, contentColor = pal.ink),
                                ) {
                                    Icon(Icons.Default.Check, null, tint = pal.leaf, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(s.markPaid, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, color = pal.ink)
                                }
                            }
                            IconButton(onClick = { vm.speakContractorSummary(who, period) }) {
                                Icon(painterResource(R.drawable.ic_speaker), s.listen, tint = pal.ink, modifier = Modifier.size(22.dp))
                            }
                            IconButton(onClick = { vm.stopSpeaking(); vm.prepareSlipPreview(period, who) }) {
                                Icon(Icons.Default.Share, s.shareSlip, tint = pal.ink, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }

        (capture as? Capture.Message)?.let {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(pal.notice)
                    .clickable(onClickLabel = s.done, onClick = vm::dismiss).padding(14.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Text(it.text, fontSize = 18.sp, color = pal.noticeInk, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Icon(Icons.Default.Close, s.done, tint = pal.noticeInk, modifier = Modifier.padding(start = 8.dp).size(26.dp))
            }
        }
        BigButton(s.readAloud, Marigold, Modifier.fillMaxWidth()) { vm.speakSummary(period) }
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                shape = RoundedCornerShape(10.dp), onClick = { vm.stopSpeaking(); vm.shareSlipImage(period) },
                enabled = !exporting,
                modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 52.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = pal.primaryBtn, contentColor = Color.White),
            ) {
                if (exporting) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                } else {
                    Icon(Icons.Default.Share, null, tint = Color.White, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(6.dp))
                Text(s.shareSlip, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 3, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.weight(1f, fill = false))
            }
            Button(
                shape = RoundedCornerShape(10.dp), onClick = { vm.exportPdf(period) },
                enabled = !exporting,
                modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 52.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = pal.secondaryBtn, contentColor = Color.White),
            ) {
                if (exporting) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                } else {
                    Icon(Icons.Default.Share, null, tint = Color.White, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(6.dp))
                Text(s.exportPdf, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 3, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.weight(1f, fill = false))
            }
        }
        Spacer(Modifier.height(24.dp))
    }
    val slipFile by vm.slipPreview.collectAsStateWithLifecycle()
    slipFile?.let { file ->
        val whatsApp = remember { vm.installedWhatsAppPackage() }
        SlipPreviewDialog(
            file = file,
            s = s,
            whatsAppPackage = whatsApp,
            onDismiss = vm::dismissSlipPreview,
            onShareWhatsApp = { whatsApp?.let { pkg -> vm.shareSlipFile(file, pkg) } },
            onShare = { vm.shareSlipFile(file) },
        )
    }
}


/** Full preview of the rendered parchi PNG before sending directly on WhatsApp or another app. */
@Composable
private fun SlipPreviewDialog(
    file: java.io.File,
    s: Strings,
    whatsAppPackage: String?,
    onDismiss: () -> Unit,
    onShareWhatsApp: () -> Unit,
    onShare: () -> Unit,
) {
    val pal = Pal
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp).clip(RoundedCornerShape(16.dp)).background(pal.chalk).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(s.slipPreviewTitle, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.ExtraBold, color = pal.ink, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, s.cancel, tint = pal.inkSoft) }
            }
            val bmp = rememberPhoto(file.path, 1400)
            Box(
                Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState())
                    .clip(RoundedCornerShape(10.dp)).border(1.dp, pal.rule, RoundedCornerShape(10.dp)).background(Paper),
                contentAlignment = Alignment.Center,
            ) {
                if (bmp != null) {
                    Image(bmp, s.slipPreviewTitle, Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
                } else {
                    CircularProgressIndicator(color = pal.ink, modifier = Modifier.padding(32.dp))
                }
            }
            if (whatsAppPackage != null) {
                Button(
                    onClick = onShareWhatsApp,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Leaf, contentColor = Color.White),
                ) {
                    Icon(Icons.Default.Share, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(s.sendOnWhatsApp, fontSize = 17.sp, lineHeight = 23.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                }
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    ) { Text(s.cancel, fontSize = 15.sp, lineHeight = 21.sp, color = pal.ink, textAlign = TextAlign.Center) }
                    OutlinedButton(
                        onClick = onShare,
                        modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Icon(Icons.Default.Share, null, tint = pal.ink, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(s.share, fontSize = 15.sp, lineHeight = 21.sp, color = pal.ink, textAlign = TextAlign.Center)
                    }
                }
            } else {
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 52.dp),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    ) { Text(s.cancel, fontSize = 16.sp, lineHeight = 22.sp, color = pal.ink, textAlign = TextAlign.Center) }
                    Button(
                        onClick = onShare,
                        modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 52.dp),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = pal.marigold, contentColor = pal.onMarigold),
                    ) {
                        Icon(Icons.Default.Share, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(s.share, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

/** Change a saved line: kind, amount, day and (for an expense) what it was for. */
@Composable
private fun EditEntryDialog(vm: AppViewModel, e: Entry, s: Strings, onDone: () -> Unit) {
    // A plain dialog (not AlertDialog): its measuring does not get along with chips that wrap.
    val allEntries by vm.entries.collectAsStateWithLifecycle()
    val recent = remember(allEntries, s.lang) {
        vm.recentContractors().map(s::localizeName).filter(String::isNotBlank).distinctBy { it.lowercase() }
    }
    val recentItems = remember(allEntries, s.lang) {
        vm.recentExpenseItems().map(s::localizeItem).filter(String::isNotBlank).distinctBy { it.lowercase() }
    }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDone) {
        EditEntryForm(e, s, onCancel = onDone, recentContractors = recent, recentExpenseItems = recentItems) { type, amount, day, category, contractor, item ->
            if (vm.editEntry(e, type, amount, day, category, contractor, item)) onDone()
        }
    }
}

@Composable
internal fun EditEntryForm(e: Entry, s: Strings, onCancel: () -> Unit, onSave: (EntryType, String, Long, ExpenseCategory) -> Unit) {
    EditEntryForm(e, s, onCancel, emptyList(), emptyList()) { type, amount, day, category, _, _ -> onSave(type, amount, day, category) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EditEntryForm(
    e: Entry,
    s: Strings,
    onCancel: () -> Unit,
    recentContractors: List<String> = emptyList(),
    recentExpenseItems: List<String> = emptyList(),
    onSave: (EntryType, String, Long, ExpenseCategory, String, String) -> Unit,
) {
    var type by remember(e.id) { mutableStateOf(e.type) }
    var category by remember(e.id) { mutableStateOf(e.category ?: ExpenseCategory.OTHER) }
    var day by remember(e.id) { mutableStateOf(e.epochDay) }
    var amount by remember(e.id) { mutableStateOf(Money.format(e.amountPaise)) }
    var contractor by remember(e.id, s.lang) { mutableStateOf(s.localizeName(Detail.decode(e.detail).contractor)) }
    var item by remember(e.id, s.lang) { mutableStateOf(s.localizeItem(Detail.decode(e.detail).item)) }
    val bad = Money.parseTyped(amount) == null
    val today = LocalDate.now().toEpochDay()
    val pal = Pal
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(pal.paper).padding(20.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(s.editEntry, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = pal.ink)
        Choice(type, EntryType.entries, s::typeName, onPick = { type = it }, icon = ::typeIcon)
        if (type == EntryType.EXPENSE) Choice(category, ExpenseCategory.entries, s::categoryName, onPick = { category = it })
        var pickingCalendar by remember { mutableStateOf(false) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { day -= 1 }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, s.earlierDay, tint = pal.ink) }
            OutlinedButton(
                onClick = { pickingCalendar = true },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Icon(Icons.Default.DateRange, null, tint = pal.ink, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(LocalDate.ofEpochDay(day).format(dayFormat(s.lang)), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = pal.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = { if (day < today) day += 1 }, enabled = day < today) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, s.laterDay, tint = if (day < today) pal.ink else pal.inkSoft) }
        }
        if (pickingCalendar) {
            CalendarDateDialog(
                selectedDate = LocalDate.ofEpochDay(day),
                s = s,
                onDismiss = { pickingCalendar = false },
                onPicked = { picked -> pickingCalendar = false; day = picked.toEpochDay() },
            )
        }
        OutlinedTextField(
            value = amount, onValueChange = { amount = it }, label = { Text(s.amountLabel) },
            isError = bad, supportingText = if (bad) ({ Text(s.amountInvalid) }) else null,
            textStyle = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, color = pal.ink),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth(),
        )
        if (type == EntryType.WORK) {
            OutlinedTextField(
                value = item, onValueChange = { item = it.take(40) }, label = { Text(s.workSourceLabel) },
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = pal.ink),
                singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
        }
        if (type == EntryType.EXPENSE) {
            OutlinedTextField(
                value = item, onValueChange = { item = it.take(40) }, label = { Text(s.itemLabel) },
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = pal.ink),
                singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
            if (recentExpenseItems.isNotEmpty()) {
                RecentContractorChips(recentExpenseItems, item) { item = it }
            }
        } else {
            val whoLabel = if (type == EntryType.LOAN_TAKEN || type == EntryType.LOAN_GIVEN) s.loanPersonLabel else s.contractorLabel
            OutlinedTextField(
                value = contractor, onValueChange = { contractor = it.take(40) }, label = { Text(whoLabel) },
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = pal.ink),
                singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
            if (recentContractors.isNotEmpty()) {
                RecentContractorChips(recentContractors, contractor) { contractor = it }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onCancel, modifier = Modifier.heightIn(min = 48.dp)) { Text(s.cancel, fontSize = 17.sp) }
            TextButton(onClick = { onSave(type, amount, day, category, contractor, item) }, enabled = !bad, modifier = Modifier.heightIn(min = 48.dp)) { Text(s.done, fontSize = 17.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

/** Full calendar picker (today or earlier) shared by Review and Ledger entry editing. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CalendarDateDialog(
    selectedDate: LocalDate,
    s: Strings,
    onDismiss: () -> Unit,
    onPicked: (LocalDate) -> Unit,
) {
    val today = remember { LocalDate.now() }
    val todayUtcMs = remember(today) { today.atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli() }
    val initialUtcMs = remember(selectedDate) {
        selectedDate.coerceAtMost(today).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
    }
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initialUtcMs,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis <= todayUtcMs
            override fun isSelectableYear(year: Int): Boolean = year <= today.year
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val ms = state.selectedDateMillis
                    if (ms != null) {
                        val picked = java.time.Instant.ofEpochMilli(ms).atZone(java.time.ZoneOffset.UTC).toLocalDate()
                        onPicked(picked.coerceAtMost(today))
                    } else onDismiss()
                },
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(s.done, fontSize = 17.sp, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text(s.cancel, fontSize = 17.sp) }
        },
    ) {
        DatePicker(state = state)
    }
}
