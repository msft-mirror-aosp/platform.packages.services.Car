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
import android.hardware.camera2.CameraManager;
import android.os.Bundle;
import android.os.HandlerThread;
import android.util.Log;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.fragment.app.FragmentActivity;

import com.google.android.car.kitchensink.R;

import java.util.ArrayList;
import java.util.List;

public abstract class BaseSharedModeCameraPreviewActivity extends FragmentActivity {
    protected final List<SharedModeCameraPreviewManager> mSharedModeCameraPreviewManagerList =
            new ArrayList<>();

    protected final List<String> mSharedModeSupportingCameraIds = new ArrayList<>();

    protected final List<SurfaceView> mPreviewSurfaceViewList = new ArrayList<>();

    protected final List<CheckBox> mSelectionCheckBoxList = new ArrayList<>();

    protected CameraManager mCameraManager;

    protected HandlerThread mSessionHandlerThread;

    protected boolean mIsPreviewStarted;

    /** Required method from subclasses to provide a tag to use for logging. */
    protected abstract String getTagForSubclass();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setupContentViewForSubclass();

        setContentView(R.layout.camera2_shared_mode_camera_preview_activity);

        Button startPreviewButton = (Button) findViewById(R.id.start_preview_button);
        startPreviewButton.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        startSharedCameraPreviews();
                    }
                });

        Button stopPreviewButton = (Button) findViewById(R.id.stop_preview_button);
        stopPreviewButton.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        stopSharedCameraPreviews();
                    }
                });

        Button quitButton = (Button) findViewById(R.id.quit_button);
        quitButton.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        finish();
                    }
                });

        // Set up the session handler.
        mSessionHandlerThread = new HandlerThread(getTagForSubclass() + "_session_thread");
        mSessionHandlerThread.start();

        TextView processInfoText = findViewById(R.id.process_info_text);
        processInfoText.setText(
                getString(R.string.camera2_client_label_with_pid, android.os.Process.myPid()));

        // Add supported cameras (that have configurations which allow
        // for shared mode).
        mSharedModeSupportingCameraIds.addAll(retrieveConnectedSharedModeCameraIds());

        // Set up views only for the applicable connected cameras.
        addEmptyCellPreviewsForConnectedCameras();

        // Create a connection to each applicable camera.
        for (int cameraIdx = 0; cameraIdx < mSharedModeSupportingCameraIds.size(); cameraIdx++) {
            Log.i(
                    getTagForSubclass(),
                    "Setting up a connection to the camera with ID "
                            + mSharedModeSupportingCameraIds.get(cameraIdx));

            SharedModeCameraPreviewManager sharedModeCameraPreviewManager =
                    new SharedModeCameraPreviewManager(
                            mSharedModeSupportingCameraIds.get(cameraIdx),
                            mPreviewSurfaceViewList.get(cameraIdx),
                            mCameraManager,
                            mSessionHandlerThread);
            mSharedModeCameraPreviewManagerList.add(sharedModeCameraPreviewManager);
        }
    }

    /* Optional method for subclasses to configure their own views. */
    protected void setupContentViewForSubclass() {
        // By default, this is a no-op, but allows for subclasses to configure their view content.
    }

    private void initializeCameraManagerIfNeeded() {
        if (mCameraManager != null) {
            return;
        }

        mCameraManager = getSystemService(CameraManager.class);
    }

    private List<String> retrieveConnectedSharedModeCameraIds() {
        initializeCameraManagerIfNeeded();

        ArrayList<String> sharedModeSupportingCameraIds = new ArrayList<>();
        try {
            String[] connectedCameraIds = mCameraManager.getCameraIdListNoLazy();
            if (connectedCameraIds.length == 0) {
                Log.w(
                        getTagForSubclass(),
                        "Camera service reported no cameras connected to device.");
                return sharedModeSupportingCameraIds;
            }

            for (String thisCameraId : connectedCameraIds) {
                // Only cameras that support shared mode will be added for the preview.
                if (mCameraManager.isCameraDeviceSharingSupported(thisCameraId)) {
                    sharedModeSupportingCameraIds.add(thisCameraId);
                }
            }
        } catch (CameraAccessException e) {
            Log.e(getTagForSubclass(), "Failed to get camera ID list, got:", e);
        } catch (Exception e) {
            Log.e(getTagForSubclass(), "Unable to retrieve camera IDs, got:", e);
        }

        Log.i(
                getTagForSubclass(),
                "Detected "
                        + sharedModeSupportingCameraIds.size()
                        + " camera(s) "
                        + "supporting shared mode.");
        return sharedModeSupportingCameraIds;
    }

    private void addEmptyCellPreviewsForConnectedCameras() {
        if (mSharedModeSupportingCameraIds.isEmpty()) {
            return;
        }

        // Adds preview cells in a square-like grid.
        int numColumns = (int) Math.ceil(Math.sqrt(mSharedModeSupportingCameraIds.size()));
        int numRows = -Math.floorDiv(-mSharedModeSupportingCameraIds.size(), numColumns);
        int numPadded = numColumns * numRows - mSharedModeSupportingCameraIds.size();
        int numCellsInTheLastRow = numColumns - numPadded;

        LinearLayout previewRoot = (LinearLayout) findViewById(R.id.preview_root);

        // Fill every row completely with preview cells expect for the last row.
        for (int i = 0; i < numRows - 1; i++) {
            LinearLayout previewRow =
                    (LinearLayout)
                            View.inflate(this, R.layout.camera2_preview_row, /* root= */ null);
            previewRoot.addView(
                    previewRow,
                    new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            /* weight= */ 1f));
            for (int j = 0; j < numColumns; j++) {
                addPreviewSurfaceViewForCamera(previewRow, /* camIdx= */ i * numColumns + j);
            }
        }

        // Add the last row.
        LinearLayout lastPreviewRow =
                (LinearLayout)
                        View.inflate(
                                /* context= */ this,
                                R.layout.camera2_preview_row,
                                /* root= */ null);
        previewRoot.addView(
                lastPreviewRow,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        /* weight= */ 1f));
        for (int j = 0; j < numCellsInTheLastRow; j++) {
            addPreviewSurfaceViewForCamera(
                    lastPreviewRow, /* camIdx= */ (numRows - 1) * numColumns + j);
        }

        // If the last row has only one cell, add padding to ensure it's the appropriate width.
        for (int j = numCellsInTheLastRow; j < numColumns; j++) {
            LinearLayout emptyCellForPadding =
                    (LinearLayout)
                            View.inflate(
                                    /* context= */ this,
                                    R.layout.camera2_preview_empty_cell,
                                    /* root= */ null);
            lastPreviewRow.addView(
                    emptyCellForPadding,
                    new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            /* weight= */ 1f));
        }
    }

    private void addPreviewSurfaceViewForCamera(ViewGroup parent, int camIdx) {
        LinearLayout previewLayout =
                (LinearLayout)
                        View.inflate(
                                /* context= */ this,
                                R.layout.camera2_preview_cell,
                                /* root= */ null);
        parent.addView(
                previewLayout,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        /* weight= */ 1f));

        CheckBox selectionCheckBox = (CheckBox) previewLayout.findViewById(R.id.selection_checkbox);
        selectionCheckBox.setText(
                getString(
                        R.string.camera2_selection_checkbox,
                        mSharedModeSupportingCameraIds.get(camIdx)));
        mSelectionCheckBoxList.add(selectionCheckBox);

        SurfaceView surfaceView = (SurfaceView) previewLayout.findViewById(R.id.preview_surface);
        mPreviewSurfaceViewList.add(surfaceView);
    }

    protected void startSharedCameraPreviews() {
        // Do nothing if a session has already started.
        if (mIsPreviewStarted) {
            Log.i(
                    getTagForSubclass(),
                    "Start preview button pressed when a session is already running.");
            return;
        }

        // Disable the checkboxes while the session is ongoing.
        boolean atleastOneCameraSelected =
                mSelectionCheckBoxList.stream().anyMatch(CheckBox::isChecked);
        if (!atleastOneCameraSelected) {
            Log.w(getTagForSubclass(), "Start preview clicked but no cameras were selected");
            Toast.makeText(
                            this,
                            getString(R.string.camera2_no_cameras_selected),
                            Toast.LENGTH_SHORT)
                    .show();
            return;
        }

        ArrayList<String> camerasWithPreviewStarted = new ArrayList<>();

        // Start previews depending on the selected cameras.
        for (int thisCamIdx = 0; thisCamIdx < mSharedModeSupportingCameraIds.size(); thisCamIdx++) {
            if (mSelectionCheckBoxList.get(thisCamIdx).isChecked()) {
                String thisCameraId = mSharedModeSupportingCameraIds.get(thisCamIdx);
                SharedModeCameraPreviewManager thisCameraPreviewManager =
                        mSharedModeCameraPreviewManagerList.get(thisCamIdx);
                // Before starting streaming, ensure that the camera has been opened.
                if (!thisCameraPreviewManager.isCameraCurrentlyOpen()) {
                    boolean openSuccess = thisCameraPreviewManager.openSharedCamera();
                    if (!openSuccess) {
                        Log.e(getTagForSubclass(), "Error opening the camera " + thisCameraId);
                        thisCameraPreviewManager.releaseResources();
                        continue;
                    }
                }

                try {
                    thisCameraPreviewManager.startSharedPreviewSession();
                } catch (Exception e) {
                    Log.e(
                            getTagForSubclass(),
                            "Failed to start the preview session for camera " + thisCameraId,
                            e);
                    thisCameraPreviewManager.releaseResources();
                    continue;
                }

                camerasWithPreviewStarted.add(thisCameraId);
            }
        }

        if (!camerasWithPreviewStarted.isEmpty()) {
            mIsPreviewStarted = true;

            // Disable the checkboxes while the preview is being shown.
            for (int thisCamIdx = 0;
                    thisCamIdx < mSharedModeSupportingCameraIds.size();
                    thisCamIdx++) {
                String thisCameraId = mSharedModeSupportingCameraIds.get(thisCamIdx);
                CheckBox thisCheckbox = mSelectionCheckBoxList.get(thisCamIdx);
                if (thisCheckbox.isChecked() && !camerasWithPreviewStarted.contains(thisCameraId)) {
                    // A preview wasn't started for this camera, so uncheck the box.
                    thisCheckbox.setChecked(false);
                }
                thisCheckbox.setEnabled(false);
            }
        }
    }

    protected void stopSharedCameraPreviews() {
        if (!mIsPreviewStarted) {
            Log.i(getTagForSubclass(), "Stop previews called when no previews have been started");
            return;
        }

        // Stop all active previews, and close the cameras as well.
        for (int thisCamIdx = 0; thisCamIdx < mSharedModeSupportingCameraIds.size(); thisCamIdx++) {
            if (mSelectionCheckBoxList.get(thisCamIdx).isChecked()) {
                SharedModeCameraPreviewManager thisCamPreviewManager =
                        mSharedModeCameraPreviewManagerList.get(thisCamIdx);
                try {
                    thisCamPreviewManager.stopSession();
                    thisCamPreviewManager.closeCamera();
                } catch (Exception e) {
                    Log.e(
                            getTagForSubclass(),
                            "Failed to stop the session or close camera "
                                    + mSharedModeSupportingCameraIds.get(thisCamIdx),
                            e);
                    thisCamPreviewManager.releaseResources();
                }
            }
        }

        // Re-enable the checkboxes.
        for (CheckBox thisCheckbox : mSelectionCheckBoxList) {
            thisCheckbox.setEnabled(true);
        }

        mIsPreviewStarted = false;
    }

    @Override
    protected void onDestroy() {
        Log.i(getTagForSubclass(), "onDestroy called to clean up the shared mode session");
        for (SharedModeCameraPreviewManager sharedModePreviewManager :
                mSharedModeCameraPreviewManagerList) {
            sharedModePreviewManager.releaseResources();
        }
        try {
            if (mSessionHandlerThread != null) {
                mSessionHandlerThread.quitSafely();
                mSessionHandlerThread.join();
            }
        } catch (Exception e) {
            Log.e(getTagForSubclass(), "Error while closing session thread.", e);
        }
        super.onDestroy();
    }
}
