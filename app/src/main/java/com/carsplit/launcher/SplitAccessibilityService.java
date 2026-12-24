package com.carsplit.launcher;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Path;
import android.graphics.Rect;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Toast;

public class SplitAccessibilityService extends AccessibilityService {

    public static final String PKG_YOUTUBE = "com.google.android.youtube";
    public static final String PKG_NETFLIX = "com.netflix.mediaclient";

    private static volatile SplitAccessibilityService instance;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private EdgePanelController edgePanelController;
    private Runnable pendingModeRunnable;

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
        if (edgePanelController == null) {
            edgePanelController = new EdgePanelController(this, this::switchToMode);
        }
        edgePanelController.showHandle();
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (edgePanelController != null) {
            edgePanelController.repositionHandle();
        }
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
        cleanup();
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        cleanup();
        super.onDestroy();
    }

    private void cleanup() {
        if (pendingModeRunnable != null) {
            mainHandler.removeCallbacks(pendingModeRunnable);
            pendingModeRunnable = null;
        }
        if (edgePanelController != null) {
            edgePanelController.destroy();
            edgePanelController = null;
        }
        instance = null;
    }

    public void onModeApplied(int modeId) {
        mainHandler.post(() -> {
            if (edgePanelController != null) {
                edgePanelController.setActiveMode(modeId);
                edgePanelController.showHandle();
            }
        });
    }

    public void switchToMode(final int modeId) {
        if (pendingModeRunnable != null) {
            mainHandler.removeCallbacks(pendingModeRunnable);
            pendingModeRunnable = null;
        }

        final String leftPkg = Prefs.getLeftApp(this);
        final String musicPkg = Prefs.getRightApp(this);

        if (modeId == EdgePanelController.MODE_NAV_MUSIC) {
            if (!checkAppExists(leftPkg, "NAV") || !checkAppExists(musicPkg, "Music")) return;
            applyModeVisual(modeId);
            performGlobalAction(GLOBAL_ACTION_HOME);
            pendingModeRunnable = () -> launchSplitViaActivity(leftPkg, musicPkg, modeId);
            mainHandler.postDelayed(pendingModeRunnable, 400);
            return;
        }

        if (modeId == EdgePanelController.MODE_NAV_YOUTUBE) {
            if (!checkAppExists(leftPkg, "NAV") || !checkAppExists(PKG_YOUTUBE, "YouTube")) return;
            applyModeVisual(modeId);
            performGlobalAction(GLOBAL_ACTION_HOME);
            pendingModeRunnable = () -> launchSplitViaActivity(leftPkg, PKG_YOUTUBE, modeId);
            mainHandler.postDelayed(pendingModeRunnable, 400);
            return;
        }

        final String targetPkg;
        final String label;
        if (modeId == EdgePanelController.MODE_YOUTUBE) {
            targetPkg = PKG_YOUTUBE;
            label = "YouTube";
        } else if (modeId == EdgePanelController.MODE_NETFLIX) {
            targetPkg = PKG_NETFLIX;
            label = "Netflix";
        } else {
            targetPkg = leftPkg;
            label = "NAV";
        }

        if (!checkAppExists(targetPkg, label)) return;
        applyModeVisual(modeId);
        performGlobalAction(GLOBAL_ACTION_HOME);
        pendingModeRunnable = () -> launchFullscreenApp(targetPkg);
        mainHandler.postDelayed(pendingModeRunnable, 400);
    }

    private void applyModeVisual(int modeId) {
        if (edgePanelController != null) {
            edgePanelController.setActiveMode(modeId);
            edgePanelController.showHandle();
        }
    }

    private boolean checkAppExists(String pkg, String label) {
        if (pkg != null && getPackageManager().getLaunchIntentForPackage(pkg) != null) {
            return true;
        }
        Toast.makeText(this, label + " 앱을 찾을 수 없습니다.", Toast.LENGTH_SHORT).show();
        return false;
    }

    private void launchSplitViaActivity(String leftPkg, String rightPkg, int modeId) {
        Intent intent = new Intent(this, LaunchActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        intent.putExtra(LaunchActivity.EXTRA_FORCE_RUN, true);
        intent.putExtra(LaunchActivity.EXTRA_LEFT_PKG, leftPkg);
        intent.putExtra(LaunchActivity.EXTRA_RIGHT_PKG, rightPkg);
        intent.putExtra(LaunchActivity.EXTRA_MODE_ID, modeId);
        startActivity(intent);
    }

    private void launchFullscreenApp(String pkg) {
        Intent intent = getPackageManager().getLaunchIntentForPackage(pkg);
        if (intent == null) return;
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        startActivity(intent);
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
            float startX = width * 0.50f;
            float endX = width * (targetLeftPercent / 100.0f);
            float centerY = height * 0.50f;
            path.moveTo(startX, centerY);
            path.lineTo(endX, centerY);
        } else {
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
