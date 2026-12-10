package com.mihir.tvhome;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.view.View;

/**
 * A small solar sparkline, drawn from the last day's readings. No axes and no labels: it is a
 * shape behind the energy card's numbers, not a chart to be read off. Values are kW; the line
 * scales to the window, and a flat window draws a flat line instead of dividing by zero.
 */
final class Spark extends View {
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path(), area = new Path();
    private float[] values;

    Spark(Context c) {
        super(c);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(Math.max(1.5f, getResources().getDisplayMetrics().density * 1.5f));
        line.setColor(0xD9FFFFFF);
        line.setStrokeJoin(Paint.Join.ROUND);
        line.setStrokeCap(Paint.Cap.ROUND);
    }

    void setValues(float[] v) {
        values = v == null || v.length < 2 ? null : v.clone();
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        if (values == null || getWidth() == 0 || getHeight() == 0) return;
        float min = Float.MAX_VALUE, max = -Float.MAX_VALUE;
        for (float v : values) {
            if (v < min) min = v;
            if (v > max) max = v;
        }
        float span = max - min;
        if (span < 0.05f) span = 0.05f;
        final float pad = dp(3), h = getHeight() - pad * 2, w = getWidth();
        // After dark the window is a row of zeroes. Scaled, that line sits on the card's bottom
        // edge, where the hairline hides it; a flat line a little above centre says "quiet" and
        // still shows. No fill under it, because there is nothing to fill.
        final boolean flat = max - min < 0.05f;   // a constant window, zero or not, has no shape
        path.reset();
        if (flat) {
            float y = getHeight() * 0.58f;
            path.moveTo(0, y);
            path.lineTo(w, y);
        } else {
            path.moveTo(0, pad + h - (values[0] - min) / span * h);
            for (int i = 1; i < values.length; i++) {
                float x = w * i / (values.length - 1f);
                float y = pad + h - (values[i] - min) / span * h;
                path.lineTo(x, y);
            }
            area.set(path);
            area.lineTo(w, getHeight());
            area.lineTo(0, getHeight());
            area.close();
            fill.setShader(new LinearGradient(0, 0, 0, getHeight(),
                    0x33FFFFFF, 0x00000000, Shader.TileMode.CLAMP));
            c.drawPath(area, fill);
        }
        c.drawPath(path, line);
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }
}
