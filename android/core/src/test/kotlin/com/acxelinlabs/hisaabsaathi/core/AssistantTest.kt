package com.acxelinlabs.hisaabsaathi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Voice commands to move between screens, "how do I" questions, and the polite fallback. */
class AssistantTest {
    private fun go(text: String) = (Assistant.of(text) as? Reply.Go)?.to

    @Test fun commandsGoToEachScreenInEveryLanguage() {
        val cases = mapOf(
            Nav.LEDGER to listOf("खाता खोलो", "मेरा खाता दिखाओ", "open ledger", "show my ledger", "khata kholo", "ଖାତା ଖୋଲ", "ఖాతా చూపించు", "ಖಾತೆ ತೋರಿಸಿ", "லெட்ஜர் திற"),
            Nav.SETTINGS to listOf("सेटिंग खोलो", "settings", "open settings", "ସେଟିଂ ଖୋଲ", "సెట్టింగ్స్", "ಸೆಟ್ಟಿಂಗ್ ತೆರೆ", "செட்டிங்ஸ் திறங்க"),
            Nav.PROFILE to listOf("प्रोफाइल दिखाओ", "my profile", "ପ୍ରୋଫାଇଲ ଦେଖାଅ", "నా వివరాలు చూపించు", "ಪ್ರೊಫೈಲ್ ತೋರಿಸು", "ப்ரொஃபைல் காட்டு"),
            Nav.HOME to listOf("होम पर चलो", "go home", "ହୋମ ଯାଅ", "హోమ్ కి వెళ్ళు", "ಹೋಮ್ ಗೆ ಹೋಗು", "ஹோம் போ"),
            Nav.ADD_INCOME to listOf("इनकम जोड़ो", "add income", "कमाई लिखनी है", "ଆୟ ଲେଖ", "ఆదాయం రాయండి", "ಆದಾಯ ಸೇರಿಸಿ", "வருமானம் சேர்"),
            Nav.ADD_ENTRY to listOf("हिसाब जोड़ो", "add hisaab", "नया हिसाब", "add entry", "ହିସାବ ଲେଖ", "లెక్క రాయండి", "ಲೆಕ್ಕ ಬರೆಯಿರಿ", "கணக்கு எழுது"),
            Nav.TODAY to listOf("आज का हिसाब दिखाओ", "today's summary", "show today summary", "ଆଜି ହିସାବ ଦେଖାଅ", "ఈరోజు లెక్క చూపించు", "ಇವತ್ತಿನ ಲೆಕ್ಕ ತೋರಿಸು", "இன்னைக்கு கணக்கு காட்டு"),
            Nav.SUMMARY to listOf("कुल हिसाब दिखाओ", "show totals", "summary", "ମୋଟ ହିସାବ ଦେଖାଅ", "మొత్తం లెక్క చూపించు", "ಒಟ್ಟು ಲೆಕ್ಕ ತೋರಿಸು", "மொத்த கணக்கு காட்டு"),
            Nav.PHOTO to listOf("बिल की फोटो खींचो", "take a photo of the bill", "ଫଟୋ ଉଠାଅ", "ఫోటో తీయండి", "ಫೋಟೋ ತೆಗೆ", "போட்டோ எடு"),
            Nav.SWITCH_PERSON to listOf("व्यक्ति बदलो", "change user", "switch person", "ବ୍ୟକ୍ତି ବଦଳାଅ", "వ్యక్తిని మార్చు", "ವ್ಯಕ್ತಿ ಬದಲಾಯಿಸಿ", "நபர் மாத்து"),
            Nav.ADD_PERSON to listOf("नया व्यक्ति जोड़ो", "add a new person", "ନୂଆ ବ୍ୟକ୍ତି", "కొత్త వ్యక్తి", "ಹೊಸ ವ್ಯಕ್ತಿ ಸೇರಿಸಿ", "புது நபர் சேர்"),
            Nav.TYPE to listOf("टाइप करना है", "type instead", "keyboard"),
        )
        val wrong = cases.flatMap { (nav, list) -> list.mapNotNull { t -> go(t).takeIf { it != nav }?.let { "$t → $it (want $nav)" } } }
        assertTrue(wrong.joinToString("\n"), wrong.isEmpty())
    }

    @Test fun aLineWithAnAmountIsNeverACommand() {
        for (t in listOf("इनकम 500 जोड़ो", "add income 500", "आज 500 रुपये मजदूरी मिली", "300 एडवांस लिखो", "ఆదాయం 500 రాయండి")) {
            assertTrue(t, Assistant.of(t) is Reply.Ledger)
        }
    }

    @Test fun questionsAboutTheRecordsAreStillAnsweredAloud() {
        // "Tell" is answered by voice, as before: only "open", "show", "go" change the screen.
        for (t in listOf("इस हफ्ते कितना कमाया", "how much did I earn this week", "आज कितना खर्च हुआ", "कितना बाकी है")) {
            val r = Assistant.of(t)
            assertTrue("$t → $r", r is Reply.Ledger && r.understood is Understood.Ask)
        }
        val greeting = Assistant.of("नमस्ते")
        assertTrue(greeting is Reply.Ledger && greeting.understood is Understood.Talk)
    }

    @Test fun howDoIQuestionsFindTheFeature() {
        val cases = mapOf(
            Feature.ADD_INCOME to listOf("इनकम कैसे जोड़ें", "how do I add income", "ଆୟ କିପରି ଲେଖିବି", "ఆదాయం ఎలా రాయాలి", "ಆದಾಯ ಹೇಗೆ ಸೇರಿಸುವುದು", "வருமானம் எப்படி சேர்க்கணும்"),
            Feature.DELETE to listOf("एंट्री कैसे हटाएं", "how can I delete an entry", "ଏଣ୍ଟ୍ରି କିପରି ହଟାଇବି", "ఎంట్రీ ఎలా తొలగించాలి"),
            Feature.EDIT to listOf("गलत एंट्री कैसे ठीक करूं", "how do I fix a mistake", "தப்பா போட்டதை எப்படி சரி பண்ணுவது"),
            Feature.LANGUAGE to listOf("भाषा कैसे बदलें", "how do I change the language", "ଭାଷା କିପରି ବଦଳାଇବି", "భాష ఎలా మార్చాలి", "ಭಾಷೆ ಹೇಗೆ ಬದಲಾಯಿಸುವುದು", "மொழி எப்படி மாத்துறது"),
            Feature.REPORT to listOf("ठेकेदार को रिपोर्ट कैसे भेजूं", "can I get a pdf report", "how do I send proof"),
            Feature.BACKUP to listOf("नए फोन में हिसाब कैसे ले जाऊं", "how do I backup", "பேக்கப் எப்படி"),
            Feature.PHOTO to listOf("बिल की फोटो कैसे लूं", "how do I scan a bill"),
            Feature.FACE to listOf("चेहरे से कैसे खुलेगा", "how does face login work", "முகம் எப்படி"),
            Feature.PERSONS to listOf("परिवार के दूसरे व्यक्ति का हिसाब कैसे रखें", "can another person use this app"),
            Feature.LEDGER to listOf("पुरानी एंट्री कहाँ दिखेगी", "where can I see my old entries"),
            Feature.REMINDER to listOf("रिमाइंडर कैसे बंद करें", "how do I stop the reminder"),
        )
        val wrong = cases.flatMap { (f, list) -> list.mapNotNull { t -> Assistant.of(t).let { r -> if ((r as? Reply.Explain)?.feature != f) "$t → $r (want $f)" else null } } }
        assertTrue(wrong.joinToString("\n"), wrong.isEmpty())
    }

    @Test fun whatTheAppDoesNotHaveIsSaidPlainly() {
        for (t in listOf("यूपीआई से पेमेंट कैसे करें", "can I pay by UPI", "can you find me a job", "आज मौसम कैसा है", "मुझे लोन चाहिए", "ரீசார்ஜ் பண்ண முடியுமா", "ఉద్యోగం ఎక్కడ దొరుకుతుంది", "can I watch a movie")) {
            assertEquals(t, Reply.NotAvailable, Assistant.of(t))
        }
    }

    @Test fun nonsenseIsNotUnderstoodButNeverSilent() {
        for (t in listOf("blue elephant purple", "ग ब ड")) assertEquals(t, Reply.NotUnderstood, Assistant.of(t))
    }

    @Test fun aFeatureWordInsideAnotherWordIsNotThatFeature() {
        // "कुल" (total) is inside "चुटकुला" (joke): not a question about the summary.
        val r = Assistant.of("एक चुटकुला सुनाओ")
        assertTrue("$r", r !is Reply.Explain && r !is Reply.Go)
    }

    @Test fun theAnswerToTheOfferOfFourIsOneWordEnough() {
        assertEquals(Nav.ADD_INCOME, Navigate.choice("इनकम"))
        assertEquals(Nav.ADD_INCOME, Navigate.choice("income"))
        assertEquals(Nav.LEDGER, Navigate.choice("खाता"))
        assertEquals(Nav.LEDGER, Navigate.choice("ledger"))
        assertEquals(Nav.TODAY, Navigate.choice("आज का"))
        assertEquals(Nav.TODAY, Navigate.choice("summary"))
        assertEquals(Nav.ADD_ENTRY, Navigate.choice("हिसाब"))
        assertEquals(Nav.ADD_ENTRY, Navigate.choice("add hisaab"))
        assertEquals(Nav.ADD_ENTRY, Navigate.choice("ହିସାବ"))
        assertEquals(Nav.LEDGER, Navigate.choice("ఖాతా"))
        assertEquals(Nav.TODAY, Navigate.choice("ಇವತ್ತಿನ"))
        assertEquals(Nav.ADD_INCOME, Navigate.choice("வருமானம்"))
        assertNull(Navigate.choice("कुछ नहीं"))
    }

    /**
     * The new layer must not take over what the app already understood: every ledger question,
     * entry and greeting in the question sets and the corpus that the rules answered before
     * must still reach the rules.
     */
    @Test fun nothingTheRulesUnderstoodIsTakenOver() {
        val texts = listOf("/voice_questions.jsonl", "/questions_unseen.jsonl", "/questions_heldout.jsonl", "/corpus.jsonl").flatMap { name ->
            javaClass.getResource(name)!!.readText().lines().filter { it.isNotBlank() }
                .map { kotlinx.serialization.json.Json.parseToJsonElement(it).let { e -> (e as kotlinx.serialization.json.JsonObject)["text"].toString().trim('"') } }
        }
        var before = 0
        val taken = mutableListOf<String>()
        for (t in texts) {
            val u = Understand.of(t)
            if (u is Understood.Unknown || (u is Understood.Talk && u.chat == Chat.HELP)) continue
            before++
            val r = Assistant.of(t)
            // "Show today's hisaab" may open the screen that shows it (Today also says it aloud).
            val shows = u is Understood.Ask && r is Reply.Go && r.to in setOf(Nav.TODAY, Nav.SUMMARY, Nav.LEDGER)
            if (r != Reply.Ledger(u) && !shows) taken += "$t → $r"
        }
        assertTrue("${taken.size} of $before taken over:\n" + taken.take(40).joinToString("\n"), taken.size * 200 <= before)
    }

    @Test fun everyFeatureHasAnExplanationAndEveryCommandAConfirmation() {
        for (lang in Lang.entries) {
            val s = Strings(lang)
            Feature.entries.forEach { assertTrue(s.explain(it).isNotBlank()) }
            Nav.entries.forEach { assertTrue(s.going(it).isNotBlank()) }
            // Home 4-line card labels, explanations, mute/unmute, language switch, update ask
            assertTrue(s.homeIncome.isNotBlank())
            assertTrue(s.homeExpenses.isNotBlank())
            assertTrue(s.homeAdvances.isNotBlank())
            assertTrue(s.homeLoan.isNotBlank())
            assertTrue(s.explainExpenses.isNotBlank())
            assertTrue(s.explainLoan.isNotBlank())
            assertTrue(s.muteSpeaker.isNotBlank())
            assertTrue(s.unmuteSpeaker.isNotBlank())
            assertTrue(s.languageChanged.isNotBlank())
            assertTrue(s.updateFoundAsk("0.9.42").contains("0.9.42"))
            assertTrue(s.nameChanged("Monish").contains("Monish"))
            assertTrue(s.stateChanged("Karnataka").contains("Karnataka"))
            assertTrue(s.editedLast("Work ₹600").contains("600"))
            assertTrue(s.cannotEditLast.isNotBlank())
            assertTrue(s.deleteMatchAsk("Food ₹20").contains("20"))
            assertTrue(s.noMatchingEntry.isNotBlank())
            assertTrue(s.recentEntriesHeader.isNotBlank())
            assertTrue(s.noEntriesYet.isNotBlank())
            assertTrue(s.profileSummary("Monish", "Karnataka", 5).contains("5"))
            assertTrue(s.appVersionSpoken("0.9.42").contains("0.9.42"))
            assertTrue(s.filterLedgerSpoken("Spent").isNotBlank())
            assertTrue("$lang: ${s.missing}", s.missing.isEmpty())
        }
    }

    @Test fun fullAppHomeMicVoiceConciergeCommands() {
        // User's exact conversational Home mic commands & ASR-typo tolerance
        assertEquals(Reply.Go(Nav.SETTINGS), Assistant.of("open the settings"))
        assertEquals(Reply.Go(Nav.SETTINGS), Assistant.of("open settings page"))
        assertEquals(Reply.Go(Nav.SETTINGS), Assistant.of("can you please open the settings page"))
        assertEquals(Reply.Go(Nav.SETTINGS), Assistant.of("open setings page"))
        assertEquals(Reply.Go(Nav.SUMMARY), Assistant.of("open hisaab page"))
        assertEquals(Reply.Go(Nav.SUMMARY), Assistant.of("take me to hisaab"))
        assertEquals(Reply.Go(Nav.SUMMARY), Assistant.of("open summery page"))
        assertEquals(Reply.Go(Nav.LEDGER), Assistant.of("open ladger"))
        assertEquals(Reply.Go(Nav.HOME), Assistant.of("open talk page"))
        assertEquals(Reply.Go(Nav.HOME), Assistant.of("open baatchit"))
        assertEquals(Reply.Go(Nav.PHOTO), Assistant.of("upload a bill from gallery"))
        assertEquals(Reply.Go(Nav.CHECK_UPDATE), Assistant.of("is the new update available?"))
        assertEquals(Reply.Go(Nav.CHECK_UPDATE), Assistant.of("is there any update"))
        assertEquals(Reply.Go(Nav.CHECK_UPDATE), Assistant.of("नया अपडेट आया है क्या"))
        assertEquals(Reply.Go(Nav.CHECK_UPDATE), Assistant.of("కొత్త అప్‌డేట్ ఉందా"))
        assertEquals(Reply.Go(Nav.ADD_PERSON), Assistant.of("Can you add a person"))
        assertEquals(Reply.SetLanguage(Lang.TE), Assistant.of("I want to change my language to telugu"))
        assertEquals(Reply.SetLanguage(Lang.HI), Assistant.of("switch to hindi"))
        assertEquals(Reply.SetLanguage(Lang.OR), Assistant.of("change language to odia"))
        assertEquals(Reply.SetLanguage(Lang.KN), Assistant.of("ಕನ್ನಡಕ್ಕೆ ಬದಲಾಯಿಸಿ"))
        assertEquals(Reply.SetLanguage(Lang.TA), Assistant.of("தமிழ் மாத்து"))
        assertEquals(Reply.SetLanguage(Lang.TE), Assistant.of("తెలుగులోకి మార్చు"))
        assertEquals(Reply.Go(Nav.SUMMARY), Assistant.of("Can you open summary page"))
        assertEquals(Reply.Go(Nav.LEDGER), Assistant.of("can you open ledger page"))
        // Direct toggles, profile/state mutations, ledger filtering, recent/version, edit/delete
        assertEquals(Reply.Go(Nav.DARK_MODE_ON), Assistant.of("turn on dark mode"))
        assertEquals(Reply.Go(Nav.DARK_MODE_OFF), Assistant.of("switch to light mode"))
        assertEquals(Reply.Go(Nav.REMINDERS_ON), Assistant.of("turn on daily reminders"))
        assertEquals(Reply.Go(Nav.REMINDERS_OFF), Assistant.of("turn off reminders"))
        assertEquals(Reply.Go(Nav.MUTE), Assistant.of("mute"))
        assertEquals(Reply.Go(Nav.MUTE), Assistant.of("stop talking"))
        assertEquals(Reply.Go(Nav.UNMUTE), Assistant.of("unmute"))
        assertEquals(Reply.Go(Nav.FACE_ENROLL), Assistant.of("set up face lock"))
        assertEquals(Reply.Go(Nav.FACE_FORGET), Assistant.of("remove face lock"))
        assertEquals(Reply.Go(Nav.SHARE_OFF), Assistant.of("turn off voice sharing"))
        assertEquals(Reply.Go(Nav.SHARE_ON), Assistant.of("turn on voice sharing"))
        assertEquals(Reply.Go(Nav.READ_RECENT), Assistant.of("read my recent entries"))
        assertEquals(Reply.Go(Nav.READ_PROFILE), Assistant.of("what is my name"))
        assertEquals(Reply.Go(Nav.APP_VERSION), Assistant.of("what version is this"))
        assertEquals(Reply.Go(Nav.ERASE_ALL_ASK), Assistant.of("delete all entries"))
        assertEquals(Reply.Go(Nav.UNDO), Assistant.of("delete my last entry"))
        assertEquals(Reply.Go(Nav.SHARE_PDF), Assistant.of("share my pdf"))
        assertEquals(Reply.Go(Nav.SHARE_SLIP), Assistant.of("send my slip"))
        assertEquals(Reply.Go(Nav.BACKUP), Assistant.of("backup my data"))
        assertEquals(Reply.Go(Nav.SEND_NOW), Assistant.of("send now"))
        assertEquals(Reply.SetName("Monish"), Assistant.of("change my name to Monish"))
        assertEquals(Reply.SetState("Karnataka"), Assistant.of("change my state to Karnataka"))
        assertEquals(Reply.SetState("Telangana"), Assistant.of("set my state to Telangana"))
        assertEquals(Reply.FilterLedger(EntryType.EXPENSE), Assistant.of("show my expenses"))
        assertEquals(Reply.FilterLedger(EntryType.ADVANCE), Assistant.of("show my advances"))
        assertEquals(Reply.FilterLedger(EntryType.LOAN_TAKEN), Assistant.of("show my loans"))
        assertTrue(Assistant.of("change last entry to 600") is Reply.EditLastEntry)
        assertTrue(Assistant.of("delete my tea expense") is Reply.DeleteMatching)
        assertTrue(Assistant.of("delete the 500 entry") is Reply.DeleteMatching)
        // Natural language disambiguation: "Ramesh gave me 500" -> PAYMENT, "my balance" -> DUE query
        val gave = Assistant.of("Ramesh gave me 500")
        assertTrue("Expected payment entry, got $gave", gave is Reply.Ledger && gave.understood is Understood.Entries && gave.understood.extraction.entries.firstOrNull()?.type == EntryType.PAYMENT)
        val bal = Assistant.of("my balance")
        assertTrue("Expected due query, got $bal", bal is Reply.Ledger && bal.understood is Understood.Ask && bal.understood.query.topic == QueryTopic.DUE)
    }
}
