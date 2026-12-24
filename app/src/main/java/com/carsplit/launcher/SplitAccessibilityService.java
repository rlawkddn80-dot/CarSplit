package com.carsplit.launcher;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.Intent;
import android.graphics.Path;
import android.graphics.Rect;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;

public class SplitAccessibilityService extends AccessibilityService {

    private static volatile SplitAccessibilityService instance;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public static boolean isRunning() {
        return instance != null;
    }

    public static SplitAccessibilityService getInstance() {
        return instance;
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        // On-demand service only; no background overhead
    }

    @Override
    public void onInterrupt() {
        // No-op
    }

    @Override
    public boolean onUnbind(Intent intent) {
        instance = null;
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        instance = null;
        super.onDestroy();
    }

    /**
     * Fallback split-screen sequence for ROMs where FLAG_ACTIVITY_LAUNCH_ADJACENT
     * does not trigger split-screen from fullscreen.
     */
    public void runAccessibilitySplit(
            final String leftPkg,
            final String rightPkg,
            final int stepDelayMs,
            final boolean autoRatio,
            final int targetLeftPercent
    ) {
        mainHandler.post(() -> {
            Intent leftIntent = getPackageManager().getLaunchIntentForPackage(leftPkg);
            if (leftIntent == null) return;
            leftIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(leftIntent);

            mainHandler.postDelayed(() -> {
                performGlobalAction(GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN);

                mainHandler.postDelayed(() -> {
                    Intent rightIntent = getPackageManager().getLaunchIntentForPackage(rightPkg);
                    if (rightIntent != null) {
                        rightIntent.addFlags(
                                Intent.FLAG_ACTIVITY_NEW_TASK
                                        | Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT
                                        | Intent.FLAG_ACTIVITY_CLEAR_TOP
                        );
                        startActivity(rightIntent);
                    }

                    if (autoRatio && targetLeftPercent != 50) {
                        scheduleDividerDrag(targetLeftPercent, 1400);
                    }
                }, Math.max(600, stepDelayMs));
            }, Math.max(800, stepDelayMs));
        });
    }

    /**
     * Schedules a smooth swipe on the split-screen center divider bar
     * from 50% to the desired ratio (e.g., 67% for 2:1).
     */
    public void scheduleDividerDrag(final int targetLeftPercent, final long delayMs) {
        if (targetLeftPercent <= 51) return;
        mainHandler.postDelayed(() -> performDividerDrag(targetLeftPercent), delayMs);
    }

    private void performDividerDrag(int targetLeftPercent) {
        WindowManager wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        if (wm == null) return;

        int width;
        int height;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Rect bounds = wm.getCurrentWindowMetrics().getBounds();
            width = bounds.width();
            height = bounds.height();
        } else {
            DisplayMetrics dm = new DisplayMetrics();
            wm.getDefaultDisplay().getRealMetrics(dm);
            width = dm.widthPixels;
            height = dm.heightPixels;
        }

        if (width <= 0 || height <= 0) return;

        Path path = new Path();
        if (width >= height) {
            // Landscape (12.3" carlet): drag divider horizontally from center (50%) to target%
            float startX = width * 0.50f;
            float endX = width * (targetLeftPercent / 100.0f);
            float centerY = height * 0.50f;
            path.moveTo(startX, centerY);
            path.lineTo(endX, centerY);
        } else {
            // Portrait fallback
            float centerX = width * 0.50f;
            float startY = height * 0.50f;
            float endY = height * (targetLeftPercent / 100.0f);
            path.moveTo(centerX, startY);
            path.lineTo(centerX, endY);
        }

        GestureDescription.StrokeDescription stroke =
                new GestureDescription.StrokeDescription(path, 0, 450);
        GestureDescription gesture = new GestureDescription.Builder()
                .addStroke(stroke)
                .build();

        dispatchGesture(gesture, null, null);
    }
}
