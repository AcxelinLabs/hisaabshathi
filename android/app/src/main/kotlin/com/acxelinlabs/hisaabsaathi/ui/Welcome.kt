package com.acxelinlabs.hisaabsaathi.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acxelinlabs.hisaabsaathi.R
import com.acxelinlabs.hisaabsaathi.core.Strings
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Shown each time the app opens: the HisaabSaathi Voice-Parchi ₹ emblem, "Welcome to your
 * HisaabSaathi" in the worker's language, the Acxelin Labs lockup underneath, and a short ting.
 * Moves on automatically after a moment, or immediately on tap.
 */
@Composable
fun WelcomeScreen(s: Strings, playSound: Boolean = true, quick: Boolean = false, onDone: () -> Unit) {
    val context = LocalContext.current
    val grow = remember { Animatable(0.84f) }
    val fade = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (playSound) ting(context)
        launch { fade.animateTo(1f, tween(if (quick) 200 else 350)) }
        grow.animateTo(1f, tween(if (quick) 250 else 450, easing = FastOutSlowInEasing))
        delay(if (quick) 350 else 1_150)
        onDone()
    }
    Box(
        Modifier.fillMaxSize().background(Ink)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDone),
    ) {
        Column(
            Modifier.align(Alignment.Center).padding(horizontal = 32.dp).alpha(fade.value),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_hisaabsaathi_logo),
                contentDescription = s.appName,
                modifier = Modifier.scale(grow.value).size(176.dp),
            )
            Spacer(Modifier.height(28.dp))
            Text(
                s.welcome, color = Color.White, fontSize = 30.sp, lineHeight = 40.sp,
                fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(Modifier.height(18.dp))
            Box(Modifier.width(56.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Marigold))
        }
        Text(
            "Acxelin Labs · CA, USA",
            color = Color.White.copy(alpha = 0.72f),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 22.dp).alpha(fade.value),
        )
    }
}

/** A short, soft bell (res/raw/ting.wav), as a notification-type sound. Never fails the app. */
private fun ting(context: Context) {
    runCatching {
        val player = MediaPlayer()
        player.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        context.resources.openRawResourceFd(R.raw.ting).use { player.setDataSource(it) }
        player.setOnCompletionListener { it.release() }
        player.setOnErrorListener { mp, _, _ -> mp.release(); true }
        player.prepare()
        player.start()
    }
}
