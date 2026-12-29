package com.consentwise.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.Nullable;

import com.consentwise.app.model.AppInfo;
import com.consentwise.app.model.VisibilityObservation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Custom Canvas View rendering non-overlapping circular nodes with directed arrowheads. Graph
 * computation stays in Member 2's layer; this view strictly renders observations.
 */
public class VisibilityGraphView extends View {

    public enum FilterMode {
        ALL,
        OUTGOING,
        INCOMING
    }

    public interface OnSelectionListener {
        void onNodeSelected(AppInfo app);

        void onEdgeSelected(VisibilityObservation observation);
    }

    private final Paint nodePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint nodeStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arrowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private List<AppInfo> apps = new ArrayList<>();
    private List<VisibilityObservation> observations = new ArrayList<>();
    private final Map<String, float[]> nodePositions = new HashMap<>();
    private String selectedPackage = null;
    private FilterMode filterMode = FilterMode.ALL;
    private OnSelectionListener selectionListener;

    private float zoom = 1, dx, dy, lastX, lastY;
    private boolean moved;
    private final android.view.ScaleGestureDetector gesture =
            new android.view.ScaleGestureDetector(
                    getContext(),
                    new android.view.ScaleGestureDetector.SimpleOnScaleGestureListener() {
                        public boolean onScale(android.view.ScaleGestureDetector d) {
                            zoom = Math.max(1, Math.min(4, zoom * d.getScaleFactor()));
                            moved = true;
                            invalidate();
                            return true;
                        }
                    });
    private float nodeRadius = 46f;
    private final Map<String, android.graphics.drawable.Drawable> icons = new HashMap<>();
    private float dash;
    private android.animation.ValueAnimator motion;

    @Override
    protected void onDetachedFromWindow() {
        if (motion != null) motion.cancel();
        super.onDetachedFromWindow();
    }

    private void animateEdges() {
        if (motion != null) motion.cancel();
        if (!android.animation.ValueAnimator.areAnimatorsEnabled() || observations.isEmpty())
            return;
        motion = android.animation.ValueAnimator.ofFloat(0, Ui.dp(getContext(), 60));
        motion.setDuration(2000);
        motion.addUpdateListener(
                a -> {
                    dash = (float) a.getAnimatedValue();
                    invalidate();
                });
        motion.start();
    }

    public VisibilityGraphView(Context context) {
        super(context);
        init();
    }

    public VisibilityGraphView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public VisibilityGraphView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        nodeStrokePaint.setStyle(Paint.Style.STROKE);
        nodeStrokePaint.setStrokeWidth(5f);
        nodeStrokePaint.setColor(Color.parseColor("#1E293B"));

        textPaint.setColor(Color.WHITE);
        textPaint.setTextSize(26f);
        textPaint.setTextAlign(Paint.Align.CENTER);

        edgePaint.setStyle(Paint.Style.STROKE);
        edgePaint.setStrokeWidth(4.5f);

        arrowPaint.setStyle(Paint.Style.FILL);
    }

    public void setGraphData(
            List<AppInfo> apps,
            List<VisibilityObservation> observations,
            String selectedPackage,
            FilterMode filterMode) {
        zoom = 1;
        dx = dy = 0;
        this.apps = apps == null ? new ArrayList<>() : apps;
        this.observations = observations == null ? new ArrayList<>() : observations;
        icons.clear();
        nodePositions.clear();
        for (var app : this.apps)
            icons.put(app.getPackageName(), Ui.icon(getContext(), app.getPackageName()));
        animateEdges();
        this.selectedPackage = selectedPackage;
        this.filterMode = filterMode == null ? FilterMode.ALL : filterMode;
        invalidate();
    }

    public void setOnSelectionListener(OnSelectionListener listener) {
        this.selectionListener = listener;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (apps.isEmpty()) return;

        int w = getWidth();
        int h = getHeight();
        float cx = w / 2f;
        float cy = h / 2f;
        canvas.translate(dx, dy);
        canvas.scale(zoom, zoom, cx, cy);
        float orbit = Math.max(60f, Math.min(w, h) * 0.34f);
        nodeRadius = Math.min(w, h) * 0.078f;

        nodePositions.clear();
        int count = apps.size();
        for (int i = 0; i < count; i++) {
            double angle = (2.0 * Math.PI * (i - 1) / Math.max(1, count - 1)) - (Math.PI / 2.0);
            float nx = (float) (cx + orbit * Math.cos(angle));
            float ny = (float) (cy + orbit * Math.sin(angle));
            nodePositions.put(
                    apps.get(i).getPackageName(),
                    i == 0 ? new float[] {cx, cy} : new float[] {nx, ny});
        }

        // Draw directed edges first
        for (VisibilityObservation obs : observations) {
            if (!passesFilter(obs)) continue;
            float[] src = nodePositions.get(obs.getSourcePackage());
            float[] dst = nodePositions.get(obs.getTargetPackage());
            if (src == null || dst == null) continue;

            edgePaint.setColor(0xff60e3bf);
            arrowPaint.setColor(0xff60e3bf);
            edgePaint.setStrokeWidth(nodeRadius * .075f);
            edgePaint.setPathEffect(
                    new android.graphics.DashPathEffect(
                            new float[] {Ui.dp(getContext(), 6), Ui.dp(getContext(), 4)}, -dash));
            drawArrow(canvas, src[0], src[1], dst[0], dst[1], nodeRadius * 1.15f);
        }
        for (var app : apps) {
            var pos = nodePositions.get(app.getPackageName());
            float x = pos[0], y = pos[1];
            boolean center = app.getPackageName().equals(selectedPackage);
            float radius = nodeRadius * (center ? 1.12f : .92f);
            nodePaint.setColor(center ? 0x3536ffc7 : 0x2432edba);
            canvas.drawCircle(x, y, radius * 1.24f, nodePaint);
            nodePaint.setColor(0xff112c24);
            canvas.drawCircle(x, y, radius, nodePaint);
            nodeStrokePaint.setStrokeWidth(radius * .065f);
            nodeStrokePaint.setColor(center ? 0xff4ce7b8 : 0xff35836e);
            canvas.drawCircle(x, y, radius, nodeStrokePaint);
            var icon = icons.get(app.getPackageName());
            float d = radius * .89f;
            icon.setBounds((int) (x - d), (int) (y - d), (int) (x + d), (int) (y + d));
            icon.draw(canvas);
            textPaint.setTextSize(nodeRadius * .47f);
            String label = app.getLabel();
            int n = textPaint.breakText(label, true, nodeRadius * 3, null);
            if (n < label.length()) label = label.substring(0, n) + "…";
            float ty = y + radius + nodeRadius * .57f,
                    half = textPaint.measureText(label) / 2 + nodeRadius * .16f;
            nodePaint.setColor(0xef061e17);
            canvas.drawRoundRect(
                    x - half,
                    ty - nodeRadius * .47f,
                    x + half,
                    ty + nodeRadius * .16f,
                    8,
                    8,
                    nodePaint);
            canvas.drawText(label, x, ty, textPaint);
        }
    }

    private boolean passesFilter(VisibilityObservation obs) {
        if (filterMode == FilterMode.ALL || selectedPackage == null) return true;
        if (filterMode == FilterMode.OUTGOING) {
            return obs.getSourcePackage().equals(selectedPackage);
        }
        return obs.getTargetPackage().equals(selectedPackage);
    }

    private void drawArrow(Canvas canvas, float sx, float sy, float ex, float ey, float radius) {
        float dx = ex - sx;
        float dy = ey - sy;
        float dist = (float) Math.hypot(dx, dy);
        if (dist < radius * 2f + 10f) return;

        float ux = dx / dist;
        float uy = dy / dist;
        float startX = sx + ux * radius;
        float startY = sy + uy * radius;
        float endX = ex - ux * (radius + 6f);
        float endY = ey - uy * (radius + 6f);

        canvas.drawLine(startX, startY, endX, endY, edgePaint);

        float arrowLen = radius * .36f;
        float arrowHalfW = radius * .20f;
        float px = -uy;
        float py = ux;

        Path path = new Path();
        path.moveTo(endX, endY);
        path.lineTo(endX - ux * arrowLen + px * arrowHalfW, endY - uy * arrowLen + py * arrowHalfW);
        path.lineTo(endX - ux * arrowLen - px * arrowHalfW, endY - uy * arrowLen - py * arrowHalfW);
        path.close();
        canvas.drawPath(path, arrowPaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN)
            getParent().requestDisallowInterceptTouchEvent(true);
        if (event.getActionMasked() == MotionEvent.ACTION_UP
                || event.getActionMasked() == MotionEvent.ACTION_CANCEL)
            getParent().requestDisallowInterceptTouchEvent(false);
        gesture.onTouchEvent(event);
        float x = event.getX(), y = event.getY();
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            lastX = x;
            lastY = y;
            moved = false;
        }
        if (event.getPointerCount() > 1) moved = true;
        if (event.getActionMasked() == MotionEvent.ACTION_MOVE && event.getPointerCount() == 1) {
            if (moved || Math.hypot(x - lastX, y - lastY) > 12) {
                moved = true;
                float w = getWidth() * (zoom - 1) / 2, h = getHeight() * (zoom - 1) / 2;
                dx = Math.max(-w, Math.min(w, dx + x - lastX));
                dy = Math.max(-h, Math.min(h, dy + y - lastY));
                lastX = x;
                lastY = y;
                invalidate();
            }
        }
        if (event.getAction() == MotionEvent.ACTION_UP && !moved) {
            float tx = (x - dx - getWidth() / 2f) / zoom + getWidth() / 2f;
            float ty = (y - dy - getHeight() / 2f) / zoom + getHeight() / 2f;

            // Check node tap first
            for (AppInfo app : apps) {
                float[] pos = nodePositions.get(app.getPackageName());
                if (pos == null) continue;
                if (Math.hypot(tx - pos[0], ty - pos[1]) <= nodeRadius + 14f) {

                    invalidate();
                    if (selectionListener != null) {
                        selectionListener.onNodeSelected(app);
                    }
                    performClick();
                    return true;
                }
            }

            // Check edge midpoint tap
            for (VisibilityObservation obs : observations) {
                if (!passesFilter(obs)) continue;
                float[] src = nodePositions.get(obs.getSourcePackage());
                float[] dst = nodePositions.get(obs.getTargetPackage());
                if (src == null || dst == null) continue;
                float mx = (src[0] + dst[0]) / 2f;
                float my = (src[1] + dst[1]) / 2f;
                if (Math.hypot(tx - mx, ty - my) <= nodeRadius * .65f) {
                    if (selectionListener != null) {
                        selectionListener.onEdgeSelected(obs);
                    }
                    performClick();
                    return true;
                }
            }
        }
        return true;
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }
}
