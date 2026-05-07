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

package com.google.android.car.kitchensink.ace;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;
import android.util.Log;

/**
 * A broadcast receiver that listens to BOOT_COMPLETED and automatically
 * sets PERSONAL_CONTEXT_ENABLED and PERSONAL_CONTEXT_MODE_ENABLED_DEFAULT to 1.
 */
public class AceBootReceiver extends BroadcastReceiver {
    private static final String TAG = "AceBootReceiver";

    // Define keys directly as robust fallback constants
    private static final String PERSONAL_CONTEXT_ENABLED = "personal_context_enabled";
    private static final String PERSONAL_CONTEXT_MODE_ENABLED_DEFAULT =
            "personal_context_mode_enabled_default";

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        Log.i(TAG, "onReceive called with action: " + action);
        if (Intent.ACTION_BOOT_COMPLETED.equals(action)) {
            Log.i(TAG, "AceBootReceiver successfully received BOOT_COMPLETED broadcast!");

            int userId = context.getUserId();
            try {
                // 1. Set secure setting PERSONAL_CONTEXT_ENABLED to 1
                boolean successEnabled = Settings.Secure.putIntForUser(
                        context.getContentResolver(),
                        PERSONAL_CONTEXT_ENABLED,
                        1,
                        userId);
                Log.i(TAG, "Set Settings.Secure." + PERSONAL_CONTEXT_ENABLED
                        + " = 1 success: " + successEnabled);

                // 2. Set secure setting PERSONAL_CONTEXT_MODE_ENABLED_DEFAULT to 1
                boolean successMode = Settings.Secure.putIntForUser(
                        context.getContentResolver(),
                        PERSONAL_CONTEXT_MODE_ENABLED_DEFAULT,
                        1,
                        userId);
                Log.i(TAG, "Set Settings.Secure." + PERSONAL_CONTEXT_MODE_ENABLED_DEFAULT
                        + " = 1 success: " + successMode);

                // Read back and verify
                int valEnabled = Settings.Secure.getIntForUser(
                        context.getContentResolver(),
                        PERSONAL_CONTEXT_ENABLED,
                        0,
                        userId);
                int valMode = Settings.Secure.getIntForUser(
                        context.getContentResolver(),
                        PERSONAL_CONTEXT_MODE_ENABLED_DEFAULT,
                        0,
                        userId);

                Log.i(TAG, "Read back verification for user " + userId + " -> "
                        + PERSONAL_CONTEXT_ENABLED + ": " + valEnabled + ", "
                        + PERSONAL_CONTEXT_MODE_ENABLED_DEFAULT + ": " + valMode);

            } catch (Exception e) {
                Log.e(TAG, "Error writing/reading Settings.Secure during boot completed", e);
            }
        }
    }
}
