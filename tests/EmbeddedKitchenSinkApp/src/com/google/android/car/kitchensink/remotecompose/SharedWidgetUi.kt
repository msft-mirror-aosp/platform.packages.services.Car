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
import android.car.Car
import android.car.VehicleAreaType
import android.car.widget.remotecompose.CarRemoteComposeApplier
import android.content.Context
import android.util.Log
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.compose.remote.creation.compose.ExperimentalRemoteCreationComposeApi
import androidx.compose.remote.creation.compose.action.Action
import androidx.compose.remote.creation.compose.capture.captureSingleRemoteDocument
import androidx.compose.remote.creation.compose.layout.RemoteAlignment
import androidx.compose.remote.creation.compose.layout.RemoteBox
import androidx.compose.remote.creation.compose.layout.RemoteCanvas
import androidx.compose.remote.creation.compose.layout.RemoteColumn
import androidx.compose.remote.creation.compose.layout.RemoteRow
import androidx.compose.remote.creation.compose.layout.RemoteSize
import androidx.compose.remote.creation.compose.layout.RemoteText
import androidx.compose.remote.creation.compose.modifier.RemoteModifier
import androidx.compose.remote.creation.compose.modifier.background
import androidx.compose.remote.creation.compose.modifier.clickable
import androidx.compose.remote.creation.compose.modifier.clip
import androidx.compose.remote.creation.compose.modifier.fillMaxSize
import androidx.compose.remote.creation.compose.modifier.padding
import androidx.compose.remote.creation.compose.modifier.size
import androidx.compose.remote.creation.compose.shapes.RemoteRoundedCornerShape
import androidx.compose.remote.creation.compose.state.RemoteColor
import androidx.compose.remote.creation.compose.state.RemoteFloat
import androidx.compose.remote.creation.compose.state.RemoteInt
import androidx.compose.remote.creation.compose.state.RemoteMutableFloatArray
import androidx.compose.remote.creation.compose.state.RemotePaint
import androidx.compose.remote.creation.compose.state.RemoteState
import androidx.compose.remote.creation.compose.state.RemoteString
import androidx.compose.remote.creation.compose.state.rdp
import androidx.compose.remote.creation.compose.state.rememberNamedRemoteColor
import androidx.compose.remote.creation.compose.state.rememberNamedRemoteFloat
import androidx.compose.remote.creation.compose.state.rememberNamedRemoteInt
import androidx.compose.remote.creation.compose.state.rf
import androidx.compose.remote.creation.compose.state.rsp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import com.android.car.oem.tokens.Token
import java.lang.reflect.Field
import java.text.DecimalFormat
import java.util.Collections
import java.util.HashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@SuppressLint("RestrictedApiAndroidX", "RestrictedApi")
@OptIn(ExperimentalRemoteCreationComposeApi::class)
object SharedWidgetUi {
    private const val TAG = "SharedWidgetUi"

    // Cached constructors for reflection workarounds to avoid class loading overhead during composition
    private val backgroundModifierConstructor by lazy {
        try {
            val clazz = Class.forName(
                "androidx.compose.remote.creation.compose.modifier.BackgroundModifier"
            )
            val constructor = clazz.getDeclaredConstructor(RemoteColor::class.java)
            constructor.isAccessible = true
            constructor
        } catch (e: Exception) {
            Log.e(TAG, "Failed to resolve BackgroundModifier constructor", e)
            null
        }
    }

    private val clipModifierConstructor by lazy {
        try {
            val clazz = Class.forName(
                "androidx.compose.remote.creation.compose.modifier.ClipModifier"
            )
            val shapeClazz = Class.forName(
                "androidx.compose.remote.creation.compose.shapes.RemoteShape"
            )
            val constructor = clazz.getDeclaredConstructor(shapeClazz)
            constructor.isAccessible = true
            constructor
        } catch (e: Exception) {
            Log.e(TAG, "Failed to resolve ClipModifier constructor", e)
            null
        }
    }

    // Cache resolved Field references to eliminate hierarchy traversal overhead during composition
    private val fieldCache = Collections.synchronizedMap(HashMap<Class<*>, Field?>())
    const val DEFAULT_BG_TOKEN = "color.car.surface_container_high"
    const val DEFAULT_TEXT_TOKEN = "color.car.on_surface"
    const val DEFAULT_SHAPE_TOKEN = "car.shape.corner.medium"

    // Static named constants to eliminate hardcoded magic numeric fallback literals
    const val FALLBACK_BATTERY = -1.0f
    const val FALLBACK_FUEL = -1.0f
    const val FALLBACK_RANGE = -1.0f
    const val FALLBACK_SPEED = -999.0f
    const val FALLBACK_GEAR = -1f
    const val FALLBACK_TEMP = -999.9f
    const val FALLBACK_TOGGLE = -1f

    // Static named string constants for VHAL keys to avoid magic duplicate literals
    const val KEY_SPEED = "car.vhal.speed"
    const val KEY_SPEED_DISPLAY = "car.vhal.speed_display"
    const val KEY_EV_BATTERY_LEVEL = "car.vhal.ev_battery_level"
    const val KEY_FUEL_LEVEL = "car.vhal.fuel_level"
    const val KEY_RANGE_REMAINING = "car.vhal.range_remaining"
    const val KEY_EV_CHARGE_TIME_REMAINING = "car.vhal.ev_charge_time_remaining"
    const val KEY_OUTSIDE_TEMPERATURE = "car.vhal.outside_temperature"
    const val KEY_HVAC_TEMPERATURE_SET = "car.vhal.hvac_temperature_set"
    const val KEY_CURRENT_GEAR = "car.vhal.current_gear"
    const val KEY_GEAR_SELECTION = "car.vhal.gear_selection"
    const val KEY_DOOR_LOCK = "car.vhal.door_lock"
    const val KEY_HVAC_AC_ON = "car.vhal.hvac_ac_on"
    const val KEY_HVAC_AUTO_ON = "car.vhal.hvac_auto_on"
    const val KEY_HVAC_POWER_ON = "car.vhal.hvac_power_on"
    const val KEY_CRUISE_CONTROL_ENABLED = "car.vhal.cruise_control_enabled"

    data class PropertyToken(
        val displayName: String,
        val tokenName: String,
        val shortDescription: String,
        val numericFallback: Float,
        val isFloat: Boolean,
        val unit: String = "",
        val areaType: Int = VehicleAreaType.VEHICLE_AREA_TYPE_GLOBAL
    ) {
        val dummyValue: String
            get() = if (tokenName == "none") {
                ""
            } else if (numericFallback % 1.0f == 0.0f) {
                "${numericFallback.toInt()}$unit"
            } else {
                "$numericFallback$unit"
            }
    }

    val PROPERTY_TOKENS = listOf(
        PropertyToken("None (Hello World)", "none", "Hello World!", 0f, true, ""),
        PropertyToken(
            "EV Battery Level",
            KEY_EV_BATTERY_LEVEL,
            "Battery Level",
            FALLBACK_BATTERY,
            true,
            " Wh"
        ),
        PropertyToken(
            "Fuel Level",
            KEY_FUEL_LEVEL,
            "Fuel Level",
            FALLBACK_FUEL,
            true,
            " mL"
        ),
        PropertyToken(
            "Range Remaining",
            KEY_RANGE_REMAINING,
            "Range",
            FALLBACK_RANGE,
            true,
            " m"
        ),
        PropertyToken(
            "Speed (Display)",
            KEY_SPEED_DISPLAY,
            "Speed (Display)",
            FALLBACK_SPEED,
            true,
            " m/s"
        ),
        PropertyToken("Speed", KEY_SPEED, "Speed", FALLBACK_SPEED, true, " m/s"),
        PropertyToken(
            "Current Gear",
            KEY_CURRENT_GEAR,
            "Gear",
            FALLBACK_GEAR,
            false,
            ""
        ),
        PropertyToken(
            "Gear Selection",
            KEY_GEAR_SELECTION,
            "Selected Gear",
            FALLBACK_GEAR,
            false,
            ""
        ),
        PropertyToken(
            "EV Charge Time Remaining",
            KEY_EV_CHARGE_TIME_REMAINING,
            "Charge Time",
            FALLBACK_RANGE,
            true,
            "s"
        ),
        PropertyToken(
            "HVAC Temp Set",
            KEY_HVAC_TEMPERATURE_SET,
            "HVAC Temp",
            FALLBACK_TEMP,
            true,
            "°C",
            VehicleAreaType.VEHICLE_AREA_TYPE_SEAT
        ),
        PropertyToken(
            "HVAC AC On",
            KEY_HVAC_AC_ON,
            "HVAC AC",
            FALLBACK_TOGGLE,
            false,
            "",
            VehicleAreaType.VEHICLE_AREA_TYPE_SEAT
        ),
        PropertyToken(
            "HVAC Auto On",
            KEY_HVAC_AUTO_ON,
            "HVAC Auto",
            FALLBACK_TOGGLE,
            false,
            "",
            VehicleAreaType.VEHICLE_AREA_TYPE_SEAT
        ),
        PropertyToken(
            "HVAC Power On",
            KEY_HVAC_POWER_ON,
            "HVAC Power",
            FALLBACK_TOGGLE,
            false,
            "",
            VehicleAreaType.VEHICLE_AREA_TYPE_SEAT
        ),
        PropertyToken(
            "Outside Temperature",
            KEY_OUTSIDE_TEMPERATURE,
            "Outside Temp",
            FALLBACK_TEMP,
            true,
            "°C"
        ),
        PropertyToken(
            "Door Lock",
            KEY_DOOR_LOCK,
            "Doors",
            FALLBACK_TOGGLE,
            false,
            "",
            VehicleAreaType.VEHICLE_AREA_TYPE_DOOR
        ),
        PropertyToken(
            "Cruise Control Enabled",
            KEY_CRUISE_CONTROL_ENABLED,
            "Cruise Control",
            FALLBACK_TOGGLE,
            false,
            ""
        )
    )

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

    fun getBasePropertyToken(token: String): String {
        return PROPERTY_TOKENS.firstOrNull {
            it.tokenName != "none" &&
                (token == it.tokenName || token.startsWith("${it.tokenName}."))
        }?.tokenName ?: token
    }

    fun isZonedVhalProperty(tokenName: String): Boolean {
        val baseToken = getBasePropertyToken(tokenName)
        return PROPERTY_TOKENS.firstOrNull {
            it.tokenName == baseToken
        }?.areaType != VehicleAreaType.VEHICLE_AREA_TYPE_GLOBAL
    }

    fun getRequiredPermission(tokenName: String): String? {
        val baseToken = getBasePropertyToken(tokenName)
        return when (baseToken) {
            KEY_EV_BATTERY_LEVEL,
            KEY_FUEL_LEVEL,
            KEY_RANGE_REMAINING,
            KEY_EV_CHARGE_TIME_REMAINING ->
                Car.PERMISSION_ENERGY
            KEY_SPEED, KEY_SPEED_DISPLAY ->
                Car.PERMISSION_SPEED
            else -> null
        }
    }

    data class AreaOption(
        val displayName: String,
        val suffix: String
    )

    val SEAT_AREA_OPTIONS = listOf(
        // Clean Logical Aliases (Driver/Passenger)
        AreaOption("Driver Seat", "driver"),
        AreaOption("Passenger Seat", "passenger"),
        AreaOption("Rear Left Seat", "rear_left"),
        AreaOption("Rear Right Seat", "rear_right"),

        // Raw AOSP Seat Physical Suffixes
        AreaOption("Row 1 Left Seat", "row_1_left"),
        AreaOption("Row 1 Right Seat", "row_1_right"),
        AreaOption("Row 2 Left Seat", "row_2_left"),
        AreaOption("Row 2 Right Seat", "row_2_right"),
        AreaOption("Row 2 Center Seat", "row_2_center"),
        AreaOption("Global Seats", "global")
    )

    val DOOR_AREA_OPTIONS = listOf(
        // Clean Logical Aliases (Driver/Passenger)
        AreaOption("Driver Door", "driver"),
        AreaOption("Passenger Door", "passenger"),
        AreaOption("Rear Left Door", "rear_left"),
        AreaOption("Rear Right Door", "rear_right"),

        // Raw AOSP Door Physical Suffixes
        AreaOption("Row 1 Left Door", "row_1_left"),
        AreaOption("Row 1 Right Door", "row_1_right"),
        AreaOption("Row 2 Left Door", "row_2_left"),
        AreaOption("Row 2 Right Door", "row_2_right"),
        AreaOption("Global Doors", "global")
    )

    fun getAreaOptions(tokenName: String): List<AreaOption> {
        val baseToken = getBasePropertyToken(tokenName)
        val token = PROPERTY_TOKENS.firstOrNull { it.tokenName == baseToken }
        return when (token?.areaType) {
            VehicleAreaType.VEHICLE_AREA_TYPE_DOOR -> DOOR_AREA_OPTIONS
            VehicleAreaType.VEHICLE_AREA_TYPE_SEAT -> SEAT_AREA_OPTIONS
            else -> emptyList()
        }
    }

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
    fun rememberColor(name: String, fallback: Color): RemoteColor {
        val domain = NoneDomain
        val base = rememberNamedRemoteColor(name, fallback, domain)
        return remember(base) {
            Log.d(TAG, "rememberColor called: name=$name")
            clearConstantValue(base)
            base
        }
    }

    // TODO(b/499049643): Remove reflection workaround once public background extension is fixed.
    @Composable
    fun RemoteModifier.backgroundWithToken(color: RemoteColor): RemoteModifier {
        val constructor = backgroundModifierConstructor
        return if (constructor != null) {
            try {
                val instance = constructor.newInstance(color) as RemoteModifier.Element
                this.then(instance)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to instantiate BackgroundModifier using cached constructor", e)
                this.background(color)
            }
        } else {
            this.background(color)
        }
    }

    @Composable
    fun rememberFloat(name: String, fallback: Float): RemoteFloat {
        Log.d(TAG, "rememberFloat called: name=$name")
        val domain = NoneDomain
        val base = rememberNamedRemoteFloat(name, domain) { fallback.rf }
        return remember(base) {
            clearConstantValue(base)
            base
        }
    }

    @Composable
    fun rememberInt(name: String, fallback: Int): RemoteInt {
        Log.d(TAG, "rememberInt called: name=$name")
        val domain = NoneDomain
        val base = rememberNamedRemoteInt(name, fallback, domain)
        return remember(base) {
            clearConstantValue(base)
            base
        }
    }

    private fun clearConstantValue(variable: Any) {
        val clazz = variable.javaClass
        try {
            val field: Field? = if (fieldCache.containsKey(clazz)) {
                fieldCache[clazz]
            } else {
                var currentClazz: Class<*>? = clazz
                var resolvedField: Field? = null
                while (currentClazz != null) {
                    try {
                        resolvedField = currentClazz.getDeclaredField("constantValueOrNull")
                        resolvedField.isAccessible = true
                        break
                    } catch (e: NoSuchFieldException) {
                        currentClazz = currentClazz.superclass
                    }
                }
                fieldCache[clazz] = resolvedField
                resolvedField
            }

            if (field != null) {
                field.set(variable, null)
            } else {
                Log.w(TAG, "Field constantValueOrNull not found in hierarchy of ${clazz.name}")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to clear constantValueOrNull on ${clazz.name}", e)
        }
    }

    // TODO(b/499049643): Remove reflection workaround once public clip extension is fixed.
    @Composable
    fun RemoteModifier.clipWithToken(shape: RemoteRoundedCornerShape): RemoteModifier {
        val constructor = clipModifierConstructor
        return if (constructor != null) {
            try {
                val instance = constructor.newInstance(shape) as RemoteModifier.Element
                this.then(instance)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to instantiate ClipModifier using cached constructor", e)
                this.clip(shape)
            }
        } else {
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
        onClickActionId: Int? = null,
        onClickAction: Action? = null,
        labelText: String = "Hello World!",
        propertyToken: String = "none"
    ) {
        val backgroundColor = rememberColor(backgroundToken, backgroundFallback)
        val textColor = rememberColor(textToken, textFallback)
        val cornerRadius = rememberFloat(shapeToken, 0f)

        // Declare all VHAL variables at root scope to force dynamic root-level index registration
        val speed = rememberFloat(KEY_SPEED, FALLBACK_SPEED)
        val speedDisplay = rememberFloat(KEY_SPEED_DISPLAY, FALLBACK_SPEED)
        val evBattery = rememberFloat(KEY_EV_BATTERY_LEVEL, FALLBACK_BATTERY)
        val fuelLevel = rememberFloat(KEY_FUEL_LEVEL, FALLBACK_FUEL)
        val range = rememberFloat(KEY_RANGE_REMAINING, FALLBACK_RANGE)
        val evChargeTime = rememberFloat(KEY_EV_CHARGE_TIME_REMAINING, FALLBACK_RANGE)
        val outsideTemp = rememberFloat(KEY_OUTSIDE_TEMPERATURE, FALLBACK_TEMP)
        val hvacTemp = rememberFloat(
            if (propertyToken.startsWith(
                    KEY_HVAC_TEMPERATURE_SET
                )) {
                    propertyToken
                } else {
                    KEY_HVAC_TEMPERATURE_SET
                },
            FALLBACK_TEMP
        )
        val currentGear = rememberInt(KEY_CURRENT_GEAR, FALLBACK_GEAR.toInt())
        val gearSelection = rememberInt(KEY_GEAR_SELECTION, FALLBACK_GEAR.toInt())
        val doorLock = rememberInt(
            if (propertyToken.startsWith(KEY_DOOR_LOCK)) propertyToken else KEY_DOOR_LOCK,
            FALLBACK_TOGGLE.toInt()
        )
        val hvacAc = rememberInt(
            if (propertyToken.startsWith(KEY_HVAC_AC_ON)) propertyToken else KEY_HVAC_AC_ON,
            FALLBACK_TOGGLE.toInt()
        )
        val hvacAuto = rememberInt(
            if (propertyToken.startsWith(KEY_HVAC_AUTO_ON)) propertyToken else KEY_HVAC_AUTO_ON,
            FALLBACK_TOGGLE.toInt()
        )
        val hvacPower = rememberInt(
            if (propertyToken.startsWith(KEY_HVAC_POWER_ON)) propertyToken else KEY_HVAC_POWER_ON,
            FALLBACK_TOGGLE.toInt()
        )
        val cruiseControl = rememberInt(KEY_CRUISE_CONTROL_ENABLED, FALLBACK_TOGGLE.toInt())

        // Dummy container to force serialization of all VHAL variables by drawing
        // them using RemoteCanvas to preserve their variable bindings.
        // TODO(b/499049643): Replace this fragile array-indexing workaround with a safe cast
        // once the library supports direct RemoteInt to RemoteFloat conversion.
        // We use an optimized array size of 500 with a small offset of 10 to cover all valid VHAL
        // integer values (gears -1 to 6, toggles 0/1) while keeping the serialized document payload tiny.
        val dummyPaint = remember { RemotePaint() }
        val dummyArray = remember { RemoteMutableFloatArray(500) }
        val offset = 10
        RemoteCanvas(modifier = RemoteModifier.size(0.rdp)) {
            // Float variables
            drawRect(dummyPaint, size = RemoteSize(speed, 0.rf))
            drawRect(dummyPaint, size = RemoteSize(speedDisplay, 0.rf))
            drawRect(dummyPaint, size = RemoteSize(evBattery, 0.rf))
            drawRect(dummyPaint, size = RemoteSize(fuelLevel, 0.rf))
            drawRect(dummyPaint, size = RemoteSize(range, 0.rf))
            drawRect(dummyPaint, size = RemoteSize(evChargeTime, 0.rf))
            drawRect(dummyPaint, size = RemoteSize(outsideTemp, 0.rf))
            drawRect(dummyPaint, size = RemoteSize(hvacTemp, 0.rf))

            // Int variables
            drawRect(dummyPaint, size = RemoteSize(dummyArray[currentGear + offset], 0.rf))
            drawRect(dummyPaint, size = RemoteSize(dummyArray[gearSelection + offset], 0.rf))
            drawRect(dummyPaint, size = RemoteSize(dummyArray[doorLock + offset], 0.rf))
            drawRect(dummyPaint, size = RemoteSize(dummyArray[hvacAc + offset], 0.rf))
            drawRect(dummyPaint, size = RemoteSize(dummyArray[hvacAuto + offset], 0.rf))
            drawRect(dummyPaint, size = RemoteSize(dummyArray[hvacPower + offset], 0.rf))
            drawRect(dummyPaint, size = RemoteSize(dummyArray[cruiseControl + offset], 0.rf))
        }

        val baseModifier = RemoteModifier.fillMaxSize()
            .padding(16.rdp)
            .clipWithToken(RemoteRoundedCornerShape(cornerRadius))
            .backgroundWithToken(backgroundColor)

        val modifier = if (onClickAction != null) {
            baseModifier.clickable(onClickAction)
        } else {
            baseModifier
        }

        RemoteBox(
            modifier = modifier,
            contentAlignment = RemoteAlignment.Center
        ) {
            if (propertyToken == "none") {
                RemoteText(RemoteString(labelText), color = textColor)
            } else {
                val cleanPropertyToken = getBasePropertyToken(propertyToken)

                RemoteColumn(
                    modifier = RemoteModifier.padding(8.rdp),
                    horizontalAlignment = RemoteAlignment.CenterHorizontally
                ) {
                    val token = PROPERTY_TOKENS.firstOrNull { it.tokenName == cleanPropertyToken }
                    val desc = token?.shortDescription ?: ""

                    val suffixIndex = propertyToken.lastIndexOf('.')
                    val suffix = if (suffixIndex != -1) {
                        propertyToken.substring(
                            suffixIndex + 1
                        )
                    } else {
                        ""
                    }
                    val options = getAreaOptions(cleanPropertyToken)
                    val areaName = options.firstOrNull { it.suffix == suffix }?.displayName
                    val displayDesc = desc

                    // 1. VHAL Property Description on top
                    RemoteText(
                        RemoteString(displayDesc),
                        textColor,
                        14.rsp
                    )

                    // 2. Target Cockpit Zone Name stacked vertically below it
                    if (areaName != null) {
                        RemoteBox(modifier = RemoteModifier.size(2.rdp))
                        RemoteText(
                            RemoteString(areaName),
                            textColor,
                            11.rsp
                        )
                    }

                    // Spatial padding
                    RemoteBox(modifier = RemoteModifier.size(4.rdp))

                    // 3. Emphasized value row directly below it
                    RemoteRow(
                        modifier = RemoteModifier.padding(top = 4.rdp),
                        verticalAlignment = RemoteAlignment.CenterVertically
                    ) {
                        val valueString: RemoteString? = when (cleanPropertyToken) {
                            KEY_SPEED -> speed.toRemoteString(DecimalFormat("0"))
                            KEY_SPEED_DISPLAY -> speedDisplay.toRemoteString(DecimalFormat("0"))
                            KEY_EV_BATTERY_LEVEL -> evBattery.toRemoteString(DecimalFormat("0"))
                            KEY_FUEL_LEVEL -> fuelLevel.toRemoteString(DecimalFormat("0"))
                            KEY_RANGE_REMAINING -> range.toRemoteString(DecimalFormat("0"))
                            KEY_EV_CHARGE_TIME_REMAINING -> evChargeTime.toRemoteString(
                                DecimalFormat("0")
                            )
                            KEY_OUTSIDE_TEMPERATURE -> outsideTemp.toRemoteString(
                                DecimalFormat("0.0")
                            )
                            KEY_HVAC_TEMPERATURE_SET -> hvacTemp.toRemoteString(
                                DecimalFormat("0.0")
                            )
                            KEY_CURRENT_GEAR -> currentGear.toRemoteString(DecimalFormat("0"))
                            KEY_GEAR_SELECTION -> gearSelection.toRemoteString(DecimalFormat("0"))
                            KEY_DOOR_LOCK -> doorLock.toRemoteString(DecimalFormat("0"))
                            KEY_HVAC_AC_ON -> hvacAc.toRemoteString(DecimalFormat("0"))
                            KEY_HVAC_AUTO_ON -> hvacAuto.toRemoteString(DecimalFormat("0"))
                            KEY_HVAC_POWER_ON -> hvacPower.toRemoteString(DecimalFormat("0"))
                            KEY_CRUISE_CONTROL_ENABLED -> cruiseControl.toRemoteString(
                                DecimalFormat("0")
                            )
                            else -> null
                        }

                        if (valueString != null) {
                            RemoteText(valueString, textColor, 32.rsp)
                        } else {
                            RemoteText(RemoteString("ERROR"), textColor, 20.rsp)
                        }
                        if (token != null && token.unit.isNotEmpty()) {
                            RemoteBox(modifier = RemoteModifier.size(2.rdp))
                            RemoteText(
                                RemoteString(token.unit),
                                textColor,
                                16.rsp,
                                modifier = RemoteModifier.padding(bottom = 2.rdp)
                            )
                        }
                    }
                }
            }
        }
    }

    fun updatePreview(
        context: Context,
        scope: CoroutineScope,
        container: FrameLayout,
        backgroundToken: String,
        textToken: String,
        shapeToken: String = "car.shape.corner.medium",
        labelText: String = "Hello World!",
        propertyToken: String = "none",
        previewSize: Int
    ): Job {
        return scope.launch {
            try {
                val doc = withContext(Dispatchers.Default) {
                    captureSingleRemoteDocument(context) {
                        Content(
                            backgroundToken = backgroundToken,
                            textToken = textToken,
                            shapeToken = shapeToken,
                            backgroundFallback = Color.Gray,
                            textFallback = Color.White,
                            labelText = labelText,
                            propertyToken = propertyToken
                        )
                    }
                }

                val instructions = RemoteViews.DrawInstructions.Builder(listOf(doc.bytes)).build()
                val views = RemoteViews(instructions)

                CarRemoteComposeApplier.applyCarRemoteComposePlayer(views, context.packageName)

                val themedContext = Token.createOemStyledContext(context)

                val inflatedView = views.apply(themedContext, container)

                inflatedView.layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )

                container.removeAllViews()
                container.addView(inflatedView)

                val player = inflatedView as?
                    com.android.internal.widget.remotecompose.player.RemoteComposePlayer
                if (player != null) {
                    Log.d(
                        TAG,
                        "Player named colors: " +
                            (player.namedColors?.joinToString() ?: "null")
                    )
                    Log.d(
                        TAG,
                        "Player named floats: " +
                            (player.namedFloats?.joinToString() ?: "null")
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
