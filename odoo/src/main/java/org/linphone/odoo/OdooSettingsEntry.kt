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

import android.content.Intent
import android.util.TypedValue
import android.widget.TextView
import androidx.constraintlayout.widget.ConstraintLayout

/**
 * The "Odoo" row in Linphone's settings screen, which opens [OdooSettingsActivity].
 *
 * The row is built here and styled after an existing row of that screen, so Linphone's
 * layout file stays untouched: its settings fragment only calls [addAbove].
 */
object OdooSettingsEntry {
    /** Adds the row right above [anchor], a row of Linphone's settings screen that opens a sub-screen. */
    @JvmStatic
    fun addAbove(anchor: TextView) {
        val parent = anchor.parent as? ConstraintLayout ?: return
        if (parent.findViewById<TextView>(R.id.odoo_interface_settings) != null) return
        val context = anchor.context

        // Same caret as the anchor, tinted the same way
        val caret = anchor.compoundDrawablesRelative[2]?.constantState?.newDrawable()?.mutate()
        caret?.setBounds(0, 0, caret.intrinsicWidth, caret.intrinsicHeight)
        caret?.setTintList(anchor.compoundDrawableTintList)

        val entry = TextView(context).apply {
            id = R.id.odoo_interface_settings
            setText(R.string.odoo_settings_title)
            setTextColor(anchor.textColors)
            setTextSize(TypedValue.COMPLEX_UNIT_PX, anchor.textSize)
            typeface = anchor.typeface
            gravity = anchor.gravity
            setPaddingRelative(anchor.paddingStart, anchor.paddingTop, anchor.paddingEnd, anchor.paddingBottom)
            background = anchor.background?.constantState?.newDrawable()?.mutate()
            setCompoundDrawablesRelative(null, null, caret, null)
            setOnClickListener { context.startActivity(Intent(context, OdooSettingsActivity::class.java)) }
        }

        // Take the anchor's place in the layout, and move the anchor below
        val anchorParams = anchor.layoutParams as ConstraintLayout.LayoutParams
        val entryParams = ConstraintLayout.LayoutParams(anchorParams)
        entryParams.bottomMargin = 0
        entryParams.bottomToBottom = ConstraintLayout.LayoutParams.UNSET
        parent.addView(entry, entryParams)

        anchorParams.topToBottom = entry.id
        anchor.layoutParams = anchorParams
    }
}
