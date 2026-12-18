package com.acxelinlabs.hisaabsaathi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.Base64

class AppUpdatesTest {
    private fun keyPair() = KeyPairGenerator.getInstance("EC").apply {
        initialize(ECGenParameterSpec("secp256r1"))
    }.generateKeyPair()

    @Test fun signedNewerReleaseIsAcceptedAndTamperedRejected() {
        val kp = keyPair()
        val pub = Base64.getEncoder().encodeToString(kp.public.encoded)
        val release = AppRelease(
            versionCode = 38,
            versionName = "0.9.20",
            url = "https://huggingface.co/AcxelinLabs/hisaabsaathi-model/resolve/main/HisaabSaathi.apk",
            notes = "Smaller APK and contractor tracking",
        )
        val bytes = AppUpdates.encode(release).toByteArray(Charsets.UTF_8)
        val sig = Signature.getInstance("SHA256withECDSA").run {
            initSign(kp.private); update(bytes); Base64.getEncoder().encodeToString(sign())
        }

        assertTrue(AppUpdates.verify(bytes, sig, pub))
        assertFalse(AppUpdates.verify(bytes + " ".toByteArray(), sig, pub))

        val parsed = AppUpdates.parse(String(bytes, Charsets.UTF_8))
        assertNotNull(parsed)
        assertEquals(release, AppUpdates.newer(parsed!!, currentVersionCode = 37))
        assertNull(AppUpdates.newer(parsed, currentVersionCode = 38))
        assertNull(AppUpdates.newer(parsed, currentVersionCode = 39))
    }

    @Test fun untrustedDownloadHostIsRejected() {
        val bad = AppRelease(versionCode = 99, versionName = "1.0.0", url = "https://evil.example.com/HisaabSaathi.apk")
        assertFalse(AppUpdates.acceptable(bad))
        assertNull(AppUpdates.newer(bad, currentVersionCode = 37))
    }
}
