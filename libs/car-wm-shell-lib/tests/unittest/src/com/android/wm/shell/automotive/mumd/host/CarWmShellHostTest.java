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

package com.android.wm.shell.automotive.mumd.host;

import static com.android.dx.mockito.inline.extended.ExtendedMockito.doReturn;
import static com.android.dx.mockito.inline.extended.ExtendedMockito.mockitoSession;

import static com.google.common.truth.Truth.assertThat;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.app.ActivityManager.RunningTaskInfo;
import android.os.Handler;
import android.os.IBinder;
import android.os.UserHandle;
import android.platform.test.annotations.EnableFlags;
import android.platform.test.flag.junit.SetFlagsRule;
import android.view.SurfaceControl;
import android.window.DisplayAreaInfo;
import android.window.TaskAppearedInfo;
import android.window.TaskCreationParams;
import android.window.WindowContainerTransaction;

import androidx.test.runner.AndroidJUnit4;

import com.android.dx.mockito.inline.extended.ExtendedMockito;
import com.android.wm.shell.RootTaskDisplayAreaOrganizer;
import com.android.wm.shell.ShellTaskOrganizer;
import com.android.wm.shell.automotive.Flags;
import com.android.wm.shell.automotive.mumd.common.AutoWmShellUtils;
import com.android.wm.shell.transition.Transitions;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.MockitoSession;
import org.mockito.quality.Strictness;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

@RunWith(AndroidJUnit4.class)
@EnableFlags(Flags.FLAG_ENABLE_MUMD_CAR_WM_SHELL)
public class CarWmShellHostTest {

    private MockitoSession mSession;
    private CarWmShellHost mHost;

    @Rule
    public SetFlagsRule mSetFlagsRule = new SetFlagsRule();

    @Mock private ShellTaskOrganizer mShellTaskOrganizer;
    @Mock private RootTaskDisplayAreaOrganizer mRootTaskDisplayAreaOrganizer;
    @Mock private Transitions mTransitions;
    @Mock private Handler mMainHandler;
    @Mock private AutoTransitionHandlerMediator mTransitionHandlerMediator;

    private static final int TEST_USER_ID = 10;
    private static final int TEST_DISPLAY_ID = 0;

    @Before
    public void setUp() {
        mSession = mockitoSession()
                .initMocks(this)
                .spyStatic(AutoWmShellUtils.class)
                .spyStatic(UserHandle.class)
                .strictness(Strictness.LENIENT)
                .startMocking();

        doReturn(TEST_USER_ID).when(UserHandle::getCallingUserId);
        doReturn(true).when(AutoWmShellUtils::isDriverMUMDScalableUIEnabled);
        doReturn(TEST_DISPLAY_ID).when(() ->
                AutoWmShellUtils.getMainDisplayIdAssignedToUser(any(), eq(TEST_USER_ID)));

        mHost = new CarWmShellHost(
                mShellTaskOrganizer,
                mRootTaskDisplayAreaOrganizer,
                mTransitions,
                mMainHandler,
                mTransitionHandlerMediator);
    }

    @After
    public void tearDown() {
        if (mSession != null) {
            mSession.finishMocking();
        }
    }

    @Test
    public void updateDisplayIdsForUser_delegatesToMediator() {
        // Arrange
        List<Integer> displayIds = List.of(TEST_DISPLAY_ID);

        // Act
        mHost.updateDisplayIdsForUser(TEST_USER_ID, displayIds);

        // Assert
        verify(mTransitionHandlerMediator).updateDisplayIdsForUser(TEST_USER_ID, displayIds);
    }

    @Test
    public void startTransition_success_returnsBinder() throws Exception {
        // Arrange
        int transitionType = 1;
        WindowContainerTransaction wct = new WindowContainerTransaction();
        IBinder mockTransitionBinder = mock(IBinder.class);

        ExtendedMockito.doAnswer(invocation -> {
            Supplier<IBinder> supplier = invocation.getArgument(1);
            return supplier.get();
        }).when(() -> AutoWmShellUtils.getSyncResult(
                eq(mMainHandler),
                any(Supplier.class),
                anyString()));

        when(mTransitions.startTransition(
                eq(transitionType), eq(wct), eq(mTransitionHandlerMediator)))
                .thenReturn(mockTransitionBinder);

        // Act
        IBinder result = mHost.startTransition(transitionType, wct);

        // Assert
        verify(mTransitions).startTransition(
                eq(transitionType), eq(wct), eq(mTransitionHandlerMediator));
        assertThat(result).isEqualTo(mockTransitionBinder);
    }

    @Test
    public void addHandler_registersWrappedHandlerToMediator() {
        // Arrange
        IBinder mockRemoteHandlerBinder = mock(IBinder.class);

        // Act
        mHost.addHandler(mockRemoteHandlerBinder);

        // Assert
        verify(mTransitionHandlerMediator).addTransitionHandlerForUser(
                any(AutoTransitionHandler.class), eq(TEST_USER_ID));
    }

    @Test
    public void createTask_registersListenerAndDelegatesToOrganizer() {
        // Arrange
        TaskCreationParams params = new TaskCreationParams.Builder().build();
        IBinder mockListenerBinder = mock(IBinder.class);
        TaskAppearedInfo expectedInfo = mock(TaskAppearedInfo.class);

        when(mShellTaskOrganizer.createTask(eq(params), any(RemoteTaskListenerWrapper.class)))
                .thenReturn(expectedInfo);

        // Act
        TaskAppearedInfo result = mHost.createTask(params, mockListenerBinder);

        // Assert
        verify(mShellTaskOrganizer).createTask(eq(params), any(RemoteTaskListenerWrapper.class));
        assertThat(result).isEqualTo(expectedInfo);
    }

    @Test
    public void getRunningTasks_delegatesToShellTaskOrganizer() {
        // Arrange
        ArrayList<RunningTaskInfo> tasks = new ArrayList<>();
        tasks.add(new RunningTaskInfo());
        when(mShellTaskOrganizer.getRunningTasks()).thenReturn(tasks);

        // Act
        ArrayList<RunningTaskInfo> result = mHost.getRunningTasks();

        // Assert
        verify(mShellTaskOrganizer).getRunningTasks();
        assertThat(result).isEqualTo(tasks);
    }

    @Test
    public void getRunningTasksForDisplay_delegatesWithDisplayId() {
        // Arrange
        int displayId = 2;
        ArrayList<RunningTaskInfo> tasksForDisplay = new ArrayList<>();
        when(mShellTaskOrganizer.getRunningTasks(displayId)).thenReturn(tasksForDisplay);

        // Act
        ArrayList<RunningTaskInfo> result = mHost.getRunningTasksForDisplay(displayId);

        // Assert
        verify(mShellTaskOrganizer).getRunningTasks(displayId);
        assertThat(result).isEqualTo(tasksForDisplay);
    }

    @Test
    public void getDisplayAreaLeash_callsRootTaskDisplayAreaOrganizer() {
        // Arrange
        int displayId = TEST_DISPLAY_ID;
        SurfaceControl mockLeash = mock(SurfaceControl.class);
        when(mockLeash.isValid()).thenReturn(true);
        when(mRootTaskDisplayAreaOrganizer.getDisplayAreaLeash(displayId)).thenReturn(mockLeash);

        // Act
        SurfaceControl result = mHost.getDisplayAreaLeash(displayId);

        // Assert
        verify(mRootTaskDisplayAreaOrganizer).getDisplayAreaLeash(displayId);
        assertThat(result).isNotNull();
    }

    @Test
    public void getDisplayAreaInfo_delegatesToRootTaskDisplayAreaOrganizer() {
        // Arrange
        int displayId = TEST_DISPLAY_ID;
        DisplayAreaInfo expectedInfo = mock(DisplayAreaInfo.class);
        when(mRootTaskDisplayAreaOrganizer.getDisplayAreaInfo(displayId)).thenReturn(expectedInfo);

        // Act
        DisplayAreaInfo result = mHost.getDisplayAreaInfo(displayId);

        // Assert
        verify(mRootTaskDisplayAreaOrganizer).getDisplayAreaInfo(displayId);
        assertThat(result).isEqualTo(expectedInfo);
    }
}
