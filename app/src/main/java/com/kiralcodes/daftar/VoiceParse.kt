package com.kiralcodes.daftar

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

/**
 * 1.26.0: what the app understood from one spoken sentence.
 *
 * [text] is the sentence as the phone's recogniser wrote it, kept so the card can show the user what it heard.
 * [amount] is in minor units (cents for the dollar, lira for the lira), the same as every other amount in the app.
 * [heardAmount] and [heardCurrency] say whether the sentence actually carried them, so the card knows what it guessed.
 */
data class VoiceDraft(
    val text: String,
    val amount: Long,
    val cur: Cur,
    val kind: TxKind,
    val cat: String,
    val date: LocalDate,
    val note: String = "",
    val heardAmount: Boolean = false,
    val heardCurrency: Boolean = false,
    val heardKind: Boolean = false,
    val heardDate: Boolean = false,
    /** 1.29.0: a transfer carries two accounts instead of a category. Empty on an expense or an income. */
    val fromAcc: String = "",
    val toAcc: String = "",
    /** 1.30.0: how sure the model was of this movement, kept so the save gate can decide whether to just save it. */
    val confidence: Double = 1.0,
    /**
     * 1.30.6: read on the phone from the words themselves. The figure-versus-words check exists to catch a model that
     * wrote the wrong number; on this path the number came from those words, and the check would only ever disagree with
     * its own reading («تلاتين ألف» is 30,000, not 30).
     */
    val local: Boolean = false,
) {
    /** True when the sentence carried a usable amount, which is the only thing the card cannot fill in for the user. */
    val ready: Boolean get() = heardAmount && amount > 0L

    /** A movement between two of the user's own accounts: no category, a source and a destination. */
    val isTransfer: Boolean get() = kind == TxKind.TRANSFER
}

/**
 * 1.26.0: the local reading of a spoken movement. No network, no model: the phone's own recogniser turns the speech into
 * words, and this object turns the words into an amount, a currency, a category and a date.
 *
 * The sentence is dialect, so the words it looks for are the words people actually say: «صرفت عشرين دولار عالبنزين»,
 * «دفعت ألف ليرة عالمواصلات», «قبضت خمسمية دولار راتب». Anything it does not recognise is left in [VoiceDraft.note]
 * instead of being thrown away, and everything it fills in stays editable on the card.
 */
object Voice {

    /** The filler words that carry no meaning of their own, dropped from the note. */
    private val filler = setOf(
        "على", "عال", "علي", "عن", "من", "في", "ب", "ال", "و", "يا", "هلق", "هلا", "كمان", "بس", "عشان", "ل", "ع",
    )

    private val incomeWords = setOf(
        "قبضت", "قبض", "استلمت", "استلم", "دخل", "راتب", "ربحت", "ربح", "كسبت", "وارد", "ايداع", "اودعت", "حولوا",
        "بعت", "بيعه", "استرجعت", "رجعتلي", "عايدني", "عطوني", "عطاني",
    )

    private val expenseWords = setOf(
        "صرفت", "صرف", "دفعت", "دفع", "اشتريت", "شريت", "شراء", "خصمت", "طلع", "طلعت", "خسرت", "حولت",
    )

    private val todayWords = setOf("اليوم", "هلق", "هلا", "حالا")
    private val yesterdayWords = setOf("امبارح", "مبارح", "امس", "البارحه")
    private val beforeYesterdayWords = setOf("قبل", "اول")

    private val usdWords = setOf("دولار", "دولارات", "دولارين", "دولارا", "اميركي", "اميركيه", "اميركا", "usd", "dollar", "dollars")
    private val lbpWords = setOf("ليره", "ليرات", "ليرتين", "لبناني", "لبنانيه", "لبنان", "lbp", "lira", "liras")

    private val units = mapOf(
        "واحد" to 1, "واحده" to 1, "اثنين" to 2, "اثنان" to 2, "اثنتين" to 2, "تنين" to 2, "ثلاث" to 3, "ثلاثه" to 3,
        "اربع" to 4, "اربعه" to 4, "خمس" to 5, "خمسه" to 5, "ست" to 6, "سته" to 6, "سبع" to 7, "سبعه" to 7,
        "ثمان" to 8, "ثمانيه" to 8, "تمن" to 8, "تمنيه" to 8, "تسع" to 9, "تسعه" to 9, "عشر" to 10, "عشره" to 10,
    )
    private val teens = mapOf(
        "احدعشر" to 11, "اثناعشر" to 12, "ثلاثعشر" to 13, "اربعتعشر" to 14, "خمستعشر" to 15,
        "ستعشر" to 16, "سبعتعشر" to 17, "ثمانتعشر" to 18, "تسعتعشر" to 19,
    )
    private val tens = mapOf(
        "عشرين" to 20, "ثلاثين" to 30, "تلاتين" to 30, "اربعين" to 40, "خمسين" to 50,
        "ستين" to 60, "سبعين" to 70, "تمانين" to 80, "ثمانين" to 80, "تسعين" to 90,
    )
    private val hundreds = mapOf(
        "ميه" to 100, "مئه" to 100, "مائه" to 100, "ميتين" to 200, "مئتين" to 200,
        "ثلاثميه" to 300, "ثلاثمئه" to 300, "ربعميه" to 400, "اربعميه" to 400, "خمسميه" to 500,
        "ستميه" to 600, "سبعميه" to 700, "ثمانميه" to 800, "تمانميه" to 800, "تسعميه" to 900,
    )
    private val thousands = mapOf(
        "الف" to 1000, "الاف" to 1000, "الفين" to 2000, "الفي" to 2000, "k" to 1000,
    )

    /**
     * The words people use for a category that are not the category's own name. Longest first, so «بنزينه» wins over
     * «بنزين». A word here matches anywhere inside a spoken word, so «عالبنزين» and «للبنزين» both count.
     */
    private val spoken = listOf(
        "سوبرماركت" to "food.grocery", "بقاله" to "food.grocery", "بقالة" to "food.grocery", "خضره" to "food.grocery",
        "مطعم" to "food.restaurant", "مطاعم" to "food.restaurant", "اكل" to "food.restaurant", "غدا" to "food.restaurant",
        "عشا" to "food.restaurant", "فطور" to "food.restaurant", "سناك" to "food.restaurant", "وجبه" to "food.restaurant",
        "قهوه" to "food.cafe", "كافيه" to "food.cafe", "ستاربكس" to "food.cafe", "كوفي" to "food.cafe",
        "توصيل" to "food.delivery", "دليفري" to "food.delivery", "طلبات" to "food.delivery",
        "بنزينه" to "car.fuel", "بنزين" to "car.fuel", "بترول" to "car.fuel", "مازوت" to "car.fuel", "وقود" to "car.fuel",
        "تاكسي" to "transport.taxi", "اوبر" to "transport.taxi", "باص" to "transport.bus", "سرفيس" to "transport.bus",
        "مواصلات" to "transport", "نقليه" to "transport", "بنشري" to "car.service", "صيانه" to "car.service",
        "موقف" to "car.parking", "غسيل" to "car.wash", "مخالفه" to "car.fines",
        "كهربا" to "home.electricity", "كهرباء" to "home.electricity", "مولده" to "home.generator", "اشتراك مولده" to "home.generator",
        "ماي" to "home.water", "مياه" to "home.water", "غاز" to "home.gas", "ايجار" to "home.rent",
        "تنظيف" to "home.cleaning", "فرش" to "home.furniture", "اثاث" to "home.furniture",
        "موبايل" to "net.mobile", "رصيد" to "net.mobile", "انترنت" to "net.internet", "نت" to "net.internet", "واي فاي" to "net.internet",
        "اشتراك" to "net.software", "نتفليكس" to "fun.streaming", "سبوتيفاي" to "fun.streaming", "سينما" to "fun.movies",
        "لعبه" to "fun.games", "بلايستيشن" to "fun.games", "نادي" to "fun.sport", "جيم" to "fun.sport",
        "دوا" to "health.pharmacy", "دواء" to "health.pharmacy", "صيدليه" to "health.pharmacy", "دكتور" to "health.doctor",
        "طبيب" to "health.doctor", "مستشفى" to "health.doctor", "اسنان" to "health.dental", "تحاليل" to "health.lab",
        "مدرسه" to "edu.tuition", "جامعه" to "edu.tuition", "قسط" to "edu.tuition", "دوره" to "edu.courses", "كتاب" to "edu.books",
        "اواعي" to "shop.clothes", "ملابس" to "shop.clothes", "جزمه" to "shop.shoes", "موبايل جديد" to "shop.electronics",
        "هديه" to "shop.gifts", "العاب" to "shop.kids", "فواتير" to "bills", "ضريبه" to "bills.tax",
        "عموله" to "fees.bank", "بنك" to "fees.bank", "ذهب" to "invest.gold", "اسهم" to "invest.stocks",
        "راتب" to "salary", "معاش" to "salary", "شغل" to "freelance", "فريلانس" to "freelance",
    )

    /**
     * Reads one sentence. [cats] are the user's own categories, [txs] their movements (so a word they used before keeps
     * the category they gave it), [today] the day the sheet opened, and [fallbackCur] the currency to show when the
     * sentence named none (the last one they saved with).
     */
    fun parse(
        text: String,
        cats: List<Category> = emptyList(),
        txs: List<Tx> = emptyList(),
        today: LocalDate = LocalDate.now(),
        fallbackCur: Cur = Cur.USD,
    ): VoiceDraft {
        // Each word twice: the spoken form for the readers below, the original spelling for the note the card shows.
        val ws = words(text)
        val said = ws.map { it.first }
        val used = BooleanArray(ws.size)

        // ---- the amount ----
        var amount: BigDecimal? = digits(text)
        var heardAmount = amount != null
        if (amount == null) {
            val (v, idx) = numberWords(said)
            if (v != null) { amount = BigDecimal(v); heardAmount = true; idx.forEach { used[it] = true } }
        } else {
            ws.forEachIndexed { i, w -> if (w.second.any { it.isDigit() }) used[i] = true }
        }

        // ---- the currency ----
        var cur = fallbackCur
        var heardCur = false
        said.forEachIndexed { i, w ->
            if (!heardCur && w in usdWords) { cur = Cur.USD; heardCur = true; used[i] = true }
            if (!heardCur && w in lbpWords) { cur = Cur.LBP; heardCur = true; used[i] = true }
        }
        if (!heardCur && text.contains("$")) { cur = Cur.USD; heardCur = true }
        if (!heardCur && (text.contains("ل.ل") || text.contains("ل ل"))) { cur = Cur.LBP; heardCur = true }

        // ---- income or expense ----
        var kind = TxKind.EXPENSE
        var heardKind = false
        said.forEachIndexed { i, w ->
            if (w in incomeWords) { kind = TxKind.INCOME; heardKind = true; used[i] = true }
            if (w in expenseWords) { if (!heardKind) kind = TxKind.EXPENSE; heardKind = true; used[i] = true }
        }

        // ---- the day ----
        var date = today
        var heardDate = false
        said.forEachIndexed { i, w ->
            if (w in yesterdayWords) { date = today.minusDays(1); heardDate = true; used[i] = true }
            else if (w in todayWords) { date = today; heardDate = true; used[i] = true }
        }
        if (said.any { it == "قبل" } && said.any { it in yesterdayWords }) { date = today.minusDays(2); heardDate = true }

        // ---- the category ----
        var cat = categoryOf(said, used, kind, cats)
        if (cat.isEmpty()) {
            val rest = said.filterIndexed { i, _ -> !used[i] }.joinToString(" ")
            cat = Finance.suggestCat(txs, kind, rest, cats) ?: ""
        }

        // ---- what is left is the note, in the spelling the user's own words had ----
        val note = ws.filterIndexed { i, w -> !used[i] && w.first !in filler && w.second.length > 1 }
            .joinToString(" ") { it.second }.trim().take(60)

        val minor = amount?.let { toMinor(it, cur) } ?: 0L
        return VoiceDraft(
            text = text.trim(), amount = minor, cur = cur, kind = kind, cat = cat, date = date, note = note,
            heardAmount = heardAmount, heardCurrency = heardCur, heardKind = heardKind, heardDate = heardDate,
        )
    }

    /** Dollars keep cents, lira are whole, exactly as the keypad and the full form do it. */
    fun toMinor(amount: BigDecimal, cur: Cur): Long =
        if (cur == Cur.USD) amount.multiply(BigDecimal(100)).setScale(0, RoundingMode.HALF_UP).toLong()
        else amount.setScale(0, RoundingMode.HALF_UP).toLong()

    /** «20» / «٢٠» / «20.5» / «1,200» — the first number in the sentence. */
    private fun digits(text: String): BigDecimal? {
        val ascii = StringBuilder()
        for (ch in text) {
            when (ch) {
                in '\u0660'..'\u0669' -> ascii.append('0' + (ch - '\u0660'))
                in '\u06F0'..'\u06F9' -> ascii.append('0' + (ch - '\u06F0'))
                // A thousands separator disappears, so «1,200» is one number; the Arabic comma separates words.
                ',', '\u066C' -> {}
                '\u060C' -> ascii.append(' ')
                else -> ascii.append(ch)
            }
        }
        val m = Regex("""\d+(?:\.\d+)?""").find(ascii) ?: return null
        return m.value.toBigDecimalOrNull()
    }

    /** The Arabic number words in the sentence, and which words they used. */
    private fun numberWords(words: List<String>): Pair<Long?, List<Int>> {
        var total = 0L
        var current = 0L
        val hit = ArrayList<Int>()
        var found = false
        words.forEachIndexed { i, raw ->
            val w = raw
            // 1.30.5: people say «بمية دولار» and «لألف ليرة», so a number word wearing a ب or a ل still counts.
            val bare = if (w.length > 2 && (w.startsWith("ب") || w.startsWith("ل"))) w.drop(1) else w
            val value = units[w] ?: teens[w] ?: tens[w] ?: hundreds[w]
                ?: units[bare] ?: teens[bare] ?: tens[bare] ?: hundreds[bare]
            val thousand = thousands[w] ?: thousands[bare]
            when {
                thousand != null -> {
                    val group = if (current == 0L) 1L else current
                    total += group * thousand
                    current = 0L
                    found = true; hit.add(i)
                }
                value != null -> {
                    current += value
                    found = true; hit.add(i)
                }
            }
        }
        val sum = total + current
        return if (found && sum > 0) sum to hit else null to emptyList()
    }

    /**
     * The category the sentence is about: the longest name that appears in it, and on a tie the more specific one, so
     * «بنزين» (a sub-category) beats «سيارة» (the group it sits in) even though the user said «عالبنزين للسيارة».
     */
    private fun categoryOf(words: List<String>, used: BooleanArray, kind: TxKind, cats: List<Category>): String {
        val sentence = words.joinToString(" ")
        val names = ArrayList<Triple<String, String, Boolean>>() // spoken form, category, whether it is the specific one
        Cats.tree(kind, cats).forEach { t ->
            if (!t.top.hide) names.add(Triple(norm(t.top.name), t.top.id, false))
            t.subs.forEach { s -> if (!s.hide) names.add(Triple(norm(s.name), s.id, true)) }
        }
        spoken.forEach { (w, id) ->
            if (id.isNotEmpty()) names.add(Triple(norm(w), id, id.contains(".") || !Cats.isBuiltin(id)))
        }
        var best = ""
        var bestWord = ""
        var bestSub = false
        for ((word, id, sub) in names) {
            if (word.length < 3 || !sentence.contains(word)) continue
            if (word.length > bestWord.length || (word.length == bestWord.length && sub && !bestSub)) {
                best = id
                bestWord = word
                bestSub = sub
            }
        }
        if (best.isEmpty()) return ""
        // The words the name came from are used up: they must not turn up again in the note.
        val parts = bestWord.split(" ").filter { it.length >= 3 }
        words.forEachIndexed { i, w ->
            val n = norm(w)
            if (n.length >= 3 && parts.any { n.contains(it) || it.contains(n) }) used[i] = true
        }
        return best
    }

    /**
     * The words of a sentence, each one twice: the spoken form (no diacritics, alef/ya/ta-marbuta folded, the «و» of
     * «وعشرين» split off so it counts on its own) and the original spelling. The note keeps the second, the readers use
     * the first.
     */
    fun words(text: String): List<Pair<String, String>> {
        val out = ArrayList<Pair<String, String>>()
        val raw = StringBuilder()
        fun flush() {
            val w = raw.toString()
            raw.setLength(0)
            if (w.isEmpty()) return
            val n = fold(w)
            if (n.isEmpty()) return
            if (n.length > 3 && n.startsWith("و") && isNumber(n.drop(1))) {
                out.add("و" to "و")
                out.add(n.drop(1) to w.drop(1))
            } else {
                out.add(n to w)
            }
        }
        for (ch in text) if (isBreak(ch)) flush() else raw.append(ch)
        flush()
        return out
    }

    /** Just the spoken forms, for comparing category names with what was said. */
    fun tokens(text: String): List<String> = words(text).map { it.first }

    /** 1.30.5: whether one folded word is a number word, so the splitter can tell «مية وخمسين» from two movements. */
    fun isNumberWord(w: String): Boolean = isNumber(w)

    private fun isNumber(w: String): Boolean =
        units.containsKey(w) || teens.containsKey(w) || tens.containsKey(w) || hundreds.containsKey(w) || thousands.containsKey(w)

    private fun isBreak(ch: Char): Boolean = when (ch) {
        ' ', '\n', '\t', '\u00A0' -> true
        '\u060C', '\u061F', '!', '?', '.', ',', ':', ';', '"', '\'', '(', ')', '[', ']', '-', '_', '/', '\\' -> true
        else -> false
    }

    /** One word with its diacritics and its letter variants folded away. */
    private fun fold(word: String): String {
        val sb = StringBuilder()
        for (ch in word) {
            when (ch) {
                in '\u064B'..'\u0652', '\u0640', '\u0670', '\u0653', '\u0654', '\u0655' -> {}
                '\u0623', '\u0625', '\u0622', '\u0671' -> sb.append('ا')
                '\u0649' -> sb.append('ي')
                '\u0629' -> sb.append('ه')
                '\u0624' -> sb.append('و')
                '\u0626' -> sb.append('ي')
                else -> sb.append(ch)
            }
        }
        return sb.toString().lowercase()
    }

    /** One name folded the way the sentence is folded, so the two can be compared. */
    fun norm(text: String): String = tokens(text).joinToString(" ")
}
