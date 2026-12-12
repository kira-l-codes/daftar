package com.kiralcodes.daftar

import java.time.LocalDate

/**
 * 1.30.5: the phone reads the sentence itself, with no network at all.
 *
 * The model was never the slow part of a bad connection, it was the whole of the wait: two round trips, one of them
 * carrying audio, and anything from one second to forty. Almost every sentence Kira says is ordinary: a direction word,
 * an amount, a currency, something from his own category list. [Voice] already turns those words into an amount, a
 * currency, a kind, a category and a day, on the phone, with no network. This is the layer that decides whether the
 * phone can answer the whole sentence alone, and hands the rest to the model.
 *
 * The rule is deliberately strict, because a silent save has no reader:
 *  - every clause must carry an amount it actually heard, a category from his list, and no transfer (a transfer needs
 *    two accounts matched by name, and that stays the model's job);
 *  - a sentence it cannot place in full goes to the model as a whole, so half a reading never lands.
 */
internal object LocalSay {

    /** Words that begin a new movement when they follow a «و». */
    private val starts = setOf(
        "صرفت", "صرف", "دفعت", "دفع", "اشتريت", "شريت", "طلعت", "طلع", "حولت", "حول", "نقلت",
        "دخل", "قبضت", "قبض", "استلمت", "استلم", "ربحت", "كسبت", "اخدت", "عطيت",
    )

    /** A movement between two of his own accounts needs both ends matched by name: the model's job, never a guess here. */
    private val transferWords = setOf("حولت", "حول", "نقلت", "نقل", "تحويل")

    /** Whole phrases that always begin a new movement, whatever follows them. */
    private val strong = listOf("وكمان", "و كمان", "بعدين", "وبعدين", "و بعدها", "وبعدها", "و بعدين", "و كمان")

    /**
     * The movements the phone can read on its own, or null when the sentence has to go to the model. Null is the safe
     * answer: the caller falls back to the existing path, which is exactly what shipped in 1.30.4.
     */
    fun read(sentence: String, data: LedgerData, today: LocalDate): List<VoiceDraft>? {
        if (sentence.isBlank()) return null
        val fallbackCur = data.txs.lastOrNull()?.c ?: Cur.USD
        val parts = clauses(sentence)
        if (parts.isEmpty()) return null
        // A transfer spoken as an ordinary expense would file money in a category; the model is asked instead.
        if (Voice.tokens(sentence).any { it in transferWords }) return null
        val out = ArrayList<VoiceDraft>(parts.size)
        for (part in parts) {
            val d = Voice.parse(part, data.cats, data.txs, today, fallbackCur)
            if (!d.heardAmount || d.amount <= 0L) return null
            // A transfer names two of his own accounts; matching those by name is the model's job, not a guess here.
            if (d.kind == TxKind.TRANSFER) return null
            if (d.cat.isBlank()) return null
            out.add(liraWhenBig(d).copy(local = true))
        }
        return if (out.isEmpty()) null else out
    }

    /**
     * A big number with no currency named is lira, not dollars: «تلاتين ألف عالمازوت» is diesel, and nobody says thirty
     * thousand dollars for a tank. Below a thousand the last currency he used stands, the same default the card uses.
     */
    private fun liraWhenBig(d: VoiceDraft): VoiceDraft {
        if (d.heardCurrency || d.cur != Cur.USD) return d
        val major = d.amount / 100L
        if (major < 1000L) return d
        return d.copy(cur = Cur.LBP, amount = Voice.toMinor(java.math.BigDecimal.valueOf(major), Cur.LBP))
    }

    /**
     * The sentence cut into one clause per movement. A «و» splits only when what follows it starts a movement or carries
     * its own number, so «مية وخمسين» stays one amount while «خمسين دولار عالمطعم و تلاتين ألف عالمازوت» becomes two.
     */
    fun clauses(sentence: String): List<String> {
        var text = sentence
        for (s in strong) text = text.replace(s, " | ")
        val ws = Voice.words(text)
        val parts = ArrayList<String>()
        val cur = StringBuilder()
        fun flush() {
            val done = cur.toString().trim()
            if (done.isNotEmpty()) parts.add(done)
            cur.setLength(0)
        }
        ws.forEachIndexed { i, pair ->
            val folded = pair.first
            if (folded == "|") { flush(); return@forEachIndexed }
            if (folded == "و" && cur.isNotEmpty()) {
                val next = ws.getOrNull(i + 1)?.first.orEmpty()
                val before = ws.getOrNull(i - 1)?.first.orEmpty()
                val startsMovement = next in starts
                val anotherAmount = amountish(next) && !Voice.isNumberWord(before) && before.isNotEmpty()
                if (startsMovement || anotherAmount) { flush(); return@forEachIndexed }
            }
            if (cur.isNotEmpty()) cur.append(' ')
            cur.append(pair.second)
        }
        flush()
        return parts
    }

    private fun amountish(w: String): Boolean =
        w.isNotEmpty() && (Voice.isNumberWord(w) || w.any { it.isDigit() } ||
            w == "دولار" || w == "ليره" || w == "الف")
}
