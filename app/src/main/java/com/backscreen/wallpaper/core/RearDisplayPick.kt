package com.backscreen.wallpaper.core

data class DisplayCandidate(
    val id: Int,
    val width: Int,
    val height: Int,
    val isPrivate: Boolean = false
)

object RearDisplayPick {
    const val LONG_SIDE = 976
    const val SHORT_SIDE = 596
    const val LONG_SIDE_18_PRO = 912

    private const val MAIN_DISPLAY = 0

    fun choose(
        candidates: List<DisplayCandidate>,
        rememberedId: Int?
    ): Int? {
        val others = candidates.filter {
            it.id != MAIN_DISPLAY && !it.isPrivate
        }

        val sized = others.filter {
            val longSide = maxOf(it.width, it.height)
            val shortSide = minOf(it.width, it.height)

            shortSide == SHORT_SIDE &&
                (longSide == LONG_SIDE ||
                 longSide == LONG_SIDE_18_PRO)
        }

        return sized.firstOrNull {
            it.id == rememberedId
        }?.id
            ?: sized.minByOrNull { it.id }?.id
            ?: others.firstOrNull {
                it.id == rememberedId
            }?.id
    }
}
