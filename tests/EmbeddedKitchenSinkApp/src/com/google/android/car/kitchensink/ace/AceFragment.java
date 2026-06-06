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

import android.annotation.Nullable;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.res.Resources;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.fragment.app.Fragment;

import com.google.android.car.kitchensink.R;

import java.util.Arrays;
import java.util.concurrent.Executors;

/**
 * Fragment to test, inspect, and control Auto Context Engine (ACE) settings and configurations.
 */
public class AceFragment extends Fragment {
    private static final String TAG = "AceFragment";

    // Keys defined directly as robust fallback constants
    private static final String PERSONAL_CONTEXT_ENABLED = "personal_context_enabled";
    private static final String PERSONAL_CONTEXT_MODE_ENABLED_DEFAULT =
            "personal_context_mode_enabled_default";

    // UI Elements: PERSONAL_CONTEXT_ENABLED
    private TextView mStatusCurrentUser;
    private TextView mStatusUser0;
    private Button mBtnEnableCurrent;
    private Button mBtnDisableCurrent;
    private Button mBtnEnableUser0;
    private Button mBtnDisableUser0;

    // UI Elements: PERSONAL_CONTEXT_MODE_ENABLED_DEFAULT
    private TextView mStatusModeCurrentUser;
    private TextView mStatusModeUser0;
    private Button mBtnModeEnableCurrent;
    private Button mBtnModeDisableCurrent;
    private Button mBtnModeEnableUser0;
    private Button mBtnModeDisableUser0;

    // Send Navigation Notification
    private Button mBtnSendNavigation;
    private Button mBtnSendSmartReply;
    private Button mBtnSendSmartCall;

    // Config elements
    private LinearLayout mConfigContainer;

    // Notif Log Text
    private TextView mNotifLogText;

    @Nullable
    @Override
    public View onCreateView(LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.ace_fragment, container, false);

        // Bind: PERSONAL_CONTEXT_ENABLED
        mStatusCurrentUser = view.findViewById(R.id.status_current_user);
        mStatusUser0 = view.findViewById(R.id.status_user_0);
        mBtnEnableCurrent = view.findViewById(R.id.btn_enable_current);
        mBtnDisableCurrent = view.findViewById(R.id.btn_disable_current);
        mBtnEnableUser0 = view.findViewById(R.id.btn_enable_user0);
        mBtnDisableUser0 = view.findViewById(R.id.btn_disable_user0);

        // Bind: PERSONAL_CONTEXT_MODE_ENABLED_DEFAULT
        mStatusModeCurrentUser = view.findViewById(R.id.status_mode_current_user);
        mStatusModeUser0 = view.findViewById(R.id.status_mode_user_0);
        mBtnModeEnableCurrent = view.findViewById(R.id.btn_mode_enable_current);
        mBtnModeDisableCurrent = view.findViewById(R.id.btn_mode_disable_current);
        mBtnModeEnableUser0 = view.findViewById(R.id.btn_mode_enable_user0);
        mBtnModeDisableUser0 = view.findViewById(R.id.btn_mode_disable_user0);

        // Bind: Send Navigation Button
        mBtnSendNavigation = view.findViewById(R.id.btn_send_navigation);
        mBtnSendSmartReply = view.findViewById(R.id.btn_send_smart_reply);
        mBtnSendSmartCall = view.findViewById(R.id.btn_send_smart_call);

        // Bind Config
        mConfigContainer = view.findViewById(R.id.config_container);

        // Bind Notif Log Text
        mNotifLogText = view.findViewById(R.id.notif_log_text);

        setupListeners();
        refreshStatus();
        loadPlatformConfigs();

        // Run dynamic listener activation asynchronously in the background
        Executors.newSingleThreadExecutor().execute(() -> {
            AceNotificationListenerService.enable(getContext());
        });

        AceNotificationListenerService.setRankingUpdateListener(summary -> {
            if (getActivity() != null) {
                getActivity().runOnUiThread(() -> {
                    if (mNotifLogText != null) {
                        mNotifLogText.setText(summary);
                    }
                });
            }
        });

        return view;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        AceNotificationListenerService.setRankingUpdateListener(null);
    }

    private void setupListeners() {
        // Listeners: PERSONAL_CONTEXT_ENABLED
        mBtnEnableCurrent.setOnClickListener(v -> {
            setSecureSetting(PERSONAL_CONTEXT_ENABLED, getContext().getUserId(), 1);
            refreshStatus();
        });
        mBtnDisableCurrent.setOnClickListener(v -> {
            setSecureSetting(PERSONAL_CONTEXT_ENABLED, getContext().getUserId(), 0);
            refreshStatus();
        });
        mBtnEnableUser0.setOnClickListener(v -> {
            setSecureSetting(PERSONAL_CONTEXT_ENABLED, 0, 1);
            refreshStatus();
        });
        mBtnDisableUser0.setOnClickListener(v -> {
            setSecureSetting(PERSONAL_CONTEXT_ENABLED, 0, 0);
            refreshStatus();
        });

        // Listeners: PERSONAL_CONTEXT_MODE_ENABLED_DEFAULT
        mBtnModeEnableCurrent.setOnClickListener(v -> {
            setSecureSetting(PERSONAL_CONTEXT_MODE_ENABLED_DEFAULT, getContext().getUserId(), 1);
            refreshStatus();
        });
        mBtnModeDisableCurrent.setOnClickListener(v -> {
            setSecureSetting(PERSONAL_CONTEXT_MODE_ENABLED_DEFAULT, getContext().getUserId(), 0);
            refreshStatus();
        });
        mBtnModeEnableUser0.setOnClickListener(v -> {
            setSecureSetting(PERSONAL_CONTEXT_MODE_ENABLED_DEFAULT, 0, 1);
            refreshStatus();
        });
        mBtnModeDisableUser0.setOnClickListener(v -> {
            setSecureSetting(PERSONAL_CONTEXT_MODE_ENABLED_DEFAULT, 0, 0);
            refreshStatus();
        });

        // Listener: Send Navigation & Smart Reply
        mBtnSendNavigation.setOnClickListener(v -> sendNavigationNotification());
        if (mBtnSendSmartReply != null) {
            mBtnSendSmartReply.setOnClickListener(v -> sendSmartReplyNotification());
        }
        if (mBtnSendSmartCall != null) {
            mBtnSendSmartCall.setOnClickListener(v -> sendSmartCallNotification());
        }
    }

    private void setSecureSetting(String key, int userId, int value) {
        try {
            boolean success = Settings.Secure.putIntForUser(
                    getContext().getContentResolver(),
                    key,
                    value,
                    userId);
            Toast.makeText(getContext(), "Set " + key + " to " + value
                    + " for User " + userId + " (Success: " + success + ")",
                    Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Log.e(TAG, "Failed to set secure setting " + key + " for user " + userId, e);
            Toast.makeText(getContext(), "Error: " + e.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
    }

    private void refreshStatus() {
        int currentUserId = getContext().getUserId();
        Executors.newSingleThreadExecutor().execute(() -> {
            // 1. PERSONAL_CONTEXT_ENABLED
            int enabledCurrentVal = getSecureSetting(PERSONAL_CONTEXT_ENABLED, currentUserId);
            int enabledUser0Val = getSecureSetting(PERSONAL_CONTEXT_ENABLED, 0);

            // 2. PERSONAL_CONTEXT_MODE_ENABLED_DEFAULT
            int modeCurrentVal = getSecureSetting(
                    PERSONAL_CONTEXT_MODE_ENABLED_DEFAULT, currentUserId);
            int modeUser0Val = getSecureSetting(PERSONAL_CONTEXT_MODE_ENABLED_DEFAULT, 0);

            if (getActivity() != null) {
                getActivity().runOnUiThread(() -> {
                    mStatusCurrentUser.setText(
                            enabledCurrentVal == 1 ? "ENABLED (1)" : "DISABLED (0)");
                    mStatusCurrentUser.setTextColor(
                            enabledCurrentVal == 1 ? 0xFF00E676 : 0xFFFF1744);

                    mStatusUser0.setText(enabledUser0Val == 1 ? "ENABLED (1)" : "DISABLED (0)");
                    mStatusUser0.setTextColor(enabledUser0Val == 1 ? 0xFF00E676 : 0xFFFF1744);

                    mStatusModeCurrentUser.setText(
                            modeCurrentVal == 1 ? "ENABLED (1)" : "DISABLED (0)");
                    mStatusModeCurrentUser.setTextColor(
                            modeCurrentVal == 1 ? 0xFF00E676 : 0xFFFF1744);

                    mStatusModeUser0.setText(modeUser0Val == 1 ? "ENABLED (1)" : "DISABLED (0)");
                    mStatusModeUser0.setTextColor(modeUser0Val == 1 ? 0xFF00E676 : 0xFFFF1744);
                });
            }
        });
    }

    private int getSecureSetting(String key, int userId) {
        try {
            return Settings.Secure.getIntForUser(
                    getContext().getContentResolver(),
                    key,
                    0,
                    userId);
        } catch (Exception e) {
            Log.e(TAG, "Failed to read secure setting " + key + " for user " + userId, e);
            return -1;
        }
    }

    private void loadPlatformConfigs() {
        mConfigContainer.removeAllViews();
        TextView loadingText = new TextView(getContext());
        loadingText.setText("Loading configurations...");
        loadingText.setTextColor(0xFFFFFFFF);
        mConfigContainer.addView(loadingText);

        Executors.newSingleThreadExecutor().execute(() -> {
            Resources sysRes = null;
            try {
                sysRes = getContext().getPackageManager().getResourcesForApplication("android");
            } catch (Exception e) {
                Log.e(TAG, "Failed to fetch system resources", e);
            }

            String valService = queryFrameworkConfig(
                    sysRes, "config_enablePersonalContextManagerService", "bool");
            String valIntel = queryFrameworkConfig(
                    sysRes, "config_systemVendorIntelligence", "string");
            String valHint = queryFrameworkConfig(
                    sysRes, "config_allowlistPersonalContextHintReceiving", "array");
            String valInsight = queryFrameworkConfig(
                    sysRes, "config_allowlistPersonalContextInsightPublishing", "array");

            if (getActivity() != null) {
                getActivity().runOnUiThread(() -> {
                    mConfigContainer.removeAllViews();
                    addConfigView("config_enablePersonalContextManagerService", valService);
                    addConfigView("config_systemVendorIntelligence", valIntel);
                    addConfigView("config_allowlistPersonalContextHintReceiving", valHint);
                    addConfigView("config_allowlistPersonalContextInsightPublishing", valInsight);
                });
            }
        });
    }

    private void addConfigView(String name, String value) {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(0, 8, 0, 8);

        TextView nameTxt = new TextView(getContext());
        nameTxt.setText(name);
        nameTxt.setTextColor(0xFFB0BEC5);
        nameTxt.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 14);
        nameTxt.setTextAppearance(R.style.TextAppearance_CarUi_Body2);

        TextView valTxt = new TextView(getContext());
        valTxt.setText(value);
        valTxt.setTextColor(0xFFFFFFFF);
        valTxt.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 16);
        valTxt.setPadding(0, 2, 0, 0);
        valTxt.setTypeface(null, android.graphics.Typeface.BOLD);

        row.addView(nameTxt);
        row.addView(valTxt);

        mConfigContainer.addView(row);
    }

    private String queryFrameworkConfig(Resources sysRes, String name, String type) {
        if (sysRes == null) {
            return "Resources unavailable";
        }
        try {
            int id = sysRes.getIdentifier(name, type, "android");
            if (id == 0) {
                return "Not defined in system resources";
            }
            if ("bool".equals(type)) {
                return sysRes.getBoolean(id) ? "TRUE" : "FALSE";
            } else if ("string".equals(type)) {
                String s = sysRes.getString(id);
                return s == null || s.isEmpty() ? "[Empty String]" : s;
            } else if ("array".equals(type)) {
                String[] arr = sysRes.getStringArray(id);
                return arr == null || arr.length == 0 ? "[] (Empty List)" : Arrays.toString(arr);
            }
        } catch (Exception e) {
            return "Error: " + e.getMessage();
        }
        return "Unknown";
    }

    private void sendNavigationNotification() {
        try {
            // 1. Clear the logcat buffer FIRST, before posting the notification
            try {
                Runtime.getRuntime().exec(new String[]{"logcat", "-c"}).waitFor();
            } catch (Exception e) {
                Log.e(TAG, "Failed to clear logcat buffer before notification", e);
            }

            if (mNotifLogText != null) {
                mNotifLogText.setText("Waiting for Ranking Update...");
            }

            // 2. Post the notification
            NotificationManager nm = (NotificationManager) getContext()
                    .getSystemService(android.content.Context.NOTIFICATION_SERVICE);
            String channelId = "ace_navigation_channel";
            NotificationChannel channel = new NotificationChannel(
                    channelId,
                    "ACE Navigation Suggestions",
                    NotificationManager.IMPORTANCE_HIGH);
            nm.createNotificationChannel(channel);

            Notification notification = new Notification.Builder(getContext(), channelId)
                    .setContentTitle("Navigation Suggestion")
                    .setContentText("lets meet at googleplex")
                    .setCategory(Notification.CATEGORY_NAVIGATION)
                    .setSmallIcon(R.drawable.car_ic_mode)
                    .build();

            nm.notify(1001, notification);
            Toast.makeText(getContext(), "Navigation Notification Sent!",
                    Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Log.e(TAG, "Failed to send navigation notification", e);
            Toast.makeText(getContext(), "Error: " + e.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
    }

    private void sendSmartReplyNotification() {
        try {
            // 1. Clear the logcat buffer FIRST, before posting the notification
            try {
                Runtime.getRuntime().exec(new String[]{"logcat", "-c"}).waitFor();
            } catch (Exception e) {
                Log.e(TAG, "Failed to clear logcat buffer before notification", e);
            }

            if (mNotifLogText != null) {
                mNotifLogText.setText("Waiting for Ranking Update...");
            }

            // 2. Post the notification
            NotificationManager nm = (NotificationManager) getContext()
                    .getSystemService(android.content.Context.NOTIFICATION_SERVICE);
            String channelId = "ace_smart_reply_channel";
            NotificationChannel channel = new NotificationChannel(
                    channelId,
                    "ACE Smart Reply Suggestions",
                    NotificationManager.IMPORTANCE_HIGH);
            nm.createNotificationChannel(channel);

            Notification notification = new Notification.Builder(getContext(), channelId)
                    .setContentTitle("Message from John")
                    .setContentText("what is the number of the nanny")
                    .setCategory(Notification.CATEGORY_MESSAGE)
                    .setSmallIcon(R.drawable.car_ic_mode)
                    .build();

            nm.notify(1002, notification);
            Toast.makeText(getContext(), "Smart Reply Notification Sent!",
                    Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Log.e(TAG, "Failed to send smart reply notification", e);
            Toast.makeText(getContext(), "Error: " + e.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
    }

    private void sendSmartCallNotification() {
        try {
            // 1. Clear the logcat buffer FIRST, before posting the notification
            try {
                Runtime.getRuntime().exec(new String[]{"logcat", "-c"}).waitFor();
            } catch (Exception e) {
                Log.e(TAG, "Failed to clear logcat buffer before notification", e);
            }

            if (mNotifLogText != null) {
                mNotifLogText.setText("Waiting for Ranking Update...");
            }

            // 2. Post the notification
            NotificationManager nm = (NotificationManager) getContext()
                    .getSystemService(android.content.Context.NOTIFICATION_SERVICE);
            String channelId = "ace_smart_call_channel";
            NotificationChannel channel = new NotificationChannel(
                    channelId,
                    "ACE Smart Call Suggestions",
                    NotificationManager.IMPORTANCE_HIGH);
            nm.createNotificationChannel(channel);

            Notification notification = new Notification.Builder(getContext(), channelId)
                    .setContentTitle("Message from Sarah")
                    .setContentText("can you call yosemite park")
                    .setCategory(Notification.CATEGORY_MESSAGE)
                    .setSmallIcon(R.drawable.car_ic_mode)
                    .build();

            nm.notify(1003, notification);
            Toast.makeText(getContext(), "Smart Action Call Notification Sent!",
                    Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Log.e(TAG, "Failed to send smart call notification", e);
            Toast.makeText(getContext(), "Error: " + e.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
    }
}
