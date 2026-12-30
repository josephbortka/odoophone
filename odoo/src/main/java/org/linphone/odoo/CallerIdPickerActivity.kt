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
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/** "Choose number for this call": the dual-SIM style dialog, floating over whatever started the call. */
class CallerIdPickerActivity : AppCompatActivity() {
    companion object {
        const val EXTRA_DESTINATION = "destination"
    }

    private var dialog: AlertDialog? = null
    private var answered = false

    override fun onCreate(savedInstanceState: Bundle?) {
        OdooTheme.applyTo(this)
        super.onCreate(savedInstanceState)

        val store = OdooStore.get(this)
        val numbers = store.numbers
        if (!OdooCallerId.hasPending() || numbers.isEmpty()) {
            finish()
            return
        }

        val content = layoutInflater.inflate(R.layout.odoo_caller_id_picker, null)
        content.findViewById<TextView>(R.id.odoo_picker_calling).text =
            getString(R.string.odoo_picker_calling, intent.getStringExtra(EXTRA_DESTINATION).orEmpty())
        val remember = content.findViewById<CheckBox>(R.id.odoo_picker_remember)
        content.findViewById<ImageButton>(R.id.odoo_picker_settings).setOnClickListener {
            startActivity(Intent(this, OdooSettingsActivity::class.java))
            dialog?.cancel()
        }

        val list = content.findViewById<ViewGroup>(R.id.odoo_picker_list)
        for (number in numbers) {
            val row = NumberRow.inflate(this, list, store, number)
            row.setOnClickListener {
                answered = true
                OdooCallerId.onPicked(this, number.number, remember.isChecked)
                dialog?.dismiss()
            }
            list.addView(row)
        }

        dialog = MaterialAlertDialogBuilder(this)
            .setView(content)
            .setOnDismissListener { finish() }
            .show()
    }

    override fun onDestroy() {
        dialog?.setOnDismissListener(null)
        dialog?.dismiss()
        if (!answered) OdooCallerId.onPicked(this, null, false)
        super.onDestroy()
    }
}

internal object NumberRow {
    fun inflate(activity: AppCompatActivity, parent: ViewGroup, store: OdooStore, number: OdooNumber): View {
        val row = activity.layoutInflater.inflate(R.layout.odoo_number_row, parent, false)
        val displayName = store.displayNameFor(activity, number)
        // Company logo when Odoo has one, else the initial of the name
        val initial = row.findViewById<TextView>(R.id.odoo_row_initial)
        val logo = row.findViewById<ImageView>(R.id.odoo_row_company_logo)
        val companyLogo = store.companyLogoFor(number)
        val companyColor = OdooTheme.colorOf(number)
        val density = activity.resources.displayMetrics.density
        if (companyLogo != null) {
            logo.setImageBitmap(companyLogo)
            // White tile, so any logo is readable, outlined in the company's color
            logo.background = GradientDrawable().apply {
                setColor(Color.WHITE)
                cornerRadius = 8 * density
                setStroke((2 * density).toInt(), companyColor)
            }
            logo.visibility = View.VISIBLE
            initial.visibility = View.INVISIBLE
        } else {
            initial.text = displayName.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "#"
            initial.backgroundTintList = ColorStateList.valueOf(companyColor)
        }
        row.findViewById<TextView>(R.id.odoo_row_name).text = displayName
        row.findViewById<TextView>(R.id.odoo_row_number).text = number.formatted
        row.findViewById<TextView>(R.id.odoo_row_default).apply {
            visibility = if (number.isDefault) View.VISIBLE else View.GONE
            setTextColor(OdooTheme.accentColor(activity))
        }
        return row
    }
}
