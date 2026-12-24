package com.carsplit.launcher;

import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

public class LaunchActivity extends AppCompatActivity {

    public static final String EXTRA_FORCE_RUN = "extra_force_run";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean leftLaunched = false;
    private String leftPkg;
    private String rightPkg;
    private int splitMode;
    private int stepDelayMs;
    private boolean autoRatio;
    private int ratioPercent;

    private final Runnable fallbackCheckRunnable = new Runnable() {
        @Override
        public void run() {
            if (leftLaunched || isFinishing()) return;

            if (isInMultiWindowMode()) {
                launchLeftInCurrentPane();
                return;
            }

            // If Android 13 native adjacent launch didn't enter split-screen:
            if (splitMode == Prefs.MODE_AUTO && SplitAccessibilityService.isRunning()) {
                leftLaunched = true;
                SplitAccessibilityService svc = SplitAccessibilityService.getInstance();
                if (svc != null) {
                    svc.runAccessibilitySplit(leftPkg, rightPkg, stepDelayMs, autoRatio, ratioPercent);
                }
                finish();
            } else {
                // Still launch left app (Navi) so user isn't stuck on empty screen
                launchLeftInCurrentPane();
                if (!SplitAccessibilityService.isRunning()) {
                    Toast.makeText(
                            LaunchActivity.this,
                            "분할이 되지 않으면 '카분할 설정'에서 접근성 권한을 켜주세요.",
                            Toast.LENGTH_LONG
                    ).show();
                }
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_launch);

        boolean forceRun = getIntent().getBooleanExtra(EXTRA_FORCE_RUN, false);
        if (!forceRun && !Prefs.isConfigured(this)) {
            startActivity(new Intent(this, SettingsActivity.class));
            finish();
            return;
        }

        leftPkg = Prefs.getLeftApp(this);
        rightPkg = Prefs.getRightApp(this);
        splitMode = Prefs.getSplitMode(this);
        stepDelayMs = Prefs.getStepDelayMs(this);
        autoRatio = Prefs.isAutoRatioEnabled(this);
        ratioPercent = Prefs.getRatioPercent(this);

        Intent leftCheck = getPackageManager().getLaunchIntentForPackage(leftPkg);
        Intent rightCheck = getPackageManager().getLaunchIntentForPackage(rightPkg);
        if (leftCheck == null || rightCheck == null) {
            Toast.makeText(
                    this,
                    "선택된 앱을 찾을 수 없습니다. 카분할 설정에서 앱을 다시 선택해 주세요.",
                    Toast.LENGTH_LONG
            ).show();
            startActivity(new Intent(this, SettingsActivity.class));
            finish();
            return;
        }

        if (splitMode == Prefs.MODE_ACCESSIBILITY) {
            SplitAccessibilityService svc = SplitAccessibilityService.getInstance();
            if (svc == null) {
                Toast.makeText(
                        this,
                        "접근성 강제 모드에는 접근성 권한이 필요합니다.",
                        Toast.LENGTH_LONG
                ).show();
                startActivity(new Intent(this, SettingsActivity.class));
                finish();
                return;
            }
            svc.runAccessibilitySplit(leftPkg, rightPkg, stepDelayMs, autoRatio, ratioPercent);
            finish();
            return;
        }

        // Mode AUTO or ADJACENT:
        // Launch Right app with FLAG_ACTIVITY_LAUNCH_ADJACENT from this opaque Activity.
        // On Android 12L/13 tablets, this splits the screen: [LaunchActivity (Left) | RightApp (Right)].
        handler.postDelayed(this::startAdjacentFlow, 150);
    }

    private void startAdjacentFlow() {
        if (isFinishing()) return;
        Intent rightIntent = getPackageManager().getLaunchIntentForPackage(rightPkg);
        if (rightIntent == null) {
            finish();
            return;
        }

        rightIntent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT
                        | Intent.FLAG_ACTIVITY_CLEAR_TOP
        );
        startActivity(rightIntent);

        // Wait for multi-window callback or check after stepDelayMs
        handler.postDelayed(fallbackCheckRunnable, stepDelayMs);
    }

    @Override
    public void onMultiWindowModeChanged(boolean isInMultiWindowMode, Configuration newConfig) {
        super.onMultiWindowModeChanged(isInMultiWindowMode, newConfig);
        if (isInMultiWindowMode && !leftLaunched) {
            handler.removeCallbacks(fallbackCheckRunnable);
            handler.postDelayed(this::launchLeftInCurrentPane, 300);
        }
    }

    private void launchLeftInCurrentPane() {
        if (leftLaunched || isFinishing()) return;
        leftLaunched = true;
        handler.removeCallbacks(fallbackCheckRunnable);

        Intent leftIntent = getPackageManager().getLaunchIntentForPackage(leftPkg);
        if (leftIntent != null) {
            // Do NOT add FLAG_ACTIVITY_LAUNCH_ADJACENT so it replaces the LEFT pane
            leftIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(leftIntent);
        }

        if (autoRatio && ratioPercent > 51) {
            SplitAccessibilityService svc = SplitAccessibilityService.getInstance();
            if (svc != null) {
                svc.scheduleDividerDrag(ratioPercent, 1300);
            }
        }

        handler.postDelayed(this::finish, 250);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
