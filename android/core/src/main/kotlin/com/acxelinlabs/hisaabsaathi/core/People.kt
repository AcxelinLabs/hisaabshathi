package com.acxelinlabs.hisaabsaathi.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.sqrt

/**
 * One person who keeps their own account on this phone. Person 0 is whoever set the app up
 * first (their ledger and details stay where they always were). [face]: a face template is kept
 * for them on this phone. [faceAsked]: they were asked once whether to remember their face, so
 * the question is not repeated (they can still turn it on from their profile page).
 */
@Serializable
data class Person(val id: Int, val name: String, val lang: String = Lang.HI.code, val face: Boolean = false, val faceAsked: Boolean = false)

/** Everyone who uses the app on this phone, and who is using it now. Kept encrypted on the phone only. */
@Serializable
data class People(val persons: List<Person> = emptyList(), val current: Int = 0) {
    val now: Person? get() = persons.firstOrNull { it.id == current } ?: persons.firstOrNull()

    /** More than one person: the app asks who is using it when it opens. */
    val shared: Boolean get() = persons.size > 1

    fun person(id: Int): Person? = persons.firstOrNull { it.id == id }

    /** A new person, with the next free number; they become the current one. */
    fun add(name: String, lang: Lang): People {
        val id = (persons.maxOfOrNull { it.id } ?: -1) + 1
        return copy(persons = persons + Person(id, name.trim(), lang.code), current = id)
    }

    fun update(id: Int, change: (Person) -> Person): People = copy(persons = persons.map { if (it.id == id) change(it) else it })

    fun use(id: Int): People = if (person(id) != null) copy(current = id) else this

    /** Removes a person (never the last one); the first remaining person becomes current if needed. */
    fun remove(id: Int): People {
        if (persons.size <= 1) return this
        val left = persons.filter { it.id != id }
        return copy(persons = left, current = if (current == id) left.first().id else current)
    }

    /**
     * Who said their name ("mera naam Sita hai", "సీత", "Sita"): the one person whose name sounds
     * like it, across scripts; null if nobody or more than one fits (then the app asks to tap).
     */
    fun byName(spoken: String): Person? {
        val heard = SpokenDetails.name(spoken).ifBlank { spoken }
        val said = NameSound.key(heard)
        if (said.isEmpty()) return null
        val scored = persons.filter { it.name.isNotBlank() }.map { p ->
            val key = NameSound.key(p.name)
            p to minOf(Fuzzy.distance(said, key, 3), NameSound.firstWordDistance(heard, p.name))
        }
        val best = scored.minByOrNull { it.second } ?: return null
        val allowed = if (minOf(NameSound.key(best.first.name).length, said.length) <= 3) 0 else 1
        if (best.second > allowed) return null
        if (scored.count { it.second == best.second } > 1) return null
        return best.first
    }

    fun encode(): String = json.encodeToString(serializer(), this)

    companion object {
        private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        fun decode(text: String): People? = runCatching { json.decodeFromString(serializer(), text) }.getOrNull()
    }
}

/**
 * The consonant outline of a name, the same in every script: "Lakshmi", "लक्ष्मी", "లక్ష్మి" and
 * "ଲକ୍ଷ୍ମୀ" all become "lksm". Names said aloud are written by the speech pack in the worker's
 * script while the saved name may be in another, so names are compared by this outline.
 */
object NameSound {
    // Devanagari consonants (U+0915…U+0939) to a rough sound; the other Indian scripts sit at
    // the same places in their own blocks.
    private val consonant = mapOf(
        0x15 to "k", 0x16 to "k", 0x17 to "g", 0x18 to "g", 0x19 to "n",
        0x1A to "c", 0x1B to "c", 0x1C to "j", 0x1D to "j", 0x1E to "n",
        0x1F to "t", 0x20 to "t", 0x21 to "d", 0x22 to "d", 0x23 to "n",
        0x24 to "t", 0x25 to "t", 0x26 to "d", 0x27 to "d", 0x28 to "n", 0x29 to "n",
        0x2A to "p", 0x2B to "p", 0x2C to "b", 0x2D to "b", 0x2E to "m",
        0x2F to "y", 0x30 to "r", 0x31 to "r", 0x32 to "l", 0x33 to "l", 0x34 to "l", 0x35 to "v",
        0x36 to "s", 0x37 to "s", 0x38 to "s", 0x39 to "h",
    )
    private val blocks = listOf(0x0900, 0x0B00, 0x0B80, 0x0C00, 0x0C80) // Devanagari, Odia, Tamil, Telugu, Kannada

    private fun indic(c: Char, next: Char? = null): String? {
        val code = c.code
        val base = blocks.firstOrNull { code in it..(it + 0x7F) } ?: return null
        val off = code - base
        consonant[off]?.let { return it }
        // Anusvara (ं, ଂ, ం, ಂ) and chandrabindu: nasal sound ("m" before p/b/m, "n" elsewhere).
        if (off == 0x02 || (off == 0x01 && (base == 0x0900 || base == 0x0B00))) {
            val nextOff = next?.code?.let { nc -> if (nc in base..(base + 0x7F)) nc - base else -1 } ?: -1
            return if (nextOff in 0x2A..0x2E) "m" else "n"
        }
        // Odia's ୟ, ୱ, ଡ଼, ଢ଼, and Devanagari nukta letters, sit outside the main run.
        return when (code) {
            0x0B5F -> "y"; 0x0B71 -> "v"; 0x0B5C, 0x0B5D -> "d"
            0x0958, 0x0959, 0x095A -> "k"; 0x095B -> "j"; 0x095E -> "p"; 0x095C, 0x095D -> "d"
            else -> "" // vowels, vowel signs, virama: the outline keeps consonants only
        }
    }

    private fun latin(word: String): String {
        var w = word.lowercase().filter { it in 'a'..'z' }
        listOf("ksh" to "ks", "chh" to "c", "sh" to "s", "ch" to "c", "th" to "t", "dh" to "d", "bh" to "b", "ph" to "p", "kh" to "k", "gh" to "g", "jh" to "j",
            "w" to "v", "z" to "j", "q" to "k", "x" to "ks", "f" to "p").forEach { (a, b) -> w = w.replace(a, b) }
        return w.filter { it !in "aeiou" }
    }

    /** The outline: consonant sounds in order, doubles made single. */
    fun key(name: String): String {
        val sb = StringBuilder()
        for (word in name.trim().split(Regex("\\s+"))) {
            if (word.all { it.code < 128 }) sb.append(latin(word))
            else for (i in word.indices) sb.append(indic(word[i], word.getOrNull(i + 1)) ?: "")
        }
        // Tamil writes no voiced stops and one letter for "ch" and "s": compare without those differences.
        val plain = sb.toString().map { when (it) { 'g' -> 'k'; 'd' -> 't'; 'b' -> 'p'; 'c' -> 's'; 'j' -> 's'; else -> it } }.joinToString("")
        return plain.replace(Regex("(.)\\1+"), "$1")
    }

    /**
     * The vowel heard after the first consonant sound, as one of a, i, u, e, o (long and short
     * alike), in Latin or any of the five Indian scripts; null when there is none to compare.
     */
    fun firstVowel(name: String): Char? {
        val word = name.trim().split(Regex("\\s+")).firstOrNull()?.lowercase() ?: return null
        if (word.all { it.code < 128 }) {
            val letters = word.filter { it in 'a'..'z' }
            val start = letters.indexOfFirst { it !in "aeiou" }.takeIf { it >= 0 } ?: return null
            val rest = letters.substring(start).dropWhile { it !in "aeiou" }
            if (rest.isEmpty()) return null
            return when {
                rest.startsWith("ai") || rest.startsWith("ay") -> 'e'
                rest.startsWith("au") -> 'o'
                rest.startsWith("ee") -> 'i'
                rest.startsWith("oo") -> 'u'
                else -> rest[0]
            }
        }
        var seenConsonant = false
        for (c in word) {
            val base = blocks.firstOrNull { c.code in it..(it + 0x7F) } ?: continue
            val off = c.code - base
            val isConsonant = consonant.containsKey(off) || c.code in setOf(0x0B5F, 0x0B71, 0x0B5C, 0x0B5D) || c.code in 0x0958..0x095F
            if (isConsonant) {
                if (seenConsonant) return 'a' // no sign after the consonant: the inherent "a"
                seenConsonant = true
                continue
            }
            if (!seenConsonant) continue
            when (off) {
                0x4D -> seenConsonant = false // virama: a cluster, the vowel comes after the next consonant
                0x3E -> return 'a'
                0x3F, 0x40, 0x43, 0x44 -> return 'i'
                0x41, 0x42 -> return 'u'
                0x45, 0x46, 0x47, 0x48 -> return 'e'
                0x49, 0x4A, 0x4B, 0x4C -> return 'o'
                0x3C -> {} // nukta
                else -> return 'a' // anusvara, visarga…: the consonant carried the inherent "a"
            }
        }
        return if (seenConsonant) 'a' else null
    }

    /** Distance between the first words only ("Sita" said, "Sita Devi" saved). */
    fun firstWordDistance(a: String, b: String): Int {
        val ka = key(a.trim().split(Regex("\\s+")).first())
        val kb = key(b.trim().split(Regex("\\s+")).first())
        if (ka.isEmpty() || kb.isEmpty()) return Int.MAX_VALUE
        return Fuzzy.distance(ka, kb, 3)
    }
}

/**
 * Face templates and matching, on the phone only. A face is cut out and turned upright from
 * five points (two eyes, nose tip, two mouth corners) into the 112 × 112 picture SFace expects,
 * and SFace (OpenCV Zoo, Apache-2.0) turns it into 128 numbers; nothing else of the face is kept.
 * The picture and its mirror image are both used, so a phone that mirrors its front camera
 * gives the same numbers.
 */
object Faces {
    const val SIZE = 112
    const val DIM = 128

    /**
     * Same person when the two templates are this alike (cosine). SFace's published threshold is
     * 0.363 on clear, aligned web photos; for real face-lock security on front cameras, we require
     * a strict 0.50 cosine match (plus two consecutive agreeing frames in AppViewModel) so
     * strangers cannot unlock another person's ledger.
     */
    const val SAME = 0.50f

    /** The best match must also beat the next person by this much, or it is rejected. */
    const val MARGIN = 0.08f

    /** Where SFace expects the five points in its 112 × 112 picture (OpenCV FaceRecognizerSF.alignCrop). */
    private val template = floatArrayOf(
        38.2946f, 51.6963f, 73.5318f, 51.5014f, 56.0252f, 71.7366f, 41.5493f, 92.3655f, 70.7299f, 92.2041f,
    )

    /**
     * The five points in picture order: the eye on the picture's left, the other eye, the nose
     * tip, the mouth corner on the picture's left, the other corner. Detectors name eyes by the
     * person's left and right, which swap in a mirrored picture; sorting by position avoids that.
     */
    fun points(eyeA: Pair<Float, Float>, eyeB: Pair<Float, Float>, nose: Pair<Float, Float>, mouthA: Pair<Float, Float>, mouthB: Pair<Float, Float>): FloatArray {
        val (e1, e2) = if (eyeA.first <= eyeB.first) eyeA to eyeB else eyeB to eyeA
        val (m1, m2) = if (mouthA.first <= mouthB.first) mouthA to mouthB else mouthB to mouthA
        return floatArrayOf(e1.first, e1.second, e2.first, e2.second, nose.first, nose.second, m1.first, m1.second, m2.first, m2.second)
    }

    /**
     * The similarity (turn, scale, shift; no stretch) that takes the 112 × 112 picture's points to
     * the photo's: [a, b, tx, ty] with x = a·u − b·v + tx, y = b·u + a·v + ty. Least squares.
     */
    fun alignment(src: FloatArray): FloatArray {
        require(src.size == 10)
        var mu = 0.0; var mv = 0.0; var mx = 0.0; var my = 0.0
        for (i in 0 until 5) { mu += template[2 * i]; mv += template[2 * i + 1]; mx += src[2 * i]; my += src[2 * i + 1] }
        mu /= 5; mv /= 5; mx /= 5; my /= 5
        var num1 = 0.0; var num2 = 0.0; var den = 0.0
        for (i in 0 until 5) {
            val u = template[2 * i] - mu; val v = template[2 * i + 1] - mv
            val x = src[2 * i] - mx; val y = src[2 * i + 1] - my
            num1 += u * x + v * y; num2 += u * y - v * x; den += u * u + v * v
        }
        val a = num1 / den; val b = num2 / den
        val tx = mx - (a * mu - b * mv); val ty = my - (b * mu + a * mv)
        return floatArrayOf(a.toFloat(), b.toFloat(), tx.toFloat(), ty.toFloat())
    }

    /**
     * True when the five face points are all inside the picture, upright (eyes above mouth),
     * large enough for a clear 112 × 112 crop (eyes at least [minEyePx] apart) and non-degenerate.
     */
    fun usable(pts: FloatArray, w: Int, h: Int, minEyePx: Float = 20f): Boolean {
        if (pts.size != 10 || w <= 0 || h <= 0) return false
        for (i in 0 until 5) {
            val x = pts[2 * i]; val y = pts[2 * i + 1]
            if (!x.isFinite() || !y.isFinite() || x < 0f || x >= w || y < 0f || y >= h) return false
        }
        val eyeDx = pts[2] - pts[0]; val eyeDy = pts[3] - pts[1]
        if (kotlin.math.hypot(eyeDx.toDouble(), eyeDy.toDouble()) < minEyePx) return false
        if ((pts[1] + pts[3]) * 0.5f >= (pts[7] + pts[9]) * 0.5f) return false
        val al = alignment(pts)
        return al.all { it.isFinite() } && al[0] > 0f
    }

    /**
     * The face cut out of [argb] (width [w], height [h], 0xAARRGGBB pixels) as SFace's input:
     * 3 × 112 × 112, red, green, blue planes, values 0…255 (OpenCV's blobFromImage with swapRB,
     * no scaling). [mirror] gives the mirror image. Points outside the photo are black.
     */
    fun crop(argb: IntArray, w: Int, h: Int, align: FloatArray, mirror: Boolean = false): FloatArray {
        val a = align[0]; val b = align[1]; val tx = align[2]; val ty = align[3]
        val out = FloatArray(3 * SIZE * SIZE)
        val plane = SIZE * SIZE
        val plane2 = 2 * plane
        for (v in 0 until SIZE) for (uu in 0 until SIZE) {
            val u = if (mirror) SIZE - 1 - uu else uu
            val x = a * u - b * v + tx
            val y = b * u + a * v + ty
            val x0 = kotlin.math.floor(x).toInt(); val y0 = kotlin.math.floor(y).toInt()
            val fx = x - x0; val fy = y - y0
            val w00 = (1f - fx) * (1f - fy)
            val w10 = fx * (1f - fy)
            val w01 = (1f - fx) * fy
            val w11 = fx * fy
            var r = 0f; var g = 0f; var bl = 0f
            if (y0 in 0 until h) {
                val row = y0 * w
                if (x0 in 0 until w && w00 != 0f) {
                    val c = argb[row + x0]
                    r += w00 * ((c shr 16) and 0xFF); g += w00 * ((c shr 8) and 0xFF); bl += w00 * (c and 0xFF)
                }
                val x1 = x0 + 1
                if (x1 in 0 until w && w10 != 0f) {
                    val c = argb[row + x1]
                    r += w10 * ((c shr 16) and 0xFF); g += w10 * ((c shr 8) and 0xFF); bl += w10 * (c and 0xFF)
                }
            }
            val y1 = y0 + 1
            if (y1 in 0 until h) {
                val row = y1 * w
                if (x0 in 0 until w && w01 != 0f) {
                    val c = argb[row + x0]
                    r += w01 * ((c shr 16) and 0xFF); g += w01 * ((c shr 8) and 0xFF); bl += w01 * (c and 0xFF)
                }
                val x1 = x0 + 1
                if (x1 in 0 until w && w11 != 0f) {
                    val c = argb[row + x1]
                    r += w11 * ((c shr 16) and 0xFF); g += w11 * ((c shr 8) and 0xFF); bl += w11 * (c and 0xFF)
                }
            }
            val i = v * SIZE + uu
            out[i] = r; out[plane + i] = g; out[plane2 + i] = bl
        }
        return out
    }

    fun unit(v: FloatArray): FloatArray {
        val n = sqrt(v.fold(0.0) { s, x -> s + x * x }).toFloat()
        return if (n == 0f) v.copyOf() else FloatArray(v.size) { v[it] / n }
    }

    fun cosine(a: FloatArray, b: FloatArray): Float {
        require(a.size == b.size)
        var dot = 0.0; var na = 0.0; var nb = 0.0
        for (i in a.indices) { dot += a[i] * b[i]; na += a[i] * a[i]; nb += b[i] * b[i] }
        return if (na == 0.0 || nb == 0.0) 0f else (dot / sqrt(na * nb)).toFloat()
    }

    /** One template from several looks at the face (each already a unit vector or not): their mean direction. */
    fun enroll(looks: List<FloatArray>): FloatArray? {
        if (looks.isEmpty()) return null
        val sum = FloatArray(looks.first().size)
        for (l in looks) { val u = unit(l); for (i in sum.indices) sum[i] += u[i] }
        return unit(sum)
    }

    /**
     * Looks taken during enrolment that disagree with the rest (someone else stepped in, a blur)
     * are dropped before averaging. Picks the largest cluster that agrees pairwise (>= [SAME]), so
     * two good looks are still kept when one stray look slipped in, and two different people are
     * never averaged together.
     */
    fun consistent(looks: List<FloatArray>): List<FloatArray> {
        if (looks.size < 3) return looks
        val seed = looks.indices.maxByOrNull { i ->
            looks.indices.count { j -> j != i && cosine(looks[i], looks[j]) >= SAME }
        } ?: return emptyList()
        val cluster = looks.filterIndexed { j, l -> j == seed || cosine(looks[seed], l) >= SAME }
        if (cluster.size < 2) return emptyList()
        val center = enroll(cluster) ?: return emptyList()
        return cluster.filter { cosine(it, center) >= SAME }
    }

    sealed interface Match {
        data class Person(val id: Int, val score: Float) : Match
        /** Someone like a known person, but not clearly enough (or like two people): ask the name. */
        data class Unsure(val bestId: Int?, val score: Float) : Match
        data object Nobody : Match
    }

    fun identify(probe: FloatArray, templates: Map<Int, FloatArray>, same: Float = SAME, margin: Float = MARGIN): Match {
        if (templates.isEmpty()) return Match.Nobody
        val scores = templates.map { (id, t) -> id to cosine(probe, t) }.sortedByDescending { it.second }
        val (id, best) = scores.first()
        val second = scores.getOrNull(1)?.second ?: -1f
        return when {
            best >= same && best - second >= margin -> Match.Person(id, best)
            best >= same - 0.1f -> Match.Unsure(id, best)
            else -> Match.Nobody
        }
    }

    /** A crop as bytes (values 0…255), small enough to hand to the voice process. */
    fun cropBytes(crop: FloatArray): ByteArray = ByteArray(crop.size) { (crop[it] + 0.5f).toInt().coerceIn(0, 255).toByte() }

    fun cropFloats(bytes: ByteArray): FloatArray = FloatArray(bytes.size) { (bytes[it].toInt() and 0xFF).toFloat() }

    /** A template as text (little-endian floats, base64), to keep in the encrypted file. */
    fun encode(t: FloatArray): String {
        val buf = java.nio.ByteBuffer.allocate(t.size * 4).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        t.forEach { buf.putFloat(it) }
        return java.util.Base64.getEncoder().encodeToString(buf.array())
    }

    fun decode(text: String): FloatArray? = runCatching {
        val bytes = java.util.Base64.getDecoder().decode(text.trim())
        if (bytes.size != DIM * 4) return null
        val buf = java.nio.ByteBuffer.wrap(bytes).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        FloatArray(DIM) { buf.getFloat() }
    }.getOrNull()
}

/**
 * Runs SFace with ONNX Runtime (the app ships it for its voices). [embed] gives a face's 128
 * numbers from [Faces.crop] of the picture and of its mirror image together.
 */
class FaceEmbedder(model: java.io.File, threads: Int = 2) : AutoCloseable {
    private val env = ai.onnxruntime.OrtEnvironment.getEnvironment()
    private val session = env.createSession(model.path, ai.onnxruntime.OrtSession.SessionOptions().apply {
        setIntraOpNumThreads(threads); setInterOpNumThreads(1)
    })
    private val input = session.inputNames.first()

    private fun run(chw: FloatArray): FloatArray {
        ai.onnxruntime.OnnxTensor.createTensor(env, java.nio.FloatBuffer.wrap(chw), longArrayOf(1, 3, Faces.SIZE.toLong(), Faces.SIZE.toLong())).use { t ->
            session.run(mapOf(input to t)).use { r ->
                @Suppress("UNCHECKED_CAST")
                return when (val v = r[0].value) {
                    is Array<*> -> (v[0] as FloatArray)
                    is FloatArray -> v
                    else -> error("unexpected output ${v?.javaClass}")
                }
            }
        }
    }

    fun embed(argb: IntArray, w: Int, h: Int, points: FloatArray): FloatArray {
        val align = Faces.alignment(points)
        return embedCrops(Faces.crop(argb, w, h, align), Faces.crop(argb, w, h, align, mirror = true))
    }

    /** The 128 numbers from a crop and its mirror image (as [Faces.crop] makes them). */
    fun embedCrops(crop: FloatArray, mirrored: FloatArray): FloatArray {
        val a = Faces.unit(run(crop))
        val b = Faces.unit(run(mirrored))
        return Faces.unit(FloatArray(a.size) { a[it] + b[it] })
    }

    override fun close() { runCatching { session.close() } }
}
