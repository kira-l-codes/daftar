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

    /** What came back: the draft when there is one, and the sentence to show when there is not. */
    data class Answer(val draft: VoiceDraft? = null, val problem: String = "")

    /** The reading of one answer, with the reason when it was refused. */
    data class Read(val draft: VoiceDraft?, val reason: String = "")

    /** The one thing the assistant cannot do without. */
    fun canRecord(key: String): Boolean = key.isNotBlank()

    /** A clip shorter than this is a tap, not a sentence. */
    fun tooShort(ms: Long): Boolean = ms < 700L

    /** 1.28.3: the cap, cut from 30 seconds. The model reads a 3-second clip as well as a 30-second one. */
    const val CAP_MS = 15_000L
    fun capped(ms: Long): Boolean = ms >= CAP_MS

    /** 1.28.3: below this the microphone is hearing room, not a voice. */
    const val SILENCE_LEVEL = 0.06f

    /** A second and a half of quiet after the sentence ends the clip, instead of waiting for the cap. */
    const val SILENCE_MS = 1_500L

    /** Nothing stops on silence before this: the first moment of a clip is always quiet. */
    const val SPEECH_GRACE_MS = 700L

    /** Whether the clip has heard enough and gone quiet long enough to stop itself. */
    fun shouldAutoStop(elapsedMs: Long, quietMs: Long): Boolean =
        elapsedMs >= SPEECH_GRACE_MS && quietMs >= SILENCE_MS

    /** The prompt: the sentence is in the audio, the categories are here, the answer is one JSON object. */
    fun prompt(cats: List<String>, today: LocalDate = LocalDate.now()): String = buildString {
        append("اليوم هو ").append(today.toString()).append(".\n")
        append("استمع إلى المقطع الصوتي، وهو مستخدم لتطبيق مصاريف عربي يحكي حركة مالية.\n")
        append("أعد كائن JSON واحداً فقط بلا أي نص خارجه بهذه المفاتيح: ")
        append("transcript (ما سمعته حرفياً)، amount (رقم بلا فواصل، أو 0 إذا لم تسمع مبلغاً)، ")
        append("currency (\"USD\" أو \"LBP\")، category (اسم واحد من هذه الفئات حرفياً: ")
        append(cats.joinToString("، ")).append("، أو \"\" إذا لم تعرف)، ")
        append("kind (\"expense\" أو \"income\")، date (\"YYYY-MM-DD\"، ويوم اليوم إذا لم يُذكر)، ")
        append("confidence (رقم بين 0 و 1)، note (كلمات لم تفهمها أو \"\").\n")
        append("إذا لم تكن واثقاً من المبلغ اجعله 0 و confidence صفراً.")
    }

    /** The Gemini schema that forces the answer into those keys. */
    fun schema(): JSONObject {
        fun str() = JSONObject().put("type", "STRING")
        fun num() = JSONObject().put("type", "NUMBER")
        val props = JSONObject()
            .put("transcript", str()).put("amount", num()).put("currency", str()).put("category", str())
            .put("kind", str()).put("date", str()).put("confidence", num()).put("note", str())
        return JSONObject()
            .put("type", "OBJECT")
            .put("properties", props)
            .put("required", org.json.JSONArray(listOf("transcript", "amount", "currency", "category", "kind", "date", "confidence")))
    }

    /** The request body: the prompt, the audio inline, and the schema. */
    fun body(audioBase64: String, mime: String, cats: List<String>, today: LocalDate = LocalDate.now()): String {
        val text = JSONObject().put("text", prompt(cats, today))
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
     * The model's answer as a draft, or the reason it was refused: not JSON, no amount, or a confidence below
     * [MIN_CONFIDENCE]. A day the model invents is ignored: anything further than [MAX_DAY_DRIFT] days from today becomes
     * today, because the model has no clock and used to answer with 2023.
     */
    fun readDetailed(answer: String, cats: List<Category>, today: LocalDate, fallbackCur: Cur): Read {
        val json = jsonOf(answer) ?: return Read(null, NO_JSON)
        val amount = json.optDouble("amount", 0.0)
        if (amount <= 0.0) return Read(null, NO_AMOUNT)
        val confidence = json.optDouble("confidence", 0.0)
        if (confidence < MIN_CONFIDENCE) return Read(null, LOW_CONF)
        val cur = when (json.optString("currency").uppercase()) {
            "USD", "$" -> Cur.USD
            "LBP", "L.L", "LL" -> Cur.LBP
            else -> fallbackCur
        }
        val kind = if (json.optString("kind").equals("income", true)) TxKind.INCOME else TxKind.EXPENSE
        val said = runCatching { LocalDate.parse(json.optString("date").trim()) }.getOrNull()
        val date = if (said != null && kotlin.math.abs(said.toEpochDay() - today.toEpochDay()) <= MAX_DAY_DRIFT) said else today
        return Read(
            VoiceDraft(
                text = json.optString("transcript").trim(),
                amount = Voice.toMinor(java.math.BigDecimal.valueOf(amount), cur),
                cur = cur, kind = kind,
                cat = VoiceAi.categoryId(json.optString("category"), cats, kind),
                date = date,
                note = json.optString("note").trim().take(60),
                heardAmount = true, heardCurrency = true, heardKind = true, heardDate = true,
            ),
        )
    }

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
        connectMs: Int = CONNECT_TIMEOUT_MS, readMs: Int = READ_TIMEOUT_MS,
    ): Answer {
        if (!canRecord(key)) return Answer(problem = NO_KEY)
        val names = ArrayList<String>()
        for (k in listOf(TxKind.EXPENSE, TxKind.INCOME)) {
            Cats.tree(k, cats).forEach { t ->
                if (!t.top.hide) names.add(t.top.name)
                t.subs.forEach { s -> if (!s.hide) names.add(s.name) }
            }
        }
        val base64 = android.util.Base64.encodeToString(audio, android.util.Base64.NO_WRAP)
        val conn = runCatching {
            (URL(ENDPOINT + MODEL + ":generateContent?key=" + key).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = connectMs
                readTimeout = readMs
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }.getOrNull() ?: return Answer(problem = OFFLINE)
        return try {
            conn.outputStream.use { out -> out.write(body(base64, mime, names, today).toByteArray(Charsets.UTF_8)) }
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
            val r = readDetailed(answer, cats, today, fallbackCur)
            if (r.draft == null) Answer(problem = r.reason) else Answer(draft = r.draft)
        } catch (e: Exception) {
            Answer(problem = failureOf(e))
        } finally {
            runCatching { conn.disconnect() }
        }
    }
}
