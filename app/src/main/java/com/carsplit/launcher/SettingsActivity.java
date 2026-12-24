package com.carsplit.launcher;

import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.content.ContextCompat;

public class SettingsActivity extends AppCompatActivity {

    private ImageView ivLeftIcon;
    private TextView tvLeftName;
    private TextView tvLeftPkg;

    private ImageView ivRightIcon;
    private TextView tvRightName;
    private TextView tvRightPkg;

    private SwitchCompat switchAutoRatio;
    private TextView tvRatioValue;
    private SeekBar seekRatio;

    private RadioGroup rgSplitMode;
    private RadioButton rbModeAuto;
    private RadioButton rbModeAdjacent;
    private RadioButton rbModeAccessibility;

    private TextView tvDelayValue;
    private SeekBar seekDelay;

    private TextView tvAccessibilityStatus;

    private String currentLeftPkg;
    private String currentRightPkg;
    private int currentRatioPercent;
    private int currentDelayMs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        ivLeftIcon = findViewById(R.id.ivLeftIcon);
        tvLeftName = findViewById(R.id.tvLeftName);
        tvLeftPkg = findViewById(R.id.tvLeftPkg);

        ivRightIcon = findViewById(R.id.ivRightIcon);
        tvRightName = findViewById(R.id.tvRightName);
        tvRightPkg = findViewById(R.id.tvRightPkg);

        switchAutoRatio = findViewById(R.id.switchAutoRatio);
        tvRatioValue = findViewById(R.id.tvRatioValue);
        seekRatio = findViewById(R.id.seekRatio);

        rgSplitMode = findViewById(R.id.rgSplitMode);
        rbModeAuto = findViewById(R.id.rbModeAuto);
        rbModeAdjacent = findViewById(R.id.rbModeAdjacent);
        rbModeAccessibility = findViewById(R.id.rbModeAccessibility);

        tvDelayValue = findViewById(R.id.tvDelayValue);
        seekDelay = findViewById(R.id.seekDelay);

        tvAccessibilityStatus = findViewById(R.id.tvAccessibilityStatus);

        loadSavedValues();
        setupListeners();
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateAccessibilityStatus();
    }

    private void loadSavedValues() {
        currentLeftPkg = Prefs.getLeftApp(this);
        currentRightPkg = Prefs.getRightApp(this);
        currentRatioPercent = Prefs.getRatioPercent(this);
        currentDelayMs = Prefs.getStepDelayMs(this);

        updateAppCard(currentLeftPkg, ivLeftIcon, tvLeftName, tvLeftPkg);
        updateAppCard(currentRightPkg, ivRightIcon, tvRightName, tvRightPkg);

        switchAutoRatio.setChecked(Prefs.isAutoRatioEnabled(this));
        seekRatio.setProgress(currentRatioPercent - 50);
        updateRatioLabel();

        int mode = Prefs.getSplitMode(this);
        if (mode == Prefs.MODE_ADJACENT) {
            rbModeAdjacent.setChecked(true);
        } else if (mode == Prefs.MODE_ACCESSIBILITY) {
            rbModeAccessibility.setChecked(true);
        } else {
            rbModeAuto.setChecked(true);
        }

        seekDelay.setProgress((currentDelayMs - 400) / 100);
        updateDelayLabel();
    }

    private void setupListeners() {
        Button btnPickLeft = findViewById(R.id.btnPickLeft);
        Button btnPickRight = findViewById(R.id.btnPickRight);
        Button btnSwapApps = findViewById(R.id.btnSwapApps);
        Button btnRatio50 = findViewById(R.id.btnRatio50);
        Button btnRatio67 = findViewById(R.id.btnRatio67);
        Button btnRatio70 = findViewById(R.id.btnRatio70);
        Button btnOpenAccessibility = findViewById(R.id.btnOpenAccessibility);
        Button btnSave = findViewById(R.id.btnSave);
        Button btnTestNow = findViewById(R.id.btnTestNow);

        btnPickLeft.setOnClickListener(v ->
                AppPickerDialog.show(this, "왼쪽 화면(2/3) 앱 선택", pkg -> {
                    currentLeftPkg = pkg;
                    updateAppCard(currentLeftPkg, ivLeftIcon, tvLeftName, tvLeftPkg);
                }));

        btnPickRight.setOnClickListener(v ->
                AppPickerDialog.show(this, "오른쪽 화면(1/3) 앱 선택", pkg -> {
                    currentRightPkg = pkg;
                    updateAppCard(currentRightPkg, ivRightIcon, tvRightName, tvRightPkg);
                }));

        btnSwapApps.setOnClickListener(v -> {
            String tmp = currentLeftPkg;
            currentLeftPkg = currentRightPkg;
            currentRightPkg = tmp;
            updateAppCard(currentLeftPkg, ivLeftIcon, tvLeftName, tvLeftPkg);
            updateAppCard(currentRightPkg, ivRightIcon, tvRightName, tvRightPkg);
        });

        seekRatio.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                currentRatioPercent = 50 + progress;
                updateRatioLabel();
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        btnRatio50.setOnClickListener(v -> {
            currentRatioPercent = 50;
            seekRatio.setProgress(0);
            updateRatioLabel();
        });

        btnRatio67.setOnClickListener(v -> {
            currentRatioPercent = 67;
            seekRatio.setProgress(17);
            updateRatioLabel();
        });

        btnRatio70.setOnClickListener(v -> {
            currentRatioPercent = 70;
            seekRatio.setProgress(20);
            updateRatioLabel();
        });

        seekDelay.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                currentDelayMs = 400 + (progress * 100);
                updateDelayLabel();
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        btnOpenAccessibility.setOnClickListener(v -> {
            Intent intent = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
            startActivity(intent);
        });

        btnSave.setOnClickListener(v -> {
            saveAllSettings();
            Toast.makeText(
                    this,
                    "저장 완료! AutoStart Plus에서 '카분할 실행' 앱을 선택해 주세요.",
                    Toast.LENGTH_LONG
            ).show();
        });

        btnTestNow.setOnClickListener(v -> {
            saveAllSettings();
            Intent runIntent = new Intent(this, LaunchActivity.class);
            runIntent.putExtra(LaunchActivity.EXTRA_FORCE_RUN, true);
            startActivity(runIntent);
        });
    }

    private void saveAllSettings() {
        Prefs.setLeftApp(this, currentLeftPkg);
        Prefs.setRightApp(this, currentRightPkg);
        Prefs.setAutoRatioEnabled(this, switchAutoRatio.isChecked());
        Prefs.setRatioPercent(this, currentRatioPercent);
        Prefs.setStepDelayMs(this, currentDelayMs);

        int checkedId = rgSplitMode.getCheckedRadioButtonId();
        int mode = Prefs.MODE_AUTO;
        if (checkedId == R.id.rbModeAdjacent) {
            mode = Prefs.MODE_ADJACENT;
        } else if (checkedId == R.id.rbModeAccessibility) {
            mode = Prefs.MODE_ACCESSIBILITY;
        }
        Prefs.setSplitMode(this, mode);
        Prefs.setConfigured(this, true);
    }

    private void updateAppCard(String pkg, ImageView ivIcon, TextView tvName, TextView tvPkg) {
        PackageManager pm = getPackageManager();
        tvPkg.setText(pkg);
        try {
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            String label = pm.getApplicationLabel(ai).toString();
            Drawable icon = pm.getApplicationIcon(ai);
            tvName.setText(label);
            ivIcon.setImageDrawable(icon);
        } catch (PackageManager.NameNotFoundException e) {
            tvName.setText("미설치 앱 (변경 필요)");
            ivIcon.setImageResource(android.R.drawable.sym_def_app_icon);
        }
    }

    private void updateRatioLabel() {
        int right = 100 - currentRatioPercent;
        String suffix = (currentRatioPercent >= 65 && currentRatioPercent <= 68) ? " (2:1 추천)" : "";
        tvRatioValue.setText("왼쪽 " + currentRatioPercent + "% : 오른쪽 " + right + "%" + suffix);
    }

    private void updateDelayLabel() {
        float sec = currentDelayMs / 1000.0f;
        tvDelayValue.setText(String.format("앱 간 전환 대기시간: %.1f초", sec));
    }

    private void updateAccessibilityStatus() {
        boolean running = SplitAccessibilityService.isRunning();
        if (running) {
            tvAccessibilityStatus.setText("접근성 서비스: 활성화됨 (정상)");
            tvAccessibilityStatus.setTextColor(ContextCompat.getColor(this, R.color.accent_green));
        } else {
            tvAccessibilityStatus.setText("접근성 서비스: 꺼짐 (자동 2:1 드래그/강제 분할 시 필요)");
            tvAccessibilityStatus.setTextColor(ContextCompat.getColor(this, R.color.accent_orange));
        }
    }
}
