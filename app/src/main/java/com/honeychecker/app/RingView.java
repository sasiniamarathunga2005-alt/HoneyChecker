package com.honeychecker.app;

import android.content.Context;
import android.graphics.*;
import android.util.AttributeSet;
import android.view.View;

/** Purity score ring (reference design eke "60%" ring eka wage). */
public class RingView extends View {
    private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint big = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint small = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private int percent = 0;
    private boolean has = false;
    private String sub = "";

    public RingView(Context c) { super(c); init(); }
    public RingView(Context c, AttributeSet a) { super(c, a); init(); }

    private void init() {
        for (Paint p : new Paint[]{bg, fg}) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
        }
        bg.setColor(Color.parseColor("#FFE8B0"));
        fg.setColor(Color.parseColor("#F59E0B"));
        big.setTextAlign(Paint.Align.CENTER);
        big.setFakeBoldText(true);
        big.setColor(Color.parseColor("#4A3000"));
        small.setTextAlign(Paint.Align.CENTER);
        small.setColor(Color.parseColor("#8A6D3B"));
    }

    public void set(int percent, String sub, int color) {
        this.percent = Math.max(0, Math.min(100, percent));
        this.sub = sub;
        fg.setColor(color);
        has = true;
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        float d = getResources().getDisplayMetrics().density;
        float stroke = 12 * d;
        bg.setStrokeWidth(stroke);
        fg.setStrokeWidth(stroke);
        float size = Math.min(getWidth(), getHeight()) - stroke - 2 * d;
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        rect.set(cx - size / 2, cy - size / 2, cx + size / 2, cy + size / 2);
        c.drawArc(rect, 0, 360, false, bg);
        if (has) c.drawArc(rect, -90, 360f * percent / 100f, false, fg);
        big.setTextSize(28 * d);
        small.setTextSize(12 * d);
        c.drawText(has ? percent + "%" : "--", cx, cy + 6 * d, big);
        c.drawText(has ? sub : "no data", cx, cy + 26 * d, small);
    }
}
