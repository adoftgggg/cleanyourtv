package com.gathin.tvhome;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/**
 * Where the focused row is among Home's rows, at the right edge beside it: one dot per row, the current one bright and
 * long, and a small chevron above or below while there are rows that way. Drawn only when a row changes.
 */
final class RowDots extends View {
    private final float d;
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint chevron = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private int rows, current;

    RowDots(Context ctx, int color) {
        super(ctx);
        d = ctx.getResources().getDisplayMetrics().density;
        dot.setColor(color);
        chevron.setColor(color);
        chevron.setStyle(Paint.Style.STROKE);
        chevron.setStrokeWidth(2.2f * d);
        chevron.setStrokeCap(Paint.Cap.ROUND);
        chevron.setStrokeJoin(Paint.Join.ROUND);
    }

    /** The row count and the focused row; the view shows only when there is more than one row. */
    void set(int rows, int current) {
        if (rows == this.rows && current == this.current) return;
        this.rows = rows;
        this.current = current;
        setVisibility(rows > 1 ? VISIBLE : GONE);
        invalidate();
    }

    /** Height the dots and chevrons need, in pixels, for this many rows. */
    static float height(int rows, float density) {
        return (Math.max(1, rows) * 14 + 4 + 2 * 22) * density;
    }

    @Override
    protected void onDraw(Canvas c) {
        if (rows <= 1) return;
        float cx = getWidth() / 2f;
        float total = height(rows, d);
        float y = (getHeight() - total) / 2f;
        float arrow = 5 * d;
        // Chevron up while rows lie above.
        if (current > 0) {
            float ay = y + 10 * d;
            path.reset();
            path.moveTo(cx - arrow, ay + arrow * 0.6f);
            path.lineTo(cx, ay - arrow * 0.4f);
            path.lineTo(cx + arrow, ay + arrow * 0.6f);
            chevron.setAlpha(200);
            c.drawPath(path, chevron);
        }
        y += 22 * d;
        for (int i = 0; i < rows; i++) {
            boolean on = i == current;
            dot.setAlpha(on ? 235 : 90);
            float r = 3.2f * d;
            if (on) {
                c.drawRoundRect(cx - r, y, cx + r, y + 14 * d, r, r, dot);   // the current row: a short bar
                y += 14 * d + 4 * d;
            } else {
                c.drawCircle(cx, y + r, r, dot);
                y += 14 * d;
            }
        }
        // Chevron down while rows lie below.
        if (current < rows - 1) {
            float ay = y + 8 * d;
            path.reset();
            path.moveTo(cx - arrow, ay - arrow * 0.4f);
            path.lineTo(cx, ay + arrow * 0.6f);
            path.lineTo(cx + arrow, ay - arrow * 0.4f);
            chevron.setAlpha(200);
            c.drawPath(path, chevron);
        }
    }
}
