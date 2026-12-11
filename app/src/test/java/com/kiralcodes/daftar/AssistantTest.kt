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

    @Test fun theClipStopsAtFifteenSeconds() {
        assertFalse(AssistantAi.capped(14_900))
        assertTrue(AssistantAi.capped(15_000))
        assertEquals(15_000L, AssistantAi.CAP_MS)
    }

    // ---- 1.28.3: the fast model, and a clip that ends itself ----

    @Test fun theModelIsTheFastLiteOne() {
        assertEquals("gemini-3.5-flash-lite", AssistantAi.MODEL)
    }

    @Test fun aQuietMicrophoneEndsTheClipByItself() {
        // Not in the first moment, not on a short pause mid-sentence, but after a second and a half of quiet.
        assertFalse(AssistantAi.shouldAutoStop(300, 5_000))
        assertFalse(AssistantAi.shouldAutoStop(2_000, 1_400))
        assertTrue(AssistantAi.shouldAutoStop(2_000, 1_500))
        assertTrue(AssistantAi.shouldAutoStop(6_000, 1_600))
    }

    @Test fun theSilenceFloorIsRoomAndNotAVoice() {
        assertTrue(AssistantAi.SILENCE_LEVEL > 0f)
        assertTrue(AssistantAi.SILENCE_LEVEL < 0.2f)
    }

    // ---- the reasons a real answer can be refused, each with its own line ----

    @Test fun aRetiredModelIsNotAConfusingAnswer() {
        // The model id itself is asserted by theModelIsTheFastLiteOne; this one is about the line a 404 earns.
        assertTrue(AssistantAi.MODEL_GONE.contains("الموديل"))
    }

    @Test fun aWrongDayFromTheModelIsIgnored() {
        // The model has no clock: it answered 2024-05-15 and 2023-10-25 in the diagnosis, so a far day becomes today.
        assertEquals(day, AssistantAi.read(answer(date = "2024-05-15"), cats, day, Cur.USD)!!.date)
        assertEquals(day, AssistantAi.read(answer(date = "2023-10-25"), cats, day, Cur.USD)!!.date)
        assertEquals(day.minusDays(3), AssistantAi.read(answer(date = "2026-12-08"), cats, day, Cur.USD)!!.date)
    }

    @Test fun theReasonSaysWhichFailureItWas() {
        assertEquals(AssistantAi.NO_JSON, AssistantAi.readDetailed("ما سمعت شي", cats, day, Cur.USD).reason)
        assertEquals(AssistantAi.NO_AMOUNT, AssistantAi.readDetailed(answer(amount = 0.0), cats, day, Cur.USD).reason)
        assertEquals(AssistantAi.LOW_CONF, AssistantAi.readDetailed(answer(confidence = 0.4), cats, day, Cur.USD).reason)
        assertEquals("", AssistantAi.readDetailed(answer(), cats, day, Cur.USD).reason)
    }

    @Test fun thePromptCarriesTodaySoTheModelDoesNotInventIt() {
        val p = AssistantAi.prompt(listOf("بنزين"), day)
        assertTrue(p.contains("2026-12-11"))
        assertTrue(p.contains("بنزين"))
    }

    // ---- 1.28.2: the wait counts up, and a timeout is not a connection failure ----

    @Test fun theWaitCountsUpSoASlowAnswerIsNotAFrozenSheet() {
        assertEquals("جارٍ فهم التسجيل… 0 ث", waitText(0))
        assertEquals("جارٍ فهم التسجيل… 12 ث", waitText(12_400))
        assertEquals("جارٍ فهم التسجيل… 77 ث", waitText(77_900))
    }

    @Test fun aTimeoutSaysTheWaitRanOutNotThatTheNetworkIsDown() {
        assertEquals(AssistantAi.TIMEOUT, AssistantAi.failureOf(java.net.SocketTimeoutException("Read timed out")))
        assertFalse(AssistantAi.TIMEOUT == AssistantAi.OFFLINE)
    }

    @Test fun aPhoneWithNoNetworkStillSaysSo() {
        assertEquals(AssistantAi.OFFLINE, AssistantAi.failureOf(java.net.UnknownHostException("generativelanguage.googleapis.com")))
        assertEquals(AssistantAi.OFFLINE, AssistantAi.failureOf(java.net.ConnectException("Connection refused")))
        assertEquals(AssistantAi.OFFLINE, AssistantAi.failureOf(java.io.IOException("unexpected end of stream")))
    }

    @Test fun anAnswerWeCannotReadIsNotTheNetworksFault() {
        assertEquals(AssistantAi.BAD_ANSWER, AssistantAi.failureOf(org.json.JSONException("not json")))
    }

    @Test fun theWaitsFitTheModelAndTheDeadPhone() {
        // Measured on the live model: 41s with the short thinking pass, 77s with the default one.
        assertTrue(AssistantAi.READ_TIMEOUT_MS >= 90_000)
        assertTrue(AssistantAi.CONNECT_TIMEOUT_MS <= 20_000)
        assertTrue(AssistantAi.CONNECT_TIMEOUT_MS < AssistantAi.READ_TIMEOUT_MS)
    }

    @Test fun theRequestAsksForTheShortThinkingPass() {
        val cfg = org.json.JSONObject(AssistantAi.body("QUJD", "audio/mp4", listOf("بنزين")))
            .getJSONObject("generationConfig")
        assertEquals("minimal", cfg.getJSONObject("thinkingConfig").getString("thinkingLevel"))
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
