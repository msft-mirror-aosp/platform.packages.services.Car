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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import android.appwidget.flags.Flags;
import android.car.test.AbstractExpectableTestCase;
import android.content.Context;
import android.platform.test.annotations.DisableFlags;
import android.platform.test.annotations.DisabledOnRavenwood;
import android.platform.test.annotations.EnableFlags;
import android.platform.test.flag.junit.SetFlagsRule;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.RemoteViews;

import androidx.test.InstrumentationRegistry;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;

@RunWith(MockitoJUnitRunner.class)
public final class CarRemoteComposeApplierTest extends AbstractExpectableTestCase {

    @Rule
    public final SetFlagsRule mSetFlagsRule = new SetFlagsRule();

    @Mock
    private RemoteViews mRemoteViews;

    @Test
    @EnableFlags(Flags.FLAG_REPLACEABLE_REMOTE_COMPOSE_PLAYER)
    public void applyCarRemoteComposePlayer_flagEnabled_setsFactory() {
        CarRemoteComposeApplier.applyCarRemoteComposePlayer(
                mRemoteViews, "android.car.test.provider");

        verify(mRemoteViews).setLayoutInflaterFactory(any(LayoutInflater.Factory2.class));
    }

    @Test
    @DisableFlags(Flags.FLAG_REPLACEABLE_REMOTE_COMPOSE_PLAYER)
    public void applyCarRemoteComposePlayer_flagDisabled_doesNothing() {
        CarRemoteComposeApplier.applyCarRemoteComposePlayer(
                mRemoteViews, "android.car.test.provider");

        verify(mRemoteViews, never()).setLayoutInflaterFactory(any());
    }

    @Test
    @EnableFlags(Flags.FLAG_REPLACEABLE_REMOTE_COMPOSE_PLAYER)
    @DisabledOnRavenwood(reason = "RemoteComposePlayer ViewGroup is not supported under Ravenwood")
    public void applyCarRemoteComposePlayer_factoryInterceptsRemoteComposePlayer() {
        CarRemoteComposeApplier.applyCarRemoteComposePlayer(
                mRemoteViews, "android.car.test.provider");

        ArgumentCaptor<LayoutInflater.Factory2> captor =
                ArgumentCaptor.forClass(LayoutInflater.Factory2.class);
        verify(mRemoteViews).setLayoutInflaterFactory(captor.capture());

        LayoutInflater.Factory2 factory = captor.getValue();
        Context context = InstrumentationRegistry.getTargetContext();
        View view = factory.onCreateView(
                "com.android.internal.widget.remotecompose.player.RemoteComposePlayer",
                context, null);

        expectThat(view).isNotNull();
    }
}
