/*
 * Copyright (C) 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.google.android.car.kitchensink.remotecompose

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.FrameLayout
import android.widget.Spinner
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.android.car.oem.tokens.Token
import com.google.android.car.kitchensink.R
import kotlinx.coroutines.Job

class WidgetConfigActivity : AppCompatActivity() {

    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private var activePreviewJob: Job? = null
    private lateinit var container: FrameLayout

    private var selectedBackgroundToken = DEFAULT_BG_TOKEN
    private var selectedTextToken = DEFAULT_TEXT_TOKEN
    private var selectedShapeToken = DEFAULT_SHAPE_TOKEN

    override fun onCreate(savedInstanceState: Bundle?) {
        Token.applyOemTokenStyle(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.widget_config)

        setResult(RESULT_CANCELED)

        val intent = intent
        val extras = intent.extras
        if (extras != null) {
            appWidgetId = extras.getInt(
                AppWidgetManager.EXTRA_APPWIDGET_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID
            )
        }

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        container = findViewById(R.id.container)

        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        selectedBackgroundToken = prefs.getString(
            PREF_PREFIX_KEY_BG_TOKEN + appWidgetId,
            DEFAULT_BG_TOKEN
        ) ?: DEFAULT_BG_TOKEN

        selectedTextToken = prefs.getString(
            PREF_PREFIX_KEY_TEXT_TOKEN + appWidgetId,
            DEFAULT_TEXT_TOKEN
        ) ?: DEFAULT_TEXT_TOKEN

        selectedShapeToken = prefs.getString(
            PREF_PREFIX_KEY_SHAPE_TOKEN + appWidgetId,
            DEFAULT_SHAPE_TOKEN
        ) ?: DEFAULT_SHAPE_TOKEN

        val spinner = findViewById<Spinner>(R.id.token_pair_spinner)
        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            SharedWidgetUi.TOKEN_PAIRS.map { it.displayName }
        )
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinner.adapter = adapter

        val pairIndex = SharedWidgetUi.TOKEN_PAIRS.indexOfFirst {
            it.backgroundToken == selectedBackgroundToken && it.textToken == selectedTextToken
        }
        if (pairIndex != -1) {
            spinner.setSelection(pairIndex)
        } else {
            val defaultIndex = SharedWidgetUi.TOKEN_PAIRS.indexOfFirst {
                it.backgroundToken == DEFAULT_BG_TOKEN && it.textToken == DEFAULT_TEXT_TOKEN
            }
            spinner.setSelection(if (defaultIndex != -1) defaultIndex else 0)
        }

        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long
            ) {
                val pair = SharedWidgetUi.TOKEN_PAIRS[position]
                selectedBackgroundToken = pair.backgroundToken
                selectedTextToken = pair.textToken
                updatePreview()
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        val shapeSpinner = findViewById<Spinner>(R.id.shape_token_spinner)
        val shapeAdapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            SharedWidgetUi.SHAPE_TOKENS.map { it.displayName }
        )
        shapeAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        shapeSpinner.adapter = shapeAdapter

        val shapeIndex = SharedWidgetUi.SHAPE_TOKENS.indexOfFirst {
            it.tokenName == selectedShapeToken
        }
        if (shapeIndex != -1) {
            shapeSpinner.setSelection(shapeIndex)
        } else {
            shapeSpinner.setSelection(3)
        }

        shapeSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long
            ) {
                val token = SharedWidgetUi.SHAPE_TOKENS[position]
                selectedShapeToken = token.tokenName
                updatePreview()
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        findViewById<Button>(R.id.btn_save).setOnClickListener {
            savePreferences()

            val appWidgetManager = AppWidgetManager.getInstance(this)
            val appContext = applicationContext
            WidgetProvider.updateAppWidgetAsync(appContext, appWidgetManager, appWidgetId)

            val resultValue = Intent()
            resultValue.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            setResult(Activity.RESULT_OK, resultValue)
            finish()
        }

        updatePreview()
    }

    private fun updatePreview() {
        activePreviewJob?.cancel()
        activePreviewJob = SharedWidgetUi.updatePreview(
            context = this,
            scope = lifecycleScope,
            container = container,
            backgroundToken = selectedBackgroundToken,
            textToken = selectedTextToken,
            shapeToken = selectedShapeToken,
            previewSize = 120
        )
    }

    private fun savePreferences() {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        prefs.putString(PREF_PREFIX_KEY_BG_TOKEN + appWidgetId, selectedBackgroundToken)
        prefs.putString(PREF_PREFIX_KEY_TEXT_TOKEN + appWidgetId, selectedTextToken)
        prefs.putString(PREF_PREFIX_KEY_SHAPE_TOKEN + appWidgetId, selectedShapeToken)
        prefs.apply()
    }

    companion object {
        const val PREFS_NAME = "com.android.car.remotecompose.testwidget.WidgetPrefs"
        const val PREF_PREFIX_KEY_BG_TOKEN = "appwidget_bg_token_"
        const val PREF_PREFIX_KEY_TEXT_TOKEN = "appwidget_text_token_"
        const val PREF_PREFIX_KEY_SHAPE_TOKEN = "appwidget_shape_token_"
        const val DEFAULT_BG_TOKEN = SharedWidgetUi.DEFAULT_BG_TOKEN
        const val DEFAULT_TEXT_TOKEN = SharedWidgetUi.DEFAULT_TEXT_TOKEN
        const val DEFAULT_SHAPE_TOKEN = SharedWidgetUi.DEFAULT_SHAPE_TOKEN
    }
}
