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
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import java.lang.ref.WeakReference

/**
 * The banner on Linphone's call screen that says which company number the call is on: the
 * company's logo, and under it "From Acme Handyman" for an outgoing call or
 * "To Riverside Youth Soccer League" for an incoming one, in that company's color.
 *
 * It is added on top of the call screen from outside, see [OdooTheme.ScreenWatcher], so
 * Linphone's call layouts stay untouched.
 */
internal object OdooCallBanner {
    /** Linphone's call screen, by name: this module does not depend on the app's classes. */
    private const val CALL_SCREEN = "org.linphone.ui.call.CallActivity"

    /** Distance from the top of the screen, below the bar with the name and the duration. */
    private const val TOP_MARGIN_DP = 132

    /** Size of the logo tile. Company logos are mostly wide wordmarks. */
    private const val LOGO_WIDTH_DP = 200
    private const val LOGO_HEIGHT_DP = 64

    private val mainThread = Handler(Looper.getMainLooper())
    private var callScreen = WeakReference<Activity>(null)

    fun isCallScreen(activity: Activity) = activity.javaClass.name == CALL_SCREEN

    /** Shows the banner of the latest call on [activity], Linphone's call screen. Main thread only. */
    fun showOn(activity: Activity) {
        callScreen = WeakReference(activity)
        val content = activity.findViewById<FrameLayout>(android.R.id.content) ?: return
        val banner = content.findViewById<LinearLayout>(R.id.odoo_call_banner) ?: create(activity).also { content.addView(it) }

        val line = try {
            OdooCallerId.lineOfLatestCall(activity)
        } catch (e: Exception) {
            null
        }
        if (line == null) {
            banner.visibility = View.GONE
            return
        }
        val (text, number) = line
        val color = OdooTheme.colorOf(number)
        val density = activity.resources.displayMetrics.density

        val logo = banner.getChildAt(0) as ImageView
        val companyLogo = OdooStore.get(activity).companyLogoFor(number)
        logo.setImageBitmap(companyLogo)
        logo.visibility = if (companyLogo != null) View.VISIBLE else View.GONE
        // White tile, so any logo is readable, outlined in the company's color
        logo.background = GradientDrawable().apply {
            setColor(Color.WHITE)
            cornerRadius = 12 * density
            setStroke((2 * density).toInt(), color)
        }

        val label = banner.getChildAt(1) as TextView
        label.text = text
        label.setTextColor(if (ColorUtils.calculateLuminance(color) > 0.5) Color.BLACK else Color.WHITE)
        (label.background as GradientDrawable).setColor(color)
        banner.visibility = View.VISIBLE
    }

    /** Call when the line of the latest call changes, from any thread. */
    fun refresh() {
        mainThread.post {
            val activity = callScreen.get() ?: return@post
            if (!activity.isDestroyed) showOn(activity)
        }
    }

    /** The banner: the logo tile above the label. */
    private fun create(activity: Activity): LinearLayout {
        val density = activity.resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()

        val logo = ImageView(activity).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(dp(12), dp(8), dp(12), dp(8))
            layoutParams = LinearLayout.LayoutParams(dp(LOGO_WIDTH_DP), dp(LOGO_HEIGHT_DP)).apply {
                bottomMargin = dp(8)
            }
        }
        val label = TextView(activity).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            maxLines = 1
            setPadding(dp(16), dp(6), dp(16), dp(6))
            ellipsize = TextUtils.TruncateAt.END
            // As wide as its text: the default in a vertical layout would be the width of the logo
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            background = GradientDrawable().apply {
                cornerRadius = 100 * density
                // Thin white outline, so a dark company color still stands out on the dark call screen
                setStroke(dp(1).coerceAtLeast(1), Color.argb(96, 255, 255, 255))
            }
        }
        return LinearLayout(activity).apply {
            id = R.id.odoo_call_banner
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            addView(logo)
            addView(label)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.CENTER_HORIZONTAL
            ).apply {
                topMargin = dp(TOP_MARGIN_DP)
                marginStart = dp(16)
                marginEnd = dp(16)
            }
        }
    }
}
