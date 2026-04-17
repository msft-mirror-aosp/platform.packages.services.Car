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

package android.car.builtin.remotecompose;

import android.annotation.NonNull;
import android.annotation.SystemApi;
import android.view.LayoutInflater;
import android.widget.RemoteViews;

/**
 * Utility class providing access to hidden RemoteViews methods for RemoteCompose.
 */
@SystemApi(client = SystemApi.Client.MODULE_LIBRARIES)
public final class RemoteViewsPlatformHelper {
    private RemoteViewsPlatformHelper() {}

    /**
     * Sets the layout inflater factory on the given RemoteViews.
     */
    @SystemApi(client = SystemApi.Client.MODULE_LIBRARIES)
    public static void setLayoutInflaterFactory(@NonNull RemoteViews remoteViews,
            @NonNull LayoutInflater.Factory2 factory) {
        remoteViews.setLayoutInflaterFactory(factory);
    }
}
