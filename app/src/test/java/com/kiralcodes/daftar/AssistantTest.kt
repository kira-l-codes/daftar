package com.kiralcodes.daftar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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

    // ---- 1.29.0: one clip, several movements, and transfers ----

    private val accounts = listOf(
        Account("a1", "كاش", openUsd = 300_00, openLbp = 1_000_000),
        Account("a2", "واش", openUsd = 50_00),
        Account("a3", "بنك", openUsd = 0),
    )

    private fun mv(
        kind: String = "expense", amount: Double = 20.0, currency: String = "USD", category: String = "بنزين",
        from: String = "", to: String = "", date: String = "2026-12-11", text: String = "صرفت عشرين دولار عالبنزين",
        confidence: Double = 0.9,
    ) = """{"kind":"$kind","amount":$amount,"currency":"$currency","category":"$category","from":"$from","to":"$to","date":"$date","text":"$text","confidence":$confidence}"""

    private fun listAnswer(vararg items: String, transcript: String = "صرفت عشرين دولار عالبنزين ورجعت قبضت ألف دولار راتب") =
        """{"transcript":"$transcript","confidence":0.9,"movements":[${items.joinToString(",")}]}"""

    @Test fun severalMovementsComeBackAsAList() {
        val r = AssistantAi.readMovements(
            listAnswer(
                mv(),
                mv(kind = "income", amount = 1000.0, category = "راتب", text = "ورجعت قبضت ألف دولار راتب"),
            ),
            cats, accounts, day, Cur.USD,
        )
        assertEquals(2, r.drafts.size)
        assertEquals(TxKind.EXPENSE, r.drafts[0].kind)
        assertEquals(2000L, r.drafts[0].amount)
        assertEquals(TxKind.INCOME, r.drafts[1].kind)
        assertEquals(100000L, r.drafts[1].amount)
    }

    @Test fun aTransferCarriesTwoAccountsAndNeverACategory() {
        val r = AssistantAi.readMovements(
            listAnswer(mv(kind = "transfer", amount = 100.0, category = "بنزين", from = "كاش", to = "واش", text = "حوّلت 100 دولار من كاش لواش")),
            cats, accounts, day, Cur.USD,
        )
        val t = r.drafts.single()
        assertEquals(TxKind.TRANSFER, t.kind)
        assertTrue(t.isTransfer)
        assertEquals("", t.cat)
        assertEquals("a1", t.fromAcc)
        assertEquals("a2", t.toAcc)
    }

    @Test fun aMovementWithNoAmountIsDroppedAndTheRestAreKept() {
        val r = AssistantAi.readMovements(listAnswer(mv(), mv(amount = 0.0)), cats, accounts, day, Cur.USD)
        assertEquals(1, r.drafts.size)
        assertEquals(2000L, r.drafts.single().amount)
    }

    @Test fun aListWithNothingUsableSaysWhy() {
        assertEquals(AssistantAi.NO_AMOUNT, AssistantAi.readMovements(listAnswer(mv(amount = 0.0)), cats, accounts, day, Cur.USD).reason)
        assertEquals(AssistantAi.LOW_CONF, AssistantAi.readMovements(listAnswer(mv(confidence = 0.2)), cats, accounts, day, Cur.USD).reason)
        assertEquals(AssistantAi.NO_JSON, AssistantAi.readMovements("ما سمعت شي", cats, accounts, day, Cur.USD).reason)
    }

    @Test fun theOldFlatAnswerStillReads() {
        // 1.28.x asked for one flat object; an answer in that shape is one movement.
        val r = AssistantAi.readMovements(answer(), cats, accounts, day, Cur.USD)
        assertEquals(1, r.drafts.size)
        assertEquals(2000L, r.drafts.single().amount)
    }

    @Test fun theSchemaAsksForAListOfMovements() {
        val schema = AssistantAi.schema()
        val names = (0 until schema.getJSONArray("required").length()).map { schema.getJSONArray("required").getString(it) }
        assertEquals(listOf("transcript", "confidence", "movements"), names)
        val item = schema.getJSONObject("properties").getJSONObject("movements").getJSONObject("items")
        val mvNames = (0 until item.getJSONArray("required").length()).map { item.getJSONArray("required").getString(it) }
        assertTrue(mvNames.contains("kind") && mvNames.contains("from") && mvNames.contains("to") && mvNames.contains("text"))
    }

    @Test fun thePromptNamesTheAccountsAndKeepsTransfersCategoryFree() {
        val p = AssistantAi.prompt(listOf("بنزين"), listOf("كاش", "واش"), day)
        assertTrue(p.contains("كاش") && p.contains("واش"))
        assertTrue(p.contains("transfer"))
        assertTrue(p.contains("movements"))
    }

    // ---- 1.29.0: the rows of the list become the movements that get saved ----

    @Test fun eachRowBecomesOneMovementAndATransferKeepsItsTwoAccounts() {
        val rows = listOf(
            VoiceDraft("بنزين", 2000L, Cur.USD, TxKind.EXPENSE, "car.fuel", day, fromAcc = "a1"),
            VoiceDraft("راتب", 100000L, Cur.USD, TxKind.INCOME, "salary", day, fromAcc = "a3"),
            VoiceDraft("تحويل", 10000L, Cur.USD, TxKind.TRANSFER, "", day, fromAcc = "a1", toAcc = "a2"),
        )
        var n = 0
        val txs = MovementRows.txs(rows, { "id" + (n++) }, "09:00")
        assertEquals(3, txs.size)
        assertEquals(TxKind.EXPENSE, txs[0].kind)
        assertEquals("car.fuel", txs[0].cat)
        assertEquals("a1", txs[0].acc)
        assertEquals(TxKind.INCOME, txs[1].kind)
        assertEquals(TxKind.TRANSFER, txs[2].kind)
        assertEquals("a1", txs[2].acc)
        assertEquals("a2", txs[2].to)
        assertEquals("", txs[2].cat)
        assertEquals("09:00", txs[2].tm)
    }

    @Test fun aRowThatCannotBeSavedIsCaughtBeforeTheWrite() {
        val ok = VoiceDraft("بنزين", 2000L, Cur.USD, TxKind.EXPENSE, "c", day, fromAcc = "a1")
        assertNull(MovementRows.broken(listOf(ok)))
        assertNotNull(MovementRows.broken(listOf(ok.copy(amount = 0L))))
        assertNotNull(MovementRows.broken(listOf(ok.copy(fromAcc = ""))))
        val t = ok.copy(kind = TxKind.TRANSFER, fromAcc = "a1", toAcc = "a1")
        assertNotNull(MovementRows.broken(listOf(t)))
    }

    // ---- 1.30.0: the save gate, the undo, and the figures behind an answer ----

    private fun draft(
        amount: Long = 2000L, conf: Double = 0.95, cat: String = "car.fuel", kind: TxKind = TxKind.EXPENSE,
        from: String = "a1", to: String = "", text: String = "صرفت 20 دولار عالبنزين",
    ) = VoiceDraft(text, amount, Cur.USD, kind, cat, day, fromAcc = from, toAcc = to, confidence = conf)

    private fun ledger(vararg txs: Tx) = LedgerData(accounts = accounts, cats = cats, txs = txs.toList())

    private fun tx(id: String, a: Long, d: String, cat: String = "car.fuel", kind: TxKind = TxKind.EXPENSE, c: Cur = Cur.USD) =
        Tx(id, kind, "a1", "", c, a, cat, d, "", "")

    @Test fun aClearSentenceIsSavedStraightAway() {
        assertTrue(SaveGate.verdict(listOf(draft()), ledger()) is SaveGate.Verdict.Save)
    }

    @Test fun theGateAsksWhenSomethingIsMissingOrWeak() {
        val l = ledger()
        assertTrue(SaveGate.verdict(listOf(draft(amount = 0L)), l) is SaveGate.Verdict.Ask)
        assertTrue(SaveGate.verdict(listOf(draft(conf = 0.6)), l) is SaveGate.Verdict.Ask)
        assertTrue(SaveGate.verdict(listOf(draft(cat = "")), l) is SaveGate.Verdict.Ask)
        // «صرفت ألف دولار» read as 20: the words and the figure disagree, so it never saves silently.
        assertTrue(SaveGate.verdict(listOf(draft(amount = 2000L, text = "صرفت ألف دولار")), l) is SaveGate.Verdict.Ask)
    }

    @Test fun aTransferNeedsBothEndsAndADifferentDestination() {
        val l = ledger()
        assertTrue(SaveGate.verdict(listOf(draft(kind = TxKind.TRANSFER, cat = "", from = "a1", to = "a2")), l) is SaveGate.Verdict.Save)
        assertTrue(SaveGate.verdict(listOf(draft(kind = TxKind.TRANSFER, cat = "", from = "a1", to = "")), l) is SaveGate.Verdict.Ask)
        assertTrue(SaveGate.verdict(listOf(draft(kind = TxKind.TRANSFER, cat = "", from = "a1", to = "a1")), l) is SaveGate.Verdict.Ask)
    }

    @Test fun aWholeTurnSavesOnlyWhenEveryRowPasses() {
        val l = ledger()
        assertTrue(SaveGate.verdict(listOf(draft(), draft()), l) is SaveGate.Verdict.Save)
        assertTrue(SaveGate.verdict(listOf(draft(), draft(conf = 0.5)), l) is SaveGate.Verdict.Ask)
    }

    @Test fun anAccountGoingUnderZeroAsksFirst() {
        val l = ledger(tx("t1", 100L, "2026-12-01"))
        assertTrue(SaveGate.verdict(listOf(draft(amount = 50000L)), l) is SaveGate.Verdict.Ask)
    }

    @Test fun theUndoRemovesExactlyWhatTheTurnWrote() {
        val l = ledger(tx("t1", 100L, "2026-12-01"), tx("t2", 200L, "2026-12-02"), tx("t3", 300L, "2026-12-03"))
        val after = Undo.remove(l, setOf("t2"))
        assertEquals(listOf("t1", "t3"), after.txs.map { it.id })
        assertEquals(15_000L, SaveGate.UNDO_MS)
    }

    @Test fun aQuestionAboutTheMonthIsCountedFromTheLedger() {
        val fuel = listOf(Category("car.fuel", "بنزين", "", false, "fuel"))
        val l = LedgerData(accounts = accounts, cats = fuel, txs = listOf(
            tx("t1", 1500L, "2026-12-10"), tx("t2", 1500L, "2026-12-06"), tx("t3", 1250L, "2026-12-05"),
            tx("t4", 900L, "2026-11-20"),
        ))
        val f = Figures.read("قدّيش صرفت عالبنزين هالشهر؟", l, day)!!
        assertEquals(TxKind.EXPENSE, f.kind)
        assertEquals(4250L, f.total)
        assertEquals(3, f.count)
        assertEquals("car.fuel", f.cat)
        assertEquals(3, Figures.movements("قدّيش صرفت عالبنزين هالشهر؟", l, day).size)
    }

    @Test fun aQuestionItCannotPlaceIsNotAnswered() {
        val l = ledger(tx("t1", 100L, "2026-12-10"))
        assertNull(Figures.read("قدّيش ربحت من الأسهم هالسنة؟", l, day))
        assertNull(Figures.read("مرحبا", l, day))
    }

    // ---- 1.30.0: the conversation, its history, and the undo window ----

    @Test fun theHistoryIsShortAndSurvivesARoundTrip() {
        val turns = (1..50).map { ChatTurn("user", "س$it", it.toLong()) }
        assertEquals(ChatLogic.MAX_TURNS, ChatLogic.trim(turns).size)
        assertEquals("س50", ChatLogic.trim(turns).last().text)
        val one = ChatTurn("assistant", "انحفظت", 1000L, "saved", listOf("t1", "t2"), SaveGate.UNDO_MS)
        val back = ChatLogic.fromJson(ChatLogic.toJson(listOf(one))).single()
        assertEquals(one, back)
    }

    @Test fun theUndoIsRealForFifteenSecondsAndThenItIsTooLate() {
        val t = ChatTurn("assistant", "انحفظت", 10_000L, "saved", listOf("t1"), SaveGate.UNDO_MS)
        assertTrue(ChatLogic.undoOpen(t, 10_000L))
        assertTrue(ChatLogic.undoOpen(t, 24_000L))
        assertFalse(ChatLogic.undoOpen(t, 25_500L))
        assertEquals(15, ChatLogic.undoLeft(t, 10_000L))
        assertEquals(0, ChatLogic.undoLeft(t, 40_000L))
    }

    @Test fun aSavedTurnSaysWhatItWrote() {
        val text = summary(listOf(draft()), LedgerData(accounts = accounts, cats = cats))
        assertTrue(text.contains("مصروف"))
        assertTrue(text.contains("20"))
        assertTrue(text.contains("كاش"))
    }

    @Test fun aBudgetCommandIsReadAndShownBeforeItIsStored() {
        val fuel = listOf(Category("car.fuel", "بنزين", "", false, "fuel"))
        val l = LedgerData(accounts = accounts, cats = fuel)
        var n = 0
        val p = BudgetCommand.read("حطّ ميزانية 300 دولار للبنزين", l) { "b" + (n++) }!!
        assertEquals("car.fuel", p.budget.cat)
        assertEquals(30000L, p.budget.limit)
        assertEquals(Cur.USD, p.budget.c)
        assertNull(BudgetCommand.read("حطّ ميزانية 300 دولار", l) { "x" })
        assertNull(BudgetCommand.read("صرفت 20 دولار عالبنزين", l) { "x" })
    }

    @Test fun aSentenceWithNoAccountSavesIntoTheDefaultAccount() {
        // Kira: «صرفت اليوم خمسين دولار على مطعم» names no account, and that is not a question.
        val l = ledger(tx("t1", 100L, "2026-12-01"))
        val bare = draft(amount = 5000L, from = "", text = "صرفت اليوم خمسين دولار على مطعم")
        assertTrue(SaveGate.verdict(listOf(bare), l) is SaveGate.Verdict.Save)
        assertEquals("a1", SaveGate.withDefaults(listOf(bare), l).single().fromAcc)
        assertEquals("a1", SaveGate.defaultAccount(l))
    }

    @Test fun theLastAccountUsedIsTheDefaultOne() {
        val l = ledger(tx("t1", 100L, "2026-12-01").copy(acc = "a2"))
        assertEquals("a2", SaveGate.defaultAccount(l))
        assertEquals("a2", SaveGate.withDefaults(listOf(draft(from = "")), l).single().fromAcc)
    }

    // ---- 1.30.2: one utterance, raced, with a bound on the worst case ----

    @Test fun theRaceGivesTheFirstCallSixSecondsAndFallsBackToASecondModel() {
        assertEquals(6_000L, AssistantAi.HEDGE_MS)
        assertEquals(60_000L, AssistantAi.HARD_MS)
        assertEquals("gemini-3.5-flash-lite", AssistantAi.MODEL)
        assertTrue(AssistantAi.FALLBACK_MODEL != AssistantAi.MODEL)
    }

    // ---- 1.30.3: the losers of the race are cancelled, and that is not a crash ----

    @Test fun cancellingTheLosersNeverThrowsAndExactlyOneAnswerWins() {
        val started = java.util.concurrent.atomic.AtomicInteger()
        val escaped = java.util.concurrent.atomic.AtomicInteger()
        val winner = draft()
        val result = Race.first(listOf("a", "b", "c"), hedgeMs = 60L, hardMs = 4_000L) { model ->
            started.incrementAndGet()
            try {
                if (model == "a") { Thread.sleep(300); AssistantAi.Answer(draft = winner, drafts = listOf(winner)) }
                else { Thread.sleep(5_000); AssistantAi.Answer(problem = AssistantAi.TIMEOUT) }
            } catch (e: InterruptedException) {
                // What a cancelled attempt does: it stops, and nothing else happens.
                escaped.incrementAndGet()
                Thread.currentThread().interrupt()
                throw e
            }
        }
        assertEquals(1, result.drafts.size)
        assertEquals(2000L, result.drafts.single().amount)
        assertEquals("", result.problem)
        // All three went out, and the two that lost were cancelled without anything escaping the race. The interruption
        // happens on the pool threads just after the winner returns, so give them a moment before counting.
        assertEquals(3, started.get())
        val deadline = System.currentTimeMillis() + 2_000L
        while (escaped.get() < 2 && System.currentTimeMillis() < deadline) Thread.sleep(20)
        assertEquals(2, escaped.get())
    }

    @Test fun aRaceWhereNobodyAnswersInTimeSaysTheWaitRanOut() {
        val result = Race.first(listOf("a", "b"), hedgeMs = 30L, hardMs = 200L) {
            Thread.sleep(1_000); AssistantAi.Answer(problem = "late")
        }
        assertEquals(AssistantAi.TIMEOUT, result.problem)
        assertTrue(result.drafts.isEmpty())
    }

    // ---- 1.30.4: the sentence goes as text, and the clip never leaves the phone ----

    @Test fun theTextRequestCarriesTheSentenceAndNoAudio() {
        val body = AssistantAi.bodyText("صرفت عشرين دولار عالبنزين", listOf("بنزين"), listOf("كاش"), day)
        assertTrue(body.contains("صرفت عشرين دولار عالبنزين"))
        assertTrue(body.contains("بنزين"))
        assertTrue(body.contains("movements"))
        assertFalse(body.contains("inline_data"))
        assertFalse(body.contains("audio/mp4"))
    }

    @Test fun theTextRequestIsSmallEnoughToBeFast() {
        val body = AssistantAi.bodyText("صرفت عشرين دولار عالبنزين", listOf("بنزين", "طعام وشراب"), listOf("كاش", "واش"), day)
        // The audio request carried about twenty thousand bytes of base64 for a three-second clip.
        assertTrue(body.length < 4_000)
    }

    @Test fun theAudioPathIsStillThereForPhonesWithoutARecogniser() {
        val body = AssistantAi.body("QUJD", "audio/mp4", listOf("بنزين"))
        assertTrue(body.contains("inline_data"))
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
