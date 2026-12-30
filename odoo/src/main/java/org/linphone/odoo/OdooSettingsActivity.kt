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

import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.graphics.ColorUtils
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import kotlin.concurrent.thread

class OdooSettingsActivity : AppCompatActivity() {
    private lateinit var store: OdooStore
    private lateinit var status: TextView
    private lateinit var list: ViewGroup
    private lateinit var colorSchemeValue: TextView
    private var loading = false

    override fun onCreate(savedInstanceState: Bundle?) {
        OdooTheme.applyTo(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.odoo_settings)
        store = OdooStore.get(this)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        status = findViewById(R.id.odoo_status)
        list = findViewById(R.id.odoo_numbers)
        val url = findViewById<EditText>(R.id.odoo_url)
        val apiKey = findViewById<EditText>(R.id.odoo_api_key)
        val save = findViewById<Button>(R.id.odoo_save)

        findViewById<MaterialSwitch>(R.id.odoo_enabled).apply {
            isChecked = store.enabled
            setOnCheckedChangeListener { _, checked -> store.enabled = checked }
        }
        findViewById<MaterialSwitch>(R.id.odoo_show_line).apply {
            isChecked = store.showLine
            setOnCheckedChangeListener { _, checked -> store.showLine = checked }
        }
        if (savedInstanceState == null) {
            url.setText(store.baseUrl)
            apiKey.setText(store.apiKey)
        }

        save.setOnClickListener {
            var address = url.text.toString().trim()
            if (address.isNotEmpty() && !address.contains("://")) address = "https://$address"
            store.baseUrl = address
            store.apiKey = apiKey.text.toString()
            url.setText(address)
            if (store.isConfigured) loadFromOdoo() else status.setText(R.string.odoo_missing)
        }

        colorSchemeValue = findViewById(R.id.odoo_color_scheme_value)
        findViewById<View>(R.id.odoo_color_scheme).setOnClickListener { chooseColorScheme() }

        findViewById<Button>(R.id.odoo_forget).setOnClickListener {
            store.forgetAll()
            status.setText(R.string.odoo_forgotten)
        }

        showNumbers()
    }

    /** The back arrow of the title bar goes back to Linphone's settings. */
    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    /** Opening the screen brings the numbers, names and logos up to date. */
    override fun onStart() {
        super.onStart()
        if (store.isConfigured) loadFromOdoo()
    }

    private fun loadFromOdoo() {
        if (loading) return
        loading = true
        status.setText(R.string.odoo_loading)
        thread(name = "OdooLoad") {
            val message = try {
                getString(R.string.odoo_loaded, store.refresh().size)
            } catch (e: Exception) {
                getString(R.string.odoo_error, e.message ?: e.javaClass.simpleName)
            }
            runOnUiThread {
                loading = false
                status.text = message
                showNumbers()
            }
        }
    }

    /** The choices of [OdooStore.colorScheme] and their names: the default company, each company of the numbers, Linphone's. */
    private fun colorSchemes(): List<Pair<String, String>> {
        val defaultCompany = store.defaultCompany?.name
            ?.let { getString(R.string.odoo_color_scheme_default_company_named, it) }
            ?: getString(R.string.odoo_color_scheme_default_company)
        return listOf(OdooStore.COLOR_SCHEME_DEFAULT_COMPANY to defaultCompany) +
            store.numbers.filter { it.companyId != 0 }.distinctBy { it.companyId }
                .map { it.companyId.toString() to it.companyName } +
            listOf(OdooStore.COLOR_SCHEME_ODOO to getString(R.string.odoo_color_scheme_odoo))
    }

    /** Draws the controls of this screen in the color the app follows. */
    private fun showAccentColor() {
        val accent = OdooTheme.accentColor(this)
        val onAccent = if (ColorUtils.calculateLuminance(accent) > 0.5) Color.BLACK else Color.WHITE
        findViewById<Button>(R.id.odoo_save).apply {
            backgroundTintList = ColorStateList.valueOf(accent)
            setTextColor(onAccent)
        }
        findViewById<Button>(R.id.odoo_forget).setTextColor(accent)
        val checked = intArrayOf(android.R.attr.state_checked)
        for (id in listOf(R.id.odoo_enabled, R.id.odoo_show_line)) {
            findViewById<MaterialSwitch>(id).apply {
                val off = trackTintList?.getColorForState(intArrayOf(), Color.GRAY) ?: Color.GRAY
                trackTintList = ColorStateList(arrayOf(checked, intArrayOf()), intArrayOf(accent, off))
            }
        }
    }

    private fun chooseColorScheme() {
        val schemes = colorSchemes()
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.odoo_color_scheme)
            .setSingleChoiceItems(
                schemes.map { it.second }.toTypedArray(),
                schemes.indexOfFirst { it.first == store.colorScheme }
            ) { dialog, which ->
                // Linphone's screens pick the new colors up when they come back to the front
                store.colorScheme = schemes[which].first
                showNumbers()
                dialog.dismiss()
            }
            .show()
    }

    private fun showNumbers() {
        val schemes = colorSchemes()
        colorSchemeValue.text = (schemes.find { it.first == store.colorScheme } ?: schemes.first()).second
        showAccentColor()
        list.removeAllViews()
        val numbers = store.numbers
        if (numbers.isEmpty()) {
            val empty = TextView(this)
            empty.setText(R.string.odoo_no_numbers)
            val padding = (24 * resources.displayMetrics.density).toInt()
            empty.setPadding(padding, padding / 2, padding, padding / 2)
            list.addView(empty)
            return
        }
        for (number in numbers) {
            val row = NumberRow.inflate(this, list, store, number)
            row.setOnClickListener { rename(number) }
            list.addView(row)
        }
    }

    private fun rename(number: OdooNumber) {
        val input = EditText(this)
        input.setText(store.displayNameFor(this, number))
        input.setSelection(input.text.length)
        val margin = (24 * resources.displayMetrics.density).toInt()
        val container = FrameLayout(this)
        container.setPadding(margin, margin / 2, margin, 0)
        container.addView(input)

        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.odoo_rename_title, number.formatted))
            .setView(container)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                val name = input.text.toString().trim()
                // Back to Odoo's own name when emptied or unchanged from it
                store.setCustomName(number.number, if (name == store.odooNameFor(number)) "" else name)
                showNumbers()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}
