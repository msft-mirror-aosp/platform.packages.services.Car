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

package com.google.android.car.kitchensink.camera2;

import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CameraSharedCaptureSession;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.TotalCaptureResult;
import android.hardware.camera2.params.OutputConfiguration;
import android.hardware.camera2.params.SessionConfiguration;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.Message;
import android.util.Log;
import android.util.Size;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicLong;

final class SharedModeCameraPreviewManager {
    private static final String TAG = SharedModeCameraPreviewManager.class.getSimpleName();
    private static final int MSG_SHARED_SURFACE_READY = 1;
    private static final int MSG_SHARED_CAMERA_OPENED = 2;
    private static final int MSG_SHARED_SESSION_REQUESTED = 3;
    private static final Size DEFAULT_SHARED_SESSION_VIDEO_SIZE =
            new Size(/* width= */ 1920, /* height= */ 1080);
    private final SessionStateListener mSessionStateListener;
    private final CameraDeviceStateListener mCameraDeviceStateListener;
    private final SurfacePreviewListener mSurfacePreviewListener;
    private final SessionCaptureListener mSessionCaptureListener;
    private final String mCameraId;
    private final SurfaceView mSurfaceView;
    private final CameraManager mCameraManager;
    private final Handler mSessionHandler;
    private final Handler mConfigHandler;
    private boolean mIsSurfaceCreated;
    private volatile boolean mIsPrimaryClientConnected;
    private volatile boolean mIsCameraConnected;
    private volatile boolean mIsPreviewSessionRequested;
    private volatile boolean mIsPreviewSessionInitiated;
    private volatile CameraDevice mCameraDevice;
    private volatile CaptureRequest mCaptureRequest;
    private volatile CameraCaptureSession mCaptureSession;

    /**
     * SharedModeCameraPreviewManager Class designed to create and manage a shared camera preview
     * for a single camera device.
     *
     * @param cameraId Specifies for which camera this instance is managing the preview
     * @param surfaceView The SurfaceView on which the preview will be shown
     * @param cameraManager The system camera manager
     */
    SharedModeCameraPreviewManager(
            String cameraId,
            SurfaceView surfaceView,
            CameraManager cameraManager,
            HandlerThread sessionHandlerThread) {
        mCameraId = cameraId;
        mSurfaceView = surfaceView;
        mCameraManager = cameraManager;

        // Set a size in accordance with the default shared session config. */
        mSurfaceView
                .getHolder()
                .setFixedSize(
                        DEFAULT_SHARED_SESSION_VIDEO_SIZE.getWidth(),
                        DEFAULT_SHARED_SESSION_VIDEO_SIZE.getHeight());

        mSurfacePreviewListener = new SurfacePreviewListener();
        mSurfaceView.getHolder().addCallback(mSurfacePreviewListener);

        mCameraDeviceStateListener = new CameraDeviceStateListener();
        mSessionStateListener = new SessionStateListener();
        mSessionCaptureListener = new SessionCaptureListener();

        mSessionHandler = new Handler(sessionHandlerThread.getLooper());
        mConfigHandler = new Handler(Looper.getMainLooper(), new CameraSurfaceInitListener());
    }

    boolean openSharedCamera() {
        try {
            Log.d(TAG, "Opening camera " + mCameraId);
            Executor sessionExecutor = new SessionExecutor(mSessionHandler);
            mCameraManager.openSharedCamera(mCameraId, sessionExecutor, mCameraDeviceStateListener);
        } catch (CameraAccessException | IllegalStateException e) {
            Log.e(TAG, "Failed to open camera " + mCameraId + ". Got:", e);
            return false;
        }

        return true;
    }

    void closeCamera() {
        // Since the current active camera device variable is marked as a volatile one, invoke its
        // `close` method on a local reference to ensure it stays stable throughout here.
        CameraDevice camera = mCameraDevice;
        if (camera != null) {
            try {
                camera.close();
            } catch (Exception e) {
                Log.e(TAG, "Failed to close camera device " + mCameraId, e);
            }

            // `mCameraDevice` is used for clearing the reference itself.
            mCameraDevice = null;
            mIsCameraConnected = false;
            Log.d(TAG, "Closed camera " + mCameraId);
        }
    }

    void releaseResources() {
        // Ensure that the session has stopped and then close the connection to the camera.
        stopSession();
        closeCamera();

        if (mSurfaceView != null) {
            mSurfaceView.getHolder().removeCallback(mSurfacePreviewListener);
        }
    }

    /*
     * Whether the camera is currently open.
     *
     * Note that this does not check whether a surface has been attached as well.
     */
    boolean isCameraCurrentlyOpen() {
        return (mCameraDevice != null) && mIsCameraConnected;
    }

    void startSharedPreviewSession() {
        mIsPreviewSessionRequested = true;
        mConfigHandler.sendEmptyMessage(MSG_SHARED_SESSION_REQUESTED);
    }

    void stopSession() {
        Log.d(TAG, "Attempting to stop current preview session of camera " + mCameraId);
        try {
            if (mCaptureSession != null) {
                if (mIsPrimaryClientConnected) {
                    // `stopRepeating()` is meant to be called by the primary client.
                    try {
                        mCaptureSession.stopRepeating();
                    } catch (Exception e) {
                        Log.e(TAG, "Failed to stop the stream from the primary client", e);
                    }
                } else {
                    // For secondary clients, use `stopStreaming()` instead.
                    CameraSharedCaptureSession sharedCaptureSession =
                            (CameraSharedCaptureSession) mCaptureSession;
                    try {
                        sharedCaptureSession.stopStreaming();
                    } catch (Exception e) {
                        Log.w(TAG, "Failed to stop the stream from a secondary client", e);
                    }
                }

                try {
                    mCaptureSession.close();
                } catch (Exception e) {
                    Log.e(TAG, "Failed to close the capture session", e);
                }

                mCaptureSession = null;
            }
            Log.d(TAG, "Stopped capture session " + mCameraId);
        } catch (Exception e) {
            Log.e(TAG, "Exception caught while stopping camera session " + mCameraId, e);
        }
        mIsPreviewSessionRequested = false;
        mIsPreviewSessionInitiated = false;
    }

    long getFrameCountOfLastSession() {
        return mSessionCaptureListener.getFrameCount();
    }

    final class SurfacePreviewListener implements SurfaceHolder.Callback {

        @Override
        public void surfaceCreated(@NonNull SurfaceHolder holder) {
            Log.d(TAG, "Surface created");
            mIsSurfaceCreated = true;
            mConfigHandler.sendEmptyMessage(MSG_SHARED_SURFACE_READY);
        }

        @Override
        public void surfaceChanged(
                @NonNull SurfaceHolder holder, int format, int width, int height) {
            Log.d(TAG, "Surface Changed to: " + width + "x" + height);
        }

        @Override
        public void surfaceDestroyed(@NonNull SurfaceHolder holder) {
            Log.d(TAG, "Surface destroyed");
            mIsSurfaceCreated = false;
        }
    }

    static final class SessionExecutor implements Executor {
        private final Handler mExecutorHandler;

        SessionExecutor(Handler handler) {
            mExecutorHandler = handler;
        }

        @Override
        public void execute(Runnable runCmd) {
            mExecutorHandler.post(runCmd);
        }
    }

    final class CameraDeviceStateListener extends CameraDevice.StateCallback {

        @Override
        public void onOpened(@NonNull CameraDevice camera) {
            Log.w(TAG, "onOpened called, which is unexpected since this is a shared mode session.");
        }

        @Override
        public void onOpenedInSharedMode(@NonNull CameraDevice camera, boolean isPrimaryClient) {
            Log.d(
                    TAG,
                    "Camera Opened in Shared mode. For Camera Id: "
                            + mCameraId
                            + ". Is Primary Client? "
                            + isPrimaryClient);
            mCameraDevice = camera;
            mIsPrimaryClientConnected = isPrimaryClient;
            mIsCameraConnected = true;
            mConfigHandler.sendEmptyMessage(MSG_SHARED_CAMERA_OPENED);
        }

        @Override
        public void onClientSharedAccessPriorityChanged(
                CameraDevice camera, boolean isPrimaryClient) {
            if (mIsPrimaryClientConnected == isPrimaryClient) {
                return;
            }

            Log.i(
                    TAG,
                    "Client shared access priority changed for camera "
                            + mCameraId
                            + ". New primary client status: "
                            + isPrimaryClient);
            mIsPrimaryClientConnected = isPrimaryClient;
        }

        @Override
        public void onDisconnected(@NonNull CameraDevice camera) {
            mIsCameraConnected = false;

            // Explicitly stop the session if there is one and close the connection to the camera.
            stopSession();
            closeCamera();
        }

        @Override
        public void onClosed(@NonNull CameraDevice camera) {
            mIsCameraConnected = false;

            // Since the connection to the camera is already closed, update the reference
            // accordingly.
            mCameraDevice = null;
        }

        @Override
        public void onError(@NonNull CameraDevice camera, int error) {
            mIsCameraConnected = false;

            // Explicitly stop the session if there is one and close the connection to the camera.
            stopSession();
            closeCamera();
        }
    }

    final class CameraSurfaceInitListener implements Handler.Callback {
        @Override
        public boolean handleMessage(@NonNull Message msg) {
            switch (msg.what) {
                case MSG_SHARED_CAMERA_OPENED:
                case MSG_SHARED_SURFACE_READY:
                case MSG_SHARED_SESSION_REQUESTED:
                    if (isCameraCurrentlyOpen() && mIsSurfaceCreated) {
                        // Camera and surfaces ready to start new capture session
                        if (mIsPreviewSessionRequested && !mIsPreviewSessionInitiated) {
                            // Preview session requested but not created
                            Log.d(TAG, "All conditions satisfied, starting preview session.");
                            createSharedPreviewSession();
                        }
                    }
            }
            return true;
        }
    }

    private void createSharedPreviewSession() {
        mIsPreviewSessionInitiated = true;

        try {
            List<OutputConfiguration> outputs = new ArrayList<>();
            outputs.add(new OutputConfiguration(mSurfaceView.getHolder().getSurface()));
            // Since the camera can be shared across processes, set up the config that way.
            SessionConfiguration sessionConfig =
                    new SessionConfiguration(
                            SessionConfiguration.SESSION_SHARED,
                            outputs,
                            new SessionExecutor(mSessionHandler),
                            mSessionStateListener);

            // Only primary clients can create and modify the capture parameters.
            if (mIsPrimaryClientConnected) {
                CaptureRequest.Builder captureRequestBuilder =
                        mCameraDevice.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
                captureRequestBuilder.addTarget(mSurfaceView.getHolder().getSurface());
                mCaptureRequest = captureRequestBuilder.build();
                sessionConfig.setSessionParameters(mCaptureRequest);
            }

            mCameraDevice.createCaptureSession(sessionConfig);
            Log.d(TAG, "Created preview capture session for camera " + mCameraId);
        } catch (CameraAccessException | IllegalStateException e) {
            Log.e(TAG, "Failed to create preview capture session with camera " + mCameraId, e);
            mIsPreviewSessionInitiated = false;
        }
    }

    final class SessionStateListener extends CameraCaptureSession.StateCallback {
        @Override
        public void onConfigured(@NonNull CameraCaptureSession session) {
            mCaptureSession = session;
            try {
                mSessionCaptureListener.resetFrameCount();

                if (mIsPrimaryClientConnected) {
                    // For the primary camera, start the stream.
                    mCaptureSession.setRepeatingRequest(
                            mCaptureRequest, mSessionCaptureListener, mSessionHandler);
                } else {
                    // Since this is not a primary camera, and a stream has already started, join
                    // it via the shared capture session.
                    CameraSharedCaptureSession sharedCaptureSession =
                            (CameraSharedCaptureSession) session;
                    List<Surface> surfaces = List.of(mSurfaceView.getHolder().getSurface());
                    Executor executor = new SessionExecutor(mSessionHandler);
                    sharedCaptureSession.startStreaming(
                            surfaces, executor, mSessionCaptureListener);
                }

                if (mIsPreviewSessionRequested) {
                    Log.d(TAG, "Successfully started preview session with camera " + mCameraId);
                }
            } catch (CameraAccessException | IllegalStateException | IllegalArgumentException e) {
                Log.e(TAG, "Failed to start camera preview with camera " + mCameraId, e);
            }

            mIsPreviewSessionInitiated = false;
        }

        @Override
        public void onConfigureFailed(@NonNull CameraCaptureSession session) {
            Log.e(TAG, "Failed to configure session with camera " + mCameraId);
            mIsPreviewSessionInitiated = false;
        }
    }

    static final class SessionCaptureListener extends CameraCaptureSession.CaptureCallback {
        private final AtomicLong mFrameCount = new AtomicLong(0);

        @Override
        public void onCaptureCompleted(
                @NonNull CameraCaptureSession session,
                @NonNull CaptureRequest request,
                @NonNull TotalCaptureResult result) {
            mFrameCount.incrementAndGet();
        }

        public void resetFrameCount() {
            mFrameCount.set(0);
        }

        public long getFrameCount() {
            return mFrameCount.get();
        }
    }
}
