package com.kiralcodes.daftar

import org.json.JSONObject
import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate

/**
 * 1.27.0: the optional second reading of a sentence, through Google's Gemini API, for the messy sentences the local
 * parser cannot read (Kira's decision, 2026-12-11).
 *
 * It is off until the user puts a Google AI Studio key in the settings, and it only ever runs when the local parser
 * found no amount or no category. One sentence and the names of the user's categories go out; no balances, no history,
 * no note of any other movement, and the key itself stays on the phone. Every failure (no network, a bad key, a quota,
 * an answer that is not the JSON we asked for) comes back as null, and the card is filled by hand as before.
 */
internal object VoiceAi {
    /** Flash, because this is one short sentence and the user is waiting on it. */
    const val MODEL = "gemini-2.0-flash"
    private const val ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/models/"

    /** What the model is told to do. It never sees anything but the sentence and the category names. */
    fun prompt(sentence: String, cats: List<String>): String = buildString {
        append("أنت تقرأ جملة قصيرة كتبها مستخدم تطبيق مصاريف عربي وتخرجها JSON فقط بلا أي شرح.\n")
        append("الجملة: «").append(sentence).append("»\n")
        append("الفئات المتاحة: ").append(cats.joinToString("، ")).append('\n')
        append("أعد كائن JSON واحداً بهذه المفاتيح فقط: ")
        append("amount (رقم بلا فواصل)، currency (\"USD\" أو \"LBP\")، ")
        append("category (اسم واحد من الفئات المتاحة كما هو، أو \"\" إذا لم تعرف)، ")
        append("kind (\"expense\" أو \"income\")، date (\"YYYY-MM-DD\"، واليوم إذا لم يُذكر)، ")
        append("confidence (رقم بين 0 و 1)، note (كلمات الجملة التي لم تفهمها، أو \"\").\n")
        append("إذا لم تجد مبلغاً في الجملة، اجعل amount صفراً و confidence صفراً. لا تكتب أي نص خارج JSON.")
    }

    /** The request body for one call. */
    fun body(sentence: String, cats: List<String>): String {
        val part = JSONObject().put("text", prompt(sentence, cats))
        val content = JSONObject().put("parts", org.json.JSONArray().put(part))
        val generation = JSONObject()
            .put("temperature", 0.0)
            .put("responseMimeType", "application/json")
        return JSONObject().put("contents", org.json.JSONArray().put(content)).put("generationConfig", generation).toString()
    }

    /**
     * The model's answer as a draft, or null when it is not the JSON we asked for, when it found no amount, or when it
     * is not sure enough to be worth showing. [cats] is the user's own list, used to turn the name back into an id.
     */
    fun read(answer: String, sentence: String, cats: List<Category>, today: LocalDate, fallbackCur: Cur): VoiceDraft? {
        val json = jsonOf(answer) ?: return null
        val amount = json.optDouble("amount", 0.0)
        val confidence = json.optDouble("confidence", 0.0)
        if (amount <= 0.0 || confidence < 0.5) return null
        val cur = when (json.optString("currency").uppercase()) {
            "USD", "$" -> Cur.USD
            "LBP", "L.L", "LL" -> Cur.LBP
            else -> fallbackCur
        }
        val kind = if (json.optString("kind").equals("income", true)) TxKind.INCOME else TxKind.EXPENSE
        val name = json.optString("category").trim()
        val date = runCatching { LocalDate.parse(json.optString("date").trim()) }.getOrNull() ?: today
        return VoiceDraft(
            text = sentence.trim(),
            amount = Voice.toMinor(java.math.BigDecimal.valueOf(amount), cur),
            cur = cur, kind = kind,
            cat = categoryId(name, cats, kind),
            date = date,
            note = json.optString("note").trim().take(60),
            heardAmount = true, heardCurrency = true, heardKind = true, heardDate = true,
        )
    }

    /** The category id whose name the model gave back, or "" when it gave a name that is not one of them. */
    fun categoryId(name: String, cats: List<Category>, kind: TxKind): String {
        val wanted = Voice.norm(name)
        if (wanted.isEmpty()) return ""
        for (k in listOf(kind, if (kind == TxKind.INCOME) TxKind.EXPENSE else TxKind.INCOME)) {
            Cats.tree(k, cats).forEach { t ->
                if (Voice.norm(t.top.name) == wanted) return t.top.id
                t.subs.forEach { s -> if (Voice.norm(s.name) == wanted) return s.id }
            }
        }
        return ""
    }

    /** The JSON object inside the model's text, with or without the code fences a model sometimes adds. */
    fun jsonOf(answer: String): JSONObject? {
        val text = answer.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return runCatching { JSONObject(text.substring(start, end + 1)) }.getOrNull()
    }

    /** What came back: the reading when there is one, and the sentence to show when there is not. */
    data class Answer(val draft: VoiceDraft?, val problem: String = "")

    /** The one line the card shows when the cloud reading could not be used. */
    const val NO_KEY = "ما في مفتاح Gemini بالإعدادات، فالفهم بالذكاء الاصطناعي مقفول."
    const val BAD_KEY = "مفتاح Gemini غير صحيح أو غير مسموح. تحقّق منه في الإعدادات."
    const val QUOTA = "خدمة Gemini رفضت الطلب (انتهت الحصة أو تجاوزت الحد). جرّب لاحقاً."
    const val OFFLINE = "ما قدرنا نوصل لخدمة Gemini. تحقّق من الاتصال."
    const val BAD_ANSWER = "جواب Gemini ما كان واضح، فعبّينا الكارت محلياً."

    /**
     * One call to the API. It blocks, so the caller runs it off the main thread; every failure comes back as an
     * [Answer] with a sentence to show and no draft, because the movement still has to be saveable by hand.
     */
    fun ask(sentence: String, cats: List<Category>, key: String, today: LocalDate, fallbackCur: Cur, timeoutMs: Int = 20000): Answer {
        if (key.isBlank()) return Answer(null, NO_KEY)
        val names = ArrayList<String>()
        Cats.tree(TxKind.EXPENSE, cats).forEach { t -> if (!t.top.hide) names.add(t.top.name); t.subs.forEach { s -> if (!s.hide) names.add(s.name) } }
        Cats.tree(TxKind.INCOME, cats).forEach { t -> if (!t.top.hide) names.add(t.top.name); t.subs.forEach { s -> if (!s.hide) names.add(s.name) } }
        val conn = runCatching {
            (URL(ENDPOINT + MODEL + ":generateContent?key=" + key).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }.getOrNull() ?: return Answer(null, OFFLINE)
        return try {
            conn.outputStream.use { out -> out.write(body(sentence, names).toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code !in 200..299) {
                return Answer(
                    null,
                    when (code) {
                        400, 401, 403 -> BAD_KEY
                        429 -> QUOTA
                        else -> BAD_ANSWER
                    },
                )
            }
            val text = BufferedReader(conn.inputStream.reader(Charsets.UTF_8)).use { it.readText() }
            val answer = JSONObject(text).optJSONArray("candidates")
                ?.optJSONObject(0)?.optJSONObject("content")
                ?.optJSONArray("parts")?.optJSONObject(0)?.optString("text").orEmpty()
            val draft = read(answer, sentence, cats, today, fallbackCur)
            if (draft == null) Answer(null, BAD_ANSWER) else Answer(draft)
        } catch (e: Exception) {
            Answer(null, OFFLINE)
        } finally {
            runCatching { conn.disconnect() }
        }
    }
}
