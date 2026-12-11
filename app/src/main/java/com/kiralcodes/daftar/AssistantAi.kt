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
    const val MODEL = "gemini-2.0-flash"
    private const val ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/models/"

    /** Below this the answer is not trusted and the card is not filled. */
    const val MIN_CONFIDENCE = 0.5

    const val NO_KEY = "المساعد يحتاج مفتاح Gemini من الإعدادات."
    const val OFFLINE = "ما قدرنا نوصل لخدمة Google. تحقّق من الاتصال."
    const val BAD_KEY = "مفتاح Gemini غير صحيح أو غير مسموح. تحقّق منه في الإعدادات."
    const val QUOTA = "خدمة Google رفضت الطلب (انتهت الحصة أو تجاوزت الحد). جرّب لاحقاً."
    const val UNCLEAR = "ما فهمت الجملة. جرّب تحكيها أوضح."
    const val BAD_ANSWER = "جواب Google ما كان واضح. جرّب مرة تانية."

    /** What came back: the draft when there is one, and the sentence to show when there is not. */
    data class Answer(val draft: VoiceDraft? = null, val problem: String = "")

    /** The one thing the assistant cannot do without. */
    fun canRecord(key: String): Boolean = key.isNotBlank()

    /** A clip shorter than this is a tap, not a sentence. */
    fun tooShort(ms: Long): Boolean = ms < 700L

    /** The hard cap Kira asked for. */
    const val CAP_MS = 30_000L
    fun capped(ms: Long): Boolean = ms >= CAP_MS

    /** The prompt: the sentence is in the audio, the categories are here, the answer is one JSON object. */
    fun prompt(cats: List<String>): String = buildString {
        append("استمع إلى المقطع الصوتي، وهو مستخدم لتطبيق مصاريف عربي يحكي حركة مالية.\n")
        append("أعد كائن JSON واحداً فقط بلا أي نص خارجه بهذه المفاتيح: ")
        append("transcript (ما سمعته حرفياً)، amount (رقم بلا فواصل، أو 0 إذا لم تسمع مبلغاً)، ")
        append("currency (\"USD\" أو \"LBP\")، category (اسم واحد من هذه الفئات حرفياً: ")
        append(cats.joinToString("، ")).append("، أو \"\" إذا لم تعرف)، ")
        append("kind (\"expense\" أو \"income\")، date (\"YYYY-MM-DD\"، واليوم إذا لم يُذكر)، ")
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
    fun body(audioBase64: String, mime: String, cats: List<String>): String {
        val text = JSONObject().put("text", prompt(cats))
        val audio = JSONObject().put("inline_data", JSONObject().put("mime_type", mime).put("data", audioBase64))
        val content = JSONObject().put("parts", org.json.JSONArray().put(text).put(audio))
        val generation = JSONObject()
            .put("temperature", 0.0)
            .put("responseMimeType", "application/json")
            .put("responseSchema", schema())
        return JSONObject().put("contents", org.json.JSONArray().put(content)).put("generationConfig", generation).toString()
    }

    /**
     * The model's answer as a draft, or null when it is not the JSON we asked for, when it heard no amount, or when it
     * is not sure enough to be worth showing.
     */
    fun read(answer: String, cats: List<Category>, today: LocalDate, fallbackCur: Cur): VoiceDraft? {
        val json = jsonOf(answer) ?: return null
        val amount = json.optDouble("amount", 0.0)
        val confidence = json.optDouble("confidence", 0.0)
        if (amount <= 0.0 || confidence < MIN_CONFIDENCE) return null
        val cur = when (json.optString("currency").uppercase()) {
            "USD", "$" -> Cur.USD
            "LBP", "L.L", "LL" -> Cur.LBP
            else -> fallbackCur
        }
        val kind = if (json.optString("kind").equals("income", true)) TxKind.INCOME else TxKind.EXPENSE
        val date = runCatching { LocalDate.parse(json.optString("date").trim()) }.getOrNull() ?: today
        return VoiceDraft(
            text = json.optString("transcript").trim(),
            amount = Voice.toMinor(java.math.BigDecimal.valueOf(amount), cur),
            cur = cur, kind = kind,
            cat = VoiceAi.categoryId(json.optString("category"), cats, kind),
            date = date,
            note = json.optString("note").trim().take(60),
            heardAmount = true, heardCurrency = true, heardKind = true, heardDate = true,
        )
    }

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
    fun ask(audio: ByteArray, mime: String, cats: List<Category>, key: String, today: LocalDate, fallbackCur: Cur, timeoutMs: Int = 60000): Answer {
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
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }.getOrNull() ?: return Answer(problem = OFFLINE)
        return try {
            conn.outputStream.use { out -> out.write(body(base64, mime, names).toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code !in 200..299) {
                return Answer(problem = when (code) { 400, 401, 403 -> BAD_KEY; 429 -> QUOTA; else -> BAD_ANSWER })
            }
            val text = BufferedReader(conn.inputStream.reader(Charsets.UTF_8)).use { it.readText() }
            val answer = JSONObject(text).optJSONArray("candidates")
                ?.optJSONObject(0)?.optJSONObject("content")
                ?.optJSONArray("parts")?.optJSONObject(0)?.optString("text").orEmpty()
            val draft = read(answer, cats, today, fallbackCur)
            if (draft == null) Answer(problem = UNCLEAR) else Answer(draft = draft)
        } catch (e: Exception) {
            Answer(problem = OFFLINE)
        } finally {
            runCatching { conn.disconnect() }
        }
    }
}
