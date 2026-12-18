package com.acxelinlabs.hisaabsaathi.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.compose.ui.graphics.asImageBitmap
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.acxelinlabs.hisaabsaathi.R
import com.acxelinlabs.hisaabsaathi.core.Faces
import com.acxelinlabs.hisaabsaathi.core.Strings
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetector
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.face.FaceLandmark
import java.util.concurrent.Executors

/**
 * The front camera, looking for one face. ML Kit's face finder (bundled, on the phone) gives the
 * eyes, nose and mouth; each usable frame goes to [AppViewModel.faceFrame] as pixels and is then
 * dropped. No picture is ever saved or sent.
 */
@Composable
fun FaceCamera(vm: AppViewModel, modifier: Modifier = Modifier, onError: () -> Unit = { vm.faceCameraFailed() }) {
    val context = LocalContext.current
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val fail by androidx.compose.runtime.rememberUpdatedState(onError)
    val previewView = androidx.compose.runtime.remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    DisposableEffect(owner) {
        var disposed = false
        val worker = Executors.newSingleThreadExecutor()
        val finder = FaceDetection.getClient(
            FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
                .setMinFaceSize(0.25f)
                .build(),
        )
        val main = ContextCompat.getMainExecutor(context)
        val future = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null
        future.addListener({
            if (disposed) return@addListener
            val p = runCatching { future.get() }.getOrNull() ?: return@addListener fail()
            provider = p
            if (!runCatching { p.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) }.getOrDefault(false)) {
                return@addListener fail()
            }
            val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
            // A small picture is enough for a face filling a quarter of it, and quick on cheap phones.
            val analysis = ImageAnalysis.Builder()
                .setResolutionSelector(
                    ResolutionSelector.Builder().setResolutionStrategy(
                        ResolutionStrategy(android.util.Size(640, 480), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER),
                    ).build(),
                )
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
            analysis.setAnalyzer(worker) { frame ->
                readFace(frame, finder, shouldRead = { !disposed && vm.wantsFaceFrame() }) { argb, w, h, pts ->
                    vm.faceFrame(argb, w, h, pts)
                }
            }
            val bound = runCatching {
                p.unbindAll()
                p.bindToLifecycle(owner, CameraSelector.DEFAULT_FRONT_CAMERA, preview, analysis)
            }
            if (bound.isFailure) fail()
        }, main)
        onDispose {
            disposed = true
            runCatching { provider?.unbindAll() }
            runCatching { finder.close() }
            worker.shutdown()
        }
    }
    val countdown by vm.faceCountdown.collectAsStateWithLifecycle()
    val preview by vm.facePreview.collectAsStateWithLifecycle()
    androidx.compose.foundation.layout.Box(modifier.clip(RoundedCornerShape(16.dp)), contentAlignment = androidx.compose.ui.Alignment.Center) {
        AndroidView(factory = { previewView }, modifier = androidx.compose.ui.Modifier.fillMaxSize())
        preview?.let { jpeg ->
            val bmp = androidx.compose.runtime.remember(jpeg) { android.graphics.BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size)?.asImageBitmap() }
            if (bmp != null) androidx.compose.foundation.Image(bmp, null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = androidx.compose.ui.Modifier.fillMaxSize())
        }
        if (preview == null) countdown?.let {
            androidx.compose.material3.Text(it.toString(), fontSize = 120.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold, color = androidx.compose.ui.graphics.Color.White,
                style = androidx.compose.ui.text.TextStyle(shadow = androidx.compose.ui.graphics.Shadow(androidx.compose.ui.graphics.Color.Black, blurRadius = 16f)))
        }
    }
}

/** One frame: upright pixels and the five face points, only when exactly one face is clear. Always closes the frame and recycles bitmaps. */
private fun readFace(
    frame: ImageProxy,
    finder: FaceDetector,
    shouldRead: () -> Boolean,
    onFace: (IntArray, Int, Int, FloatArray) -> Unit,
) {
    var raw: android.graphics.Bitmap? = null
    var upright: android.graphics.Bitmap? = null
    try {
        if (!shouldRead()) return
        raw = frame.toBitmap()
        val turn = frame.imageInfo.rotationDegrees
        upright = if (turn == 0) raw else android.graphics.Bitmap.createBitmap(
            raw, 0, 0, raw.width, raw.height, android.graphics.Matrix().apply { postRotate(turn.toFloat()) }, true,
        )
        val bmp = upright
        val faces = Tasks.await(finder.process(InputImage.fromBitmap(bmp, 0)))
        val face = faces.singleOrNull() ?: return
        // Skip strongly turned faces: landmarks and embeddings degrade sharply in profile.
        if (kotlin.math.abs(face.headEulerAngleY) > 35f || kotlin.math.abs(face.headEulerAngleX) > 30f) return
        val w = bmp.width; val h = bmp.height
        val box = face.boundingBox
        // Skip faces badly cut off at the edge of the frame.
        if (box.left < -box.width() * 0.15f || box.top < -box.height() * 0.15f ||
            box.right > w + box.width() * 0.15f || box.bottom > h + box.height() * 0.15f
        ) return
        fun at(type: Int) = face.getLandmark(type)?.position?.let { it.x to it.y }
        val pts = Faces.points(
            at(FaceLandmark.LEFT_EYE) ?: return, at(FaceLandmark.RIGHT_EYE) ?: return, at(FaceLandmark.NOSE_BASE) ?: return,
            at(FaceLandmark.MOUTH_LEFT) ?: return, at(FaceLandmark.MOUTH_RIGHT) ?: return,
        )
        if (!Faces.usable(pts, w, h)) return
        val argb = IntArray(w * h).also { bmp.getPixels(it, 0, w, 0, 0, w, h) }
        onFace(argb, w, h, pts)
    } catch (_: Exception) {
        // A frame that cannot be read is skipped; the next one comes in a moment.
    } finally {
        if (upright != null && upright !== raw) upright.recycle()
        raw?.recycle()
        frame.close()
    }
}

/** Runs [then] with the camera permission (asked the first time). */
@Composable
private fun rememberCameraThen(onDenied: () -> Unit = {}, then: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (granted) then() else onDenied() }
    return {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) then()
        else runCatching { ask.launch(Manifest.permission.CAMERA) }
    }
}

/**
 * Face lock / "Who is it?" screen.
 * - When a single person enabled face lock, this acts as a real lock screen: only a matching face
 *   (2 consecutive frames >= Faces.SAME) or the phone's real PIN/pattern/fingerprint (KeyguardManager)
 *   can unlock the app — no tap-picture or Yes/No bypass is shown.
 * - On a multi-person phone, face-protected accounts require face (or phone PIN/fingerprint), while
 *   accounts without face lock can still be opened by name or picture.
 */
@Composable
fun WhoIsItScreen(vm: AppViewModel, s: Strings) {
    val people by vm.people.collectAsStateWithLifecycle()
    val mode by vm.faceMode.collectAsStateWithLifecycle()
    val candidate by vm.candidate.collectAsStateWithLifecycle()
    val unlockMessage by vm.faceUnlockMessage.collectAsStateWithLifecycle()
    val packStates by vm.packStates.collectAsStateWithLifecycle()
    val facePackState = packStates[vm.facePack.id]
    val context = LocalContext.current
    val singleFaceLocked = people.persons.size == 1 && people.persons.single().face
    val anyFaceLocked = people.persons.any { it.face }

    val keyguard = androidx.compose.runtime.remember {
        context.getSystemService(android.content.Context.KEYGUARD_SERVICE) as? android.app.KeyguardManager
    }
    val deviceSecure = androidx.compose.runtime.remember(keyguard) {
        runCatching { keyguard?.isDeviceSecure == true }.getOrDefault(false)
    }
    var credentialTargetId by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<Int?>(null) }
    val credentialLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == android.app.Activity.RESULT_OK) {
            vm.unlockWithDeviceCredential(credentialTargetId)
        }
        credentialTargetId = null
    }
    val unlockWithPhoneCredential: (Int?) -> Unit = { targetId ->
        @Suppress("DEPRECATION")
        val intent = runCatching { keyguard?.createConfirmDeviceCredentialIntent(s.faceLockTitle, null) }.getOrNull()
        if (intent != null) {
            credentialTargetId = targetId
            vm.stopSpeaking()
            vm.stopFace()
            vm.suppressRelockOnce()
            runCatching { credentialLauncher.launch(intent) }
        }
    }

    val look = rememberCameraThen(
        onDenied = {
            if (anyFaceLocked) {
                vm.faceUnlockMessage.value = s.faceNotMatched
                vm.speakGuide(s.faceNotMatched)
            } else {
                vm.speakGuide(s.whoTitle + " " + s.whoSayName)
            }
        },
    ) { vm.startFaceLogin() }
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (granted) vm.sayWhoByName() }
    val sayName = {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) vm.sayWhoByName()
        else micPermission.launch(Manifest.permission.RECORD_AUDIO)
    }
    // Start face verification immediately whenever any person has face lock enabled.
    LaunchedEffect(anyFaceLocked) {
        if (anyFaceLocked) look() else vm.speakGuide(s.whoTitle + " " + s.whoSayName)
    }
    DisposableEffect(Unit) { onDispose { vm.stopFace(); vm.stopSpeaking() } }

    val p = Pal
    val listening by vm.answering.collectAsStateWithLifecycle()
    val level by vm.level.collectAsStateWithLifecycle()
    val muted by vm.muted.collectAsStateWithLifecycle()
    Column(
        Modifier.fillMaxSize().background(p.chalk).systemBarsPadding().padding(20.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (singleFaceLocked) s.faceLockTitle else s.whoTitle,
                fontSize = 28.sp, fontWeight = FontWeight.Bold, color = p.ink, modifier = Modifier.weight(1f),
            )
            SpeakerButton(if (muted) s.unmuteSpeaker else s.muteSpeaker, muted = muted) {
                vm.toggleReadAloud(if (anyFaceLocked) "${if (singleFaceLocked) s.faceLockTitle else s.whoTitle}. ${s.whoLook}" else "${s.whoTitle} ${s.whoSayName}")
            }
        }
        if (mode == AppViewModel.FaceMode.LOGIN) {
            FaceCamera(vm, Modifier.fillMaxWidth().aspectRatio(3f / 4f))
            if (facePackState is com.acxelinlabs.hisaabsaathi.models.PackState.Downloading) {
                LinearProgressIndicator(
                    progress = { facePackState.fraction },
                    modifier = Modifier.fillMaxWidth(),
                    color = p.leaf,
                )
                Text("${s.faceGettingReady} ${(facePackState.fraction * 100).toInt()}%", fontSize = 15.sp, color = p.inkSoft)
            } else {
                Text(s.whoLook, fontSize = 18.sp, color = p.inkSoft)
            }
        }
        unlockMessage?.let { msg ->
            Text(msg, fontSize = 17.sp, lineHeight = 23.sp, fontWeight = FontWeight.SemiBold, color = p.sindoor)
        }
        if (anyFaceLocked && mode == null) {
            OutlinedButton(
                onClick = look, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                shape = RoundedCornerShape(10.dp), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Text(s.tryFaceAgain, fontSize = 18.sp, lineHeight = 24.sp, color = p.ink, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            }
        }
        if (anyFaceLocked && deviceSecure) {
            OutlinedButton(
                onClick = { unlockWithPhoneCredential(people.current) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                shape = RoundedCornerShape(10.dp), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Icon(Icons.Default.Lock, null, tint = p.ink, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(s.unlockWithPhoneLock, fontSize = 16.sp, lineHeight = 22.sp, color = p.ink, textAlign = TextAlign.Center)
            }
        }

        // Only show name/picture picker for multi-person households (or when no face lock is active).
        if (!singleFaceLocked) {
            val c = candidate
            if (c != null && !c.face) {
                Text(s.isItYou(c.name), fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = p.ink)
                ConsentButtons(s.yes, s.no, onYes = { vm.answerCandidate(true) }, onNo = { vm.answerCandidate(false) })
            }
            if (people.persons.any { !it.face }) {
                val haptic = LocalHapticFeedback.current
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    LiveMicButton(
                        size = 112.dp,
                        listening = listening,
                        thinking = false,
                        level = level,
                        contentDescription = s.whoSayName,
                        onClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); sayName() },
                    )
                }
                Text(
                    if (listening) "${s.listening}\n${s.tapToStop}" else s.whoSayName,
                    fontSize = 18.sp, lineHeight = 25.sp,
                    color = if (listening) p.sindoor else p.inkSoft,
                    fontWeight = if (listening) FontWeight.SemiBold else FontWeight.Normal,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                )
            }
            people.persons.forEach { person ->
                val photo by vm.photoOf(person.id).collectAsStateWithLifecycle()
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(p.paper)
                        .clickable { vm.selectPersonFromList(person.id) }
                        .padding(12.dp).heightIn(min = 56.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Avatar(photo, 56.dp)
                    Spacer(Modifier.width(14.dp))
                    Text(person.name.ifBlank { "—" }, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = p.ink, modifier = Modifier.weight(1f))
                    if (person.face) {
                        Icon(Icons.Default.Lock, s.faceLockTitle, tint = p.inkSoft, modifier = Modifier.size(20.dp))
                    }
                }
            }
            OutlinedButton(
                onClick = { vm.stopSpeaking(); vm.startAddPerson() }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                shape = RoundedCornerShape(10.dp), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Text(s.addPerson, fontSize = 18.sp, lineHeight = 24.sp, color = p.ink, textAlign = TextAlign.Center)
            }
        }
    }
}

/**
 * "Shall I remember your face?": what it is for, that it stays on this phone, and what it cannot
 * promise. Two equal buttons; nothing chosen beforehand. Asked once per person.
 */
@Composable
fun FaceConsent(vm: AppViewModel, s: Strings, onDone: () -> Unit, startNow: Boolean = false) {
    val mode by vm.faceMode.collectAsStateWithLifecycle()
    val enrollStep by vm.faceEnrollProgress.collectAsStateWithLifecycle()
    val packStates by vm.packStates.collectAsStateWithLifecycle()
    val facePackState = packStates[vm.facePack.id]
    var answered by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var saidYes by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var seen by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    // Camera not allowed: the same as no (nothing is kept), and setup goes on.
    val look = rememberCameraThen(onDenied = { saidYes = false; vm.faceConsent(false) }) { vm.faceConsent(true) }
    // A spoken yes: the same as pressing yes.
    LaunchedEffect(startNow) { if (startNow && !answered) { saidYes = true; answered = true; look() } }
    // Always release the camera and stop speaking if the worker leaves this step partway through.
    DisposableEffect(Unit) { onDispose { vm.stopFace(); vm.stopSpeaking() } }
    // No, or the face was saved, failed or stopped: setup goes on.
    LaunchedEffect(mode) { if (mode != null) seen = true }
    val twin by vm.faceDuplicateOf.collectAsStateWithLifecycle()
    LaunchedEffect(mode, answered, saidYes, seen, twin) { if (twin == null && answered && (!saidYes || (seen && mode == null))) onDone() }
    FaceDuplicatePrompt(vm, s)
    val muted by vm.muted.collectAsStateWithLifecycle()
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(s.faceTitle, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Pal.ink, lineHeight = 32.sp, modifier = Modifier.weight(1f))
            SpeakerButton(if (muted) s.unmuteSpeaker else s.muteSpeaker, muted = muted) {
                vm.toggleReadAloud(if (mode == AppViewModel.FaceMode.ENROLL) s.faceLook else "${s.faceAsk} ${s.faceLimits}")
            }
        }
        if (mode == AppViewModel.FaceMode.ENROLL) {
            FaceCamera(vm, Modifier.fillMaxWidth().aspectRatio(3f / 4f))
            if (facePackState is com.acxelinlabs.hisaabsaathi.models.PackState.Downloading) {
                LinearProgressIndicator(
                    progress = { facePackState.fraction },
                    modifier = Modifier.fillMaxWidth(),
                    color = Pal.leaf,
                )
                Text("${s.faceGettingReady} ${(facePackState.fraction * 100).toInt()}%", fontSize = 16.sp, color = Pal.inkSoft)
            } else {
                Text(if (enrollStep > 0) s.faceEnrollStep(enrollStep, 3) else s.faceLook, fontSize = 18.sp, color = Pal.inkSoft)
            }
            OutlinedButton(
                onClick = { vm.stopSpeaking(); vm.cancelFaceEnroll() }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                shape = RoundedCornerShape(10.dp), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Text(s.cancel, fontSize = 17.sp, lineHeight = 24.sp, color = Pal.ink, textAlign = TextAlign.Center)
            }
        } else if (!answered) {
            Text(s.faceAsk, fontSize = 19.sp, color = Pal.ink, lineHeight = 26.sp)
            Text(s.faceLimits, fontSize = 16.sp, color = Pal.inkSoft, lineHeight = 22.sp)
            ConsentButtons(s.yes, s.no, onYes = { vm.stopSpeaking(); saidYes = true; answered = true; look() }, onNo = { vm.stopSpeaking(); answered = true; vm.faceConsent(false) })
        }
    }
}

/** Yes and no, the same size and colour: neither is suggested. */
@Composable
fun ConsentButtons(yes: String, no: String, onYes: () -> Unit, onNo: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(
            onClick = onYes, modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 60.dp),
            shape = RoundedCornerShape(10.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
        ) {
            Text(yes, fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold, color = Pal.ink, textAlign = TextAlign.Center)
        }
        OutlinedButton(
            onClick = onNo, modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 60.dp),
            shape = RoundedCornerShape(10.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
        ) {
            Text(no, fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold, color = Pal.ink, textAlign = TextAlign.Center)
        }
    }
}

/**
 * Dual-ring live voice microphone button: an ambient breathing wave plus an inner ring that
 * swells directly with live microphone RMS level so workers immediately see it hearing them.
 */
@Composable
fun LiveMicButton(
    size: Dp,
    listening: Boolean,
    thinking: Boolean,
    level: Float,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = Pal
    val active = if (p.dark) Color(0xFFD93B3B) else Sindoor
    val levelScale by animateFloatAsState(if (listening) 1.04f + level.coerceIn(0f, 1f) * 0.42f else 1f, label = "micLevel")
    val waveScale = if (listening) {
        val infinite = rememberInfiniteTransition(label = "micWave")
        val s by infinite.animateFloat(
            initialValue = 1.0f,
            targetValue = 1.24f,
            animationSpec = infiniteRepeatable(tween(950), RepeatMode.Reverse),
            label = "micWaveScale",
        )
        s
    } else 1f
    Box(contentAlignment = Alignment.Center, modifier = modifier.size(size)) {
        if (listening) {
            Box(
                Modifier.size(size * 0.92f).scale(waveScale).clip(CircleShape)
                    .background(active.copy(alpha = 0.14f)),
            )
        }
        Box(
            Modifier.size(size * 0.90f).scale(levelScale).clip(CircleShape)
                .background(if (listening) active.copy(alpha = 0.28f) else p.marigold.copy(alpha = 0.28f)),
        )
        val bgColor by androidx.compose.animation.animateColorAsState(
            targetValue = if (listening) active else p.marigold,
            animationSpec = tween(180),
            label = "micBg",
        )
        Box(
            Modifier.size(size * 0.78f).clip(CircleShape).background(bgColor)
                .clickable(onClickLabel = contentDescription, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.animation.AnimatedContent(
                targetState = thinking,
                transitionSpec = {
                    (androidx.compose.animation.fadeIn(tween(150)) + androidx.compose.animation.scaleIn(tween(150), initialScale = 0.84f))
                        .togetherWith(androidx.compose.animation.fadeOut(tween(120)) + androidx.compose.animation.scaleOut(tween(120), targetScale = 0.84f))
                },
                label = "micIconSwap",
            ) { isThinking ->
                if (isThinking) CircularProgressIndicator(color = p.onMarigold)
                else Icon(
                    painterResource(R.drawable.ic_mic),
                    contentDescription,
                    tint = if (listening) Color.White else p.onMarigold,
                    modifier = Modifier.size(size * 0.38f),
                )
            }
        }
    }
}

/**
 * Docked voice command button for top app bars (Ledger, Summary, Settings, Profile):
 * always 1 tap away without ever floating over switches, buttons, or card text.
 */
@Composable
fun TopBarCommandMic(vm: AppViewModel, s: Strings, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (granted) vm.commandMic() }
    val capture by vm.capture.collectAsStateWithLifecycle()
    val listening = capture == Capture.Listening
    IconButton(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) vm.commandMic()
            else ask.launch(Manifest.permission.RECORD_AUDIO)
        },
        modifier = modifier,
    ) {
        Box(
            Modifier.size(36.dp).clip(CircleShape).background(if (listening) Sindoor else Pal.marigold),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(R.drawable.ic_mic),
                s.sayCommand,
                tint = if (listening) Color.White else Pal.onMarigold,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** Kept for compatibility if any caller still renders a standalone round CommandMic. */
@Composable
fun CommandMic(vm: AppViewModel, s: Strings, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (granted) vm.commandMic() }
    val capture by vm.capture.collectAsStateWithLifecycle()
    FloatingActionButton(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) vm.commandMic()
            else ask.launch(Manifest.permission.RECORD_AUDIO)
        },
        containerColor = if (capture == Capture.Listening) Pal.sindoor else Pal.marigold,
        contentColor = if (capture == Capture.Listening) Color.White else Pal.onMarigold,
        shape = CircleShape, modifier = modifier.size(64.dp),
    ) { Icon(painterResource(R.drawable.ic_mic), s.sayCommand, modifier = Modifier.size(30.dp)) }
}

/**
 * "This face is already saved as X. Are you X?" — said aloud and answered by voice or by tapping.
 * Yes opens X's khata (a person being added is dropped: they already exist). No keeps no face,
 * so a look-alike can never open X's khata; their name opens theirs.
 */
@Composable
fun FaceDuplicatePrompt(vm: AppViewModel, s: Strings) {
    val twin by vm.faceDuplicateOf.collectAsStateWithLifecycle()
    val t = twin ?: return
    val question = s.faceAlreadyKnown(t.name.ifBlank { s.notGiven })
    LaunchedEffect(t.id) { vm.askHomeCardYesNo(question) { yes -> vm.answerFaceDuplicate(yes) } }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = {},
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(question, fontSize = 19.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold, color = Pal.ink, modifier = Modifier.weight(1f))
                SpeakerButton(s.listen) { vm.toggleReadAloud(question) }
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = { vm.stopSpeaking(); vm.answerFaceDuplicate(true) }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(s.yes, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = { vm.stopSpeaking(); vm.answerFaceDuplicate(false) }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(s.no, fontSize = 18.sp)
            }
        },
    )
}
