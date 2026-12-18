package com.acxelinlabs.hisaabsaathi.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.acxelinlabs.hisaabsaathi.BuildConfig
import com.acxelinlabs.hisaabsaathi.R
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.acxelinlabs.hisaabsaathi.core.Lang
import com.acxelinlabs.hisaabsaathi.core.Strings
import com.acxelinlabs.hisaabsaathi.data.Settings
import com.acxelinlabs.hisaabsaathi.models.Catalog
import com.acxelinlabs.hisaabsaathi.models.Pack
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.acxelinlabs.hisaabsaathi.models.PackState

@Composable
internal fun PackRow(vm: AppViewModel, pack: Pack, s: Strings, allowDelete: Boolean = true, canDownload: Boolean = true, title: String = pack.title) {
    val states by vm.packStates.collectAsStateWithLifecycle()
    val state = states[pack.id] ?: PackState.Missing
    val p = Pal
    // What it does, in the worker's words, and its size. Model names and licences are in Credits.
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(title, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = p.ink)
        Text("${pack.bytes / 1_000_000} MB", fontSize = 13.sp, color = p.inkSoft)
        when (state) {
            PackState.Missing -> if (canDownload) OutlinedButton(
                shape = RoundedCornerShape(10.dp), onClick = { vm.download(pack) },
                modifier = Modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            ) { Text(s.download, color = p.ink, lineHeight = 22.sp, textAlign = TextAlign.Center) }
            is PackState.Downloading -> {
                LinearProgressIndicator(progress = { state.fraction }, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), color = p.leaf)
                Text(if (state.waiting) "${s.waitingForInternet} ${(state.fraction * 100).toInt()}%" else "${s.downloading} ${(state.fraction * 100).toInt()}%", color = p.ink)
                if (state.waiting && canDownload) OutlinedButton(
                    shape = RoundedCornerShape(10.dp), onClick = { vm.download(pack) },
                    modifier = Modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                ) { Text(s.download, color = p.ink, lineHeight = 22.sp, textAlign = TextAlign.Center) }
            }
            PackState.Ready -> Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Check, null, tint = p.leaf)
                Text(s.installed, color = p.leaf, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(start = 6.dp))
                if (allowDelete) TextButton(onClick = { vm.deletePack(pack) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(s.delete, color = p.sindoor) }
            }
            is PackState.Failed -> {
                Text(state.message.removePrefix("space:").toLongOrNull()?.takeIf { state.message.startsWith("space:") }?.let(s::notEnoughSpace) ?: s.downloadFailed, color = p.sindoor)
                if (canDownload) OutlinedButton(
                    shape = RoundedCornerShape(10.dp), onClick = { vm.download(pack) },
                    modifier = Modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                ) { Text(s.download, color = p.ink, lineHeight = 22.sp, textAlign = TextAlign.Center) }
            }
        }
    }
}

@Composable
internal fun LanguagePicker(vm: AppViewModel, settings: Settings, onDark: Boolean = false, numbered: Boolean = false, lit: Lang? = null, onPicked: (Lang) -> Unit = {}) {
    val p = Pal
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 2-column grid keeps all 6 languages compact above the fold on Screen 1 and in Settings.
        Lang.entries.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { l ->
                    val selected = settings.lang == l
                    val ink = when {
                        selected -> p.onMarigold
                        onDark -> Color.White
                        else -> p.ink
                    }
                    Button(
                        onClick = { vm.stopSpeaking(); vm.setLang(l); onPicked(l) }, shape = RoundedCornerShape(10.dp),
                        // The language the voice is saying now: a marigold ring.
                        modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 58.dp)
                            .then(if (l == lit) Modifier.border(3.dp, p.marigold, RoundedCornerShape(10.dp)) else Modifier),
                        contentPadding = PaddingValues(horizontal = if (numbered) 10.dp else 14.dp, vertical = 10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selected) p.marigold else if (l == lit) p.marigold.copy(alpha = 0.28f) else if (onDark) InkRaised else p.paper,
                            contentColor = ink,
                        ),
                    ) {
                        if (numbered) {
                            Box(Modifier.size(28.dp).border(2.dp, ink, CircleShape), contentAlignment = Alignment.Center) {
                                Text("${l.ordinal + 1}", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = ink)
                            }
                            Spacer(Modifier.width(8.dp))
                        }
                        // Each name is drawn in its own script's font, whatever the app language is.
                        Text(
                            l.nativeName,
                            fontSize = if (numbered) 19.sp else 20.sp,
                            lineHeight = 26.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = fontFor(l),
                            color = ink,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = if (numbered) TextAlign.Start else TextAlign.Center,
                            modifier = if (numbered) Modifier.weight(1f) else Modifier,
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- help improve the app


/** Workers who set up the app before the question existed answer it once, before anything else. */
// First-time setup is in OnboardingScreens.kt.

// ---------------------------------------------------------------- settings & privacy

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(vm: AppViewModel, settings: Settings, s: Strings, onBack: () -> Unit) {
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { vm.stopSpeaking() } }
    var confirmErase by remember { mutableStateOf(false) }
    var confirmDeleteShared by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val p = Pal
    val muted by vm.muted.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().background(p.bar).systemBarsPadding().background(p.chalk)) {
        Row(Modifier.fillMaxWidth().background(p.bar).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, s.done, tint = p.onBar) }
            Text(s.settings, color = p.onBar, fontSize = 20.sp, modifier = Modifier.weight(1f))
            SpeakerButton(if (muted) s.unmuteSpeaker else s.muteSpeaker, tint = p.onBar, muted = muted) {
                vm.toggleReadAloud(s.randomGuide("settings"))
            }
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            val update by vm.availableUpdate.collectAsStateWithLifecycle()
            update?.let { rel ->
                UpdateBanner(rel, vm, s, allowDismiss = false)
                HorizontalDivider()
            }
            Text(s.language, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            LanguagePicker(vm, settings)
            HorizontalDivider()

            // The same state list as setup and My details; the minimum wage follows the state.
            val profile by vm.profile.collectAsStateWithLifecycle()
            Text(s.workState, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            PickList(s.stateLabel, profile.state.ifEmpty { settings.region.takeIf { it != "Other" }.orEmpty() }, vm.pins.states, s, display = { com.acxelinlabs.hisaabsaathi.core.PlaceNames.display(it, s.lang) }) { vm.setWorkState(it) }
            HorizontalDivider()

            // A clearer voice for this language when it is not on the phone yet. English's is only
            // downloaded when the worker asks: here, one tap.
            val voiceStates by vm.packStates.collectAsStateWithLifecycle()
            vm.voicePack()?.takeIf { voiceStates[it.id] !is PackState.Ready }?.let { p ->
                PackRow(vm, p, s, title = s.voicePackReadAloud)
                HorizontalDivider()
            }

            val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                if (granted) vm.setReminders(true)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(s.reminders, Modifier.weight(1f), fontSize = 16.sp)
                Switch(
                    checked = settings.reminders,
                    onCheckedChange = { on ->
                        if (on && android.os.Build.VERSION.SDK_INT >= 33 &&
                            androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
                        ) {
                            vm.suppressRelockOnce()
                            notifPerm.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        }
                        vm.setReminders(on)
                    },
                )
            }
            HorizontalDivider()

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(s.darkModeLabel, Modifier.weight(1f), fontSize = 16.sp)
                Switch(checked = settings.darkMode, onCheckedChange = { vm.setDarkMode(it) })
            }
            HorizontalDivider()

            // Help improve: one line and a switch; what is sent is in the line, the rest under More.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(s.improveTitle, fontSize = 16.sp)
                    Text(s.shareCardLine, fontSize = 14.sp, color = p.inkSoft, lineHeight = 19.sp)
                }
                Switch(checked = settings.share == true, onCheckedChange = { vm.setShare(it) }, modifier = Modifier.padding(start = 12.dp))
            }
            val waiting by vm.waitingCount.collectAsStateWithLifecycle()
            val sending by vm.sendingNow.collectAsStateWithLifecycle()
            val sendStatus by vm.sendStatus.collectAsStateWithLifecycle()
            val sendErr by vm.sendStatusIsError.collectAsStateWithLifecycle()
            val counts = listOfNotNull(s.shareWaiting(waiting).takeIf { waiting > 0 }, s.shareSent(settings.sharedCount).takeIf { settings.sharedCount > 0 })
            if (counts.isNotEmpty()) Text(counts.joinToString(" · "), fontSize = 15.sp, color = p.inkSoft)
            if (waiting > 0 || sending) {
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (vm.canSend && (waiting > 0 || sending) && settings.share == true) {
                        Button(
                            shape = RoundedCornerShape(10.dp), onClick = { vm.sendNow() }, enabled = !sending,
                            modifier = Modifier.heightIn(min = 52.dp), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = p.primaryBtn, contentColor = Color.White),
                        ) {
                            if (sending) {
                                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                                Spacer(Modifier.width(8.dp))
                                Text(s.sendingNow, color = Color.White, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp, textAlign = TextAlign.Center)
                            } else {
                                Text(s.sendNow, color = Color.White, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp, textAlign = TextAlign.Center)
                            }
                        }
                    }
                    if (waiting > 0) {
                        OutlinedButton(
                            shape = RoundedCornerShape(10.dp), onClick = { confirmDeleteShared = true }, enabled = !sending,
                            modifier = Modifier.heightIn(min = 52.dp), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        ) { Text(s.deleteShared, color = p.sindoor, lineHeight = 22.sp, textAlign = TextAlign.Center) }
                    }
                }
            }
            sendStatus?.let { msg ->
                Text(msg, fontSize = 14.sp, lineHeight = 19.sp, color = if (sendErr) p.sindoor else p.leaf, fontWeight = FontWeight.Medium)
            }
            HorizontalDivider()

            // Everything a worker rarely needs: one tap away, not on the first screen.
            var more by rememberSaveable { mutableStateOf(false) }
            TextButton(onClick = { more = !more }, modifier = Modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(0.dp)) {
                Text(s.moreSettings, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = p.ink)
                Icon(if (more) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown, null, tint = p.ink)
            }
            if (more) {
                Text(s.modelPacks, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                PackRow(vm, vm.sttPack(), s, title = s.speechPackTitle)
                vm.voicePack()?.takeIf { voiceStates[it.id] is PackState.Ready }?.let { PackRow(vm, it, s, title = s.voicePackReadAloud) }
                if (Catalog.slmSupported) {
                    PackRow(vm, vm.slmPack, s, canDownload = Catalog.canDownloadSlm, title = s.smartPack)
                    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(vm::importModel) }
                    val states by vm.packStates.collectAsStateWithLifecycle()
                    val slmState = states[vm.slmPack.id]
                    if (slmState !is PackState.Ready && (slmState !is PackState.Downloading || slmState.waiting)) {
                        TextButton(onClick = { vm.suppressRelockOnce(); pick.launch(arrayOf("*/*")) }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(s.addFromPhone, color = p.ink, lineHeight = 22.sp)
                        }
                    }
                }
                HorizontalDivider()

                Text(s.backupTitle, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text(s.backupBody, fontSize = 15.sp)
                val shared by vm.people.collectAsStateWithLifecycle()
                if (shared.shared) Text(s.backupCurrentPersonNote, fontSize = 14.sp, color = p.inkSoft, lineHeight = 19.sp)
                val exporting by vm.exporting.collectAsStateWithLifecycle()
                val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(vm::restoreBackup) }
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        shape = RoundedCornerShape(10.dp), onClick = { vm.saveBackup() }, enabled = !exporting,
                        modifier = Modifier.heightIn(min = 52.dp), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = p.primaryBtn, contentColor = Color.White),
                    ) {
                        if (exporting) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(s.saveBackup, color = Color.White, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp, textAlign = TextAlign.Center)
                    }
                    Button(
                        shape = RoundedCornerShape(10.dp), onClick = { vm.suppressRelockOnce(); restore.launch(arrayOf("application/json", "application/octet-stream", "text/plain", "*/*")) },
                        modifier = Modifier.heightIn(min = 52.dp), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = p.secondaryBtn, contentColor = Color.White),
                    ) { Text(s.restoreBackup, color = Color.White, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp, textAlign = TextAlign.Center) }
                }
                HorizontalDivider()

                Text(s.privacyTitle, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text(s.privacyBody, fontSize = 15.sp)
                Text(s.improveBody, fontSize = 15.sp, color = p.inkSoft)
                HorizontalDivider()

                val problem by vm.lastProblem.collectAsStateWithLifecycle()
                if (problem.isNotEmpty()) {
                    Text(s.lastProblemLabel, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(problem, fontSize = 13.sp, color = p.inkSoft)
                    HorizontalDivider()
                }
                Text(s.credits, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(CREDITS, fontSize = 12.sp, color = p.inkSoft, lineHeight = 17.sp)
                OutlinedButton(
                    shape = RoundedCornerShape(10.dp), onClick = { vm.reopenSetup() },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                ) { Text(s.showSetupAgain, color = p.ink, lineHeight = 22.sp, textAlign = TextAlign.Center) }
                OutlinedButton(
                    shape = RoundedCornerShape(10.dp), onClick = { confirmErase = true },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                ) { Text(s.eraseAll, color = p.sindoor, lineHeight = 22.sp, textAlign = TextAlign.Center) }
            }
            HorizontalDivider()

            // Open-source attribution, Acxelin Labs brand lockup, and direct contact / website links.
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(p.paper).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Image(
                        painter = painterResource(R.drawable.ic_hisaabsaathi_logo),
                        contentDescription = s.appName,
                        modifier = Modifier.size(44.dp),
                    )
                    Column(Modifier.weight(1f)) {
                        Text(s.aboutProjectTitle, fontSize = 17.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold, color = p.ink)
                        Text("v${BuildConfig.VERSION_NAME}", fontSize = 13.sp, color = p.inkSoft)
                    }
                }
                Box(
                    Modifier.clip(RoundedCornerShape(10.dp)).background(Color.White).padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Image(
                        painter = painterResource(R.drawable.acxelin_labs_logo),
                        contentDescription = "Acxelin Labs",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.height(28.dp),
                    )
                }
                Text(s.developedByLine, fontSize = 14.sp, lineHeight = 20.sp, color = p.inkSoft)
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        shape = RoundedCornerShape(10.dp),
                        onClick = {
                            vm.stopSpeaking()
                            val email = "info@acxelinlabs.com"
                            runCatching {
                                context.startActivity(android.content.Intent(android.content.Intent.ACTION_SENDTO, android.net.Uri.parse("mailto:$email")))
                            }.onFailure {
                                val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                cm?.setPrimaryClip(android.content.ClipData.newPlainText("email", email))
                                android.widget.Toast.makeText(context, "${s.copiedToClipboard}: $email", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Icon(Icons.Default.Email, null, tint = p.ink, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("info@acxelinlabs.com", fontSize = 14.sp, lineHeight = 20.sp, color = p.ink)
                    }
                    OutlinedButton(
                        shape = RoundedCornerShape(10.dp),
                        onClick = {
                            vm.stopSpeaking()
                            val url = "https://acxelinlabs.com/"
                            runCatching {
                                context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)).addCategory(android.content.Intent.CATEGORY_BROWSABLE))
                            }.onFailure {
                                val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                cm?.setPrimaryClip(android.content.ClipData.newPlainText("url", url))
                                android.widget.Toast.makeText(context, "${s.copiedToClipboard}: $url", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text("acxelinlabs.com", fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, color = p.ink)
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
    if (confirmDeleteShared) {
        AlertDialog(
            onDismissRequest = { confirmDeleteShared = false },
            title = { Text(s.deleteShared) },
            text = { Text(s.deleteSharedQ) },
            confirmButton = {
                TextButton(onClick = {
                    vm.stopSpeaking(); vm.deleteShared(); confirmDeleteShared = false
                    android.widget.Toast.makeText(context, s.deleteSharedDone, android.widget.Toast.LENGTH_LONG).show()
                }, modifier = Modifier.heightIn(min = 48.dp)) { Text(s.yes, color = p.sindoor) }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteShared = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text(s.no) } },
        )
    }
    if (confirmErase) {
        AlertDialog(
            onDismissRequest = { confirmErase = false },
            title = { Text(s.eraseAll) },
            text = { Text(s.eraseAllQ) },
            confirmButton = {
                TextButton(onClick = {
                    vm.stopSpeaking(); vm.eraseAll(); confirmErase = false
                    android.widget.Toast.makeText(context, s.erasedAllDone, android.widget.Toast.LENGTH_SHORT).show()
                }, modifier = Modifier.heightIn(min = 48.dp)) { Text(s.yes, color = p.sindoor) }
            },
            dismissButton = { TextButton(onClick = { confirmErase = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text(s.no) } },
        )
    }
}

/** Attribution the open models and fonts ask for (CC-BY-4.0 requires credit). */
private const val CREDITS = """Speech recognition: AI4Bharat IndicConformer (MIT); English: NVIDIA Parakeet TDT-CTC 110M (CC-BY-4.0, ONNX export by k2-fsa); voice detection: Silero VAD (MIT); runtime: sherpa-onnx (Apache-2.0).
Voices: Indic Tiny TTS by Sulabh Katiyar (CC-BY-4.0, huggingface.co/sulabhkatiyar), trained on AI4Bharat Rasa (CC-BY-4.0); the English voice on the LIMMITS 2024 / SYSPIN corpus, IISc Bangalore SPIRE Lab (CC-BY-4.0); vocoder: Vocos by charactr (MIT); runtime: ONNX Runtime (MIT).
Understanding: Qwen3-0.6B by Alibaba Cloud (Apache-2.0), fine-tuned by Acxelin Labs; runtime: Google LiteRT-LM (Apache-2.0).
Fonts: Anek by EkType (SIL Open Font Licence).
PIN codes, states and districts: India Post, All India Pincode Directory (data.gov.in, Government Open Data Licence – India)."""
