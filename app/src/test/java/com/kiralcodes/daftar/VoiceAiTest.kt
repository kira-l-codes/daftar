package com.kiralcodes.daftar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** 1.27.0: reading the model's answer, and the promise that nothing but the sentence and the category names goes out. */
class VoiceAiTest {
    private val day = LocalDate.of(2026, 12, 11)
    private val cats = listOf(Category("c1", "مسبح", "", false, "water"))

    @Test fun theAnswerIsReadIntoTheSameDraftTheLocalParserMakes() {
        val answer = """{"amount": 20, "currency": "USD", "category": "بنزين", "kind": "expense", "date": "2026-12-10", "confidence": 0.9, "note": "عالطريق"}"""
        val d = VoiceAi.read(answer, "صرفت عشرين دولار عالبنزين عالطريق", cats, day, Cur.USD)!!
        assertEquals(2000L, d.amount)
        assertEquals(Cur.USD, d.cur)
        assertEquals("car.fuel", d.cat)
        assertEquals(day.minusDays(1), d.date)
        assertEquals("عالطريق", d.note)
        assertTrue(d.ready)
    }

    @Test fun liraComeBackWhole() {
        val answer = """{"amount": 50000, "currency": "LBP", "category": "مواصلات", "kind": "expense", "date": "2026-12-11", "confidence": 0.8}"""
        val d = VoiceAi.read(answer, "دفعت خمسين ألف عالمواصلات", cats, day, Cur.USD)!!
        assertEquals(50000L, d.amount)
        assertEquals(Cur.LBP, d.cur)
    }

    @Test fun incomeIsRead() {
        val answer = """{"amount": 500, "currency": "USD", "category": "راتب", "kind": "income", "date": "2026-12-11", "confidence": 0.9}"""
        assertEquals(TxKind.INCOME, VoiceAi.read(answer, "قبضت خمسمية", cats, day, Cur.USD)!!.kind)
    }

    @Test fun aCategoryOfTheUsersOwnIsFoundByName() {
        val answer = """{"amount": 20, "currency": "USD", "category": "مسبح", "kind": "expense", "date": "2026-12-11", "confidence": 0.9}"""
        assertEquals("c1", VoiceAi.read(answer, "دفعت عشرين عالمسبح", cats, day, Cur.USD)!!.cat)
    }

    @Test fun anAnswerWithNoAmountIsIgnored() {
        val answer = """{"amount": 0, "currency": "USD", "category": "", "kind": "expense", "date": "2026-12-11", "confidence": 0.2}"""
        assertNull(VoiceAi.read(answer, "شي ما بيفهم", cats, day, Cur.USD))
    }

    @Test fun anUnsureAnswerIsIgnored() {
        val answer = """{"amount": 20, "currency": "USD", "category": "بنزين", "kind": "expense", "date": "2026-12-11", "confidence": 0.3}"""
        assertNull(VoiceAi.read(answer, "صرفت عشرين شي", cats, day, Cur.USD))
    }

    @Test fun anAnswerThatIsNotJsonIsIgnored() {
        assertNull(VoiceAi.read("آسف، ما فهمت الجملة.", "صرفت شي", cats, day, Cur.USD))
    }

    @Test fun codeFencesAroundTheJsonAreTolerated() {
        val answer = "```json\n{\"amount\": 10, \"currency\": \"USD\", \"confidence\": 0.9}\n```"
        assertEquals(1000L, VoiceAi.read(answer, "صرفت عشرة", cats, day, Cur.USD)!!.amount)
    }

    @Test fun theRequestCarriesTheSentenceAndTheCategoryNamesOnly() {
        val body = VoiceAi.body("صرفت عشرين دولار", listOf("بنزين", "طعام وشراب"))
        assertTrue(body.contains("صرفت عشرين دولار"))
        assertTrue(body.contains("بنزين"))
        assertTrue(body.contains("responseMimeType"))
        // No ledger data of any kind travels with it.
        assertTrue(!body.contains("balance") && !body.contains("txs") && !body.contains("accounts"))
    }
}
