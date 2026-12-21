package com.rubenrups.launcher.data

import kotlin.random.Random

/** The modes of the car-mode Decider Die tile, in the order a long-press cycles through them. */
enum class DieMode(val key: String, val label: String, val sides: Int) {
    COIN("coin", "Coin flip", 2),
    D6("d6", "d6", 6),
    D20("d20", "d20", 20);

    fun next(): DieMode = entries[(ordinal + 1) % entries.size]

    /** What the big glyph shows for a roll of 1..[sides]. */
    fun face(roll: Int): String = when (this) {
        COIN -> if (roll == 1) "HEADS" else "TAILS"
        D6 -> DICE_FACES[(roll - 1).coerceIn(0, 5)].toString()
        D20 -> roll.toString()
    }

    fun roll(random: Random = Random.Default): Int = random.nextInt(1, sides + 1)

    companion object {
        private val DICE_FACES = charArrayOf('⚀', '⚁', '⚂', '⚃', '⚄', '⚅')

        /** Stored mode key to mode; anything unknown falls back to the coin, so a bad value never breaks the card. */
        fun fromKey(key: String?): DieMode = entries.firstOrNull { it.key == key } ?: COIN
    }
}
