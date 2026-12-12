package com.kiralcodes.daftar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** 1.28.0: the assistant's contract with Gemini, and the rules that keep a bad clip or a bad answer out of the ledger. */
class AssistantTest {
    private val day = LocalDate.of(2026, 12, 11)
    private val cats = listOf(Category("c1", "مسبح", "", false, "water"))

    private fun answer(
        transcript: String = "صرفت عشرين دولار عالبنزين", amount: Double = 20.0, currency: String = "USD",
        category: String = "بنزين", kind: String = "expense", date: String = "2026-12-11", confidence: Double = 0.9,
        note: String = "",
    ) = """{"transcript":"$transcript","amount":$amount,"currency":"$currency","category":"$category","kind":"$kind","date":"$date","confidence":$confidence,"note":"$note"}"""

    @Test fun theAnswerBecomesTheSameDraftTheVoiceEntryUses() {
        val d = AssistantAi.read(answer(), cats, day, Cur.USD)!!
        assertEquals("صرفت عشرين دولار عالبنزين", d.text)
        assertEquals(2000L, d.amount)
        assertEquals(Cur.USD, d.cur)
        assertEquals("car.fuel", d.cat)
        assertEquals(day, d.date)
        assertTrue(d.ready)
    }

    @Test fun liraComeBackWhole() {
        val d = AssistantAi.read(answer(amount = 50000.0, currency = "LBP", category = "مواصلات"), cats, day, Cur.USD)!!
        assertEquals(50000L, d.amount)
        assertEquals(Cur.LBP, d.cur)
    }

    @Test fun incomeIsRead() {
        val d = AssistantAi.read(answer(amount = 500.0, category = "راتب", kind = "income"), cats, day, Cur.USD)!!
        assertEquals(TxKind.INCOME, d.kind)
    }

    @Test fun aCategoryOfTheUsersOwnIsFoundByName() {
        assertEquals("c1", AssistantAi.read(answer(category = "مسبح"), cats, day, Cur.USD)!!.cat)
    }

    @Test fun theDayComesBackAsSaid() {
        assertEquals(day.minusDays(1), AssistantAi.read(answer(date = "2026-12-10"), cats, day, Cur.USD)!!.date)
    }

    @Test fun noAmountIsNoDraft() {
        assertNull(AssistantAi.read(answer(amount = 0.0, confidence = 0.2), cats, day, Cur.USD))
    }

    @Test fun aLowConfidenceAnswerIsIgnored() {
        assertNull(AssistantAi.read(answer(confidence = 0.4), cats, day, Cur.USD))
    }

    @Test fun anAnswerThatIsNotJsonIsIgnored() {
        assertNull(AssistantAi.read("ما سمعت شي", cats, day, Cur.USD))
    }

    @Test fun codeFencesAreTolerated() {
        val fenced = "```json\n" + answer() + "\n```"
        assertEquals(2000L, AssistantAi.read(fenced, cats, day, Cur.USD)!!.amount)
    }

    @Test fun theRequestCarriesTheAudioAndTheCategoryNamesAndNothingElse() {
        val body = AssistantAi.body("QUJD", "audio/mp4", listOf("بنزين", "طعام وشراب"))
        assertTrue(body.contains("inline_data"))
        assertTrue(body.contains("audio/mp4"))
        assertTrue(body.contains("بنزين"))
        assertTrue(body.contains("responseSchema"))
        assertTrue(!body.contains("balance") && !body.contains("txs") && !body.contains("accounts"))
    }

    @Test fun theSchemaAsksForEveryField() {
        val schema = AssistantAi.schema()
        val required = schema.getJSONArray("required")
        val names = (0 until required.length()).map { required.getString(it) }
        assertEquals(listOf("transcript", "amount", "currency", "category", "kind", "date", "confidence"), names)
    }

    // ---- the states the sheet can be in ----

    @Test fun withoutAKeyTheAssistantDoesNotRecord() {
        assertFalse(AssistantAi.canRecord(""))
        assertFalse(AssistantAi.canRecord("   "))
        assertTrue(AssistantAi.canRecord("AIza-something"))
    }

    @Test fun aTapIsNotASentence() {
        assertTrue(AssistantAi.tooShort(300))
        assertFalse(AssistantAi.tooShort(1200))
    }

    // ---- 1.28.3: the fast model ----

    @Test fun theModelIsTheFastLiteOne() {
        assertEquals("gemini-3.5-flash-lite", AssistantAi.MODEL)
    }

    // ---- 1.28.4: the auto-stop, as a state machine ----

    /** Feeds a run of ticks at one level and returns the states, so a clip can be replayed without a microphone. */
    private fun play(vararg runs: Pair<Float, Int>): Pair<AutoStop.State, Boolean> {
        var state = AutoStop.State()
        var stopped = false
        for ((level, ticks) in runs) {
            repeat(ticks) {
                val (next, stop) = AutoStop.step(state, level)
                state = next
                if (stop) stopped = true
            }
        }
        return state to stopped
    }

    private val VOICE = 0.4f
    private val ROOM = 0.01f

    @Test fun aPauseInsideASentenceDoesNotEndTheClip() {
        // 1.5s of voice, then a 2s pause to think, then voice again: the clip must still be recording.
        val (_, stopped) = play(VOICE to 19, ROOM to 25, VOICE to 10)
        assertFalse(stopped)
    }

    @Test fun realSilenceAfterSpeechEndsTheClip() {
        // 1.5s of voice, then 2.5s of quiet.
        val (_, stopped) = play(VOICE to 19, ROOM to 32)
        assertTrue(stopped)
    }

    @Test fun aClipCannotEndBeforeItHasHeardVoice() {
        // Ten seconds of a quiet room: no voice, so no auto-stop.
        val (_, stopped) = play(ROOM to 125)
        assertFalse(stopped)
        // A cough and then quiet is not a sentence either.
        val (_, cough) = play(VOICE to 10, ROOM to 60)
        assertFalse(cough)
    }

    @Test fun nothingEndsInTheFirstSecond() {
        // The first moment of every clip is quiet: a stop here would be a clip with nothing in it.
        assertFalse(AutoStop.step(AutoStop.State(), ROOM).second)
        val (state, stop) = play(VOICE to 12)
        assertEquals(960L, state.elapsedMs)
        assertFalse(stop)
    }

    @Test fun theHardCapIsTwentySeconds() {
        assertFalse(AssistantAi.capped(19_900))
        assertTrue(AssistantAi.capped(20_000))
        assertEquals(20_000L, AssistantAi.CAP_MS)
    }

    @Test fun theQuietWindowIsLongerThanAPause() {
        assertTrue(AutoStop.SILENCE_MS >= 2_500L)
        assertTrue(AutoStop.MIN_SPEECH_MS >= 1_200L)
        assertTrue(AutoStop.START_GRACE_MS >= 1_000L)
        assertTrue(AutoStop.LEVEL > 0f && AutoStop.LEVEL < 0.2f)
    }

    // ---- 1.28.3: the amount is checked against what the transcript says ----

    @Test fun anAmountThatDisagreesWithTheTranscriptIsFlagged() {
        // «صرفت ألف دولار» read back as 20 dollars: thousands in the sentence, a small figure from the model.
        assertTrue(AssistantAi.amountLooksWrong("صرفت ألف دولار", 2000L, Cur.USD))
        // digits in the sentence that do not match the figure
        assertTrue(AssistantAi.amountLooksWrong("صرفت 20 دولار", 20000L, Cur.USD))
        assertTrue(AssistantAi.amountLooksWrong("دفعت 3000 ليرة", 30000L, Cur.LBP))
    }

    @Test fun anAmountThatAgreesIsNotFlagged() {
        assertFalse(AssistantAi.amountLooksWrong("صرفت 20 دولاراً على البنزين", 2000L, Cur.USD))
        assertFalse(AssistantAi.amountLooksWrong("قبضت ألف دولار راتب", 100000L, Cur.USD))
        assertFalse(AssistantAi.amountLooksWrong("دفعت 3000 ليرة", 3000L, Cur.LBP))
        assertFalse(AssistantAi.amountLooksWrong("", 2000L, Cur.USD))
    }

    @Test fun theSpelledNumberIsReadWhenThereAreNoDigits() {
        assertEquals(20.0, AssistantAi.saidNumber("صرفت عشرين دولار")!!, 0.001)
        assertEquals(1000.0, AssistantAi.saidNumber("قبضت ألف دولار")!!, 0.001)
        assertEquals(3000.0, AssistantAi.saidNumber("دفعت ٣٠٠٠ ليرة")!!, 0.001)
        assertEquals(1_000_000.0, AssistantAi.saidNumber("ربحت مليون")!!, 0.001)
    }

    // ---- 1.28.4: the bubble goes anywhere, and stays readable ----

    @Test fun aRememberedPositionIsKeptInsideTheWindow() {
        assertEquals(0f, Bubble.place(-0.4f), 0.001f)
        assertEquals(1f, Bubble.place(3f), 0.001f)
        assertEquals(0.37f, Bubble.place(0.37f), 0.001f)
    }

    @Test fun theBubbleIsSeeThroughAtRest() {
        assertTrue(Bubble.REST_ALPHA < 1f)
        assertTrue(Bubble.REST_ALPHA >= 0.6f)
        assertTrue(Bubble.BOTTOM_KEEP.value > 0f)
    }

    // ---- where the pill belongs ----

    @Test fun thePillIsOnTheMainScreensAndNotOnTheForms() {
        assertTrue(assistantHere(Route.Home))
        assertTrue(assistantHere(Route.TxList))
        assertTrue(assistantHere(Route.Budgets))
        assertTrue(assistantHere(Route.Menu))
        assertFalse(assistantHere(Route.GoalEdit(null)))
        assertFalse(assistantHere(Route.QuickAdd(TxKind.EXPENSE)))
        assertFalse(assistantHere(Route.TxEdit(null, TxKind.EXPENSE)))
        assertFalse(assistantHere(Route.AccountEdit(null)))
    }

    @Test fun theTimerReadsLikeAClock() {
        assertEquals("0:00", elapsedText(0))
        assertEquals("0:04", elapsedText(4_300))
        assertEquals("0:30", elapsedText(30_000))
        assertEquals("1:05", elapsedText(65_000))
    }
}
