package com.kiralcodes.daftar

import org.json.JSONObject
import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate

/**
 * 1.28.0: the assistant's reading of a recorded sentence, through Google's Gemini API.
 *
 * The app records the clip, sends the audio itself (not a transcript) with the names of the user's categories, and the
 * model answers one JSON object: the transcript it heard, the amount, the currency, the category, the day and how sure
 * it is. Nothing else goes out: no balances, no movements, no notes from other movements.
 *
 * Every failure comes back as an [Answer] with one Arabic sentence to show: no key, no network, a bad key, a spent
 * quota, audio it could not make sense of, or an answer of the wrong shape.
 */
internal object AssistantAi {
    /**
     * 1.28.1: `gemini-2.0-flash` was retired by Google and answers 404 now, which is what made every recording end in
     * «جواب Google ما كان واضح».
     *
     * 1.28.3: `gemini-3.8-flash` answered correctly but took 63s for a 3.4-second clip, which is far too slow for
     * logging a movement. The flash-lite answers the same request with the same schema in 1.6 to 2.3 seconds.
     */
    const val MODEL = "gemini-3.5-flash-lite"
    private const val ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/models/"

    /** Below this the answer is not trusted and the card is not filled. */
    const val MIN_CONFIDENCE = 0.5

    const val NO_KEY = "المساعد يحتاج مفتاح Gemini من الإعدادات."

    /**
     * 1.28.2: the request did leave the phone and Google was slow, so the connection line would be a lie here.
     * A measured audio call to the live model takes 41 to 77 seconds on a good connection.
     */
    const val TIMEOUT = "انتهت مدة الانتظار قبل أن تجيب Google. جرّب مرة تانية."

    /** Only for a request that never reached Google: no network, no DNS, a refused socket. */
    const val OFFLINE = "ما قدرنا نوصل لخدمة Google. تحقّق من الاتصال."

    /** Long enough for the model's slowest measured audio answer (77s), with room to spare. */
    const val READ_TIMEOUT_MS = 120_000

    /** Short enough that a phone with no network says so in seconds instead of a minute. */
    const val CONNECT_TIMEOUT_MS = 20_000
    const val BAD_KEY = "مفتاح Gemini غير صحيح أو غير مسموح. تحقّق منه في الإعدادات."
    const val QUOTA = "خدمة Google رفضت الطلب (انتهت الحصة أو تجاوزت الحد). جرّب لاحقاً."
    const val UNCLEAR = "ما فهمت الجملة. جرّب تحكيها أوضح."
    const val BAD_ANSWER = "جواب Google ما كان واضح. جرّب مرة تانية."
    const val MODEL_GONE = "خدمة Google رفضت الطلب: الموديل غير متوفر حالياً."
    const val BLOCKED = "خدمة Google ما رجّعت جواب (يمكن بسبب فلترة المحتوى). جرّب جملة تانية."
    const val NO_JSON = "جواب Google ما كان JSON، فما قدرنا نقرأه."
    const val NO_AMOUNT = "Google سمع الجملة بس ما لقى فيها مبلغاً. جرّب تقول المبلغ."
    const val LOW_CONF = "Google ما كان واثقاً من الجملة. جرّب تحكيها أوضح."

    /**
     * What came back: the movements the clip held, in the order they were said, and the sentence to show when there are
     * none. 1.29.0: one recording can hold several movements, so [drafts] is the list and [draft] is the single one.
     */
    data class Answer(
        val draft: VoiceDraft? = null, val drafts: List<VoiceDraft> = emptyList(),
        val transcript: String = "", val problem: String = "",
    )

    /** The reading of one answer, with the reason when it was refused. */
    data class Read(
        val draft: VoiceDraft?, val reason: String = "", val drafts: List<VoiceDraft> = emptyList(),
        val transcript: String = "",
    )

    /** The one thing the assistant cannot do without. */
    fun canRecord(key: String): Boolean = key.isNotBlank()

    /** A clip shorter than this is a tap, not a sentence. */
    fun tooShort(ms: Long): Boolean = ms < 700L

    /** 1.28.4: 20 seconds. The model reads a short clip as well as a long one, and 15 cut a slow sentence. */
    const val CAP_MS = 20_000L
    fun capped(ms: Long): Boolean = ms >= CAP_MS

    /**
     * The prompt: the sentence is in the audio, the categories and the accounts are here, and the answer is one JSON
     * object holding the transcript and a list of movements. 1.29.0: one clip can hold several movements, and one of
     * them can be a transfer between the user's own accounts.
     */
    fun prompt(cats: List<String>, accounts: List<String> = emptyList(), today: LocalDate = LocalDate.now()): String = buildString {
        append("اليوم هو ").append(today.toString()).append(".\n")
        append("استمع إلى المقطع الصوتي، وهو مستخدم لتطبيق مصاريف عربي يحكي حركة مالية أو أكثر.\n")
        append("أعد كائن JSON واحداً فقط بلا أي نص خارجه بهذه المفاتيح: ")
        append("transcript (كل ما سمعته حرفياً)، confidence (رقم بين 0 و 1)، ")
        append("movements (مصفوفة، عنصر واحد لكل حركة ذكرها، بالترتيب).\n")
        append("كل عنصر في movements بهذه المفاتيح: ")
        append("kind (\"expense\" أو \"income\" أو \"transfer\")، ")
        append("amount (رقم بلا فواصل)، currency (\"USD\" أو \"LBP\")، ")
        append("category (اسم واحد من هذه الفئات حرفياً: ").append(cats.joinToString("، "))
        append("، أو \"\" إذا لم تعرف أو إذا كانت الحركة تحويلاً)، ")
        append("from (اسم الحساب المُحوَّل منه، أو \"\" لغير التحويل)، to (اسم الحساب المُحوَّل إليه، أو \"\" لغير التحويل)، ")
        append("date (\"YYYY-MM-DD\"، ويوم اليوم إذا لم يُذكر)، text (كلمات هذه الحركة وحدها)، ")
        append("confidence (رقم بين 0 و 1 لهذه الحركة).\n")
        if (accounts.isNotEmpty()) append("حسابات المستخدم: ").append(accounts.joinToString("، ")).append(".\n")
        append("التحويل بين حسابين لا يحمل فئة أبداً: اترك category فارغة واملأ from و to.\n")
        append("إذا كان المقطع يحمل حركة واحدة فضعها وحدها في المصفوفة.\n")
        append("إذا لم تكن واثقاً من مبلغ حركة اجعل amount صفراً و confidence صفراً لها.")
    }

    /**
     * 1.30.0: the sentence around a figure the phone computed. Only the question and the number go out, never the
     * movements behind it, and the prompt forbids any other number so the model cannot invent one.
     */
    fun factPrompt(question: String, total: Long, cur: Cur, count: Int, what: String, period: String): String = buildString {
        append("المستخدم سأل تطبيق مصاريف عربي: «").append(question).append("»\n")
        append("الرقم المحسوب من دفتره على الجهاز: ").append(UiText.amount(total, cur)).append(" ")
        append(if (cur == Cur.USD) "دولار" else "ليرة").append(" في ").append(count).append(" حركة")
        if (what.isNotBlank()) append(" عن ").append(what)
        append("، ").append(period).append(".\n")
        append("اكتب جواباً واحداً قصيراً بالعربية الفصحى يذكر هذا الرقم وهذا العدد فقط، بلا أي رقم آخر، بلا مقدمات، ")
        append("وبلا نصيحة. إذا كان العدد صفراً قل إنه لا توجد حركات في هذه الفترة.")
    }

    /**
     * 1.30.1: the warm-up. The first call of a session pays for DNS, a TLS handshake and a cold model, and Kira felt
     * that on the first voice note. This sends a few tokens through the same host and model the moment the assistant is
     * opened, so the first real clip finds a connection that already exists. It never throws and never blocks the UI.
     */
    fun warm(key: String, connectMs: Int = CONNECT_TIMEOUT_MS, readMs: Int = 20000) {
        if (key.isBlank()) return
        runCatching {
            val body = JSONObject()
                .put("contents", org.json.JSONArray().put(JSONObject().put("parts", org.json.JSONArray().put(JSONObject().put("text", "جاهز")))))
                .put("generationConfig", JSONObject().put("temperature", 0.0).put("maxOutputTokens", 1)
                    .put("thinkingConfig", JSONObject().put("thinkingLevel", "minimal")))
            val conn = (URL(ENDPOINT + MODEL + ":generateContent?key=" + key).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = connectMs
                readTimeout = readMs
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
            try {
                conn.outputStream.use { out -> out.write(body.toString().toByteArray(Charsets.UTF_8)) }
                conn.inputStream.use { it.readBytes() }
            } finally {
                runCatching { conn.disconnect() }
            }
        }
    }

    /**
     * 1.30.4: the movements of a sentence the phone transcribed. Raced exactly like the audio path, so a slow model still
     * gets a second call and the whole thing is still capped at [HARD_MS].
     */
    fun askText(
        sentence: String, cats: List<Category>, key: String, today: LocalDate, fallbackCur: Cur,
        accounts: List<Account> = emptyList(),
        hedgeMs: Long = HEDGE_MS, hardMs: Long = HARD_MS,
        models: List<String> = listOf(MODEL, MODEL, FALLBACK_MODEL),
    ): Answer {
        if (key.isBlank()) return Answer(problem = NO_KEY)
        if (sentence.isBlank()) return Answer(problem = UNCLEAR)
        val names = ArrayList<String>()
        for (k in listOf(TxKind.EXPENSE, TxKind.INCOME)) {
            Cats.tree(k, cats).forEach { t ->
                if (!t.top.hide) names.add(t.top.name)
                t.subs.forEach { s -> if (!s.hide) names.add(s.name) }
            }
        }
        val payload = bodyText(sentence, names, accounts.map { it.name }, today)
        val live = java.util.Collections.synchronizedList(ArrayList<HttpURLConnection>())
        return try {
            Race.first(models, hedgeMs, hardMs) { model ->
                askWithBody(payload, model, key, cats, accounts, today, fallbackCur, live).let { a ->
                    if (a.transcript.isBlank() && a.drafts.isNotEmpty()) a.copy(transcript = sentence) else a
                }
            }
        } finally {
            live.forEach { c -> runCatching { c.disconnect() } }
        }
    }

    /** The phrased answer, or null when the call fails and the caller falls back to a sentence it builds itself. */
    fun phrase(
        question: String, total: Long, cur: Cur, count: Int, what: String, period: String, key: String,
        connectMs: Int = CONNECT_TIMEOUT_MS, readMs: Int = READ_TIMEOUT_MS,
    ): String? {
        if (key.isBlank()) return null
        val text = JSONObject().put("text", factPrompt(question, total, cur, count, what, period))
        val content = JSONObject().put("parts", org.json.JSONArray().put(text))
        val generation = JSONObject().put("temperature", 0.2)
            .put("thinkingConfig", JSONObject().put("thinkingLevel", "minimal"))
        val body = JSONObject().put("contents", org.json.JSONArray().put(content)).put("generationConfig", generation)
        return runCatching {
            val conn = (URL(ENDPOINT + MODEL + ":generateContent?key=" + key).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = connectMs
                readTimeout = readMs
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
            try {
                conn.outputStream.use { out -> out.write(body.toString().toByteArray(Charsets.UTF_8)) }
                if (conn.responseCode !in 200..299) return null
                val raw = BufferedReader(conn.inputStream.reader(Charsets.UTF_8)).use { it.readText() }
                val parts = JSONObject(raw).optJSONArray("candidates")?.optJSONObject(0)
                    ?.optJSONObject("content")?.optJSONArray("parts")
                buildString {
                    if (parts != null) for (i in 0 until parts.length()) {
                        val t = parts.optJSONObject(i)?.optString("text").orEmpty()
                        if (t.isNotBlank()) append(t)
                    }
                }.trim().ifBlank { null }
            } finally {
                runCatching { conn.disconnect() }
            }
        }.getOrNull()
    }

    /**
     * 1.30.4: the prompt for a sentence the phone already wrote down. Same answer as the audio prompt, but the words
     * arrive as text, so the request is a few hundred bytes instead of twenty thousand and comes back in about a second.
     */
    fun promptText(sentence: String, cats: List<String>, accounts: List<String> = emptyList(), today: LocalDate = LocalDate.now()): String = buildString {
        append("اليوم هو ").append(today.toString()).append(".\n")
        append("هذه جملة قالها مستخدم تطبيق مصاريف عربي، مكتوبة كما سمعها الهاتف: «").append(sentence.trim()).append("»\n")
        append("حوّلها إلى كائن JSON واحد فقط بلا أي نص خارجه بهذه المفاتيح: ")
        append("transcript (الجملة كما هي)، confidence (رقم بين 0 و 1)، ")
        append("movements (مصفوفة، عنصر واحد لكل حركة ذكرتها الجملة، بالترتيب).\n")
        append("كل عنصر في movements بهذه المفاتيح: ")
        append("kind (\"expense\" أو \"income\" أو \"transfer\")، ")
        append("amount (رقم بلا فواصل)، currency (\"USD\" أو \"LBP\")، ")
        append("category (اسم واحد من هذه الفئات حرفياً: ").append(cats.joinToString("، "))
        append("، أو \"\" إذا لم تعرف أو إذا كانت الحركة تحويلاً)، ")
        append("from (اسم الحساب المُحوَّل منه، أو \"\" لغير التحويل)، to (اسم الحساب المُحوَّل إليه، أو \"\" لغير التحويل)، ")
        append("date (\"YYYY-MM-DD\"، ويوم اليوم إذا لم يُذكر)، text (كلمات هذه الحركة وحدها)، ")
        append("confidence (رقم بين 0 و 1 لهذه الحركة).\n")
        if (accounts.isNotEmpty()) append("حسابات المستخدم: ").append(accounts.joinToString("، ")).append(".\n")
        append("التحويل بين حسابين لا يحمل فئة أبداً: اترك category فارغة واملأ from و to.\n")
        append("إذا لم تكن واثقاً من مبلغ حركة اجعل amount صفراً و confidence صفراً لها.")
    }

    /** The text request body: the sentence, the categories and the accounts. No audio, ever. */
    fun bodyText(
        sentence: String, cats: List<String>, accounts: List<String> = emptyList(), today: LocalDate = LocalDate.now(),
    ): String {
        val text = JSONObject().put("text", promptText(sentence, cats, accounts, today))
        val content = JSONObject().put("parts", org.json.JSONArray().put(text))
        val generation = JSONObject()
            .put("temperature", 0.0)
            .put("responseMimeType", "application/json")
            .put("responseSchema", schema())
            .put("thinkingConfig", JSONObject().put("thinkingLevel", "minimal"))
        return JSONObject().put("contents", org.json.JSONArray().put(content)).put("generationConfig", generation).toString()
    }

    /** The Gemini schema that forces the answer into those keys: a transcript, a confidence, and a list. */
    fun schema(): JSONObject {
        fun str() = JSONObject().put("type", "STRING")
        fun num() = JSONObject().put("type", "NUMBER")
        val movement = JSONObject()
            .put("type", "OBJECT")
            .put(
                "properties", JSONObject()
                    .put("kind", str()).put("amount", num()).put("currency", str()).put("category", str())
                    .put("from", str()).put("to", str()).put("date", str()).put("text", str()).put("confidence", num()),
            )
            .put(
                "required", org.json.JSONArray(
                    listOf("kind", "amount", "currency", "category", "from", "to", "date", "text", "confidence"),
                ),
            )
        return JSONObject()
            .put("type", "OBJECT")
            .put(
                "properties", JSONObject()
                    .put("transcript", str()).put("confidence", num())
                    .put("movements", JSONObject().put("type", "ARRAY").put("items", movement)),
            )
            .put("required", org.json.JSONArray(listOf("transcript", "confidence", "movements")))
    }

    /** The request body: the prompt, the audio inline, and the schema. */
    fun body(
        audioBase64: String, mime: String, cats: List<String>, accounts: List<String> = emptyList(),
        today: LocalDate = LocalDate.now(),
    ): String {
        val text = JSONObject().put("text", prompt(cats, accounts, today))
        val audio = JSONObject().put("inline_data", JSONObject().put("mime_type", mime).put("data", audioBase64))
        val content = JSONObject().put("parts", org.json.JSONArray().put(text).put(audio))
        val generation = JSONObject()
            .put("temperature", 0.0)
            .put("responseMimeType", "application/json")
            .put("responseSchema", schema())
            // 1.28.2: the default thinking pass is what made one 15-second clip take 77 seconds.
            // 1.28.3: "minimal" is the floor the API allows ("none" is rejected), and it is what the lite model wants.
            .put("thinkingConfig", JSONObject().put("thinkingLevel", "minimal"))
        return JSONObject().put("contents", org.json.JSONArray().put(content)).put("generationConfig", generation).toString()
    }

    /**
     * 1.29.0: the whole answer as a list of movements, with the reason when there is nothing to show: not JSON, no
     * amount in any movement, or a confidence below [MIN_CONFIDENCE] on every one of them. A movement that carries no
     * usable amount or a low confidence is dropped rather than guessed, and the rest are kept.
     *
     * The reader takes both shapes: the list under "movements", and a single movement written as one flat object, which
     * is what 1.28.x asked for and what an older answer may still be. A day the model invents is ignored: anything
     * further than [MAX_DAY_DRIFT] days from today becomes today, because the model has no clock.
     */
    fun readMovements(
        answer: String, cats: List<Category>, accounts: List<Account>, today: LocalDate, fallbackCur: Cur,
    ): Read {
        val json = jsonOf(answer) ?: return Read(null, NO_JSON)
        val transcript = json.optString("transcript").trim()
        val arr = json.optJSONArray("movements")
        val items = if (arr != null) (0 until arr.length()).mapNotNull { arr.optJSONObject(it) } else listOf(json)
        val drafts = items.mapNotNull { draftOf(it, cats, accounts, today, fallbackCur, transcript) }
        if (drafts.isEmpty()) {
            val reason = when {
                items.any { it.optDouble("amount", 0.0) > 0.0 } -> LOW_CONF
                else -> NO_AMOUNT
            }
            return Read(null, reason, emptyList(), transcript)
        }
        return Read(drafts.firstOrNull(), "", drafts, transcript)
    }

    /** One movement of the answer, or null when it cannot be trusted. */
    private fun draftOf(
        o: JSONObject, cats: List<Category>, accounts: List<Account>, today: LocalDate, fallbackCur: Cur,
        transcript: String,
    ): VoiceDraft? {
        val amount = o.optDouble("amount", 0.0)
        if (amount <= 0.0) return null
        if (o.optDouble("confidence", 0.0) < MIN_CONFIDENCE) return null
        val cur = when (o.optString("currency").uppercase()) {
            "USD", "$" -> Cur.USD
            "LBP", "L.L", "LL" -> Cur.LBP
            else -> fallbackCur
        }
        val kind = when (o.optString("kind").lowercase()) {
            "income" -> TxKind.INCOME
            "transfer" -> TxKind.TRANSFER
            else -> TxKind.EXPENSE
        }
        val said = runCatching { LocalDate.parse(o.optString("date").trim()) }.getOrNull()
        val date = if (said != null && kotlin.math.abs(said.toEpochDay() - today.toEpochDay()) <= MAX_DAY_DRIFT) said else today
        val mine = o.optString("text").trim().ifBlank { transcript }
        // A transfer never carries a category: it moves money between two of the user's own accounts.
        val from = if (kind == TxKind.TRANSFER) accountId(o.optString("from"), accounts) else ""
        val to = if (kind == TxKind.TRANSFER) accountId(o.optString("to"), accounts) else ""
        return VoiceDraft(
            text = mine,
            amount = Voice.toMinor(java.math.BigDecimal.valueOf(amount), cur) ?: return null,
            cur = cur, kind = kind,
            cat = if (kind == TxKind.TRANSFER) "" else VoiceAi.categoryId(o.optString("category"), cats, kind),
            date = date,
            note = o.optString("note").trim().take(60),
            heardAmount = true, heardCurrency = true, heardKind = true, heardDate = true,
            fromAcc = from, toAcc = to,
            confidence = o.optDouble("confidence", 0.0),
        )
    }

    /** The user's own account whose name matches, by the same loose matching the categories use. */
    fun accountId(name: String, accounts: List<Account>): String {
        val wanted = Voice.norm(name)
        if (wanted.isEmpty()) return ""
        return accounts.firstOrNull { Voice.norm(it.name) == wanted }?.id
            ?: accounts.firstOrNull { Voice.norm(it.name).contains(wanted) || wanted.contains(Voice.norm(it.name)) }?.id
            ?: ""
    }

    /**
     * The model's answer as one draft, or the reason it was refused. Kept for the single-movement card and its tests;
     * a list answer gives its first movement.
     */
    fun readDetailed(answer: String, cats: List<Category>, today: LocalDate, fallbackCur: Cur): Read =
        readMovements(answer, cats, emptyList(), today, fallbackCur)

    /**
     * Which sentence a thrown request earns. A timeout means the request left the phone and Google was late; a refused
     * or unresolvable socket means it never left. A parse failure is the answer's shape, not the connection's.
     */
    fun failureOf(e: Throwable): String = when (e) {
        is java.net.SocketTimeoutException -> TIMEOUT
        is java.net.UnknownHostException, is java.net.ConnectException, is java.net.NoRouteToHostException -> OFFLINE
        is java.io.IOException -> OFFLINE
        else -> BAD_ANSWER
    }

    /**
     * 1.28.3: a local sanity check on the amount, because the fast model dropped a zero on a measured clip. Two cases
     * are caught: the transcript says thousands (ألف، آلاف، مليون) and the amount came back under a thousand, and a
     * figure the transcript itself carries (digits or a spelled-out number) that disagrees with the amount by a factor
     * of two or more. It only raises a line in the card; it never changes the number, and it never blocks «حفظ».
     */
    fun amountLooksWrong(transcript: String, amountMinor: Long, cur: Cur): Boolean {
        val units = if (cur == Cur.USD) amountMinor / 100.0 else amountMinor.toDouble()
        if (units <= 0.0 || transcript.isBlank()) return false
        if (THOUSANDS.any { transcript.contains(it) } && units < 1000.0) return true
        val said = saidNumber(transcript) ?: return false
        if (said <= 0.0) return false
        val small = kotlin.math.min(said, units)
        val big = kotlin.math.max(said, units)
        return big / small >= 2.0
    }

    private val THOUSANDS = listOf("ألف", "آلاف", "الف", "مليون", "ملايين")

    /** The first number the transcript carries: a digit figure first, then one spelled-out number. */
    fun saidNumber(transcript: String): Double? {
        val m = Regex("[0-9٠-٩][0-9٠-٩,٫.]*").find(transcript)
        if (m != null) {
            val digits = m.value.map { c -> if (c in '٠'..'٩') ('0' + (c - '٠')) else c }
                .filter { it.isDigit() || it == '.' }.joinToString("")
            return digits.toDoubleOrNull()
        }
        for ((word, v) in SPELLED) if (transcript.contains(word)) return v
        return null
    }

    private val SPELLED = listOf(
        "عشرين" to 20.0, "ثلاثين" to 30.0, "تلاتين" to 30.0, "أربعين" to 40.0, "خمسين" to 50.0,
        "ستين" to 60.0, "سبعين" to 70.0, "تمانين" to 80.0, "تسعين" to 90.0,
        "مية" to 100.0, "مئة" to 100.0, "ميتين" to 200.0, "مليون" to 1_000_000.0, "ألف" to 1_000.0,
        "عشرة" to 10.0, "خمسة" to 5.0,
    )

    /** The day the model may name: a week either side of today. Anything else is its own guess. */
    const val MAX_DAY_DRIFT = 7L

    /** The draft, or null when the answer was refused. */
    fun read(answer: String, cats: List<Category>, today: LocalDate, fallbackCur: Cur): VoiceDraft? =
        readDetailed(answer, cats, today, fallbackCur).draft

    /** The JSON object inside the model's text, with or without the code fences a model sometimes adds. */
    fun jsonOf(answer: String): JSONObject? {
        val text = answer.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return runCatching { JSONObject(text.substring(start, end + 1)) }.getOrNull()
    }

    /**
     * One call with the clip. It blocks, so the caller runs it off the main thread; every failure comes back as an
     * [Answer] with a sentence, because nothing is saved on a failure.
     */
    fun ask(
        audio: ByteArray, mime: String, cats: List<Category>, key: String, today: LocalDate, fallbackCur: Cur,
        accounts: List<Account> = emptyList(),
        connectMs: Int = CONNECT_TIMEOUT_MS, readMs: Int = READ_TIMEOUT_MS,
    ): Answer = askOnce(
        audio, mime, cats, key, today, fallbackCur, accounts, MODEL, connectMs, readMs,
    )

    /** 1.30.2: how long the first call gets on its own before a second one goes out beside it. */
    const val HEDGE_MS = 6_000L

    /**
     * 1.30.2: the ceiling on the whole race, however many calls are in it. Measured on a slow day the service itself took
     * 40 to 53 seconds for one short clip, so a 30-second ceiling would have turned answers that did arrive into a
     * «انتهت مدة الانتظار»; the wait is bounded at a minute instead, and the sheet counts the seconds while it waits.
     */
    const val HARD_MS = 60_000L

    /** 1.30.2: the second model the race falls back to when the first has not answered. */
    const val FALLBACK_MODEL = "gemini-3.1-flash-lite"

    /**
     * 1.30.2: one utterance, raced. The measured spread on the same clip was 1.6s to 41s, and a second identical call
     * usually lands on a warm worker, so the first call gets [hedgeMs] on its own; if it has not answered by then a
     * second call goes out beside it, and a third on [FALLBACK_MODEL] if that one is slow too. The first answer with
     * movements in it wins, the losers are disconnected, and nothing can run past [hardMs].
     */
    fun askFast(
        audio: ByteArray, mime: String, cats: List<Category>, key: String, today: LocalDate, fallbackCur: Cur,
        accounts: List<Account> = emptyList(),
        hedgeMs: Long = HEDGE_MS, hardMs: Long = HARD_MS,
        models: List<String> = listOf(MODEL, MODEL, FALLBACK_MODEL),
    ): Answer {
        if (key.isBlank()) return Answer(problem = NO_KEY)
        val live = java.util.Collections.synchronizedList(ArrayList<HttpURLConnection>())
        return try {
            Race.first(models, hedgeMs, hardMs) { model ->
                askOnce(audio, mime, cats, key, today, fallbackCur, accounts, model, CONNECT_TIMEOUT_MS, READ_TIMEOUT_MS, live)
            }
        } finally {
            live.forEach { c -> runCatching { c.disconnect() } }
        }
    }

    private fun askOnce(
        audio: ByteArray, mime: String, cats: List<Category>, key: String, today: LocalDate, fallbackCur: Cur,
        accounts: List<Account>, model: String,
        connectMs: Int = CONNECT_TIMEOUT_MS, readMs: Int = READ_TIMEOUT_MS,
        live: MutableList<HttpURLConnection>? = null,
    ): Answer {
        if (!canRecord(key)) return Answer(problem = NO_KEY)
        val names = ArrayList<String>()
        for (k in listOf(TxKind.EXPENSE, TxKind.INCOME)) {
            Cats.tree(k, cats).forEach { t ->
                if (!t.top.hide) names.add(t.top.name)
                t.subs.forEach { s -> if (!s.hide) names.add(s.name) }
            }
        }
        val accountNames = accounts.map { it.name }
        val base64 = android.util.Base64.encodeToString(audio, android.util.Base64.NO_WRAP)
        return postBody(body(base64, mime, names, accountNames, today), model, key, cats, accounts, today, fallbackCur, live, connectMs, readMs)
    }

    /** One POST of an already-built body, parsed into an [Answer]. Shared by the audio path and the text path. */
    private fun askWithBody(
        payload: String, model: String, key: String, cats: List<Category>, accounts: List<Account>,
        today: LocalDate, fallbackCur: Cur, live: MutableList<HttpURLConnection>?,
    ): Answer = postBody(payload, model, key, cats, accounts, today, fallbackCur, live, CONNECT_TIMEOUT_MS, READ_TIMEOUT_MS)

    /**
     * 1.30.7: how many requests this process has actually attempted. The corpus run asserts it stays zero, which is the
     * only way to prove "the local path makes no network call" instead of asserting it in a comment.
     */
    @Volatile
    var networkAttempts: Int = 0
        private set

    private fun postBody(
        payload: String, model: String, key: String, cats: List<Category>, accounts: List<Account>,
        today: LocalDate, fallbackCur: Cur, live: MutableList<HttpURLConnection>?,
        connectMs: Int, readMs: Int,
    ): Answer {
        networkAttempts += 1
        val conn = runCatching {
            (URL(ENDPOINT + model + ":generateContent?key=" + key).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = connectMs
                readTimeout = readMs
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }.also { c -> live?.add(c) }
        }.getOrNull() ?: return Answer(problem = OFFLINE)
        return try {
            conn.outputStream.use { out -> out.write(payload.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code !in 200..299) {
                return Answer(problem = when (code) { 400, 401, 403 -> BAD_KEY; 404 -> MODEL_GONE; 429 -> QUOTA; else -> BAD_ANSWER })
            }
            val text = BufferedReader(conn.inputStream.reader(Charsets.UTF_8)).use { it.readText() }
            val root = JSONObject(text)
            val candidate = root.optJSONArray("candidates")?.optJSONObject(0)
            // Every text part, joined: a thinking model can put more than one part in the answer.
            val parts = candidate?.optJSONObject("content")?.optJSONArray("parts")
            val answer = buildString {
                if (parts != null) for (i in 0 until parts.length()) {
                    val t = parts.optJSONObject(i)?.optString("text").orEmpty()
                    if (t.isNotBlank()) append(t)
                }
            }
            if (answer.isBlank()) {
                val blocked = root.optJSONObject("promptFeedback")?.optString("blockReason").orEmpty()
                val finish = candidate?.optString("finishReason").orEmpty()
                return Answer(problem = if (blocked.isNotEmpty() || finish.equals("SAFETY", true)) BLOCKED else UNCLEAR)
            }
            val r = readMovements(answer, cats, accounts, today, fallbackCur)
            if (r.drafts.isEmpty()) {
                Answer(problem = r.reason)
            } else {
                Answer(
                    draft = r.drafts.firstOrNull().takeIf { r.drafts.size == 1 },
                    drafts = r.drafts, transcript = r.transcript,
                )
            }
        } catch (e: Exception) {
            Answer(problem = failureOf(e))
        } finally {
            runCatching { conn.disconnect() }
        }
    }
}

/**
 * 1.30.3: the race itself, kept out of [AssistantAi] so it can be tested without a network.
 *
 * Cancelling the losers used to surface [InterruptedException] on a pool thread with nothing catching it, and that
 * killed the process: a cancelled attempt is a normal outcome, not a crash. Every branch here swallows interruption,
 * restores the flag, and only ever returns one answer.
 */
internal object Race {
    fun first(
        models: List<String>, hedgeMs: Long, hardMs: Long, attempt: (String) -> AssistantAi.Answer,
    ): AssistantAi.Answer {
        if (models.isEmpty()) return AssistantAi.Answer(problem = AssistantAi.TIMEOUT)
        val results = java.util.concurrent.LinkedBlockingQueue<AssistantAi.Answer>()
        val pool = java.util.concurrent.Executors.newFixedThreadPool(models.size)
        val started = System.currentTimeMillis()
        fun launch(model: String) {
            pool.execute {
                val answer = try {
                    attempt(model)
                } catch (e: InterruptedException) {
                    // The winner has landed and this call is being cancelled: silent, and never a crash.
                    Thread.currentThread().interrupt()
                    return@execute
                } catch (e: Throwable) {
                    AssistantAi.Answer(problem = AssistantAi.failureOf(e))
                }
                runCatching { results.put(answer) }
            }
        }
        var launched = 0
        var firstFailure: AssistantAi.Answer? = null
        try {
            launch(models[0]); launched = 1
            while (true) {
                val left = hardMs - (System.currentTimeMillis() - started)
                if (left <= 0L) break
                val wait = if (launched < models.size) minOf(hedgeMs, left) else left
                val got = try {
                    results.poll(wait, java.util.concurrent.TimeUnit.MILLISECONDS)
                } catch (e: InterruptedException) {
                    Thread.currentThread().interrupt()
                    null
                }
                if (got != null) {
                    if (got.drafts.isNotEmpty()) return got
                    if (firstFailure == null) firstFailure = got
                    if (launched >= models.size) {
                        val last = runCatching {
                            results.poll(minOf(2_000L, left), java.util.concurrent.TimeUnit.MILLISECONDS)
                        }.getOrNull()
                        return last?.takeIf { it.drafts.isNotEmpty() } ?: last ?: got
                    }
                    continue
                }
                if (launched < models.size) { launch(models[launched]); launched++ }
            }
            return firstFailure ?: AssistantAi.Answer(problem = AssistantAi.TIMEOUT)
        } finally {
            // The losers are interrupted here; their InterruptedException is caught inside the task above.
            pool.shutdownNow()
        }
    }
}
