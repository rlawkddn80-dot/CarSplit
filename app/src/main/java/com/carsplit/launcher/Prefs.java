package com.carsplit.launcher;

import android.content.Context;
import android.content.SharedPreferences;

public final class Prefs {
    private static final String PREF_NAME = "carsplit_prefs";

    public static final String DEFAULT_LEFT_PKG = "com.locnall.KimGiSa"; // 카카오내비
    public static final String DEFAULT_RIGHT_PKG = "com.google.android.apps.youtube.music"; // YouTube Music

    public static final int MODE_AUTO = 0;
    public static final int MODE_ADJACENT = 1;
    public static final int MODE_ACCESSIBILITY = 2;

    private static final String KEY_CONFIGURED = "configured";
    private static final String KEY_LEFT_PKG = "left_pkg";
    private static final String KEY_RIGHT_PKG = "right_pkg";
    private static final String KEY_AUTO_RATIO = "auto_ratio";
    private static final String KEY_RATIO_PERCENT = "ratio_percent";
    private static final String KEY_SPLIT_MODE = "split_mode";
    private static final String KEY_STEP_DELAY_MS = "step_delay_ms";

    private Prefs() {}

    private static SharedPreferences sp(Context context) {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public static boolean isConfigured(Context context) {
        return sp(context).getBoolean(KEY_CONFIGURED, false);
    }

    public static void setConfigured(Context context, boolean configured) {
        sp(context).edit().putBoolean(KEY_CONFIGURED, configured).apply();
    }

    public static String getLeftApp(Context context) {
        return sp(context).getString(KEY_LEFT_PKG, DEFAULT_LEFT_PKG);
    }

    public static void setLeftApp(Context context, String pkg) {
        sp(context).edit().putString(KEY_LEFT_PKG, pkg).apply();
    }

    public static String getRightApp(Context context) {
        return sp(context).getString(KEY_RIGHT_PKG, DEFAULT_RIGHT_PKG);
    }

    public static void setRightApp(Context context, String pkg) {
        sp(context).edit().putString(KEY_RIGHT_PKG, pkg).apply();
    }

    public static boolean isAutoRatioEnabled(Context context) {
        return sp(context).getBoolean(KEY_AUTO_RATIO, true);
    }

    public static void setAutoRatioEnabled(Context context, boolean enabled) {
        sp(context).edit().putBoolean(KEY_AUTO_RATIO, enabled).apply();
    }

    public static int getRatioPercent(Context context) {
        return sp(context).getInt(KEY_RATIO_PERCENT, 67);
    }

    public static void setRatioPercent(Context context, int percent) {
        int clamped = Math.max(50, Math.min(75, percent));
        sp(context).edit().putInt(KEY_RATIO_PERCENT, clamped).apply();
    }

    public static int getSplitMode(Context context) {
        return sp(context).getInt(KEY_SPLIT_MODE, MODE_AUTO);
    }

    public static void setSplitMode(Context context, int mode) {
        sp(context).edit().putInt(KEY_SPLIT_MODE, mode).apply();
    }

    public static int getStepDelayMs(Context context) {
        return sp(context).getInt(KEY_STEP_DELAY_MS, 900);
    }

    public static void setStepDelayMs(Context context, int ms) {
        int clamped = Math.max(400, Math.min(2500, ms));
        sp(context).edit().putInt(KEY_STEP_DELAY_MS, clamped).apply();
    }
}
