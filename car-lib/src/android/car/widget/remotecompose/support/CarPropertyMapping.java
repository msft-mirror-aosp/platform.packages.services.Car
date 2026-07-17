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

import android.car.VehicleAreaDoor;
import android.car.VehicleAreaSeat;
import android.car.VehicleAreaType;
import android.car.VehiclePropertyIds;
import android.util.Log;

import java.util.Map;
import java.util.Set;

/**
 * Internal mapping and resolution utility for Car Properties in RemoteCompose.
 */
class CarPropertyMapping {
    private static final String TAG = "CarPropertyMapping";

    static final String ZONE_GLOBAL = "global";
    static final String ZONE_DRIVER = "driver";
    static final String ZONE_PASSENGER = "passenger";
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
    private static final String ZONE_ROW1_LEFT = "row1_left";
    private static final String ZONE_ROW1_RIGHT = "row1_right";
    private static final String ZONE_ROW1_CENTER = "row1_center";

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

    private static final Map<String, PropertyInfo> sMapping = Map.ofEntries(
            Map.entry("car.vhal.ev_battery_level", new PropertyInfo(
                    VehiclePropertyIds.EV_BATTERY_LEVEL)),
            Map.entry("car.vhal.fuel_level", new PropertyInfo(
                    VehiclePropertyIds.FUEL_LEVEL)),
            Map.entry("car.vhal.range_remaining", new PropertyInfo(
                    VehiclePropertyIds.RANGE_REMAINING)),
            Map.entry("car.vhal.speed_display", new PropertyInfo(
                    VehiclePropertyIds.PERF_VEHICLE_SPEED_DISPLAY)),
            Map.entry("car.vhal.speed", new PropertyInfo(
                    VehiclePropertyIds.PERF_VEHICLE_SPEED)),
            Map.entry("car.vhal.current_gear", new PropertyInfo(
                    VehiclePropertyIds.CURRENT_GEAR)),
            Map.entry("car.vhal.gear_selection", new PropertyInfo(
                    VehiclePropertyIds.GEAR_SELECTION)),
            Map.entry("car.vhal.ev_charge_time_remaining", new PropertyInfo(
                    VehiclePropertyIds.EV_CHARGE_TIME_REMAINING)),
            Map.entry("car.vhal.hvac_temperature_set", new PropertyInfo(
                    VehiclePropertyIds.HVAC_TEMPERATURE_SET)),
            Map.entry("car.vhal.hvac_ac_on", new PropertyInfo(
                    VehiclePropertyIds.HVAC_AC_ON)),
            Map.entry("car.vhal.hvac_auto_on", new PropertyInfo(
                    VehiclePropertyIds.HVAC_AUTO_ON)),
            Map.entry("car.vhal.hvac_power_on", new PropertyInfo(
                    VehiclePropertyIds.HVAC_POWER_ON)),
            Map.entry("car.vhal.outside_temperature", new PropertyInfo(
                    VehiclePropertyIds.ENV_OUTSIDE_TEMPERATURE)),
            Map.entry("car.vhal.door_lock", new PropertyInfo(
                    VehiclePropertyIds.DOOR_LOCK)),
            Map.entry("car.vhal.cruise_control_enabled", new PropertyInfo(
                    VehiclePropertyIds.CRUISE_CONTROL_ENABLED))
    );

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
            Map.entry(CONST_SEAT_ROW_1_CENTER, VehicleAreaSeat.SEAT_ROW_1_CENTER),
            Map.entry(ZONE_ROW1_LEFT, VehicleAreaSeat.SEAT_ROW_1_LEFT),
            Map.entry(ZONE_ROW1_RIGHT, VehicleAreaSeat.SEAT_ROW_1_RIGHT),
            Map.entry(ZONE_ROW1_CENTER, VehicleAreaSeat.SEAT_ROW_1_CENTER)
    );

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
            Map.entry(CONST_DOOR_ROW_1_RIGHT, VehicleAreaDoor.DOOR_ROW_1_RIGHT),
            Map.entry(ZONE_ROW1_LEFT, VehicleAreaDoor.DOOR_ROW_1_LEFT),
            Map.entry(ZONE_ROW1_RIGHT, VehicleAreaDoor.DOOR_ROW_1_RIGHT)
    );

    static boolean containsMapping(String varName) {
        return sMapping.containsKey(varName);
    }

    static Set<String> getMappingKeys() {
        return sMapping.keySet();
    }

    static PropertyInfo getMapping(String varName) {
        return sMapping.get(varName);
    }

    static int resolveAreaId(int areaType, String zone, int driverSeatId,
            int passengerSeatId) {
        if (areaType == VehicleAreaType.VEHICLE_AREA_TYPE_GLOBAL) {
            if (zone == null || zone.isEmpty() || zone.equalsIgnoreCase(ZONE_GLOBAL)) {
                return 0;
            }
            return -1;
        }

        String normalized = (zone == null || zone.isEmpty()
                || zone.equalsIgnoreCase(ZONE_GLOBAL))
                ? ZONE_DRIVER : zone.toLowerCase();

        if (areaType == VehicleAreaType.VEHICLE_AREA_TYPE_SEAT) {
            return resolveSeatAreaId(normalized, driverSeatId, passengerSeatId);
        } else if (areaType == VehicleAreaType.VEHICLE_AREA_TYPE_DOOR) {
            return resolveDoorAreaId(normalized, driverSeatId, passengerSeatId);
        }
        return -1;
    }

    private static int resolveSeatAreaId(String normalized, int driverSeatId,
            int passengerSeatId) {
        if (normalized.equals(ZONE_DRIVER)) {
            if (driverSeatId == -1) {
                Log.w(TAG, "Driver VHAL zone requested, but vehicle layout is UNDEFINED. "
                        + "Rejecting token.");
                return -1;
            }
            return driverSeatId;
        }
        if (normalized.equals(ZONE_PASSENGER)) {
            if (passengerSeatId == -1) {
                Log.w(TAG, "Passenger VHAL zone requested, but vehicle layout is UNDEFINED. "
                        + "Rejecting token.");
                return -1;
            }
            return passengerSeatId;
        }
        return sSeatAreaMapping.getOrDefault(normalized, -1);
    }

    private static int resolveDoorAreaId(String normalized, int driverSeatId,
            int passengerSeatId) {
        if (normalized.equals(ZONE_DRIVER)) {
            if (driverSeatId == -1) {
                Log.w(TAG, "Driver VHAL zone requested, but vehicle layout is UNDEFINED. "
                        + "Rejecting token.");
                return -1;
            }
            return (driverSeatId == VehicleAreaSeat.SEAT_ROW_1_RIGHT)
                    ? VehicleAreaDoor.DOOR_ROW_1_RIGHT : VehicleAreaDoor.DOOR_ROW_1_LEFT;
        }
        if (normalized.equals(ZONE_PASSENGER)) {
            if (passengerSeatId == -1) {
                Log.w(TAG, "Passenger VHAL zone requested, but vehicle layout is UNDEFINED. "
                        + "Rejecting token.");
                return -1;
            }
            return (passengerSeatId == VehicleAreaSeat.SEAT_ROW_1_RIGHT)
                    ? VehicleAreaDoor.DOOR_ROW_1_RIGHT : VehicleAreaDoor.DOOR_ROW_1_LEFT;
        }
        return sDoorAreaMapping.getOrDefault(normalized, -1);
    }
}
