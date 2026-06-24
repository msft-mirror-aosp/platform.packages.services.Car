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

import android.annotation.SuppressLint
import android.car.widget.remotecompose.CarRemoteComposeApplier
import android.content.Context
import android.util.Log
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.compose.remote.creation.compose.ExperimentalRemoteCreationComposeApi
import androidx.compose.remote.creation.compose.capture.captureSingleRemoteDocument
import androidx.compose.remote.creation.compose.layout.RemoteAlignment
import androidx.compose.remote.creation.compose.layout.RemoteBox
import androidx.compose.remote.creation.compose.layout.RemoteText
import androidx.compose.remote.creation.compose.modifier.RemoteModifier
import androidx.compose.remote.creation.compose.modifier.background
import androidx.compose.remote.creation.compose.modifier.clip
import androidx.compose.remote.creation.compose.modifier.fillMaxSize
import androidx.compose.remote.creation.compose.modifier.padding
import androidx.compose.remote.creation.compose.modifier.rememberRemoteScrollState
import androidx.compose.remote.creation.compose.modifier.size
import androidx.compose.remote.creation.compose.modifier.verticalScroll
import androidx.compose.remote.creation.compose.shapes.RemoteRoundedCornerShape
import androidx.compose.remote.creation.compose.state.RemoteColor
import androidx.compose.remote.creation.compose.state.RemoteFloat
import androidx.compose.remote.creation.compose.state.RemoteState
import androidx.compose.remote.creation.compose.state.RemoteString
import androidx.compose.remote.creation.compose.state.rdp
import androidx.compose.remote.creation.compose.state.rememberNamedRemoteColor
import androidx.compose.remote.creation.compose.state.rememberNamedRemoteFloat
import androidx.compose.remote.creation.compose.state.rf
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import com.android.car.oem.tokens.Token
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@SuppressLint("RestrictedApiAndroidX", "RestrictedApi")
@OptIn(ExperimentalRemoteCreationComposeApi::class)
object SharedWidgetUi {
    private const val TAG = "SharedWidgetUi"
    const val DEFAULT_BG_TOKEN = "color.car.surface_container_high"
    const val DEFAULT_TEXT_TOKEN = "color.car.on_surface"
    const val DEFAULT_SHAPE_TOKEN = "car.shape.corner.medium"

    data class TokenPair(
        val displayName: String,
        val backgroundToken: String,
        val textToken: String
    )

    val TOKEN_PAIRS = listOf(
        // Standard System Mappings
        TokenPair("Primary", "color.system_primary_dark", "color.system_on_primary_dark"),
        TokenPair(
            "Primary Container",
            "color.system_primary_container_dark",
            "color.system_on_primary_container_dark"
        ),
        TokenPair("Secondary", "color.system_secondary_dark", "color.system_on_secondary_dark"),
        TokenPair(
            "Secondary Container",
            "color.system_secondary_container_dark",
            "color.system_on_secondary_container_dark"
        ),
        TokenPair("Tertiary", "color.system_tertiary_dark", "color.system_on_tertiary_dark"),
        TokenPair(
            "Tertiary Container",
            "color.system_tertiary_container_dark",
            "color.system_on_tertiary_container_dark"
        ),
        TokenPair("Error", "color.system_error_dark", "color.system_on_error_dark"),
        TokenPair(
            "Error Container",
            "color.system_error_container_dark",
            "color.system_on_error_container_dark"
        ),
        TokenPair("Surface", "color.system_surface_dark", "color.system_on_surface_dark"),
        TokenPair(
            "Surface Variant",
            "color.system_surface_variant_dark",
            "color.system_on_surface_variant_dark"
        ),
        TokenPair("Background", "color.system_background_dark", "color.system_on_background_dark"),
        TokenPair(
            "Surface Container",
            "color.system_surface_container_dark",
            "color.system_on_surface_dark"
        ),
        TokenPair(
            "Surface Container Low",
            "color.system_surface_container_low_dark",
            "color.system_on_surface_dark"
        ),
        TokenPair(
            "Surface Container Lowest",
            "color.system_surface_container_lowest_dark",
            "color.system_on_surface_dark"
        ),
        TokenPair(
            "Surface Container High",
            "color.system_surface_container_high_dark",
            "color.system_on_surface_dark"
        ),
        TokenPair(
            "Surface Container Highest",
            "color.system_surface_container_highest_dark",
            "color.system_on_surface_dark"
        ),

        // Car Specific UI Mappings
        TokenPair("Car Primary", "color.car.primary", "color.car.on_primary"),
        TokenPair(
            "Car Primary Container",
            "color.car.primary_container",
            "color.car.on_primary_container"
        ),
        TokenPair("Car Secondary", "color.car.secondary", "color.car.on_secondary"),
        TokenPair(
            "Car Secondary Container",
            "color.car.secondary_container",
            "color.car.on_secondary_container"
        ),
        TokenPair("Car Tertiary", "color.car.tertiary", "color.car.on_tertiary"),
        TokenPair(
            "Car Tertiary Container",
            "color.car.tertiary_container",
            "color.car.on_tertiary_container"
        ),
        TokenPair("Car Error", "color.car.error", "color.car.on_error"),
        TokenPair(
            "Car Error Container",
            "color.car.error_container",
            "color.car.on_error_container"
        ),
        TokenPair("Car Surface", "color.car.surface", "color.car.on_surface"),
        TokenPair(
            "Car Surface Variant",
            "color.car.surface_variant",
            "color.car.on_surface_variant"
        ),
        TokenPair(
            "Car Surface Inverse",
            "color.car.surface_inverse",
            "color.car.on_surface_inverse"
        ),
        TokenPair("Car Surface Container", "color.car.surface_container", "color.car.on_surface"),
        TokenPair(
            "Car Surface Container Low",
            "color.car.surface_container_low",
            "color.car.on_surface"
        ),
        TokenPair(
            "Car Surface Container Lowest",
            "color.car.surface_container_lowest",
            "color.car.on_surface"
        ),
        TokenPair(
            "Car Surface Container High",
            "color.car.surface_container_high",
            "color.car.on_surface"
        ),
        TokenPair(
            "Car Surface Container Highest",
            "color.car.surface_container_highest",
            "color.car.on_surface"
        ),
        TokenPair("Car Blue", "color.car.blue", "color.car.on_blue"),
        TokenPair("Car Blue Container", "color.car.blue_container", "color.car.on_blue_container"),
        TokenPair("Car Red", "color.car.red", "color.car.on_red"),
        TokenPair("Car Red Container", "color.car.red_container", "color.car.on_red_container"),
        TokenPair("Car Green", "color.car.green", "color.car.on_green"),
        TokenPair(
            "Car Green Container",
            "color.car.green_container",
            "color.car.on_green_container"
        ),
        TokenPair("Car Yellow", "color.car.yellow", "color.car.on_yellow"),
        TokenPair(
            "Car Yellow Container",
            "color.car.yellow_container",
            "color.car.on_yellow_container"
        )
    )

    // Create an empty Domain bypassing the "system:" prefixing behavior
    // using pure-Kotlin suppression of internal/invisible SDK constructors.
    @Suppress("INVISIBLE_REFERENCE", "INVISIBLE_MEMBER")
    private val NoneDomain = RemoteState.Domain(null)

    data class ShapeToken(
        val displayName: String,
        val tokenName: String
    )

    val SHAPE_TOKENS = listOf(
        ShapeToken("None", "car.shape.corner.none"),
        ShapeToken("Extra Small", "car.shape.corner.extra_small"),
        ShapeToken("Small", "car.shape.corner.small"),
        ShapeToken("Medium", "car.shape.corner.medium"),
        ShapeToken("Large", "car.shape.corner.large"),
        ShapeToken("Extra Large", "car.shape.corner.extra_large"),
        ShapeToken("Full", "car.shape.corner.full")
    )

    @Composable
    fun rememberSystemColor(name: String, fallback: Color): RemoteColor {
        Log.d(TAG, "rememberSystemColor called: name=$name")
        val domain = NoneDomain
        val base = rememberNamedRemoteColor(name, fallback, domain)
        return remember(base) {
            try {
                // Strip out the constantValueOrNull to force the system to evaluate the token ID
                // instead of short-circuiting to the literal fallback color.
                val field = base.javaClass.getDeclaredField("constantValueOrNull")
                field.isAccessible = true
                field.set(base, null)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to clear constant", e)
            }
            base
        }
    }

    @Composable
    fun RemoteModifier.backgroundWithToken(color: RemoteColor): RemoteModifier {
        return try {
            val bgModifierClass =
                Class.forName(
                    "androidx.compose.remote.creation.compose.modifier.BackgroundModifier"
                )
            val constructor = bgModifierClass.getDeclaredConstructor(RemoteColor::class.java)
            constructor.isAccessible = true
            val instance = constructor.newInstance(color) as RemoteModifier.Element
            this.then(instance)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to force BackgroundModifier", e)
            this.background(color)
        }
    }

    @Composable
    fun rememberSystemFloat(name: String, fallback: Float): RemoteFloat {
        Log.d(TAG, "rememberSystemFloat called: name=$name")
        val domain = NoneDomain
        val base = rememberNamedRemoteFloat(name, domain) { fallback.rf }
        return remember(base) {
            try {
                val field = base.javaClass.getDeclaredField("constantValueOrNull")
                field.isAccessible = true
                field.set(base, null)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to clear constant on Float", e)
            }
            base
        }
    }

    @Composable
    fun RemoteModifier.clipWithToken(shape: RemoteRoundedCornerShape): RemoteModifier {
        return try {
            val clipClass =
                Class.forName("androidx.compose.remote.creation.compose.modifier.ClipModifier")
            val constructor =
                clipClass.getDeclaredConstructor(
                    Class.forName("androidx.compose.remote.creation.compose.shapes.RemoteShape")
                )
            constructor.isAccessible = true
            val instance = constructor.newInstance(shape) as RemoteModifier.Element
            this.then(instance)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to force ClipModifier", e)
            this.clip(shape)
        }
    }

    @Composable
    fun Content(
        backgroundToken: String,
        textToken: String,
        shapeToken: String = "car.shape.corner.medium",
        backgroundFallback: Color = Color.Gray,
        textFallback: Color = Color.White,
        onClickActionId: Int? = null
    ) {
        val backgroundColor = rememberSystemColor(backgroundToken, backgroundFallback)
        val textColor = rememberSystemColor(textToken, textFallback)
        val cornerRadius = rememberSystemFloat(shapeToken, 0f)

        // Dummy box compiled at root level to force variables compilation at root.
        // Added clipWithToken to dummy Box as well to compile float cornerRadius at root!
        // Added verticalScroll when clickable to force document touch interest end-to-end!
        val dummyBase = RemoteModifier.size(0.rdp)
            .clipWithToken(RemoteRoundedCornerShape(cornerRadius))
            .backgroundWithToken(textColor)

        val dummyModifier = if (onClickActionId != null) {
            dummyBase.verticalScroll(rememberRemoteScrollState())
        } else {
            dummyBase
        }

        RemoteBox(modifier = dummyModifier)

        val baseModifier = RemoteModifier.fillMaxSize()
            .padding(16.rdp)
            .clipWithToken(RemoteRoundedCornerShape(cornerRadius))
            .backgroundWithToken(backgroundColor)

        // TODO: b/518914924 - Open configuration activity when widget is clicked
        val modifier = baseModifier

        RemoteBox(
            modifier = modifier,
            contentAlignment = RemoteAlignment.Center
        ) {
            RemoteText(RemoteString("Hello World!"), color = textColor)
        }
    }

    fun updatePreview(
        context: Context,
        scope: CoroutineScope,
        container: FrameLayout,
        backgroundToken: String,
        textToken: String,
        shapeToken: String = "car.shape.corner.medium",
        previewSize: Int
    ): Job {
        return scope.launch {
            try {
                val doc = captureSingleRemoteDocument(context) {
                    Content(
                        backgroundToken = backgroundToken,
                        textToken = textToken,
                        shapeToken = shapeToken,
                        backgroundFallback = Color.Gray,
                        textFallback = Color.White
                    )
                }

                val instructions = RemoteViews.DrawInstructions.Builder(listOf(doc.bytes)).build()
                val views = RemoteViews(instructions)

                CarRemoteComposeApplier.applyCarRemoteComposePlayer(views, context.packageName)

                val themedContext = Token.createOemStyledContext(context)

                val inflatedView = views.apply(themedContext, container)

                val dpToPx = (previewSize * themedContext.resources.displayMetrics.density).toInt()
                inflatedView.layoutParams = FrameLayout.LayoutParams(dpToPx, dpToPx).apply {
                    gravity = android.view.Gravity.CENTER
                }

                container.removeAllViews()
                container.addView(inflatedView)

                val player = inflatedView as?
                    com.android.internal.widget.remotecompose.player.RemoteComposePlayer
                if (player != null) {
                    Log.d(
                        TAG,
                        "Player named colors: " +
                            "${player.namedColors?.joinToString() ?: "null"}"
                    )
                    Log.d(
                        TAG,
                        "Player named floats: " +
                            "${player.namedFloats?.joinToString() ?: "null"}"
                    )
                } else {
                    Log.w(
                        TAG,
                        "Inflated view is not a RemoteComposePlayer " +
                            "(Class: ${inflatedView?.javaClass?.name ?: "null"})"
                    )
                }

                Log.d(
                    TAG,
                    "Preview updated successfully: bg=$backgroundToken, text=$textToken"
                )
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Log.e(TAG, "Failed to update preview", e)
            }
        }
    }
}
