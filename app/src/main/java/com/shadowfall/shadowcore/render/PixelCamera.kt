package com.shadowfall.shadowcore.render

import kotlin.math.round

/** Camera measured in virtual pixels. Coordinates are snapped to whole pixels. */
class PixelCamera(
    val virtualWidth: Int = 320,
    val virtualHeight: Int = 180
) {
    var x: Float = virtualWidth / 2f
    var y: Float = virtualHeight / 2f
    var zoom: Float = 1f
        set(value) { field = value.coerceIn(0.5f, 4f) }

    fun worldToScreenX(worldX: Float): Float =
        round((worldX - x) * zoom + virtualWidth / 2f)

    fun worldToScreenY(worldY: Float): Float =
        round((worldY - y) * zoom + virtualHeight / 2f)

    fun worldToScreenSize(size: Float): Float = (size * zoom).coerceAtLeast(1f)
}
