package com.kiralcodes.daftar

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

/** The few sounds the app makes. Each is a short synthesised tone, so there are no audio files in the app. */
enum class Sfx { TAP, INCOME, EXPENSE, TRANSFER, SAVE, DELETE }

/** One note: [from] to [to] Hz (a glide when they differ), [ms] long. */
data class Note(val from: Double, val to: Double, val ms: Int, val gain: Double = 1.0)

object SoundLogic {
    const val RATE = 22050

    /** Which sound a change of data deserves. Null when nothing was added or removed (an edit stays quiet only when it is not a save). */
    fun forChange(old: LedgerData, new: LedgerData): Sfx? {
        val removed = new.txs.size < old.txs.size || new.entries.size < old.entries.size || new.people.size < old.people.size ||
            new.accounts.size < old.accounts.size || new.goals.size < old.goals.size || new.budgets.size < old.budgets.size ||
            new.cats.size < old.cats.size
        val added = new.txs.size > old.txs.size || new.entries.size > old.entries.size || new.people.size > old.people.size ||
            new.accounts.size > old.accounts.size || new.goals.size > old.goals.size || new.budgets.size > old.budgets.size ||
            new.cats.size > old.cats.size
        if (removed && !added) return Sfx.DELETE
        if (new == old) return null
        if (new.txs.size > old.txs.size) {
            val fresh = new.txs.firstOrNull { t -> old.txs.none { it.id == t.id } }
            return when (fresh?.kind) {
                TxKind.INCOME -> Sfx.INCOME
                TxKind.EXPENSE -> Sfx.EXPENSE
                TxKind.TRANSFER -> Sfx.TRANSFER
                else -> Sfx.SAVE
            }
        }
        return Sfx.SAVE
    }

    fun notes(s: Sfx): List<Note> = when (s) {
        Sfx.TAP -> listOf(Note(1500.0, 1100.0, 22, 0.55))
        Sfx.INCOME -> listOf(Note(784.0, 784.0, 70), Note(988.0, 988.0, 70), Note(1319.0, 1319.0, 150))
        Sfx.EXPENSE -> listOf(Note(988.0, 988.0, 75), Note(659.0, 659.0, 150))
        Sfx.TRANSFER -> listOf(Note(740.0, 1110.0, 150))
        Sfx.SAVE -> listOf(Note(880.0, 880.0, 70), Note(1175.0, 1175.0, 130))
        Sfx.DELETE -> listOf(Note(380.0, 230.0, 110, 0.9))
    }

    /** Signed 16-bit mono samples. Each note has a 6 ms fade in and an exponential fade out, so there are no clicks at the edges. Peak stays well under full scale. */
    fun render(s: Sfx, volume: Double = 0.30): ShortArray {
        val out = ArrayList<Short>()
        for (n in notes(s)) {
            val count = RATE * n.ms / 1000
            var phase = 0.0
            for (i in 0 until count) {
                val t = i.toDouble() / count
                val f = n.from + (n.to - n.from) * t
                phase += 2 * PI * f / RATE
                val attack = min(1.0, i / (RATE * 0.006))
                val decay = exp(-4.0 * t)
                val fade = if (t > 0.9) (1.0 - t) / 0.1 else 1.0
                val v = sin(phase) * attack * decay * fade * n.gain * volume
                out.add((v * Short.MAX_VALUE).toInt().toShort())
            }
        }
        return out.toShortArray()
    }
}
