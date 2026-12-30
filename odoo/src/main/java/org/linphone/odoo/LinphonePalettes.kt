/*
 * Copyright (c) 2026 Joseph Bortka.
 *
 * This file is part of OdooPhone, a fork of linphone-android
 * (see https://www.linphone.org).
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package org.linphone.odoo

import kotlin.math.abs
import kotlin.math.min

/**
 * Linphone can only be colored with one of its built-in palettes. This picks the one nearest
 * to a color: the nearest in hue, or the gray one for colors that have no recognizable hue.
 */
internal object LinphonePalettes {
    /** Linphone's palettes that have a hue (names of its theme_main_color setting) and that hue, in degrees. */
    private val HUES = mapOf(
        "coral" to 5f,
        "terracotta" to 17f,
        "orange" to 22f,
        "honey" to 39f,
        "mint" to 150f,
        "mineral_blue" to 210f,
        "lavender" to 246f,
        "plum" to 304f,
        "burgundy" to 342f
    )

    /** Linphone's palette for colors too gray or too dark to have a recognizable hue. */
    private const val NEUTRAL = "titanium"

    /** Name of the palette nearest to [color], an RGB color as an int (alpha ignored). */
    fun nearestTo(color: Int): String {
        val red = (color shr 16) and 0xFF
        val green = (color shr 8) and 0xFF
        val blue = color and 0xFF
        val strongest = maxOf(red, green, blue)
        val spread = strongest - minOf(red, green, blue)

        val brightness = strongest / 255f
        val saturation = if (strongest == 0) 0f else spread.toFloat() / strongest
        if (saturation < 0.2f || brightness < 0.15f) return NEUTRAL

        val sixth = when (strongest) {
            red -> ((green - blue).toFloat() / spread).mod(6f)
            green -> (blue - red).toFloat() / spread + 2
            else -> (red - green).toFloat() / spread + 4
        }
        val hue = sixth * 60
        return HUES.minByOrNull { (_, paletteHue) ->
            val distance = abs(hue - paletteHue)
            min(distance, 360f - distance)
        }!!.key
    }
}
