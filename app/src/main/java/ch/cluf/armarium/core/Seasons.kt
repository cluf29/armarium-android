package ch.cluf.armarium.core

/**
 * Season bitmask stored on `item.seasons`: spring 1, summer 2, autumn 4,
 * winter 8. `ALL = 15` means every season; `0` means unspecified.
 */
object Seasons {
    const val SPRING = 1
    const val SUMMER = 2
    const val AUTUMN = 4
    const val WINTER = 8
    const val ALL = 15

    val BITS: List<Int> = listOf(SPRING, SUMMER, AUTUMN, WINTER)

    fun mask(spring: Boolean, summer: Boolean, autumn: Boolean, winter: Boolean): Int =
        (if (spring) SPRING else 0) or
            (if (summer) SUMMER else 0) or
            (if (autumn) AUTUMN else 0) or
            (if (winter) WINTER else 0)

    fun isValid(mask: Int): Boolean = mask in 0..ALL

    /** True when [bit] is set in [mask]; [ALL] includes every season. */
    fun includes(mask: Int, bit: Int): Boolean = (mask and bit) != 0

    fun isAll(mask: Int): Boolean = mask == ALL
}
