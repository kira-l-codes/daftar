package com.kiralcodes.daftar

/**
 * 1.26.0: when the voice pill is on the movements screen.
 *
 * The pill floats over the list, so it steps out of the way the moment the user starts reading downwards, and comes
 * back as soon as they scroll up or let go of the list. At the top of the list it is always there.
 */
object MicRule {
    /** How far the list has to move down before the pill gives way, in pixels: a small nudge keeps it. */
    const val HIDE_AFTER = 24

    /** [scrollingDown] is the direction of the gesture in progress, [scrolled] how far the list is from its top. */
    fun visible(scrollingDown: Boolean, scrolled: Int): Boolean = !(scrollingDown && scrolled > HIDE_AFTER)
}
