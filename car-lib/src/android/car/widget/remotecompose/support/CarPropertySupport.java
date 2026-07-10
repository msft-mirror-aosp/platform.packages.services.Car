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

package android.car.widget.remotecompose.support;

import android.annotation.Hide;
import android.annotation.NonNull;
import android.car.Car;
import android.car.VehicleAreaDoor;
import android.car.VehicleAreaSeat;
import android.car.VehicleAreaType;
import android.car.VehiclePropertyIds;
import android.car.builtin.os.BuildHelper;
import android.car.builtin.remotecompose.CarRemoteComposeDocumentBridge;
import android.car.builtin.remotecompose.CarRemoteComposeDocumentLifecycleListener;
import android.car.hardware.CarPropertyConfig;
import android.car.hardware.CarPropertyValue;
import android.car.hardware.property.CarPropertyManager;
import android.car.hardware.property.Subscription;
import android.content.Context;
import android.content.pm.PackageManager;
import android.util.ArrayMap;
import android.util.ArraySet;
import android.util.Log;

import com.android.internal.annotations.VisibleForTesting;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Extension to bridge Car Properties to RemoteCompose.
 * Helper class bridging Car Properties to RemoteCompose document variables.
 */
@Hide
public final class CarPropertySupport implements CarRemoteComposeDocumentLifecycleListener {
    private static final String TAG = "CarPropertySupport";
    private static final boolean DEBUG = BuildHelper.isDebuggableBuild()
            || BuildHelper.isEngBuild();
    private static final long GET_PROPERTIES_ASYNC_TIMEOUT_MS = 2000L;

    // Friendly zone suffixes used in Remote Compose layout variables (e.g., "rear_left", "driver")
    private static final String ZONE_GLOBAL = "global";
    private static final String ZONE_DRIVER = "driver";
    private static final String ZONE_PASSENGER = "passenger";
    private static final String ZONE_REAR_LEFT = "rear_left";
    private static final String ZONE_REAR_RIGHT = "rear_right";

    private static final String ZONE_ROW2_LEFT = "row2_left";
    private static final String ZONE_ROW2_RIGHT = "row2_right";
    private static final String ZONE_ROW2_CENTER = "row2_center";
    private static final String ZONE_DOOR_HOOD = "hood";
    private static final String ZONE_DOOR_REAR = "rear";

    private static final String ZONE_ROW3_LEFT = "row3_left";
    private static final String ZONE_ROW3_RIGHT = "row3_right";
    private static final String ZONE_ROW3_CENTER = "row3_center";

    // Strict AOSP physical area names supported for compatibility/strictness
    // (e.g., "seat_row_2_left")
    private static final String CONST_SEAT_ROW_1_LEFT = "seat_row_1_left";
    private static final String CONST_SEAT_ROW_1_RIGHT = "seat_row_1_right";
    private static final String CONST_SEAT_ROW_1_CENTER = "seat_row_1_center";
    private static final String CONST_SEAT_ROW_2_LEFT = "seat_row_2_left";
    private static final String CONST_SEAT_ROW_2_RIGHT = "seat_row_2_right";
    private static final String CONST_SEAT_ROW_2_CENTER = "seat_row_2_center";
    private static final String CONST_SEAT_ROW_3_LEFT = "seat_row_3_left";
    private static final String CONST_SEAT_ROW_3_RIGHT = "seat_row_3_right";
    private static final String CONST_SEAT_ROW_3_CENTER = "seat_row_3_center";

    private static final String CONST_DOOR_ROW_1_LEFT = "door_row_1_left";
    private static final String CONST_DOOR_ROW_1_RIGHT = "door_row_1_right";
    private static final String CONST_DOOR_ROW_2_LEFT = "door_row_2_left";
    private static final String CONST_DOOR_ROW_2_RIGHT = "door_row_2_right";
    private static final String CONST_DOOR_ROW_3_LEFT = "door_row_3_left";
    private static final String CONST_DOOR_ROW_3_RIGHT = "door_row_3_right";
    private static final String CONST_DOOR_HOOD = "door_hood";
    private static final String CONST_DOOR_REAR = "door_rear";

    /**
     * Internal metadata structure defining vehicle property mapping attributes.
     *
     * @param id the VHAL property ID.
     * @param permission the required Android permission.
     * @param areaType the vehicle area type.
     */
    @Hide
    @VisibleForTesting(visibility = VisibleForTesting.Visibility.PACKAGE)
    public record PropertyInfo(int id, String permission, int areaType) {}

    /**
     * Retrieves the corresponding {@link PropertyInfo} metadata for a given variable name.
     *
     * @param varName the RemoteCompose document variable name.
     * @return the resolved {@link PropertyInfo}, or {@code null} if not supported.
     */
    @Hide
    @VisibleForTesting(visibility = VisibleForTesting.Visibility.PACKAGE)
    public static PropertyInfo getPropertyInfo(String varName) {
        return sMapping.get(varName);
    }

    private static final Map<String, PropertyInfo> sMapping = Map.ofEntries(
            Map.entry("car.vhal.ev_battery_level", new PropertyInfo(
                    VehiclePropertyIds.EV_BATTERY_LEVEL, Car.PERMISSION_ENERGY,
                    VehicleAreaType.VEHICLE_AREA_TYPE_GLOBAL)),
            Map.entry("car.vhal.fuel_level", new PropertyInfo(
                    VehiclePropertyIds.FUEL_LEVEL, Car.PERMISSION_ENERGY,
                    VehicleAreaType.VEHICLE_AREA_TYPE_GLOBAL)),
            Map.entry("car.vhal.range_remaining", new PropertyInfo(
                    VehiclePropertyIds.RANGE_REMAINING, Car.PERMISSION_ENERGY,
                    VehicleAreaType.VEHICLE_AREA_TYPE_GLOBAL)),
            Map.entry("car.vhal.speed_display", new PropertyInfo(
                    VehiclePropertyIds.PERF_VEHICLE_SPEED_DISPLAY, Car.PERMISSION_SPEED,
                    VehicleAreaType.VEHICLE_AREA_TYPE_GLOBAL)),
            Map.entry("car.vhal.speed", new PropertyInfo(
                    VehiclePropertyIds.PERF_VEHICLE_SPEED, Car.PERMISSION_SPEED,
                    VehicleAreaType.VEHICLE_AREA_TYPE_GLOBAL)),
            Map.entry("car.vhal.current_gear", new PropertyInfo(
                    VehiclePropertyIds.CURRENT_GEAR, Car.PERMISSION_POWERTRAIN,
                    VehicleAreaType.VEHICLE_AREA_TYPE_GLOBAL)),
            Map.entry("car.vhal.gear_selection", new PropertyInfo(
                    VehiclePropertyIds.GEAR_SELECTION, Car.PERMISSION_POWERTRAIN,
                    VehicleAreaType.VEHICLE_AREA_TYPE_GLOBAL)),
            Map.entry("car.vhal.ev_charge_time_remaining", new PropertyInfo(
                    VehiclePropertyIds.EV_CHARGE_TIME_REMAINING, Car.PERMISSION_ENERGY,
                    VehicleAreaType.VEHICLE_AREA_TYPE_GLOBAL)),
            Map.entry("car.vhal.hvac_temperature_set", new PropertyInfo(
                    VehiclePropertyIds.HVAC_TEMPERATURE_SET,
                    Car.PERMISSION_CONTROL_CAR_CLIMATE,
                    VehicleAreaType.VEHICLE_AREA_TYPE_SEAT)),
            Map.entry("car.vhal.hvac_ac_on", new PropertyInfo(
                    VehiclePropertyIds.HVAC_AC_ON, Car.PERMISSION_CONTROL_CAR_CLIMATE,
                    VehicleAreaType.VEHICLE_AREA_TYPE_SEAT)),
            Map.entry("car.vhal.hvac_auto_on", new PropertyInfo(
                    VehiclePropertyIds.HVAC_AUTO_ON, Car.PERMISSION_CONTROL_CAR_CLIMATE,
                    VehicleAreaType.VEHICLE_AREA_TYPE_SEAT)),
            Map.entry("car.vhal.hvac_power_on", new PropertyInfo(
                    VehiclePropertyIds.HVAC_POWER_ON, Car.PERMISSION_CONTROL_CAR_CLIMATE,
                    VehicleAreaType.VEHICLE_AREA_TYPE_SEAT)),
            Map.entry("car.vhal.outside_temperature", new PropertyInfo(
                    VehiclePropertyIds.ENV_OUTSIDE_TEMPERATURE,
                    Car.PERMISSION_EXTERIOR_ENVIRONMENT,
                    VehicleAreaType.VEHICLE_AREA_TYPE_GLOBAL)),
            Map.entry("car.vhal.door_lock", new PropertyInfo(
                    VehiclePropertyIds.DOOR_LOCK, Car.PERMISSION_CONTROL_CAR_DOORS,
                    VehicleAreaType.VEHICLE_AREA_TYPE_DOOR)),
            Map.entry("car.vhal.cruise_control_enabled", new PropertyInfo(
                    VehiclePropertyIds.CRUISE_CONTROL_ENABLED,
                    Car.PERMISSION_READ_ADAS_SETTINGS,
                    VehicleAreaType.VEHICLE_AREA_TYPE_GLOBAL))
    );

    // Maps seat zone tokens to physical area IDs
    private static final Map<String, Integer> sSeatAreaMapping = Map.ofEntries(
            Map.entry(ZONE_REAR_LEFT, VehicleAreaSeat.SEAT_ROW_2_LEFT),
            Map.entry(ZONE_ROW2_LEFT, VehicleAreaSeat.SEAT_ROW_2_LEFT),
            Map.entry(CONST_SEAT_ROW_2_LEFT, VehicleAreaSeat.SEAT_ROW_2_LEFT),
            Map.entry(ZONE_REAR_RIGHT, VehicleAreaSeat.SEAT_ROW_2_RIGHT),
            Map.entry(ZONE_ROW2_RIGHT, VehicleAreaSeat.SEAT_ROW_2_RIGHT),
            Map.entry(CONST_SEAT_ROW_2_RIGHT, VehicleAreaSeat.SEAT_ROW_2_RIGHT),
            Map.entry(ZONE_ROW2_CENTER, VehicleAreaSeat.SEAT_ROW_2_CENTER),
            Map.entry(CONST_SEAT_ROW_2_CENTER, VehicleAreaSeat.SEAT_ROW_2_CENTER),
            Map.entry(ZONE_ROW3_LEFT, VehicleAreaSeat.SEAT_ROW_3_LEFT),
            Map.entry(CONST_SEAT_ROW_3_LEFT, VehicleAreaSeat.SEAT_ROW_3_LEFT),
            Map.entry(ZONE_ROW3_RIGHT, VehicleAreaSeat.SEAT_ROW_3_RIGHT),
            Map.entry(CONST_SEAT_ROW_3_RIGHT, VehicleAreaSeat.SEAT_ROW_3_RIGHT),
            Map.entry(ZONE_ROW3_CENTER, VehicleAreaSeat.SEAT_ROW_3_CENTER),
            Map.entry(CONST_SEAT_ROW_3_CENTER, VehicleAreaSeat.SEAT_ROW_3_CENTER),
            Map.entry(CONST_SEAT_ROW_1_LEFT, VehicleAreaSeat.SEAT_ROW_1_LEFT),
            Map.entry(CONST_SEAT_ROW_1_RIGHT, VehicleAreaSeat.SEAT_ROW_1_RIGHT),
            Map.entry(CONST_SEAT_ROW_1_CENTER, VehicleAreaSeat.SEAT_ROW_1_CENTER)
    );

    // Maps door zone tokens to physical area IDs
    private static final Map<String, Integer> sDoorAreaMapping = Map.ofEntries(
            Map.entry(ZONE_REAR_LEFT, VehicleAreaDoor.DOOR_ROW_2_LEFT),
            Map.entry(ZONE_ROW2_LEFT, VehicleAreaDoor.DOOR_ROW_2_LEFT),
            Map.entry(CONST_DOOR_ROW_2_LEFT, VehicleAreaDoor.DOOR_ROW_2_LEFT),
            Map.entry(ZONE_REAR_RIGHT, VehicleAreaDoor.DOOR_ROW_2_RIGHT),
            Map.entry(ZONE_ROW2_RIGHT, VehicleAreaDoor.DOOR_ROW_2_RIGHT),
            Map.entry(CONST_DOOR_ROW_2_RIGHT, VehicleAreaDoor.DOOR_ROW_2_RIGHT),
            Map.entry(ZONE_ROW3_LEFT, VehicleAreaDoor.DOOR_ROW_3_LEFT),
            Map.entry(CONST_DOOR_ROW_3_LEFT, VehicleAreaDoor.DOOR_ROW_3_LEFT),
            Map.entry(ZONE_ROW3_RIGHT, VehicleAreaDoor.DOOR_ROW_3_RIGHT),
            Map.entry(CONST_DOOR_ROW_3_RIGHT, VehicleAreaDoor.DOOR_ROW_3_RIGHT),
            Map.entry(ZONE_DOOR_HOOD, VehicleAreaDoor.DOOR_HOOD),
            Map.entry(CONST_DOOR_HOOD, VehicleAreaDoor.DOOR_HOOD),
            Map.entry(ZONE_DOOR_REAR, VehicleAreaDoor.DOOR_REAR),
            Map.entry(CONST_DOOR_REAR, VehicleAreaDoor.DOOR_REAR),
            Map.entry(CONST_DOOR_ROW_1_LEFT, VehicleAreaDoor.DOOR_ROW_1_LEFT),
            Map.entry(CONST_DOOR_ROW_1_RIGHT, VehicleAreaDoor.DOOR_ROW_1_RIGHT)
    );

    private record PropertyKey(int propId, int areaId) {}

    // Maps composite VHAL PropertyKey (Property ID + Area ID) to all bound RemoteCompose variable
    // names. This handles 1-to-many bindings (e.g., car.vhal.speed and car.vhal.speed.driver both
    // receiving global areaId = 0 updates) without duplicate binder IPC subscriptions.
    private final Map<PropertyKey, List<String>> mKeyToVarName = new ArrayMap<>();
    private int mDriverSeatId = -1; // Undefined default
    private int mPassengerSeatId = -1; // Undefined default

    private CarRemoteComposeDocumentBridge mBridge;
    private Car mCar;
    private CarPropertyManager mCarPropertyManager;
    private boolean mInitialized = false;
    private final String mProviderPackage;

    @Hide
    public CarPropertySupport(@NonNull String providerPackage) {
        mProviderPackage = providerPackage;
    }

    @VisibleForTesting
    @Hide
    public CarPropertySupport(CarPropertyManager carPropertyManager,
            @NonNull String providerPackage) {
        mCarPropertyManager = carPropertyManager;
        mProviderPackage = providerPackage;
        resolveDriverAndPassengerSeats();
        mInitialized = true;
    }

    // Dynamically queries vehicle cabin layout from VHAL (INFO_DRIVER_SEAT) to adaptively resolve
    // semantic relative zone tokens ("driver", "passenger") to correct physical LHD/RHD area IDs.
    private void resolveDriverAndPassengerSeats() {
        if (mCarPropertyManager == null) return;
        try {
            mDriverSeatId = mCarPropertyManager.getIntProperty(
                    VehiclePropertyIds.INFO_DRIVER_SEAT, 0);
            if (mDriverSeatId == VehicleAreaSeat.SEAT_ROW_1_LEFT) {
                mPassengerSeatId = VehicleAreaSeat.SEAT_ROW_1_RIGHT;
            } else if (mDriverSeatId == VehicleAreaSeat.SEAT_ROW_1_RIGHT) {
                mPassengerSeatId = VehicleAreaSeat.SEAT_ROW_1_LEFT;
            } else if (mDriverSeatId == VehicleAreaSeat.SEAT_ROW_1_CENTER) {
                mPassengerSeatId = VehicleAreaSeat.SEAT_ROW_1_LEFT;
            } else {
                mDriverSeatId = -1; // Reset to undefined on invalid VHAL value
            }
        } catch (Exception e) {
            if (DEBUG) {
                Log.w(TAG, "Failed to read INFO_DRIVER_SEAT from VHAL. Regional layout "
                        + "remains UNDEFINED; driver and passenger tokens will be strictly "
                        + "rejected.", e);
            }
        }
    }



    private final CarPropertyManager.CarPropertyEventCallback mCallback =
            new CarPropertyManager.CarPropertyEventCallback() {
                @Override
                public void onChangeEvent(CarPropertyValue value) {
                    // Note: We do not need to cache previous values here because CarPropertySupport
                    // binds to the document after it is set, and CarPropertyManager guarantees a
                    // replay callback of the last known value upon subscription. Thus, we will
                    // always receive the initial value immediately.
                    if (mBridge == null) return;

                    int propId = value.getPropertyId();
                    int areaId = value.getAreaId();

                    PropertyKey key = new PropertyKey(propId, areaId);
                    List<String> varNames = mKeyToVarName.get(key);
                    if (varNames == null) {
                        // Route incoming VHAL updates first by exact matching area ID,
                        // then fall back to global area ID = 0 if specific zoned bindings
                        // were not registered.
                        PropertyKey globalKey = new PropertyKey(propId, 0);
                        varNames = mKeyToVarName.get(globalKey);
                    }

                    if (varNames == null) return;

                    boolean anyUpdated = false;
                    for (String varName : varNames) {
                        anyUpdated |= updateVariableValue(varName, value.getValue());
                    }
                    if (anyUpdated) {
                        mBridge.invalidate();
                    }
                }

                @Override
                public void onErrorEvent(int propertyId, int zone) {
                    if (DEBUG) {
                        Log.w(TAG, "Error event for property: " + propertyId + " zone: " + zone);
                    }
                }
            };

    // Dispatches strongly-typed VHAL data into RemoteCompose state variables, returning true if
    // a change occurred. This allows caller to batch UI invalidation exactly once per event pass.
    private boolean updateVariableValue(String varName, Object val) {
        if (mBridge == null || val == null) return false;
        boolean updated = false;

        switch (val) {
            case Float v -> {
                mBridge.setLocalFloat(varName, v);
                updated = true;
            }
            case Double v -> {
                mBridge.setLocalFloat(varName, v.floatValue());
                updated = true;
            }
            case Integer i -> {
                mBridge.setLocalInt(varName, i);
                updated = true;
            }
            case Long l -> {
                mBridge.setLong(varName, l);
                // Since current remotecompose drop doesn't have rememberNamedRemoteLong
                // support that can be displayed, keep this as fallback.
                mBridge.setLocalFloat(varName, (float) l);
                updated = true;
            }
            case Boolean b -> {
                mBridge.setLocalInt(varName, b ? 1 : 0);
                updated = true;
            }
            default -> {
            }
        }

        if (updated && DEBUG) {
            Log.d(TAG, "Successfully mapped VHAL property override: " + varName + " = " + val);
        }
        return updated;
    }

    private void lazyInit(Context context) {
        if (mInitialized) {
            return;
        }
        mCar = Car.createCar(context.getApplicationContext());
        if (mCar != null) {
            mCarPropertyManager = (CarPropertyManager) mCar.getCarManager(Car.PROPERTY_SERVICE);
        }

        resolveDriverAndPassengerSeats();
        mInitialized = true;
    }

    @Override
    public void onDocumentSet(@NonNull Context context,
            @NonNull CarRemoteComposeDocumentBridge bridge) {
        lazyInit(context);
        mBridge = bridge;

        if (mCarPropertyManager == null) {
            Log.w(TAG, "CarPropertyManager not available");
            return;
        }

        if (!mKeyToVarName.isEmpty()) {
            // Wipes active subscriptions clean if a document was already set on this
            // instance. This happens when swapping documents dynamically on an existing player
            // (e.g., a widget host reusing the same view to display different widgets, or
            // updating a dynamic layout), preventing duplicate IPC listeners.
            mCarPropertyManager.unsubscribePropertyEvents(mCallback);
            mKeyToVarName.clear();
        }

        List<Subscription> subscriptions = new ArrayList<>();
        Set<Integer> subscribedIds = new ArraySet<>();
        List<CarPropertyManager.GetPropertyRequest> requests = new ArrayList<>();

        String[] namedFloats = bridge.getNamedFloats();
        for (String varName : namedFloats) {
            bindToVhalProperty(context, varName, subscriptions, subscribedIds, requests);
        }

        String[] namedInts = bridge.getNamedInts();
        for (String varName : namedInts) {
            bindToVhalProperty(context, varName, subscriptions, subscribedIds, requests);
        }

        String[] namedLongs = bridge.getNamedLongs();
        for (String varName : namedLongs) {
            bindToVhalProperty(context, varName, subscriptions, subscribedIds, requests);
        }

        if (!subscriptions.isEmpty()) {
            mCarPropertyManager.subscribePropertyEvents(
                    subscriptions,
                    context.getMainExecutor(),
                    mCallback);
        }

        if (!requests.isEmpty()) {
            mCarPropertyManager.getPropertiesAsync(
                    requests,
                    GET_PROPERTIES_ASYNC_TIMEOUT_MS,
                    null,
                    context.getMainExecutor(),
                    new CarPropertyManager.GetPropertyCallback() {
                        @Override
                        public void onSuccess(
                                @NonNull CarPropertyManager.GetPropertyResult<?> result) {
                            CarPropertyValue<?> value = new CarPropertyValue<>(
                                    result.getPropertyId(), result.getAreaId(),
                                    result.getValue());
                            mCallback.onChangeEvent(value);
                        }

                        @Override
                        public void onFailure(
                                @NonNull CarPropertyManager.PropertyAsyncError error) {
                            if (DEBUG) {
                                Log.w(TAG, "Failed async fetch for property ID: "
                                        + error.getPropertyId() + " areaId: "
                                        + error.getAreaId());
                            }
                        }
                    });
        }
    }

    private void bindToVhalProperty(Context context, String varName,
            List<Subscription> subscriptions, Set<Integer> subscribedIds,
            List<CarPropertyManager.GetPropertyRequest> requests) {
        VarAndZone resolved = resolveBaseVarAndZone(varName);
        if (resolved == null) return;

        PropertyInfo info = sMapping.get(resolved.baseVarName());
        if (info == null) return;

        // Check host permission
        if (context.checkSelfPermission(info.permission()) != PackageManager.PERMISSION_GRANTED) {
            if (DEBUG) {
                Log.w(TAG, "Host missing permission " + info.permission() + " for property "
                        + varName);
            }
            return;
        }

        // Check provider permission
        PackageManager pm = context.getPackageManager();
        if (pm.checkPermission(info.permission(), mProviderPackage)
                != PackageManager.PERMISSION_GRANTED) {
            if (DEBUG) {
                Log.w(TAG, "Provider " + mProviderPackage + " missing permission "
                        + info.permission() + " for property " + varName);
            }
            return;
        }

        // Dynamically query optimal sensor update subscription rate directly from VHAL config
        CarPropertyConfig<?> config = mCarPropertyManager.getCarPropertyConfig(info.id());
        if (config == null) {
            if (DEBUG) {
                Log.w(TAG, "Property not supported by vehicle: " + varName);
            }
            return;
        }
        float sensorRate = (config.getChangeMode()
                == CarPropertyConfig.VEHICLE_PROPERTY_CHANGE_MODE_CONTINUOUS)
                ? CarPropertyManager.SENSOR_RATE_NORMAL
                : CarPropertyManager.SENSOR_RATE_ONCHANGE;

        // Resolve target VHAL Area ID for this variable
        int resolvedAreaId = resolveAreaId(info, resolved.zoneToken());
        if (resolvedAreaId == -1) {
            if (DEBUG) {
                Log.w(TAG, "Failed to resolve area ID for variable: " + varName);
            }
            return;
        }

        int areaId = getSupportedAreaId(config, resolvedAreaId);
        if (areaId == -1) {
            if (DEBUG) {
                Log.w(TAG, "Area ID " + resolvedAreaId + " not supported for property " + info.id()
                        + " (" + varName + ")");
            }
            return;
        }

        // Deduplicate IPC binder subscriptions: computeIfAbsent registers all UI variables
        // bound to this key, but we only create a new binder subscription if this property ID
        // was not already subscribed to during this pass.
        PropertyKey key = new PropertyKey(info.id(), areaId);
        boolean isNewKey = !mKeyToVarName.containsKey(key);
        mKeyToVarName.computeIfAbsent(key, k -> new ArrayList<>()).add(varName);

        if (isNewKey && subscribedIds.add(info.id())) {
            Subscription subscription = new Subscription.Builder(info.id())
                    .setUpdateRateHz(sensorRate)
                    .build();
            subscriptions.add(subscription);
        }

        // Deduplicate initial value fetches: we query each unique PropertyKey exactly once
        if (isNewKey) {
            CarPropertyManager.GetPropertyRequest request =
                    mCarPropertyManager.generateGetPropertyRequest(info.id(), areaId);
            requests.add(request);
        }
    }

    private record VarAndZone(String baseVarName, String zoneToken) {}

    private VarAndZone resolveBaseVarAndZone(String varName) {
        if (sMapping.containsKey(varName)) {
            return new VarAndZone(varName, ZONE_GLOBAL);
        }
        for (String baseKey : sMapping.keySet()) {
            if (varName.startsWith(baseKey + ".")) {
                String suffix = varName.substring(baseKey.length() + 1);
                return new VarAndZone(baseKey, suffix);
            }
        }
        return null;
    }

    private int resolveAreaId(PropertyInfo info, String zoneToken) {
        int areaType = info.areaType();
        if (areaType == VehicleAreaType.VEHICLE_AREA_TYPE_GLOBAL) {
            return 0;
        }

        String normalized = (zoneToken == null || zoneToken.isEmpty()
                || zoneToken.equalsIgnoreCase(ZONE_GLOBAL))
                ? ZONE_DRIVER : zoneToken.toLowerCase();

        if (areaType == VehicleAreaType.VEHICLE_AREA_TYPE_SEAT) {
            return resolveSeatAreaId(normalized);
        } else if (areaType == VehicleAreaType.VEHICLE_AREA_TYPE_DOOR) {
            return resolveDoorAreaId(normalized);
        }
        return -1;
    }

    private int resolveSeatAreaId(String normalized) {
        if (normalized.equals(ZONE_DRIVER)) {
            if (mDriverSeatId == -1) {
                Log.w(TAG, "Driver VHAL zone requested, but vehicle layout is UNDEFINED. "
                        + "Rejecting token.");
                return -1;
            }
            return mDriverSeatId;
        }
        if (normalized.equals(ZONE_PASSENGER)) {
            if (mPassengerSeatId == -1) {
                Log.w(TAG, "Passenger VHAL zone requested, but vehicle layout is UNDEFINED. "
                        + "Rejecting token.");
                return -1;
            }
            return mPassengerSeatId;
        }
        return sSeatAreaMapping.getOrDefault(normalized, -1);
    }

    private int resolveDoorAreaId(String normalized) {
        if (normalized.equals(ZONE_DRIVER)) {
            if (mDriverSeatId == -1) {
                Log.w(TAG, "Driver VHAL zone requested, but vehicle layout is UNDEFINED. "
                        + "Rejecting token.");
                return -1;
            }
            return (mDriverSeatId == VehicleAreaSeat.SEAT_ROW_1_RIGHT)
                    ? VehicleAreaDoor.DOOR_ROW_1_RIGHT : VehicleAreaDoor.DOOR_ROW_1_LEFT;
        }
        if (normalized.equals(ZONE_PASSENGER)) {
            if (mPassengerSeatId == -1) {
                Log.w(TAG, "Passenger VHAL zone requested, but vehicle layout is UNDEFINED. "
                        + "Rejecting token.");
                return -1;
            }
            return (mPassengerSeatId == VehicleAreaSeat.SEAT_ROW_1_RIGHT)
                    ? VehicleAreaDoor.DOOR_ROW_1_RIGHT : VehicleAreaDoor.DOOR_ROW_1_LEFT;
        }
        return sDoorAreaMapping.getOrDefault(normalized, -1);
    }

    private static int getSupportedAreaId(CarPropertyConfig<?> config, int areaId) {
        if (config.getAreaType() == VehicleAreaType.VEHICLE_AREA_TYPE_GLOBAL) {
            return areaId == 0 ? 0 : -1;
        }
        int[] supportedAreaIds = config.getAreaIds();
        // Check if requested areaId is supported (exact match or subset of a supported one)
        if (areaId > 0) {
            for (int id : supportedAreaIds) {
                if ((id & areaId) == areaId) {
                    return id;
                }
            }
        }
        return -1;
    }

    @Override
    public void onDetachedFromWindow() {
        if (mCarPropertyManager != null) {
            mCarPropertyManager.unsubscribePropertyEvents(mCallback);
        }
        if (mCar != null) {
            mCar.disconnect();
        }
        mInitialized = false;
        mCar = null;
        mCarPropertyManager = null;
        mBridge = null;
        mKeyToVarName.clear();
    }
}
