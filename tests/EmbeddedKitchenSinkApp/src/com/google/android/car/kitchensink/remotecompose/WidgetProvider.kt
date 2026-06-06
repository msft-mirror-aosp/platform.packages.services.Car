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

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.car.widget.remotecompose.CarRemoteComposeApplier
import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.RemoteViews
import androidx.compose.remote.creation.compose.capture.captureSingleRemoteDocument
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class WidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        widgetScope.launch {
            try {
                for (appWidgetId in appWidgetIds) {
                    updateAppWidget(context, appWidgetManager, appWidgetId)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val prefs = context.getSharedPreferences(
            WidgetConfigActivity.PREFS_NAME,
            Context.MODE_PRIVATE
        ).edit()
        for (appWidgetId in appWidgetIds) {
            prefs.remove(WidgetConfigActivity.PREF_PREFIX_KEY_BG_TOKEN + appWidgetId)
            prefs.remove(WidgetConfigActivity.PREF_PREFIX_KEY_TEXT_TOKEN + appWidgetId)
            prefs.remove(WidgetConfigActivity.PREF_PREFIX_KEY_SHAPE_TOKEN + appWidgetId)
        }
        prefs.apply()
    }

    companion object {
        private const val TAG = "WidgetProvider"
        private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

        fun updateAppWidgetAsync(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            widgetScope.launch {
                updateAppWidget(context, appWidgetManager, appWidgetId)
            }
        }

        suspend fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            try {
                val (bgToken, textToken, shapeToken) = withContext(Dispatchers.IO) {
                    val prefs = context.getSharedPreferences(
                        WidgetConfigActivity.PREFS_NAME,
                        Context.MODE_PRIVATE
                    )
                    val bg = prefs.getString(
                        WidgetConfigActivity.PREF_PREFIX_KEY_BG_TOKEN + appWidgetId,
                        WidgetConfigActivity.DEFAULT_BG_TOKEN
                    ) ?: WidgetConfigActivity.DEFAULT_BG_TOKEN

                    val text = prefs.getString(
                        WidgetConfigActivity.PREF_PREFIX_KEY_TEXT_TOKEN + appWidgetId,
                        WidgetConfigActivity.DEFAULT_TEXT_TOKEN
                    ) ?: WidgetConfigActivity.DEFAULT_TEXT_TOKEN

                    val shape = prefs.getString(
                        WidgetConfigActivity.PREF_PREFIX_KEY_SHAPE_TOKEN + appWidgetId,
                        WidgetConfigActivity.DEFAULT_SHAPE_TOKEN
                    ) ?: WidgetConfigActivity.DEFAULT_SHAPE_TOKEN

                    Triple(bg, text, shape)
                }

                val doc = captureSingleRemoteDocument(context) {
                    SharedWidgetUi.Content(
                        backgroundToken = bgToken,
                        textToken = textToken,
                        shapeToken = shapeToken,
                        onClickActionId = 1001
                    )
                }

                val instructions = RemoteViews.DrawInstructions.Builder(
                    listOf(doc.bytes)
                ).build()
                val views = RemoteViews(instructions)

                val intent = Intent(context, WidgetConfigActivity::class.java).apply {
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val pendingIntent = PendingIntent.getActivity(
                    context,
                    appWidgetId,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(1001, pendingIntent)

                CarRemoteComposeApplier.applyCarRemoteComposePlayer(views)

                appWidgetManager.updateAppWidget(appWidgetId, views)
                Log.d(
                    TAG,
                    "Widget $appWidgetId updated successfully: " +
                        "bg=$bgToken, text=$textToken, shape=$shapeToken"
                )
            } catch (e: Exception) {
                Log.e(
                    TAG,
                    "Failed to update widget $appWidgetId",
                    e
                )
            }
        }
    }
}
