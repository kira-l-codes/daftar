package com.kiralcodes.daftar

import org.json.JSONArray
import org.json.JSONObject

/**
 * 1.30.0: one turn of the assistant conversation, and the small history kept on the phone.
 *
 * [role] is "user" or "assistant". [kind] says what the assistant turn is: "text" (a plain answer), "saved" (something
 * was written and can be undone), "ask" (it needs a decision), or "unknown" (it could not answer). [ids] are the
 * movements a "saved" turn wrote, so «تراجع» can remove exactly those and nothing else.
 */
data class ChatTurn(
    val role: String,
    val text: String,
    val at: Long,
    val kind: String = "text",
    val ids: List<String> = emptyList(),
    /** How long the undo stays real for a "saved" turn, in milliseconds. */
    val undoMs: Long = 0L,
)

/** 1.30.0: the history rules, kept out of the screen so they can be tested. */
internal object ChatLogic {
    /** How many turns the phone keeps. Short on purpose: this is a conversation, not a log. */
    const val MAX_TURNS = 40

    /** The history, trimmed to the newest [MAX_TURNS] turns. */
    fun trim(turns: List<ChatTurn>): List<ChatTurn> = if (turns.size <= MAX_TURNS) turns else turns.takeLast(MAX_TURNS)

    fun toJson(turns: List<ChatTurn>): String {
        val arr = JSONArray()
        turns.forEach { t ->
            arr.put(
                JSONObject().put("r", t.role).put("t", t.text).put("a", t.at).put("k", t.kind)
                    .put("i", JSONArray(t.ids)).put("u", t.undoMs),
            )
        }
        return arr.toString()
    }

    fun fromJson(raw: String): List<ChatTurn> = runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val ids = o.optJSONArray("i") ?: JSONArray()
            ChatTurn(
                role = o.optString("r", "assistant"),
                text = o.optString("t"),
                at = o.optLong("a"),
                kind = o.optString("k", "text"),
                ids = (0 until ids.length()).map { ids.optString(it) },
                undoMs = o.optLong("u"),
            )
        }
    }.getOrDefault(emptyList())

    /** Whether the undo of a saved turn is still real at [now]. */
    fun undoOpen(turn: ChatTurn, now: Long): Boolean =
        turn.kind == "saved" && turn.undoMs > 0L && now < turn.at + turn.undoMs

    /** The line under a saved turn once the window has gone. */
    const val TOO_LATE = "فات وقت التراجع."

    /** The line a saved turn carries while the undo is open. */
    fun undoLeft(turn: ChatTurn, now: Long): Int =
        (((turn.at + turn.undoMs) - now).coerceAtLeast(0L) / 1000L).toInt()
}
