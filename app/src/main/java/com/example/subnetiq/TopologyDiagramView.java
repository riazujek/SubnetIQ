package com.example.subnetiq;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

/**
 * Custom Swiss-Grid Canvas View drawing a cyan Router circle connected via
 * orthogonal branches to 3 LAN node boxes (LAN A, LAN B, LAN C) with colored
 * status dots underneath.
 */
public class TopologyDiagramView extends View {

    public static final int STATE_UNSET = 0;
    public static final int STATE_VALID = 1;
    public static final int STATE_ERROR = 2;

    public interface OnNodeClickListener {
        void onLanNodeClicked(int lanIndex);
    }

    private final Paint routerFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint routerStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint boxFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint boxStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPrimaryPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textSubPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textAccentPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final RectF[] lanRects = {new RectF(), new RectF(), new RectF()};
    private final int[] lanStates = {STATE_UNSET, STATE_UNSET, STATE_UNSET};
    private final String[] lanNames = {"LAN A", "LAN B", "LAN C"};
    private final String[] lanReqLabels = {"50 hosts", "25 hosts", "10 hosts"};
    private final String[] lanAssignedLabels = {"Unset", "Unset", "Unset"};

    private String routerSubtitle = "192.168.1.0/24";
    private OnNodeClickListener nodeClickListener;

    private int colorCyan;
    private int colorCyanDim;
    private int colorGreen;
    private int colorGreenBg;
    private int colorRed;
    private int colorRedBg;
    private int colorUnsetBg;
    private int colorGridGray;
    private int colorWhite;
    private int colorMutedGray;

    public TopologyDiagramView(Context context) {
        super(context);
        init(context);
    }

    public TopologyDiagramView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public TopologyDiagramView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        colorCyan = ContextCompat.getColor(context, R.color.accent_cyan);
        colorCyanDim = ContextCompat.getColor(context, R.color.accent_cyan_dim);
        colorGreen = ContextCompat.getColor(context, R.color.status_correct_green);
        colorGreenBg = ContextCompat.getColor(context, R.color.status_correct_bg);
        colorRed = ContextCompat.getColor(context, R.color.status_error_red);
        colorRedBg = ContextCompat.getColor(context, R.color.status_error_bg);
        colorUnsetBg = ContextCompat.getColor(context, R.color.bg_brutalist_dark);
        colorGridGray = ContextCompat.getColor(context, R.color.stroke_grid_gray);
        colorWhite = ContextCompat.getColor(context, R.color.text_primary_white);
        colorMutedGray = ContextCompat.getColor(context, R.color.text_secondary_gray);

        float d = getResources().getDisplayMetrics().density;

        routerFillPaint.setStyle(Paint.Style.FILL);
        routerFillPaint.setColor(colorCyanDim);

        routerStrokePaint.setStyle(Paint.Style.STROKE);
        routerStrokePaint.setStrokeWidth(2f * d);
        routerStrokePaint.setColor(colorCyan);

        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(1.8f * d);
        linePaint.setStrokeCap(Paint.Cap.SQUARE);

        boxFillPaint.setStyle(Paint.Style.FILL);

        boxStrokePaint.setStyle(Paint.Style.STROKE);
        boxStrokePaint.setStrokeWidth(1.6f * d);

        dotPaint.setStyle(Paint.Style.FILL);

        gridPaint.setStyle(Paint.Style.STROKE);
        gridPaint.setStrokeWidth(0.75f * d);
        gridPaint.setColor(0x222B2F36);

        textPrimaryPaint.setColor(colorWhite);
        textPrimaryPaint.setTextAlign(Paint.Align.CENTER);
        textPrimaryPaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));

        textSubPaint.setColor(colorMutedGray);
        textSubPaint.setTextAlign(Paint.Align.CENTER);
        textSubPaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL));

        textAccentPaint.setColor(colorCyan);
        textAccentPaint.setTextAlign(Paint.Align.CENTER);
        textAccentPaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
    }

    public void setOnNodeClickListener(OnNodeClickListener listener) {
        this.nodeClickListener = listener;
    }

    public void setScenarioInfo(String baseCidr, int[] requiredHosts) {
        this.routerSubtitle = baseCidr;
        for (int i = 0; i < 3; i++) {
            lanReqLabels[i] = requiredHosts[i] + " hosts";
            lanStates[i] = STATE_UNSET;
            lanAssignedLabels[i] = "Unset";
        }
        invalidate();
    }

    public void setLanStatus(int index, int state, String assignedLabel) {
        if (index < 0 || index >= 3) return;
        lanStates[index] = state;
        lanAssignedLabels[index] = (assignedLabel != null && !assignedLabel.isEmpty()) ? assignedLabel : "Unset";
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float d = getResources().getDisplayMetrics().density;

        // Subtle Swiss dot/line background grid
        float gridStep = 20f * d;
        for (float gx = gridStep; gx < w; gx += gridStep) {
            canvas.drawLine(gx, 0, gx, h, gridPaint);
        }
        for (float gy = gridStep; gy < h; gy += gridStep) {
            canvas.drawLine(0, gy, w, gy, gridPaint);
        }

        // Geometry calculations
        float centerX = w / 2f;
        float routerRadius = 21f * d;
        float routerCenterY = 28f * d;
        float routerLabelY = routerCenterY + routerRadius + 14f * d;
        float trunkStartY = routerLabelY + 5f * d;

        float busY = trunkStartY + 16f * d;
        float boxTop = busY + 12f * d;
        float boxHeight = 62f * d;
        float horizontalPad = 12f * d;
        float gap = 10f * d;
        float boxWidth = (w - (horizontalPad * 2f) - (gap * 2f)) / 3f;
        float cornerR = 6f * d;

        // Compute LAN centers & rects first
        float[] lanCenterX = new float[3];
        for (int i = 0; i < 3; i++) {
            float left = horizontalPad + i * (boxWidth + gap);
            lanRects[i].set(left, boxTop, left + boxWidth, boxTop + boxHeight);
            lanCenterX[i] = left + boxWidth / 2f;
        }

        // Draw Router trunk line from beneath Core Router (R0) label down to horizontal bus
        linePaint.setColor(colorCyan);
        canvas.drawLine(centerX, trunkStartY, centerX, busY, linePaint);

        // Draw horizontal bus + drops to each LAN box colored by LAN state
        linePaint.setColor(colorGridGray);
        canvas.drawLine(lanCenterX[0], busY, lanCenterX[2], busY, linePaint);

        for (int i = 0; i < 3; i++) {
            int stateColor = getColorForState(lanStates[i]);
            linePaint.setColor(lanStates[i] == STATE_UNSET ? colorGridGray : stateColor);
            canvas.drawLine(centerX, busY, lanCenterX[i], busY, linePaint);
            canvas.drawLine(lanCenterX[i], busY, lanCenterX[i], boxTop, linePaint);
        }

        // Draw Router Circle at top
        canvas.drawCircle(centerX, routerCenterY, routerRadius, routerFillPaint);
        canvas.drawCircle(centerX, routerCenterY, routerRadius, routerStrokePaint);

        textAccentPaint.setColor(colorCyan);
        textAccentPaint.setTextSize(11f * d);
        canvas.drawText("R0", centerX, routerCenterY - 1f * d, textAccentPaint);

        textSubPaint.setColor(colorWhite);
        textSubPaint.setTextSize(8f * d);
        canvas.drawText("CORE", centerX, routerCenterY + 9.5f * d, textSubPaint);

        // Distinct multi-interface router label (no single hardcoded gateway IP)
        textPrimaryPaint.setColor(colorWhite);
        textPrimaryPaint.setTextSize(10f * d);
        canvas.drawText("Core Router (R0)", centerX, routerLabelY, textPrimaryPaint);

        // Draw 3 LAN Node Boxes and Status Dots underneath
        for (int i = 0; i < 3; i++) {
            RectF rect = lanRects[i];
            int state = lanStates[i];
            int strokeColor = getColorForState(state);
            int fillColor = getFillForState(state);

            boxFillPaint.setColor(fillColor);
            boxStrokePaint.setColor(strokeColor);

            canvas.drawRoundRect(rect, cornerR, cornerR, boxFillPaint);
            canvas.drawRoundRect(rect, cornerR, cornerR, boxStrokePaint);

            // LAN Title (LAN A / B / C)
            textPrimaryPaint.setTextSize(11.5f * d);
            textPrimaryPaint.setColor(state == STATE_UNSET ? colorWhite : strokeColor);
            canvas.drawText(lanNames[i], lanCenterX[i], rect.top + 19f * d, textPrimaryPaint);

            // Required hosts
            textSubPaint.setTextSize(9.5f * d);
            textSubPaint.setColor(colorMutedGray);
            canvas.drawText(lanReqLabels[i], lanCenterX[i], rect.top + 35f * d, textSubPaint);

            // Assigned prefix/status inside box
            textAccentPaint.setTextSize(10f * d);
            textAccentPaint.setColor(state == STATE_UNSET ? colorMutedGray : colorWhite);
            canvas.drawText(lanAssignedLabels[i], lanCenterX[i], rect.top + 51f * d, textAccentPaint);

            // Colored status dot underneath box
            float dotY = rect.bottom + 14f * d;
            float dotR = 4.5f * d;
            dotPaint.setColor(strokeColor);
            canvas.drawCircle(lanCenterX[i], dotY, dotR, dotPaint);

            // Status caption below dot
            textSubPaint.setTextSize(8.5f * d);
            textSubPaint.setColor(state == STATE_UNSET ? colorMutedGray : strokeColor);
            String caption = (state == STATE_VALID) ? "VALID" : (state == STATE_ERROR ? "ERROR" : "UNSET");
            canvas.drawText(caption, lanCenterX[i], dotY + 14f * d, textSubPaint);
        }

        // Bottom Legend Row
        float legendY = h - 10f * d;
        float legendDotR = 3.5f * d;
        textSubPaint.setTextSize(9f * d);
        textSubPaint.setTextAlign(Paint.Align.LEFT);

        drawLegendItem(canvas, centerX - 96f * d, legendY, legendDotR, colorGreen, "Valid", d);
        drawLegendItem(canvas, centerX - 28f * d, legendY, legendDotR, colorRed, "Conflict", d);
        drawLegendItem(canvas, centerX + 54f * d, legendY, legendDotR, colorMutedGray, "Unset", d);

        textSubPaint.setTextAlign(Paint.Align.CENTER);
    }

    private void drawLegendItem(Canvas canvas, float x, float baselineY, float dotR, int color, String label, float d) {
        dotPaint.setColor(color);
        canvas.drawCircle(x, baselineY - 3f * d, dotR, dotPaint);
        textSubPaint.setColor(colorMutedGray);
        canvas.drawText(label, x + 7f * d, baselineY, textSubPaint);
    }

    private int getColorForState(int state) {
        if (state == STATE_VALID) return colorGreen;
        if (state == STATE_ERROR) return colorRed;
        return colorMutedGray;
    }

    private int getFillForState(int state) {
        if (state == STATE_VALID) return colorGreenBg;
        if (state == STATE_ERROR) return colorRedBg;
        return colorUnsetBg;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_UP && nodeClickListener != null) {
            float x = event.getX();
            float y = event.getY();
            for (int i = 0; i < 3; i++) {
                if (lanRects[i].contains(x, y)) {
                    nodeClickListener.onLanNodeClicked(i);
                    performClick();
                    return true;
                }
            }
        }
        return super.onTouchEvent(event);
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }
}
