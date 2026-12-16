package com.acxelinlabs.hisaabsaathi.export

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.acxelinlabs.hisaabsaathi.R
import com.acxelinlabs.hisaabsaathi.core.Detail
import com.acxelinlabs.hisaabsaathi.core.Entry
import com.acxelinlabs.hisaabsaathi.core.EntryType
import com.acxelinlabs.hisaabsaathi.core.ExpenseCategory
import com.acxelinlabs.hisaabsaathi.core.HashChain
import com.acxelinlabs.hisaabsaathi.core.Lang
import com.acxelinlabs.hisaabsaathi.core.Ledger
import com.acxelinlabs.hisaabsaathi.core.NameSound
import com.acxelinlabs.hisaabsaathi.core.Strings
import com.acxelinlabs.hisaabsaathi.core.Text
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Builds files the worker can choose to share: a PDF report, a WhatsApp-ready parchi PNG slip,
 * and a tamper-evident evidence pack. Files are written to the app's private cache and leave
 * the phone only through the Android share sheet, on the worker's tap.
 */
class Exporter(private val context: Context) {
    private val dir get() = File(context.cacheDir, "exports").apply { mkdirs() }
    private val dateFmt = DateTimeFormatter.ofPattern("dd-MM-yyyy")

    /** Bundled Anek typeface for [lang] so Odia, Telugu, Kannada, Tamil and Devanagari render reliably on every Android phone. */
    private fun anekTypeface(lang: Lang, bold: Boolean): Typeface {
        val res = when (lang) {
            Lang.HI -> if (bold) R.font.anek_devanagari_600 else R.font.anek_devanagari_400
            Lang.OR -> if (bold) R.font.anek_odia_600 else R.font.anek_odia_400
            Lang.TE -> if (bold) R.font.anek_telugu_600 else R.font.anek_telugu_400
            Lang.KN -> if (bold) R.font.anek_kannada_600 else R.font.anek_kannada_400
            Lang.TA -> if (bold) R.font.anek_tamil_600 else R.font.anek_tamil_400
            Lang.EN -> if (bold) R.font.anek_latin_600 else R.font.anek_latin_400
        }
        return runCatching { ResourcesCompat.getFont(context, res) }.getOrNull()
            ?: if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

    /** Wraps [text] into lines that fit inside [maxWidth] for [paint]. */
    private fun wrap(text: String, paint: Paint, maxWidth: Float): List<String> {
        if (text.isEmpty() || maxWidth <= 0f) return listOf(text)
        val out = ArrayList<String>()
        var start = 0
        while (start < text.length) {
            val count = paint.breakText(text, start, text.length, true, maxWidth, null).coerceAtLeast(1)
            var end = start + count
            if (end < text.length) {
                val space = text.lastIndexOf(' ', end - 1)
                if (space > start) end = space + 1
            }
            out += text.substring(start, end).trimEnd()
            start = end
        }
        return out
    }

    /** Truncates [text] to fit [maxWidth] pixels for [paint], adding "…" only when needed. */
    private fun fitSingleLine(text: String, paint: Paint, maxWidth: Float): String {
        if (text.isEmpty() || paint.measureText(text) <= maxWidth) return text
        val ellipsis = "…"
        val budget = (maxWidth - paint.measureText(ellipsis)).coerceAtLeast(0f)
        val count = paint.breakText(text, true, budget, null).coerceAtLeast(1)
        return text.substring(0, count).trimEnd() + ellipsis
    }

    /** [owner]: the worker's name, district, state and PIN from setup ("" if not given). */
    fun pdf(title: String, entriesNewestFirst: List<Entry>, s: Strings, chainNote: String? = null, owner: String = ""): File {
        val doc = PdfDocument()
        val width = 595; val height = 842; val margin = 40f
        val maxTextWidth = width - margin * 2
        val regular = anekTypeface(s.lang, bold = false)
        val semiBold = anekTypeface(s.lang, bold = true)
        val body = Paint().apply { textSize = 11f; isAntiAlias = true; typeface = regular; color = 0xFF14432A.toInt() }
        val bold = Paint(body).apply { typeface = semiBold }
        val head = Paint(bold).apply { textSize = 18f }
        val small = Paint(body).apply { textSize = 8.5f; color = 0xFF4F6B5A.toInt() }

        var pageNo = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(width, height, pageNo).create())
        var y = margin + 12
        fun line(text: String, paint: Paint = body, x: Float = margin, gap: Float = 16f) {
            val lines = wrap(text, paint, width - x - margin)
            for ((idx, part) in lines.withIndex()) {
                if (y > height - margin) {
                    doc.finishPage(page)
                    page = doc.startPage(PdfDocument.PageInfo.Builder(width, height, ++pageNo).create())
                    y = margin + 12
                }
                page.canvas.drawText(part, x, y, paint)
                y += if (idx == lines.lastIndex) gap else (paint.textSize + 4.5f)
            }
        }

        val t = Ledger.totals(entriesNewestFirst)
        line("${s.appName} — $title", head, gap = 24f)
        if (owner.isNotBlank()) line(owner, bold, gap = 18f)
        line(LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm")), small, gap = 20f)
        line("${s.earned}: ${s.rupees(t.earnedPaise)}    ${s.advance}: ${s.rupees(t.advancePaise)}    ${s.received}: ${s.rupees(t.paidPaise)}", bold)
        val hasLoans = t.loanTakenPaise > 0 || t.loanGivenPaise > 0
        line(
            "${s.spent}: ${s.rupees(t.expensePaise)}    ${s.due}: ${s.rupees(t.duePaise)}" +
                (if (t.owedPaise > 0) "    ${s.stillOwed}: ${s.rupees(t.owedPaise)}" else "") +
                "    ${s.daysWorked}: ${t.daysWorked}",
            bold,
            gap = if (hasLoans) 16f else 24f,
        )
        if (hasLoans) {
            val loanParts = listOfNotNull(
                t.loanTakenPaise.takeIf { it > 0 }?.let { "${s.loanTakenLabel}: ${s.rupees(it)}" },
                t.loanGivenPaise.takeIf { it > 0 }?.let { "${s.loanGivenLabel}: ${s.rupees(it)}" },
            ).joinToString("    ")
            line(loanParts, bold, gap = 24f)
        }
        chainNote?.let { line(it, bold, gap = 22f) }

        for (e in entriesNewestFirst.sortedBy { it.epochDay }) {
            val date = LocalDate.ofEpochDay(e.epochDay).format(dateFmt)
            val described = s.describe(e.detail)
            val label = when (e.type) {
                EntryType.EXPENSE -> {
                    val cat = s.categoryName(e.category ?: ExpenseCategory.OTHER)
                    val extra = if (described.isEmpty() || described.equals(cat, ignoreCase = true)) "" else ": $described"
                    "${s.typeName(e.type)} ($cat)$extra"
                }
                else -> s.typeName(e.type)
            }
            val detail = when (e.type) {
                EntryType.WORK -> s.workSummaryDetail(e.hours, e.pieces, e.ratePaise, e.detail)
                EntryType.EXPENSE -> "" // Already included once in label; avoid duplicating on the right.
                else -> described
            }
            val rowText = listOf("$date   $label   ${s.rupees(e.amountPaise)}", detail).filter { it.isNotEmpty() }.joinToString("   ")
            line(rowText, body, margin, gap = 16f)
            if (chainNote != null) line("    #${e.hash.take(16)}  \"${e.note.take(70)}\"", small, margin, gap = 13f)
        }
        doc.finishPage(page)
        val file = File(dir, "hisaab-${System.currentTimeMillis()}.pdf")
        file.outputStream().use(doc::writeTo)
        doc.close()
        return file
    }

    /**
     * WhatsApp-ready parchi PNG image summarizing [entriesNewestFirst] for [title]. Uses the app's
     * deep-green ledger palette and bundled Anek font so workers can share a clear picture slip
     * with a contractor or family member in one tap.
     */
    fun slipPng(title: String, entriesNewestFirst: List<Entry>, s: Strings, chainIntact: Boolean = true, owner: String = ""): File {
        val t = Ledger.totals(entriesNewestFirst)
        val contractors = contractorBreakdown(entriesNewestFirst).take(5)

        val w = 1080
        val pad = 48f
        val cardLeft = pad
        val cardRight = w - pad
        val innerLeft = cardLeft + 44f
        val innerRight = cardRight - 44f
        val regular = anekTypeface(s.lang, bold = false)
        val bold = anekTypeface(s.lang, bold = true)

        val ink = 0xFF14432A.toInt()
        val inkSoft = 0xFF4F6B5A.toInt()
        val chalk = 0xFFEFF4EE.toInt()
        val paper = 0xFFFFFFFF.toInt()
        val marigold = 0xFFF2A900.toInt()
        val leaf = 0xFF1E7B3C.toInt()
        val sindoor = 0xFFC62828.toInt()
        val rule = 0xFFC5D3C8.toInt()

        val pTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = bold; textSize = 46f; color = paper }
        val pSub = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = regular; textSize = 28f; color = 0xFFDCEADF.toInt() }
        val pLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = regular; textSize = 36f; color = ink }
        val pVal = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = bold; textSize = 38f; color = ink; textAlign = Paint.Align.RIGHT }
        val pDueLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = bold; textSize = 46f; color = ink }
        val pDueVal = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bold; textSize = 54f
            color = when {
                t.balancePaise > 0L -> leaf
                t.balancePaise < 0L -> sindoor
                else -> ink
            }
            textAlign = Paint.Align.RIGHT
        }
        val pSmall = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = regular; textSize = 28f; color = inkSoft }
        val pSmallBold = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = bold; textSize = 30f; color = ink }
        val pDots = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = rule; strokeWidth = 3f; style = Paint.Style.STROKE; pathEffect = DashPathEffect(floatArrayOf(6f, 10f), 0f) }
        val pDash = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = rule; strokeWidth = 4f; style = Paint.Style.STROKE; pathEffect = DashPathEffect(floatArrayOf(14f, 10f), 0f) }

        val headerH = if (owner.isNotBlank()) 228f else 184f
        val contractorH = if (contractors.isEmpty()) 0f else (72f + contractors.size * 52f)
        val cardTop = headerH + 36f
        val owedH = if (t.owedPaise > 0) 66f else 0f
        val cardBodyH = 606f + contractorH + owedH
        val tooth = 18f
        val cardBottom = cardTop + cardBodyH + tooth
        val totalH = (cardBottom + 158f).toInt()

        val bmp = Bitmap.createBitmap(w, totalH, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(chalk)

        // Header banner + marigold accent bar
        c.drawRect(0f, 0f, w.toFloat(), headerH, Paint().apply { color = ink })
        c.drawRect(0f, headerH - 10f, w.toFloat(), headerH, Paint().apply { color = marigold })
        c.drawText(fitSingleLine("${s.appName} — $title", pTitle, w - pad * 2), pad, 76f, pTitle)
        var hy = 122f
        if (owner.isNotBlank()) {
            c.drawText(fitSingleLine(owner, pSub, w - pad * 2), pad, hy, pSub)
            hy += 42f
        }
        c.drawText(LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd-MM-yyyy · HH:mm")), pad, hy, pSub)

        // Paper parchi slip with zig-zag torn bottom edge
        val slipPath = Path().apply {
            moveTo(cardLeft, cardTop)
            lineTo(cardRight, cardTop)
            lineTo(cardRight, cardBottom - tooth)
            val teeth = 24
            val step = (cardRight - cardLeft) / teeth
            for (i in 0 until teeth) {
                val r = cardRight - i * step
                lineTo(r - step / 2f, cardBottom)
                lineTo(r - step, cardBottom - tooth)
            }
            close()
        }
        c.drawPath(slipPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = paper })
        c.drawPath(slipPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = rule; style = Paint.Style.STROKE; strokeWidth = 2f })

        var y = cardTop + 72f
        fun leader(label: String, value: String, valueColor: Int = ink, big: Boolean = false) {
            val lp = if (big) pDueLabel else pLabel
            val vp = if (big) pDueVal else Paint(pVal).apply { color = valueColor }
            c.drawText(label, innerLeft, y, lp)
            c.drawText(value, innerRight, y, vp)
            val lw = lp.measureText(label)
            val vw = vp.measureText(value)
            val lineStart = innerLeft + lw + 18f
            val lineEnd = innerRight - vw - 18f
            if (lineEnd > lineStart + 16f) c.drawLine(lineStart, y - 10f, lineEnd, y - 10f, pDots)
            y += if (big) 76f else 66f
        }

        leader(s.earned, s.rupees(t.earnedPaise), leaf)
        leader(s.advance, s.rupees(t.advancePaise), leaf)
        leader(s.received, s.rupees(t.paidPaise), leaf)
        leader(s.spent, s.rupees(t.expensePaise), sindoor)
        y -= 10f
        c.drawLine(innerLeft, y, innerRight, y, pDash)
        y += 64f
        leader(s.due, s.rupees(t.balancePaise), if (t.balancePaise > 0) leaf else if (t.balancePaise < 0) sindoor else ink, big = true)
        if (t.owedPaise > 0) leader(s.stillOwed, s.rupees(t.owedPaise), sindoor) // not in pocket yet

        val inHandPaint = Paint(pSmall).apply { textAlign = Paint.Align.RIGHT }
        c.drawText("${s.daysWorked}: ${t.daysWorked}", innerLeft, y, pSmall)
        c.drawText("${s.inHand}: ${s.rupees(t.inHandPaise)}", innerRight, y, inHandPaint)
        y += 46f

        if (contractors.isNotEmpty()) {
            c.drawLine(innerLeft, y, innerRight, y, pDash)
            y += 46f
            c.drawText(s.byContractor, innerLeft, y, pSmallBold)
            y += 46f
            for ((name, duePaise) in contractors) {
                val pRowVal = Paint(pSmallBold).apply { color = if (duePaise > 0) sindoor else ink; textAlign = Paint.Align.RIGHT }
                c.drawText(s.localizeName(name), innerLeft, y, pSmall)
                c.drawText(s.rupees(duePaise), innerRight, y, pRowVal)
                y += 50f
            }
        }

        // Bottom tamper-evidence badge
        val badgeRect = RectF(cardLeft, cardBottom + 24f, cardRight, cardBottom + 92f)
        c.drawRoundRect(badgeRect, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (chainIntact) 0xFFDCEADF.toInt() else 0xFFFDE8E8.toInt() })
        val badgeText = (if (chainIntact) "✓ " else "✕ ") + (if (chainIntact) s.recordIntact else s.recordBroken)
        val pBadge = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = bold; textSize = 27f; color = if (chainIntact) leaf else sindoor }
        c.drawText(fitSingleLine(badgeText, pBadge, (cardRight - cardLeft) - 48f), cardLeft + 24f, cardBottom + 68f, pBadge)

        // Subtle open-source project footer
        val pFooter = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = regular; textSize = 22f; color = inkSoft; textAlign = Paint.Align.CENTER }
        c.drawText("HisaabSaathi · Acxelin Labs · acxelinlabs.com", w / 2f, cardBottom + 132f, pFooter)

        val file = File(dir, "hisaab-slip-${System.currentTimeMillis()}.png")
        try {
            file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        } finally {
            bmp.recycle()
        }
        return file
    }

    /** Groups entries that carry a contractor/site tag into (displayName, still-owed paise), largest first. */
    private fun contractorBreakdown(entries: List<Entry>): List<Pair<String, Long>> {
        val grouped = LinkedHashMap<String, Pair<String, ArrayList<Entry>>>()
        for (e in entries) {
            if (e.type != EntryType.WORK && e.type != EntryType.ADVANCE && e.type != EntryType.PAYMENT) continue
            val who = Detail.decode(e.detail).contractor
            if (who.isEmpty()) continue
            val key = NameSound.key(who).ifEmpty { Text.normalize(who) }
            val bucket = grouped.getOrPut(key) { who to ArrayList() }
            bucket.second += e
        }
        return grouped.values.map { (name, list) -> name to Ledger.totals(list).owedPaise }
            .sortedByDescending { it.second }
    }

    /** Machine-readable record with every hash, so anyone can re-check the chain. */
    fun evidenceJson(entriesOldestFirst: List<Entry>, papers: List<Pair<File, String>> = emptyList()): File {
        val broken = HashChain.firstBroken(entriesOldestFirst)
        val root = JSONObject()
            .put("app", "HisaabSaathi")
            .put("generatedAt", LocalDateTime.now().toString())
            .put("hashAlgorithm", "SHA-256; hash = sha256(prevHash + '|' + canonical); canonical = epochDay|createdAtMs|type|amountPaise|hours|pieces|ratePaise|category|source|note, then |detail when a line has one")
            .put("genesis", HashChain.GENESIS)
            .put("chainIntact", broken < 0)
            .put("entries", JSONArray().apply {
                for (e in entriesOldestFirst) put(
                    JSONObject()
                        .put("date", LocalDate.ofEpochDay(e.epochDay).toString())
                        .put("epochDay", e.epochDay).put("createdAtMs", e.createdAtMs)
                        .put("type", e.type.name).put("amountPaise", e.amountPaise)
                        .put("hours", e.hours ?: JSONObject.NULL).put("pieces", e.pieces ?: JSONObject.NULL)
                        .put("ratePaise", e.ratePaise ?: JSONObject.NULL)
                        .put("category", e.category?.name ?: JSONObject.NULL)
                        .put("source", e.source).put("note", e.note).put("detail", e.detail)
                        .put("prevHash", e.prevHash).put("hash", e.hash)
                        // The photo sent with this file, and its fingerprint so a changed photo shows.
                        .put("photo", e.attachment?.let(::File)?.takeIf { it.exists() }?.let { photoInfo(it) } ?: JSONObject.NULL),
                )
            })
            .put("papers", JSONArray().apply {
                for ((f, kind) in papers) if (f.exists()) put(photoInfo(f).put("kind", kind))
            })
        return File(dir, "hisaab-evidence-${System.currentTimeMillis()}.json").apply { writeText(root.toString(2)) }
    }

    private fun photoInfo(f: File): JSONObject {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        f.inputStream().use { input -> val buf = ByteArray(64 * 1024); while (true) { val n = input.read(buf); if (n < 0) break; digest.update(buf, 0, n) } }
        return JSONObject().put("file", f.name).put("sha256", digest.digest().joinToString("") { "%02x".format(it) })
    }

    companion object {
        /**
         * Reads a saved copy (the evidence file). Null if it is not one. The hashes are not
         * trusted: the lines are re-sealed when they join this phone's record.
         */
        fun readBackup(text: String): List<Entry>? = runCatching {
            val root = JSONObject(text)
            if (root.optString("app") != "HisaabSaathi") return null
            val arr = root.getJSONArray("entries")
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                fun optLong(k: String) = if (o.isNull(k)) null else o.getLong(k)
                Entry(
                    epochDay = o.getLong("epochDay"), createdAtMs = o.getLong("createdAtMs"),
                    type = EntryType.valueOf(o.getString("type")), amountPaise = o.getLong("amountPaise").coerceIn(0, com.acxelinlabs.hisaabsaathi.core.Money.MAX_PAISE),
                    hours = if (o.isNull("hours")) null else o.getDouble("hours"),
                    pieces = optLong("pieces")?.toInt(), ratePaise = optLong("ratePaise"),
                    category = if (o.isNull("category")) null else ExpenseCategory.valueOf(o.getString("category")),
                    note = o.optString("note"), source = o.optString("source", "backup"), detail = o.optString("detail"),
                )
            }
        }.getOrNull()
    }

    fun share(files: List<File>, chooserTitle: String, mime: String = "application/pdf", targetPackage: String? = null) {
        val uris = ArrayList(files.map { FileProvider.getUriForFile(context, "${context.packageName}.files", it) })
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uris[0])
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).setType("*/*").putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        }
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        if (!targetPackage.isNullOrBlank()) {
            val direct = Intent(intent).setPackage(targetPackage).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { context.startActivity(direct) }.isSuccess) return
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
