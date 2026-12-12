package com.kiralcodes.daftar

import java.time.LocalDate

/**
 * 1.30.0: the answers to «قدّيش صرفت عالبنزين هالشهر؟», computed on the device from the ledger.
 *
 * The model never produces a figure: it is handed the number this object computed and only writes the sentence around
 * it. That is why an answer can show the exact movements it counted, and why nothing about the movements has to leave
 * the phone.
 *
 * It reads the question the way Kira speaks it: a spend word or an earn word, an optional category by its own name, and
 * a period. A question it cannot place comes back as null, and the chat says so instead of guessing.
 */
internal object Figures {
    /** One answer: what was asked about, the total, and the window it was counted over. */
    data class Fact(
        val kind: TxKind, val total: Long, val cur: Cur, val count: Int,
        val cat: String, val from: LocalDate, val to: LocalDate, val period: String,
    )

    private val SPEND = listOf("صرفت", "دفعت", "مصاريف", "صرف", "دفع", "كلّفت")
    private val EARN = listOf("قبضت", "دخل", "راتب", "وارد", "ربحت", "وصلني")

    /** The window a question asks about, or null when it names none. */
    fun period(question: String, today: LocalDate): Triple<LocalDate, LocalDate, String>? = when {
        question.contains("هالشهر") || question.contains("هذا الشهر") -> Triple(today.withDayOfMonth(1), today, "هالشهر")
        question.contains("هالسنة") || question.contains("هذه السنة") -> Triple(today.withDayOfYear(1), today, "هالسنة")
        question.contains("هالاسبوع") || question.contains("هالأسبوع") -> Triple(today.minusDays(6), today, "هالأسبوع")
        question.contains("اليوم") -> Triple(today, today, "اليوم")
        question.contains("مبارح") || question.contains("امبارح") -> Triple(today.minusDays(1), today.minusDays(1), "امبارح")
        else -> null
    }

    /** The category the question names, "" when it names none, or null when it names one the user does not have. */
    private fun category(question: String, data: LedgerData): String? {
        val q = Voice.norm(question)
        val hit = data.cats.firstOrNull { c ->
            val n = Voice.norm(c.name)
            n.length >= 2 && q.contains(n)
        } ?: return ""
        return hit.id
    }

    /**
     * Whether the question is about something the ledger does not hold at all («الأسهم»), which is the honest
     * «ما عندي شي عن هالموضوع» case rather than a zero.
     */
    fun topicUnknown(question: String, data: LedgerData): Boolean {
        val m = Regex("(?:عن|عال|على|من)\\s*(\\S+)").find(question) ?: return false
        val word = Voice.norm(m.groupValues[1]).removePrefix("ال")
        if (word.length < 2) return false
        val known = data.cats.map { Voice.norm(it.name).removePrefix("ال") } +
            data.accounts.map { Voice.norm(it.name).removePrefix("ال") } +
            listOf("مصاريف", "مصروف", "دخل", "راتب", "حركات", "حركة", "ميزانية", "حساب")
        return known.none { it.isNotEmpty() && (it == word || it.contains(word) || word.contains(it)) }
    }

    /** The answer, or null when this is not a question the ledger can answer. */
    fun read(question: String, data: LedgerData, today: LocalDate): Fact? {
        val kind = when {
            EARN.any { question.contains(it) } -> TxKind.INCOME
            SPEND.any { question.contains(it) } -> TxKind.EXPENSE
            else -> return null
        }
        val (from, to, label) = period(question, today) ?: return null
        if (topicUnknown(question, data)) return null
        val cat = category(question, data) ?: return null
        val rows = data.txs.filter { t ->
            t.kind == kind && t.d >= from.toString() && t.d <= to.toString() &&
                (cat.isEmpty() || t.cat == cat || t.cat.startsWith(cat + "."))
        }
        if (rows.isEmpty()) return Fact(kind, 0L, Cur.USD, 0, cat, from, to, label)
        // One currency: the one the most of these movements are in, so a stray lira row cannot distort a dollar month.
        val cur = rows.groupingBy { it.c }.eachCount().maxByOrNull { it.value }!!.key
        val same = rows.filter { it.c == cur }
        return Fact(kind, same.sumOf { it.a }, cur, same.size, cat, from, to, label)
    }

    /** The movements an answer counted, newest first, for the list under it. */
    fun movements(question: String, data: LedgerData, today: LocalDate): List<Tx> {
        val f = read(question, data, today) ?: return emptyList()
        return data.txs.filter { t ->
            t.kind == f.kind && t.c == f.cur && t.d >= f.from.toString() && t.d <= f.to.toString() &&
                (f.cat.isEmpty() || t.cat == f.cat || t.cat.startsWith(f.cat + "."))
        }.sortedByDescending { it.d }
    }
}
