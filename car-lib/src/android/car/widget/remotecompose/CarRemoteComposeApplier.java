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

package android.car.widget.remotecompose;

import android.annotation.FlaggedApi;
import android.annotation.NonNull;
import android.appwidget.flags.Flags;
import android.car.builtin.remotecompose.CarRemoteComposeDocumentLifecycleListener;
import android.car.builtin.remotecompose.CarRemoteComposePlayerFactory;
import android.car.builtin.remotecompose.RemoteViewsPlatformHelper;
import android.car.widget.remotecompose.support.CarPropertySupport;
import android.car.widget.remotecompose.support.OemTokenSupport;
import android.content.Context;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.RemoteViews;

import java.util.ArrayList;
import java.util.List;

/**
 * Helper class to prepare {@link RemoteViews} for Car-specific RemoteCompose players.
 */
@FlaggedApi(Flags.FLAG_REPLACEABLE_REMOTE_COMPOSE_PLAYER)
public final class CarRemoteComposeApplier {
    private static final String REMOTE_COMPOSE_PLAYER_CLASS =
            "com.android.internal.widget.remotecompose.player.RemoteComposePlayer";

    private CarRemoteComposeApplier() {
    }

    /**
     * Prepares the given {@link RemoteViews} to use a Car-specific RemoteCompose player
     * instead of the standard framework player.
     *
     * @param remoteViews the RemoteViews object to prepare.
     * @param providerPackage the package name of the widget provider.
     */
    @FlaggedApi(Flags.FLAG_REPLACEABLE_REMOTE_COMPOSE_PLAYER)
    public static void applyCarRemoteComposePlayer(@NonNull RemoteViews remoteViews,
            @NonNull String providerPackage) {
        if (!Flags.replaceableRemoteComposePlayer()) {
            return;
        }
        RemoteViewsPlatformHelper.setLayoutInflaterFactory(remoteViews,
                new LayoutInflater.Factory2() {
                    @Override
                    public View onCreateView(View parent, String name, Context context,
                            AttributeSet attrs) {
                        if (REMOTE_COMPOSE_PLAYER_CLASS.equals(name)) {
                            List<CarRemoteComposeDocumentLifecycleListener> listeners =
                                    new ArrayList<>();
                            listeners.add(new OemTokenSupport());
                            listeners.add(new CarPropertySupport(providerPackage));
                            return CarRemoteComposePlayerFactory.createPlayer(context, attrs,
                                    listeners);
                        }
                        return null;
                    }

                    @Override
                    public View onCreateView(String name, Context context, AttributeSet attrs) {
                        return onCreateView(null, name, context, attrs);
                    }
                });
    }
}
