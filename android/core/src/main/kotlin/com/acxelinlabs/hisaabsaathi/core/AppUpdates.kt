package com.acxelinlabs.hisaabsaathi.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Signed metadata for a newer sideloaded/pilot APK release (`release.json` + `release.json.sig`
 * next to `models.json` on Hugging Face). Verified with the same ECDSA P-256 public key built
 * into the app (`MODEL_KEY`) before anything is shown to the worker.
 */
@Serializable
data class AppRelease(
    val format: Int = 1,
    val versionCode: Int,
    val versionName: String,
    val url: String,
    val notes: String = "",
)

object AppUpdates {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    /** Only official Hugging Face / GitHub release URLs are accepted, even if signed. */
    private val allowedUrl = Regex(
        """^https://(huggingface\.co/AcxelinLabs/hisaabsaathi-model|github\.com/acxelinlabs/hisaabsaathi)/[A-Za-z0-9._/\-]+$""",
    )

    fun parse(text: String): AppRelease? = runCatching {
        json.decodeFromString(AppRelease.serializer(), text)
    }.getOrNull()?.takeIf { it.format == 1 }

    fun encode(r: AppRelease): String = json.encodeToString(AppRelease.serializer(), r)

    fun verify(manifest: ByteArray, signatureBase64: String, publicKeyBase64: String): Boolean =
        ModelUpdates.verify(manifest, signatureBase64, publicKeyBase64)

    fun acceptable(r: AppRelease): Boolean =
        r.versionCode > 0 && r.versionName.isNotBlank() && r.versionName.length <= 32 &&
            allowedUrl.matches(r.url)

    /** Returns [r] when valid and strictly newer than [currentVersionCode], else null. */
    fun newer(r: AppRelease, currentVersionCode: Int): AppRelease? =
        r.takeIf { acceptable(it) && it.versionCode > currentVersionCode }
}
