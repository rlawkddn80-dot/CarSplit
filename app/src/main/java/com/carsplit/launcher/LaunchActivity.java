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
    public static final String EXTRA_LEFT_PKG = "extra_left_pkg";
    public static final String EXTRA_RIGHT_PKG = "extra_right_pkg";
    public static final String EXTRA_MODE_ID = "extra_mode_id";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean leftLaunched = false;
    private String leftPkg;
    private String rightPkg;
    private int splitMode;
    private int stepDelayMs;
    private boolean autoRatio;
    private int ratioPercent;
    private int modeId;

    private final Runnable fallbackCheckRunnable = new Runnable() {
        @Override
        public void run() {
            if (leftLaunched || isFinishing()) return;

            if (isInMultiWindowMode()) {
                launchLeftInCurrentPane();
                return;
            }

            if (splitMode == Prefs.MODE_AUTO && SplitAccessibilityService.isRunning()) {
                leftLaunched = true;
                SplitAccessibilityService svc = SplitAccessibilityService.getInstance();
                if (svc != null) {
                    svc.runAccessibilitySplit(leftPkg, rightPkg, stepDelayMs, autoRatio, ratioPercent);
                }
                finish();
            } else {
                launchLeftInCurrentPane();
                if (!SplitAccessibilityService.isRunning()) {
                    Toast.makeText(
                            LaunchActivity.this,
                            "엣지 바 및 자동 분할을 쓰려면 설정 > 접근성에서 '카분할'을 켜주세요.",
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
        boolean hasExplicitMode = getIntent().hasExtra(EXTRA_MODE_ID);
        if (!forceRun && !hasExplicitMode && !Prefs.isConfigured(this)) {
            startActivity(new Intent(this, SettingsActivity.class));
            finish();
            return;
        }

        modeId = getIntent().getIntExtra(EXTRA_MODE_ID, EdgePanelController.MODE_NAV_MUSIC);
        String overrideLeft = getIntent().getStringExtra(EXTRA_LEFT_PKG);
        String overrideRight = getIntent().getStringExtra(EXTRA_RIGHT_PKG);

        leftPkg = (overrideLeft != null && !overrideLeft.isEmpty())
                ? overrideLeft
                : Prefs.getLeftApp(this);
        rightPkg = (overrideRight != null && !overrideRight.isEmpty())
                ? overrideRight
                : Prefs.getRightApp(this);

        splitMode = Prefs.getSplitMode(this);
        stepDelayMs = Prefs.getStepDelayMs(this);
        autoRatio = Prefs.isAutoRatioEnabled(this);
        ratioPercent = Prefs.getRatioPercent(this);

        Intent leftCheck = getPackageManager().getLaunchIntentForPackage(leftPkg);
        Intent rightCheck = getPackageManager().getLaunchIntentForPackage(rightPkg);
        if (leftCheck == null || rightCheck == null) {
            Toast.makeText(
                    this,
                    "선택된 앱을 찾을 수 없습니다.",
                    Toast.LENGTH_LONG
            ).show();
            if (!hasExplicitMode) {
                startActivity(new Intent(this, SettingsActivity.class));
            }
            finish();
            return;
        }

        SplitAccessibilityService runningSvc = SplitAccessibilityService.getInstance();
        if (runningSvc != null) {
            runningSvc.onModeApplied(modeId);
        }

        if (splitMode == Prefs.MODE_ACCESSIBILITY) {
            if (runningSvc == null) {
                Toast.makeText(
                        this,
                        "접근성 강제 모드에는 접근성 권한이 필요합니다.",
                        Toast.LENGTH_LONG
                ).show();
                startActivity(new Intent(this, SettingsActivity.class));
                finish();
                return;
            }
            runningSvc.runAccessibilitySplit(leftPkg, rightPkg, stepDelayMs, autoRatio, ratioPercent);
            finish();
            return;
        }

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
            leftIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(leftIntent);
        }

        if (autoRatio && ratioPercent > 51) {
            SplitAccessibilityService svc = SplitAccessibilityService.getInstance();
            if (svc != null) {
                svc.scheduleDividerDrag(ratioPercent, 1300);
            }
        }

        if (!SplitAccessibilityService.isRunning()) {
            Toast.makeText(
                    this,
                    "엣지 바를 사용하려면 설정 > 접근성에서 '카분할'을 켜주세요.",
                    Toast.LENGTH_LONG
            ).show();
        }

        handler.postDelayed(this::finish, 250);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
