package com.carsplit.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Collections;

public class EdgePanelController {

    public static final int MODE_NAV_MUSIC = 0;
    public static final int MODE_NAV_YOUTUBE = 1;
    public static final int MODE_YOUTUBE = 2;
    public static final int MODE_NAV = 3;
    public static final int MODE_NETFLIX = 4;

    public interface ModeSelectListener {
        void onModeSelected(int modeId);
    }

    private static final String PREF_NAME = "carsplit_prefs";
    private static final String KEY_ACTIVE_MODE = "active_mode";

    // 왼쪽 가장자리 세로 중앙보다 살짝 아래쪽 (화면 높이 64% 지점)
    private static final float HANDLE_Y_RATIO = 0.64f;

    private static final int[] MODE_IDS = {
            MODE_NAV_MUSIC,
            MODE_NAV_YOUTUBE,
            MODE_YOUTUBE,
            MODE_NAV,
            MODE_NETFLIX
    };

    private static final String[] MODE_LABELS = {
            "NAV + Music",
            "NAV + YouTube",
            "YouTube",
            "NAV",
            "Netflix"
    };

    private final Context context;
    private final WindowManager windowManager;
    private final ModeSelectListener listener;
    private final SharedPreferences sp;

    private FrameLayout handleContainer;
    private View pillView;
    private WindowManager.LayoutParams handleParams;

    private FrameLayout panelBackdrop;
    private boolean panelVisible = false;
    private int activeMode;

    private float downRawX;
    private float downRawY;
    private boolean dragTriggered;

    public EdgePanelController(Context context, ModeSelectListener listener) {
        this.context = context;
        this.windowManager = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
        this.listener = listener;
        this.sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        this.activeMode = sp.getInt(KEY_ACTIVE_MODE, MODE_NAV_MUSIC);
    }

    public static boolean isGhostMode(int modeId) {
        return modeId == MODE_YOUTUBE || modeId == MODE_NETFLIX;
    }

    public void setActiveMode(int modeId) {
        this.activeMode = modeId;
        sp.edit().putInt(KEY_ACTIVE_MODE, modeId).apply();
        applyHandleAppearance();
    }

    public int getActiveMode() {
        return activeMode;
    }

    public void showHandle() {
        if (windowManager == null) return;
        if (handleContainer != null) {
            applyHandleAppearance();
            repositionHandle();
            return;
        }

        int touchWidth = dp(24);
        int touchHeight = dp(116); // 안드로이드 제스처 제외 한도(200dp) 이내
        int pillWidth = dp(5);
        int pillHeight = dp(76);

        handleContainer = new FrameLayout(context);
        handleContainer.setBackgroundColor(0x00000000);

        pillView = new View(context);
        GradientDrawable pillBg = new GradientDrawable();
        pillBg.setShape(GradientDrawable.RECTANGLE);
        pillBg.setCornerRadius(dp(4));
        pillBg.setColor(0xCCF1F5F9);
        pillBg.setStroke(dp(1), 0x66000000);
        pillView.setBackground(pillBg);

        FrameLayout.LayoutParams pillLp = new FrameLayout.LayoutParams(
                pillWidth, pillHeight, Gravity.LEFT | Gravity.CENTER_VERTICAL
        );
        pillLp.leftMargin = dp(4);
        handleContainer.addView(pillView, pillLp);

        applyHandleAppearance();

        // 드래그 전용: 왼쪽 끝에서 오른쪽으로 28dp 이상 수평 드래그 시에만 패널 열기
        final float triggerPx = dp(28);
        final float feedbackStartPx = dp(4);
        final float maxNudgePx = dp(8);

        handleContainer.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downRawX = event.getRawX();
                    downRawY = event.getRawY();
                    dragTriggered = false;
                    return true;

                case MotionEvent.ACTION_MOVE:
                    if (dragTriggered) return true;
                    float dx = event.getRawX() - downRawX;
                    float dy = event.getRawY() - downRawY;

                    if (dx > feedbackStartPx && dx > Math.abs(dy)) {
                        pillView.setTranslationX(Math.min(dx * 0.25f, maxNudgePx));
                        if (isGhostMode(activeMode)) {
                            pillView.setAlpha(Math.min(dx / triggerPx, 0.7f));
                        }
                    }

                    if (dx >= triggerPx && Math.abs(dx) > Math.abs(dy) * 1.15f) {
                        dragTriggered = true;
                        pillView.setTranslationX(0f);
                        applyHandleAppearance();
                        showPanel();
                    }
                    return true;

                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    pillView.setTranslationX(0f);
                    applyHandleAppearance();
                    return true;

                default:
                    return false;
            }
        });

        // 엣지 바 구역의 안드로이드 뒤로가기 제스처 충돌 방지
        handleContainer.addOnLayoutChangeListener(
                (v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) ->
                        updateGestureExclusion()
        );

        int[] size = getScreenSize();
        int screenHeight = size[1];

        handleParams = new WindowManager.LayoutParams(
                touchWidth,
                touchHeight,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
        );
        handleParams.gravity = Gravity.LEFT | Gravity.TOP;
        handleParams.x = 0;
        handleParams.y = computeHandleY(screenHeight, touchHeight);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            handleParams.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }

        try {
            windowManager.addView(handleContainer, handleParams);
            handleContainer.post(this::updateGestureExclusion);
        } catch (Exception ignored) {
            handleContainer = null;
            pillView = null;
            handleParams = null;
        }
    }

    public void repositionHandle() {
        if (windowManager == null || handleContainer == null || handleParams == null) return;
        int[] size = getScreenSize();
        handleParams.y = computeHandleY(size[1], handleParams.height);
        try {
            windowManager.updateViewLayout(handleContainer, handleParams);
            handleContainer.post(this::updateGestureExclusion);
        } catch (Exception ignored) {
        }
    }

    private int computeHandleY(int screenHeight, int touchHeight) {
        int rawY = Math.round(screenHeight * HANDLE_Y_RATIO) - (touchHeight / 2);
        int minPad = dp(24);
        int maxY = Math.max(minPad, screenHeight - touchHeight - minPad);
        return Math.max(minPad, Math.min(maxY, rawY));
    }

    private void updateGestureExclusion() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && handleContainer != null) {
            int w = handleContainer.getWidth();
            int h = handleContainer.getHeight();
            if (w > 0 && h > 0) {
                handleContainer.setSystemGestureExclusionRects(
                        Collections.singletonList(new Rect(0, 0, w, h))
                );
            }
        }
    }

    private void applyHandleAppearance() {
        if (pillView == null) return;
        pillView.setAlpha(isGhostMode(activeMode) ? 0f : 0.85f);
    }

    public void showPanel() {
        if (windowManager == null || panelVisible) return;

        panelBackdrop = new FrameLayout(context);
        panelBackdrop.setBackgroundColor(0x55000000);
        panelBackdrop.setOnClickListener(v -> hidePanel());

        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        int cardPad = dp(12);
        card.setPadding(cardPad, cardPad, cardPad, cardPad);

        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setShape(GradientDrawable.RECTANGLE);
        cardBg.setCornerRadius(dp(22));
        cardBg.setColor(0xE8161B22);
        cardBg.setStroke(dp(1), 0x33FFFFFF);
        card.setBackground(cardBg);
        card.setOnClickListener(v -> {
            // 카드 여백 터치 시 닫히지 않도록 이벤트 흡수
        });

        for (int i = 0; i < MODE_IDS.length; i++) {
            final int modeId = MODE_IDS[i];
            final String label = MODE_LABELS[i];
            final boolean isActive = (modeId == activeMode);

            LinearLayout row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(14), 0, dp(14), 0);

            GradientDrawable rowBg = new GradientDrawable();
            rowBg.setShape(GradientDrawable.RECTANGLE);
            rowBg.setCornerRadius(dp(14));
            if (isActive) {
                rowBg.setColor(0xFF2563EB);
            } else {
                rowBg.setColor(0x24FFFFFF);
                rowBg.setStroke(dp(1), 0x1AFFFFFF);
            }
            row.setBackground(rowBg);

            ModeIconView icon = new ModeIconView(
                    context,
                    modeId,
                    isActive ? 0xFFFFFFFF : 0xFFE2E8F0,
                    dp(1.7f)
            );
            LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(22), dp(22));
            iconLp.rightMargin = dp(12);
            row.addView(icon, iconLp);

            TextView tv = new TextView(context);
            tv.setText(label);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            tv.setTypeface(Typeface.DEFAULT_BOLD);
            tv.setTextColor(isActive ? 0xFFFFFFFF : 0xFFF1F5F9);
            tv.setSingleLine(true);
            row.addView(tv, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            ));

            row.setOnClickListener(v -> {
                hidePanel();
                if (listener != null) {
                    listener.onModeSelected(modeId);
                }
            });

            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(50)
            );
            if (i < MODE_IDS.length - 1) {
                rowLp.bottomMargin = dp(8);
            }
            card.addView(row, rowLp);
        }

        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(
                dp(232),
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.LEFT | Gravity.CENTER_VERTICAL
        );
        cardLp.leftMargin = dp(18);
        panelBackdrop.addView(card, cardLp);

        WindowManager.LayoutParams panelParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
        );
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            panelParams.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }

        try {
            windowManager.addView(panelBackdrop, panelParams);
            panelVisible = true;
            card.setAlpha(0f);
            card.setTranslationX(-dp(18));
            card.animate().alpha(1f).translationX(0f).setDuration(140).start();
        } catch (Exception ignored) {
            panelBackdrop = null;
            panelVisible = false;
        }
    }

    public void hidePanel() {
        if (windowManager != null && panelBackdrop != null) {
            try {
                windowManager.removeViewImmediate(panelBackdrop);
            } catch (Exception ignored) {
            }
        }
        panelBackdrop = null;
        panelVisible = false;
    }

    public void destroy() {
        hidePanel();
        if (windowManager != null && handleContainer != null) {
            try {
                windowManager.removeViewImmediate(handleContainer);
            } catch (Exception ignored) {
            }
        }
        handleContainer = null;
        pillView = null;
        handleParams = null;
    }

    private int[] getScreenSize() {
        int width;
        int height;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Rect bounds = windowManager.getCurrentWindowMetrics().getBounds();
            width = bounds.width();
            height = bounds.height();
        } else {
            DisplayMetrics dm = new DisplayMetrics();
            windowManager.getDefaultDisplay().getRealMetrics(dm);
            width = dm.widthPixels;
            height = dm.heightPixels;
        }
        return new int[]{Math.max(1, width), Math.max(1, height)};
    }

    private int dp(float value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                value,
                context.getResources().getDisplayMetrics()
        ));
    }

    // 별도 리소스 파일 없이 선명하게 그려주는 미니멀 아이콘 뷰
    private static final class ModeIconView extends View {
        private final int modeId;
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final Path path = new Path();
        private final float baseStrokePx;

        ModeIconView(Context context, int modeId, int color, float strokePx) {
            super(context);
            this.modeId = modeId;
            this.baseStrokePx = strokePx;

            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setColor(color);
            strokePaint.setStrokeWidth(strokePx);
            strokePaint.setStrokeCap(Paint.Cap.ROUND);
            strokePaint.setStrokeJoin(Paint.Join.ROUND);

            fillPaint.setStyle(Paint.Style.FILL);
            fillPaint.setColor(color);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            if (w <= 0f || h <= 0f) return;

            strokePaint.setStrokeWidth(baseStrokePx);
            path.reset();

            switch (modeId) {
                case MODE_NAV_MUSIC:
                    drawSplitFrame(canvas, w, h);
                    drawMiniNav(canvas, w, h);
                    // 우측 음표
                    canvas.drawCircle(w * 0.66f, h * 0.62f, w * 0.068f, fillPaint);
                    canvas.drawLine(w * 0.72f, h * 0.62f, w * 0.72f, h * 0.35f, strokePaint);
                    canvas.drawLine(w * 0.72f, h * 0.35f, w * 0.82f, h * 0.42f, strokePaint);
                    break;

                case MODE_NAV_YOUTUBE:
                    drawSplitFrame(canvas, w, h);
                    drawMiniNav(canvas, w, h);
                    // 우측 재생 삼각형
                    path.moveTo(w * 0.63f, h * 0.36f);
                    path.lineTo(w * 0.63f, h * 0.64f);
                    path.lineTo(w * 0.82f, h * 0.50f);
                    path.close();
                    canvas.drawPath(path, fillPaint);
                    break;

                case MODE_YOUTUBE:
                    rect.set(w * 0.06f, h * 0.18f, w * 0.94f, h * 0.82f);
                    canvas.drawRoundRect(rect, w * 0.20f, w * 0.20f, strokePaint);
                    path.moveTo(w * 0.42f, h * 0.34f);
                    path.lineTo(w * 0.42f, h * 0.66f);
                    path.lineTo(w * 0.68f, h * 0.50f);
                    path.close();
                    canvas.drawPath(path, fillPaint);
                    break;

                case MODE_NAV:
                    path.moveTo(w * 0.50f, h * 0.14f);
                    path.lineTo(w * 0.18f, h * 0.82f);
                    path.lineTo(w * 0.50f, h * 0.66f);
                    path.lineTo(w * 0.82f, h * 0.82f);
                    path.close();
                    canvas.drawPath(path, fillPaint);
                    break;

                case MODE_NETFLIX:
                    rect.set(w * 0.12f, h * 0.12f, w * 0.88f, h * 0.88f);
                    canvas.drawRoundRect(rect, w * 0.18f, w * 0.18f, strokePaint);
                    strokePaint.setStrokeWidth(baseStrokePx * 1.25f);
                    canvas.drawLine(w * 0.34f, h * 0.71f, w * 0.34f, h * 0.29f, strokePaint);
                    canvas.drawLine(w * 0.34f, h * 0.29f, w * 0.66f, h * 0.71f, strokePaint);
                    canvas.drawLine(w * 0.66f, h * 0.71f, w * 0.66f, h * 0.29f, strokePaint);
                    break;

                default:
                    break;
            }
        }

        private void drawSplitFrame(Canvas canvas, float w, float h) {
            rect.set(w * 0.08f, h * 0.16f, w * 0.92f, h * 0.84f);
            canvas.drawRoundRect(rect, w * 0.14f, w * 0.14f, strokePaint);
            canvas.drawLine(w * 0.50f, h * 0.16f, w * 0.50f, h * 0.84f, strokePaint);
        }

        private void drawMiniNav(Canvas canvas, float w, float h) {
            path.reset();
            path.moveTo(w * 0.29f, h * 0.34f);
            path.lineTo(w * 0.19f, h * 0.65f);
            path.lineTo(w * 0.29f, h * 0.58f);
            path.lineTo(w * 0.39f, h * 0.65f);
            path.close();
            canvas.drawPath(path, fillPaint);
        }
    }
}
