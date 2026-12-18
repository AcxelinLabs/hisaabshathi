package com.acxelinlabs.hisaabsaathi.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

/** Several persons on one phone: choosing who is using it, by face or by name. */
class PeopleTest {
    private val family = People()
        .add("Sita", Lang.HI).add("रमेश", Lang.HI).add("లక్ష్మి", Lang.TE).add("Anil Kumar", Lang.EN)

    @Test fun addingAPersonGivesTheNextNumberAndMakesThemCurrent() {
        assertEquals(listOf(0, 1, 2, 3), family.persons.map { it.id })
        assertEquals(3, family.current)
        assertTrue(family.shared)
        assertFalse(People().add("Sita", Lang.HI).shared)
        val back = People.decode(family.use(1).encode())!!
        assertEquals(family.use(1), back)
        assertEquals("रमेश", back.now!!.name)
    }

    @Test fun removingThePersonInUseFallsBackAndTheLastOneStays() {
        val p = family.use(2).remove(2)
        assertEquals(0, p.current)
        assertEquals(3, p.persons.size)
        val one = People().add("Sita", Lang.HI)
        assertEquals(one, one.remove(0))
    }

    @Test fun aSpokenNameFindsThePersonInAnyScript() {
        assertEquals(0, family.byName("सीता")?.id)
        assertEquals(0, family.byName("mera naam Sita hai")?.id)
        assertEquals(0, family.byName("சீதா")?.id)
        assertEquals(1, family.byName("Ramesh")?.id)
        assertEquals(1, family.byName("मेरा नाम रमेश है")?.id)
        assertEquals(1, family.byName("ரமேஷ்")?.id)
        assertEquals(2, family.byName("Lakshmi")?.id)
        assertEquals(2, family.byName("लक्ष्मी")?.id)
        assertEquals(2, family.byName("ଲକ୍ଷ୍ମୀ")?.id)
        assertEquals(2, family.byName("ಲಕ್ಷ್ಮಿ")?.id)
        assertEquals(3, family.byName("अनिल")?.id)
        assertEquals(3, family.byName("Anil Kumar")?.id)
    }

    @Test fun anUnknownOrUnclearNameFindsNobody() {
        assertNull(family.byName("Mohan"))
        assertNull(family.byName(""))
        // Two persons sound alike: never guess, ask them to press their picture.
        assertNull(People().add("Sita", Lang.HI).add("Seeta", Lang.HI).byName("सीता"))
    }

    @Test fun outlinesAreTheSameAcrossScripts() {
        val k = NameSound.key("Lakshmi")
        for (n in listOf("लक्ष्मी", "లక్ష్మి", "ಲಕ್ಷ್ಮಿ", "ଲକ୍ଷ୍ମୀ")) assertEquals(n, k, NameSound.key(n))
        assertEquals(NameSound.key("Sita"), NameSound.key("சீதா"))
        // Anusvara (nasal) names match across scripts too.
        assertEquals(NameSound.key("Ganga"), NameSound.key("गंगा"))
        assertEquals(NameSound.key("Sanjay"), NameSound.key("संजय"))
        assertEquals(NameSound.key("Sanju"), NameSound.key("संजू"))
        assertEquals(NameSound.key("Anju"), NameSound.key("अंजू"))
        assertEquals(NameSound.key("Champa"), NameSound.key("चंपा"))
        assertEquals(NameSound.key("Chhaya"), NameSound.key("छाया"))
        // A different short name must not falsely match a longer saved name by 1-edit tolerance.
        assertNull(People().add("Sita Devi", Lang.HI).byName("गीता"))
    }

    // ---- faces

    private fun randomUnit(r: Random) = Faces.unit(FloatArray(Faces.DIM) { r.nextGaussian().toFloat() })

    /** [base] seen again: a little different each time (light, angle), as a real camera gives. */
    private fun near(base: FloatArray, r: Random, noise: Float = 0.35f) =
        Faces.unit(FloatArray(base.size) { base[it] + noise * r.nextGaussian().toFloat() / kotlin.math.sqrt(base.size.toFloat()) })

    @Test fun theRightPersonIsFoundAndAStrangerIsNot() {
        val r = Random(7)
        val faces = (0..3).associateWith { randomUnit(r) }
        val templates = faces.mapValues { (_, f) -> Faces.enroll(List(3) { near(f, r) })!! }
        for ((id, f) in faces) {
            val m = Faces.identify(near(f, r), templates)
            assertEquals("person $id", Faces.Match.Person(id, (m as Faces.Match.Person).score), m)
        }
        // Someone never enrolled: nobody (the app then asks the name).
        repeat(20) { assertEquals(Faces.Match.Nobody, Faces.identify(randomUnit(r), templates)) }
    }

    @Test fun twoPeopleWhoLookAlikeMakeTheAppAskInsteadOfGuess() {
        val r = Random(11)
        val a = randomUnit(r)
        val twin = near(a, r, noise = 0.15f)
        val m = Faces.identify(near(a, r, noise = 0.1f), mapOf(0 to a, 1 to twin))
        assertTrue("$m", m is Faces.Match.Unsure)
    }

    @Test fun aStrayLookIsDroppedBeforeEnrolling() {
        val r = Random(3)
        val f = randomUnit(r)
        val looks = List(4) { near(f, r) } + listOf(randomUnit(r))
        assertEquals(4, Faces.consistent(looks).size)
    }

    @Test fun oneBlurryLookInThreeStillKeepsTheGoodPairAndNeverMixesTwoPeople() {
        // Two dim-light frames of the same person (cosine ~0.55) plus one stray frame:
        // the good pair must survive instead of all three being discarded.
        val a = Faces.unit(FloatArray(Faces.DIM) { if (it == 0) 1f else 0f })
        val b = Faces.unit(FloatArray(Faces.DIM) { when (it) { 0 -> 0.55f; 1 -> 0.835f; else -> 0f } })
        val stray = Faces.unit(FloatArray(Faces.DIM) { if (it == 2) 1f else 0f })
        val kept = Faces.consistent(listOf(stray, a, b))
        assertEquals(2, kept.size)
        // Two different people (two frames each) must never be merged into one template.
        val p2a = Faces.unit(FloatArray(Faces.DIM) { if (it == 3) 1f else 0f })
        val p2b = Faces.unit(FloatArray(Faces.DIM) { when (it) { 3 -> 0.9f; 4 -> 0.43f; else -> 0f } })
        assertEquals(2, Faces.consistent(listOf(a, b, p2a, p2b)).size)
    }

    @Test fun tinyOrCutOffOrUpsideDownFacesAreRejected() {
        val good = Faces.points(120f to 150f, 180f to 150f, 150f to 190f, 130f to 230f, 170f to 230f)
        assertTrue(Faces.usable(good, 480, 640))
        // Too small: eyes only 10 px apart.
        val tiny = Faces.points(100f to 100f, 110f to 100f, 105f to 106f, 102f to 112f, 108f to 112f)
        assertFalse(Faces.usable(tiny, 480, 640))
        // Cut off outside the frame.
        val edge = Faces.points(-5f to 150f, 55f to 150f, 25f to 190f, 5f to 230f, 45f to 230f)
        assertFalse(Faces.usable(edge, 480, 640))
        // Upside-down (eyes below mouth).
        val inverted = Faces.points(120f to 230f, 180f to 230f, 150f to 190f, 130f to 150f, 170f to 150f)
        assertFalse(Faces.usable(inverted, 480, 640))
    }

    @Test fun templatesSurviveBeingStored() {
        val t = randomUnit(Random(5))
        assertArrayEquals(t, Faces.decode(Faces.encode(t)), 0f)
        assertNull(Faces.decode("bad"))
    }

    @Test fun theFaceIsCutUprightWhereSfaceExpectsIt() {
        // A photo where the face is the template itself, scaled ×2, turned 90°, shifted.
        val tpl = floatArrayOf(38.2946f, 51.6963f, 73.5318f, 51.5014f, 56.0252f, 71.7366f, 41.5493f, 92.3655f, 70.7299f, 92.2041f)
        val src = FloatArray(10)
        for (i in 0 until 5) { val u = tpl[2 * i]; val v = tpl[2 * i + 1]; src[2 * i] = -2 * v + 300; src[2 * i + 1] = 2 * u + 40 }
        val al = Faces.alignment(src)
        assertEquals(0f, al[0], 1e-3f); assertEquals(2f, al[1], 1e-3f)
        assertEquals(300f, al[2], 1e-2f); assertEquals(40f, al[3], 1e-2f)

        // Crop: a photo with one red dot at the left eye ends up at the left-eye place of the crop.
        val w = 400; val h = 400
        val photo = IntArray(w * h) { 0xFF000000.toInt() }
        val ex = src[0].toInt(); val ey = src[1].toInt()
        for (dy in -3..3) for (dx in -3..3) photo[(ey + dy) * w + ex + dx] = 0xFFFF0000.toInt()
        val crop = Faces.crop(photo, w, h, al)
        assertEquals(3 * 112 * 112, crop.size)
        assertTrue(crop[51 * 112 + 38] > 200f)       // red plane at the left eye
        assertTrue(crop[112 * 112 + 51 * 112 + 38] < 1f) // no green
        val mirrored = Faces.crop(photo, w, h, al, mirror = true)
        assertTrue(mirrored[51 * 112 + (111 - 38)] > 200f)
    }

    @Test fun eyesAndMouthCornersAreOrderedByPlaceNotByName() {
        val p = Faces.points(70f to 50f, 30f to 52f, 50f to 70f, 66f to 90f, 34f to 91f)
        assertEquals(30f, p[0]); assertEquals(70f, p[2]); assertEquals(34f, p[6]); assertEquals(66f, p[8])
    }

    @Test fun personAndFaceSentencesExistInEveryLanguage() {
        for (lang in Lang.entries) {
            val s = Strings(lang)
            assertNotNull(s.welcomePerson("Sita")); assertNotNull(s.isItYou("Sita"))
            assertTrue("$lang: ${s.missing}", s.missing.isEmpty())
        }
    }

    @Test fun theAppSpeaksHindiAsAWoman() {
        val s = Strings(Lang.HI)
        val said = listOf(s.listening, s.thinking, s.chatFallback, s.chatName, s.notUnderstoodSorry, s.faceSaved, s.going(Nav.LEDGER), s.explain(Feature.TODAY))
        val masculine = Regex("रहा हूँ|रहा हूं|रखता हूँ|सकता हूँ|मैं नहीं समझा|समझ नहीं पाया|बता दूँगा|दूंगा|रखूँगा")
        for (line in said) assertFalse(line, masculine.containsMatchIn(line))
    }
}
