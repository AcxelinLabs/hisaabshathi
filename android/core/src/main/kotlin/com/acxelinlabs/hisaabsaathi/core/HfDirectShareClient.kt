package com.acxelinlabs.hisaabsaathi.core

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/**
 * TEST-ONLY transport for the internal pilot: sends sealed batches straight to a Hugging Face
 * dataset repo instead of the team's Azure upload service. Every real build still uses
 * [ShareClient] and the Azure path described in docs/improve-loop.md; this class exists only in
 * the test build variant (see HisaabApp.shareServer() and the hisaab.hfTest* gradle properties).
 *
 * Batches are still sealed on-phone with the team's public key (unchanged — see [Seal]), so
 * Hugging Face only ever sees HSE1 ciphertext, exactly as Azure Blob does today. This class only
 * changes where that ciphertext is dropped off.
 *
 * It writes the exact layout hisaab_improve.pipeline.ingest already reads
 * (`incoming/<install>/<batch>.zip` + `.json`, `deleted/<install>`), via one Hugging Face "commit"
 * API call per batch (https://huggingface.co/api/datasets/{repo}/commit/main, NDJSON body with
 * base64 file contents) — no Hugging Face SDK needed on-device. server/hisaab_improve/pipeline/
 * hf_test_sync.py mirrors the repo onto local disk each run and then calls the real, unmodified
 * ingest()/export() against it.
 *
 * The embedded [token] should be a Hugging Face fine-grained token scoped to write-only access
 * on this one dataset repo — nothing else — precisely because this class ships inside an APK,
 * which anyone holding the file can unzip and read strings out of. Treat it as disposable: rotate
 * it when the pilot ends. See docs/testing/hf-direct-pipeline.md.
 */
class HfDirectShareClient(
    private val repoId: String,
    private val token: String,
    private val timeoutMs: Int = 90_000,
) : ShareServer {

    /**
     * There's no server to issue identity, so the phone picks its own install id and uses it as
     * both id and "token" — [upload] and [deleteInstall] need the install id, not a real secret,
     * since the one credential that matters (the repo-scoped [token]) is already baked into this
     * client. Matches hisaab_improve.pipeline.common.INSTALL_ID ("i" + 24 hex chars).
     */
    override fun register(appVersion: String): ShareClient.Install {
        val bytes = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val id = "i" + bytes.joinToString("") { "%02x".format(it) }
        return ShareClient.Install(id, id)
    }

    override fun upload(token: String, zip: ByteArray, count: Int) {
        val install = token // see register(): the "token" IS the install id for this transport
        val sha = MessageDigest.getInstance("SHA-256").digest(zip).joinToString("") { "%02x".format(it) }
        val batch = "${System.currentTimeMillis()}-${SecureRandom().nextInt(1 shl 24).toString(16)}"
        val meta = """{"bytes":${zip.size},"sha256":"$sha","received_at":"${java.time.Instant.now()}"}"""
        commit(
            message = "test batch $install/$batch ($count exchanges)",
            files = listOf(
                "incoming/$install/$batch.zip" to zip,
                "incoming/$install/$batch.json" to meta.toByteArray(),
            ),
        )
    }

    override fun deleteInstall(installId: String, token: String) {
        commit("test delete $installId", listOf("deleted/$installId" to ByteArray(0)))
    }

    private fun commit(message: String, files: List<Pair<String, ByteArray>>) {
        val body = buildString {
            append("""{"key":"header","value":{"summary":${jsonString(message)}}}""").append('\n')
            for ((path, bytes) in files) {
                val b64 = Base64.getEncoder().encodeToString(bytes)
                append("""{"key":"file","value":{"path":${jsonString(path)},"content":"$b64","encoding":"base64"}}""").append('\n')
            }
        }.toByteArray()
        val c = (URI("https://huggingface.co/api/datasets/$repoId/commit/main").toURL().openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            doOutput = true
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("Content-Type", "application/x-ndjson")
            setFixedLengthStreamingMode(body.size)
        }
        try {
            c.outputStream.use { it.write(body) }
            val code = c.responseCode
            if (code !in 200..299) {
                val err = c.errorStream?.use { it.readBytes().decodeToString().take(200) }
                throw if (code in 400..499) ShareClient.Refused(code, "commit: $err") else IOException("$code $err")
            }
        } finally {
            c.disconnect()
        }
    }

    private fun jsonString(s: String): String {
        val sb = StringBuilder("\"")
        for (ch in s) when (ch) {
            '"', '\\' -> sb.append('\\').append(ch)
            '\n' -> sb.append("\\n")
            else -> sb.append(ch)
        }
        return sb.append('"').toString()
    }
}
