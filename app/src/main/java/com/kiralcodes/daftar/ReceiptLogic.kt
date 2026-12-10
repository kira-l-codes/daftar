package com.kiralcodes.daftar

/**
 * 1.25.0: a receipt (إيصال) is a photo or a screenshot kept with a movement: the proof of what was paid.
 *
 * The photos live in the app's own private folder, never in the phone's gallery, so nothing else can read them and
 * they leave the phone only through the backup the user makes. The saved ledger keeps their file names only.
 * This object is the part that needs no Android and no files: the names, the counts and what the screens say.
 */
object ReceiptLogic {
    /** A movement may carry this many photos: one receipt, plus a second page or a transfer screenshot. */
    const val MAX_PICS = 3

    /** The file names the app makes: "p" and letters or digits, then ".jpg". Anything else in a file is dropped. */
    private val nameRe = Regex("^p[0-9a-z]{1,24}\\.jpg$")

    fun validName(n: String?): Boolean = n != null && nameRe.matches(n)

    /** The name for a new photo: unique because the time is in it. */
    fun newName(seed: Long, salt: Int): String = "p" + seed.toString(36) + salt.toString(36) + ".jpg"

    /** Keeps the names that are real and not repeated, newest last, at most [MAX_PICS]. */
    fun clean(names: List<String>): List<String> {
        val out = ArrayList<String>()
        names.forEach { n -> if (validName(n) && n !in out && out.size < MAX_PICS) out.add(n) }
        return out
    }

    /** How many movements carry at least one photo. */
    fun withPhoto(data: LedgerData): Int = data.txs.count { it.pics.isNotEmpty() }

    /** How many movements have no photo yet, in the order the list shows them (newest first). */
    fun withoutPhoto(data: LedgerData): List<Tx> = data.txs.filter { it.pics.isEmpty() }.sortedWith(compareByDescending<Tx> { it.d }.thenByDescending { it.tm })

    /** Every movement that carries a photo, newest first. */
    fun receipts(data: LedgerData): List<Tx> = data.txs.filter { it.pics.isNotEmpty() }.sortedWith(compareByDescending<Tx> { it.d }.thenByDescending { it.tm })

    /** The movements with a photo, one month only ("2026-12"), newest first. */
    fun receiptsIn(data: LedgerData, monthKey: String): List<Tx> = receipts(data).filter { it.d.startsWith(monthKey) }

    /** Every file name any movement still points at: what the folder must keep. */
    fun referenced(data: LedgerData): Set<String> = data.txs.flatMap { it.pics }.toSet()

    /** The files in [onDisk] that no movement points at any more, so they can be removed. */
    fun orphans(data: LedgerData, onDisk: Collection<String>): List<String> = onDisk.filter { it !in referenced(data) }

    /** The line under the photos, the same words wherever the app shows where they live. */
    const val WHERE =
        "الصور تُحفظ على جهازك وتُنسخ مع النسخة الاحتياطية على Drive. ملف التصدير لا يشملها."

    /** The shorter line at the bottom of the full-screen photo. */
    const val WHERE_SHORT =
        "محفوظة على هذا الجهاز · النسخة الاحتياطية على Drive تشملها · ملف التصدير لا يشملها"

    /** What the movement's own card says: "وقود · −$45 · 09/12/2026". */
    fun card(data: LedgerData, t: Tx, today: java.time.LocalDate): String {
        val sign = if (t.kind == TxKind.INCOME) "+" else "−"
        return Finance.titleOf(t, data) + " · " + sign + UiText.amount(t.a, t.c) + " · " + Finance.dayText(t.d, today)
    }
}
