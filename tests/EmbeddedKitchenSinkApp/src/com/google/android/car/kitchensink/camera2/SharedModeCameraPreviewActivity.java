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
import android.util.Log;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;

import androidx.fragment.app.FragmentActivity;

import com.google.android.car.kitchensink.R;

import java.util.ArrayList;
import java.util.List;

public class SharedModeCameraPreviewActivity extends FragmentActivity {
    private static final String TAG = SharedModeCameraPreviewActivity.class.getSimpleName();

    private CameraManager mCameraManager;

    private final List<String> mSharedModeSupportingCameraIds = new ArrayList<>();

    private final List<SurfaceView> mPreviewSurfaceViewList = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.camera2_shared_mode_camera_preview_activity);

        Button quitButton = (Button) findViewById(R.id.quit_button);
        quitButton.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        finish();
                    }
                });

        // Add supported cameras (that have configurations which allow
        // for shared mode).
        mSharedModeSupportingCameraIds.addAll(retrieveConnectedSharedModeCameraIds());

        // Set up views only for the applicable connected cameras.
        addEmptyCellPreviewsForConnectedCameras();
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
                Log.w(TAG, "Camera service reported no cameras connected to device.");
                return sharedModeSupportingCameraIds;
            }

            for (String thisCameraId : connectedCameraIds) {
                // Only cameras that support shared mode will be added for the preview.
                if (mCameraManager.isCameraDeviceSharingSupported(thisCameraId)) {
                    sharedModeSupportingCameraIds.add(thisCameraId);
                }
            }
        } catch (CameraAccessException e) {
            Log.e(TAG, "Failed to get camera ID list, got:", e);
        } catch (Exception e) {
            Log.e(TAG, "Unable to retrieve camera IDs, got:", e);
        }

        Log.i(
                TAG,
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

        CheckBox selectionCheckbox = (CheckBox) previewLayout.findViewById(R.id.selection_checkbox);
        selectionCheckbox.setText(
                getString(
                        R.string.camera2_selection_checkbox,
                        mSharedModeSupportingCameraIds.get(camIdx)));

        SurfaceView surfaceView = (SurfaceView) previewLayout.findViewById(R.id.preview_surface);
        mPreviewSurfaceViewList.add(surfaceView);
    }
}
