package com.honeychecker.app;

import android.content.Context;
import android.graphics.*;
import android.util.AttributeSet;
import android.view.View;

import java.util.Locale;

/** Simple arc gauge. Value "ok range" ekata athule nam green, nathnam red. */
public class GaugeView extends View {
    private final Paint arcBg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arcFg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint txtVal = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint txtLabel = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private float min = 0, max = 100, value = 0, okFrom = 0, okTo = 100;
    private String label = "", unit = "";
    private boolean hasValue = false;

    public GaugeView(Context c) { super(c); init(); }
    public GaugeView(Context c, AttributeSet a) { super(c, a); init(); }

    private void init() {
        for (Paint p : new Paint[]{arcBg, arcFg}) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
        }
        arcBg.setColor(Color.parseColor("#E0E0E0"));
        txtVal.setTextAlign(Paint.Align.CENTER);
        txtVal.setFakeBoldText(true);
        txtVal.setColor(Color.parseColor("#333333"));
        txtLabel.setTextAlign(Paint.Align.CENTER);
        txtLabel.setColor(Color.parseColor("#777777"));
    }

    public void setup(String label, String unit, float min, float max, float okFrom, float okTo) {
        this.label = label; this.unit = unit; this.min = min; this.max = max;
        this.okFrom = okFrom; this.okTo = okTo;
        invalidate();
    }

    public void setValue(float v) { value = v; hasValue = true; invalidate(); }

    @Override protected void onDraw(Canvas c) {
        float d = getResources().getDisplayMetrics().density;
        float w = getWidth(), h = getHeight();
        float stroke = 12 * d;
        arcBg.setStrokeWidth(stroke);
        arcFg.setStrokeWidth(stroke);
        float size = Math.min(w, h) - stroke - 4 * d;
        float cx = w / 2f, cy = h / 2f;
        rect.set(cx - size / 2, cy - size / 2, cx + size / 2, cy + size / 2);
        c.drawArc(rect, 150, 240, false, arcBg);

        if (hasValue) {
            float f = Math.max(0f, Math.min(1f, (value - min) / (max - min)));
            boolean ok = value >= okFrom && value <= okTo;
            arcFg.setColor(Color.parseColor(ok ? "#2E7D32" : "#C62828"));
            c.drawArc(rect, 150, 240 * f, false, arcFg);
        }
        txtVal.setTextSize(20 * d);
        txtLabel.setTextSize(13 * d);
        String t = hasValue ? String.format(Locale.US, "%.1f", value) : "--";
        c.drawText(t, cx, cy + 4 * d, txtVal);
        c.drawText(unit, cx, cy + 22 * d, txtLabel);
        c.drawText(label, cx, cy + size * 0.48f, txtLabel);
    }
}
