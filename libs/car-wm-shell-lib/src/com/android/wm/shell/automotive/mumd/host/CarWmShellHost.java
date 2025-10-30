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

import static com.android.wm.shell.automotive.Flags.FLAG_ENABLE_MUMD_CAR_WM_SHELL;

import android.annotation.FlaggedApi;
import android.app.ActivityManager.RunningTaskInfo;
import android.os.Binder;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.UserHandle;
import android.util.Log;
import android.util.SparseArray;
import android.view.SurfaceControl;
import android.window.DisplayAreaInfo;
import android.window.TaskAppearedInfo;
import android.window.TaskCreationParams;
import android.window.WindowContainerTransaction;

import androidx.annotation.GuardedBy;

import com.android.wm.shell.RootTaskDisplayAreaOrganizer;
import com.android.wm.shell.ShellTaskOrganizer;
import com.android.wm.shell.automotive.mumd.common.AutoWmShellUtils;
import com.android.wm.shell.automotive.mumd.remote.internal.ITaskListener;
import com.android.wm.shell.automotive.mumd.remote.internal.ITransitionHandler;
import com.android.wm.shell.shared.annotations.ShellMainThread;
import com.android.wm.shell.transition.Transitions;

import java.util.ArrayList;
import java.util.List;

import javax.inject.Inject;

/**
 * A host that forwards requests from proxies to the wm-shell in MUMD scalable ui.
 *
 * The host can directly call methods on the wm-shell. The following is a list of wm-shell classes
 * that the host can currently connect to for proxies.
 * - Transitions, ShellTaskOrganizer, RootTaskDisplayAreaOrganizer
 */
@FlaggedApi(FLAG_ENABLE_MUMD_CAR_WM_SHELL)
public class CarWmShellHost extends ICarWmShellHost.Stub {
    private static final String TAG = CarWmShellHost.class.getSimpleName();
    private static final boolean DEBUG = Build.isDebuggable();

    private ShellTaskOrganizer mShellTaskOrganizer;
    private RootTaskDisplayAreaOrganizer mRootTaskDisplayAreaOrganizer;
    private Transitions mTransitions;
    private Handler mMainHandler;
    private AutoTransitionHandlerMediator mTransitionHandlerMediator;

    @GuardedBy("mLock")
    private SparseArray<ArrayList<RemoteTaskListenerWrapper>> mTaskListeners;
    private Object mLock = new Object();

    @Inject
    public CarWmShellHost(ShellTaskOrganizer shellTaskOrganizer,
            RootTaskDisplayAreaOrganizer rootTaskDisplayAreaOrganizer,
            Transitions transitions,
            @ShellMainThread Handler mainHandler,
            AutoTransitionHandlerMediator transitionHandlerMediator) {
        mShellTaskOrganizer = shellTaskOrganizer;
        mRootTaskDisplayAreaOrganizer = rootTaskDisplayAreaOrganizer;
        mTransitions = transitions;
        mMainHandler = mainHandler;
        mTransitionHandlerMediator = transitionHandlerMediator;

        mTaskListeners = new SparseArray<>();
    }

    /**
     * Updates the display IDs of the transition handler.
     *
     * The updated display IDs are used when selecting which transition handler to use in the
     * transition handler mediator.
     *
     * @param userId The user id for the transition handler
     * @param displayIds The display IDs of the occupant zone the user is logged into
     */
    @Override
    public void updateDisplayIdsForUser(int userId, List displayIds) {
        mTransitionHandlerMediator.updateDisplayIdsForUser(userId, displayIds);
    }

    /* For Transitions */
    /**
     * Delegates {@link Transitions#startTransition(int, WindowContainerTransaction,
     * Transitions.TransitionHandler)} from proxy to wm-shell.
     *
     * Since it needs to be executed on the main thread of the wm-shell, 'startTransition' is
     * posted into the main handler. The binder thread must wait until the main handler has
     * completed it.
     */
    @Override
    public IBinder startTransition(int type, WindowContainerTransaction wct) {
        if (DEBUG) {
            Log.d(TAG, "startTransition: type=" + type + " wct=" + wct + " callingUid="
                    + Binder.getCallingUid());
        }
        try {
            return AutoWmShellUtils.getSyncResult(mMainHandler,
                    () -> mTransitions.startTransition(type, wct, mTransitionHandlerMediator),
                    "startTransition");
        } catch (Exception e) {
            Log.e(TAG, "Failed to startTransition.", e);
            // TODO: Should we return an empty binder to prevent a SysUI crash that could occur when
            //  returning null?
            return null;
        }
    }

    /**
     * Intercepts {@link Transitions#addHandler(Transitions.TransitionHandler)} from proxy and adds
     * this handler with calling user id to the transition handler mediator.
     *
     * @param handler The transition handler for the proxy
     */
    @Override
    public void addHandler(IBinder handler) {
        int userId = UserHandle.getCallingUserId();
        ITransitionHandler remoteHandler = ITransitionHandler.Stub.asInterface(handler);
        mTransitionHandlerMediator.addTransitionHandlerForUser(
                new AutoTransitionHandler(mMainHandler, remoteHandler), userId);

        if (DEBUG) {
            Log.d(TAG, "addHandler: userId=" + userId + " handler=" + handler);
        }
    }

    /* For ShellTaskOrganizer */

    /**
     * Delegates {@link ShellTaskOrganizer#createTask(TaskCreationParams,
     * ShellTaskOrganizer.TaskListener)} from proxy to the wm-shell.
     *
     * @param listener The task listener for the proxy. It is added to mTaskListeners with calling
     *                 user id so that host can remove it when the proxy is died.
     */
    @Override
    public TaskAppearedInfo createTask(TaskCreationParams params, IBinder listener) {
        if (DEBUG) {
            Log.d(TAG, "createTask: name=" + params.getName()
                    + " displayId=" + params.getDisplayId());
        }
        int userId = UserHandle.getCallingUserId();
        ArrayList<RemoteTaskListenerWrapper> listeners = mTaskListeners.get(userId);
        if (listeners == null) {
            listeners = new ArrayList<>();
            mTaskListeners.put(userId, listeners);
        }

        ITaskListener remoteListener = ITaskListener.Stub.asInterface(listener);
        RemoteTaskListenerWrapper remoteTaskListenerWrapper =
                new RemoteTaskListenerWrapper(remoteListener);
        listeners.add(remoteTaskListenerWrapper);
        return mShellTaskOrganizer.createTask(params, remoteTaskListenerWrapper);
    }

    /**
     * Delegates {@link ShellTaskOrganizer#getRunningTasks()} from proxy to the wm-shell.
     */
    @Override
    public ArrayList<RunningTaskInfo> getRunningTasks() {
        return mShellTaskOrganizer.getRunningTasks();
    }

    /**
     * Delegates {@link ShellTaskOrganizer#getRunningTasks(int)} from proxy to the wm-shell.
     */
    @Override
    public ArrayList<RunningTaskInfo> getRunningTasksForDisplay(int displayId) {
        return mShellTaskOrganizer.getRunningTasks(displayId);
    }

    /* For RootTaskDisplayAreaOrganizer */

    /**
     * Delegates {@link RootTaskDisplayAreaOrganizer#getDisplayAreaLeash(int)} from proxy to the
     * wm-shell.
     */
    @Override
    public SurfaceControl getDisplayAreaLeash(int displayId) {
        SurfaceControl sc = new SurfaceControl();
        SurfaceControl leash = mRootTaskDisplayAreaOrganizer.getDisplayAreaLeash(displayId);
        if (leash.isValid()) {
            sc.copyFrom(leash, "getDisplayAreaLeash");
        }
        return sc;
    }

    /**
     * Delegates {@link RootTaskDisplayAreaOrganizer#getDisplayAreaInfo(int)} from proxy to the
     * wm-shell.
     */
    @Override
    public DisplayAreaInfo getDisplayAreaInfo(int displayId) {
        return mRootTaskDisplayAreaOrganizer.getDisplayAreaInfo(displayId);
    }
}
