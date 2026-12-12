package com.kiralcodes.daftar

import java.time.LocalDate

/**
 * 1.30.0: whether a clear sentence may be written straight away.
 *
 * Kira does not want to tap for the ordinary case: «صرفت 50 دولار عالمطعم» should just happen. That is only safe while
 * the reading is unambiguous, so this gate is the whole of the rule, in one place and testable without a screen:
 *
 *  - an amount above zero, and a confidence of at least [MIN_CONFIDENCE] (higher than the 0.5 the card shows, because
 *    nothing here gets a second look);
 *  - the figure agrees with the words («ألف» never becomes 20);
 *  - a category that resolves for an expense or an income, and both accounts for a transfer;
 *  - an account that exists, and that would not go under zero.
 *
 * Every refusal names the reason in Arabic, and the reason is what the chat shows when it asks instead of saving.
 */
internal object SaveGate {
    /** Higher than the card's display floor: a silent save has no reader. */
    const val MIN_CONFIDENCE = 0.8

    /** How long «تراجع» stays real. Kira asked for fifteen seconds. */
    const val UNDO_MS = 15_000L

    sealed interface Verdict {
        data object Save : Verdict
        data class Ask(val reason: String) : Verdict
    }

    /** The reason lines, one per way a reading can be too weak to save on its own. */
    const val NO_AMOUNT = "ما في مبلغ واضح بهاد الكلام."
    const val NOT_SURE = "مو متأكد من الرقم."
    const val FIGURE_MISMATCH = "الرقم ما يطابق كلامك."
    const val NO_CATEGORY = "الفئة مش واضحة."
    const val NO_ACCOUNT = "ما في حساب ينحفظ فيه."
    const val BAD_TRANSFER = "التحويل ناقص حساب."
    const val OVERDRAFT = "الرصيد ما بيكفي."

    /**
     * 1.30.1: the account a sentence does not name is not a question. It resolves to the same default the card uses,
     * the last account used or else the first one, so «صرفت اليوم خمسين دولار على مطعم» saves itself instead of asking
     * about an account the app already knows the answer to.
     */
    fun defaultAccount(data: LedgerData): String =
        data.txs.lastOrNull()?.acc?.takeIf { id -> data.accounts.any { it.id == id } }
            ?: data.accounts.firstOrNull()?.id ?: ""

    /** The rows with their accounts filled in from that default; transfers keep their own two ends. */
    fun withDefaults(rows: List<VoiceDraft>, data: LedgerData): List<VoiceDraft> {
        val fallback = defaultAccount(data)
        return rows.map { r ->
            if (r.isTransfer) r else {
                val ok = data.accounts.any { it.id == r.fromAcc }
                if (ok) r else r.copy(fromAcc = fallback)
            }
        }
    }

    /** Whether the whole turn can be written at once, or the reason it has to ask first. */
    fun verdict(rows0: List<VoiceDraft>, data: LedgerData): Verdict {
        if (data.accounts.isEmpty()) return Verdict.Ask(NO_ACCOUNT)
        val rows = withDefaults(rows0, data)
        if (rows.isEmpty()) return Verdict.Ask(NO_AMOUNT)
        rows.forEach { row ->
            if (row.amount <= 0L) return Verdict.Ask(NO_AMOUNT)
            if (row.confidence < MIN_CONFIDENCE) return Verdict.Ask(NOT_SURE)
            if (!row.isTransfer && !row.local && AssistantAi.amountLooksWrong(row.text, row.amount, row.cur)) {
                return Verdict.Ask(FIGURE_MISMATCH)
            }
            if (row.isTransfer) {
                val known = { id: String -> data.accounts.any { it.id == id } }
                if (!known(row.fromAcc) || !known(row.toAcc) || row.fromAcc == row.toAcc) return Verdict.Ask(BAD_TRANSFER)
            } else {
                if (row.cat.isBlank()) return Verdict.Ask(NO_CATEGORY)
            }
        }
        val after = rows.fold(data) { acc, row -> acc.copy(txs = acc.txs + MovementRows.txs(listOf(row), { "gate" }, "00:00")) }
        val under = rows.any { row ->
            Finance.balance(after, if (row.isTransfer) row.fromAcc else row.fromAcc, row.cur) < 0L
        }
        if (under) return Verdict.Ask(OVERDRAFT)
        return Verdict.Save
    }
}

/** 1.30.0: the undo. It removes exactly what the turn wrote, and nothing else. */
internal object Undo {
    fun remove(data: LedgerData, ids: Set<String>): LedgerData = data.copy(txs = data.txs.filterNot { it.id in ids })
}
