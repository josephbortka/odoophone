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

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import androidx.core.graphics.ColorUtils
import java.util.WeakHashMap

/**
 * Colors of the app: Odoo's purple until an Odoo database is connected, then the brand color
 * of a company, chosen in the settings (by default the user's default company in Odoo).
 * The call screen takes the colors of the company the call is on.
 *
 * Linphone can only be colored with one of its built-in palettes, so the app as a whole gets
 * the palette nearest to the brand color ([LinphonePalettes]). What this module draws itself
 * uses the exact colors ([colorOf]).
 */
object OdooTheme {
    /** Odoo's brand color. */
    const val ODOO_PURPLE = 0xFF714B67.toInt()

    /**
     * Name of the Linphone palette to use, null if it could not be worked out: Linphone then
     * keeps its own setting. Called from Linphone's theme preference, see README.md.
     */
    @JvmStatic
    fun linphonePalette(context: Context): String? {
        return try {
            ScreenWatcher.register(context)
            // Linphone asks on every access to a screen's theme, many times per screen
            val store = OdooStore.get(context)
            val revision = store.revision
            paletteCache?.takeIf { it.first == revision }?.second
                ?: LinphonePalettes.nearestTo(brandColor(store)).also { paletteCache = revision to it }
        } catch (e: Exception) {
            null
        }
    }

    /** [OdooStore.revision] and the palette worked out for it. */
    @Volatile
    private var paletteCache: Pair<Int, String>? = null

    /**
     * Name of the Linphone palette for the call screen: the one of the company the call is on.
     * Null if that company or its color is unknown, the call screen then looks like the rest of the app.
     */
    @JvmStatic
    fun callPalette(context: Context): String? {
        return try {
            val color = OdooCallerId.numberOfLatestCall(OdooStore.get(context))?.let { parse(it.companyColor) }
            color?.let { LinphonePalettes.nearestTo(it) }
        } catch (e: Exception) {
            null
        }
    }

    /** Gives a screen of this module Odoo's colors. Call before the screen's `super.onCreate()`. */
    fun applyTo(activity: Activity) {
        activity.theme.applyStyle(R.style.ThemeOverlay_Odoo_Colors, true)
    }

    /** Exact color to draw [number] with: its company's brand color, else Odoo's purple. */
    fun colorOf(number: OdooNumber): Int = parse(number.companyColor) ?: ODOO_PURPLE

    /**
     * Exact color for the controls of this module's screens: the brand color the app follows,
     * made lighter on a dark background if it would not show.
     */
    fun accentColor(context: Context): Int {
        val color = brandColor(OdooStore.get(context))
        val night = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        val tooDark = night == Configuration.UI_MODE_NIGHT_YES && ColorUtils.calculateLuminance(color) < 0.2
        return if (tooDark) ColorUtils.blendARGB(color, Color.WHITE, 0.6f) else color
    }

    /** Brand color the app follows, see [OdooStore.colorScheme]. Odoo's purple if it has none. */
    private fun brandColor(store: OdooStore): Int {
        val color = when (val choice = store.colorScheme) {
            OdooStore.COLOR_SCHEME_DEFAULT_COMPANY -> store.defaultCompany?.color
            OdooStore.COLOR_SCHEME_ODOO -> null
            else -> store.numbers.find { it.companyId.toString() == choice }?.companyColor
        }
        return color?.let { parse(it) } ?: ODOO_PURPLE
    }

    /**
     * Follows Linphone's screens from outside. Linphone only rereads its palette inside its own
     * settings: this recreates any of its screens that comes back to the front with another
     * palette than the one it was drawn with. It also puts [OdooCallBanner] on the call screen.
     */
    private object ScreenWatcher : Application.ActivityLifecycleCallbacks {
        private val drawnWith = WeakHashMap<Activity, String?>()

        @Volatile
        private var registered = false

        fun register(context: Context) {
            if (registered) return
            synchronized(this) {
                if (registered) return
                (context.applicationContext as? Application)?.registerActivityLifecycleCallbacks(this) ?: return
                registered = true
            }
        }

        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
            drawnWith[activity] = linphonePalette(activity)
        }

        override fun onActivityResumed(activity: Activity) {
            if (activity is OdooSettingsActivity || activity is CallerIdPickerActivity) return
            if (OdooCallBanner.isCallScreen(activity)) OdooCallBanner.showOn(activity)
            val palette = linphonePalette(activity)
            if (!drawnWith.containsKey(activity)) {
                drawnWith[activity] = palette
            } else if (drawnWith[activity] != palette) {
                drawnWith[activity] = palette
                activity.recreate()
            }
        }

        override fun onActivityDestroyed(activity: Activity) {
            drawnWith.remove(activity)
        }

        override fun onActivityStarted(activity: Activity) {}
        override fun onActivityPaused(activity: Activity) {}
        override fun onActivityStopped(activity: Activity) {}
        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
    }

    private fun parse(color: String): Int? = try {
        if (color.isEmpty()) null else Color.parseColor(color)
    } catch (e: IllegalArgumentException) {
        null
    }
}
