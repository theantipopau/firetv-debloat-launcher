package com.mihir.tvhome;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.LocalDate;

/**
 * The screensaver's day: solar and the house's load, midnight to midnight on one scale, so the gap
 * between the lines is what went to the battery or came from it. One figure per ten minutes. It draws
 * itself from midnight to now when it appears, and a dot marks now, with one soft ring as news arrives.
 */
final class DayGraph extends View {
    static final int SOLAR = 0xFFFFD60A;   // the sheet's sun yellow
    static final int HOUSE = 0xCCFFFFFF;
    private static final int SLOTS = 144;

    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG), fill = new Paint(Paint.ANTI_ALIAS_FLAG),
            dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private ValueAnimator anim;
    private float drawn = 1f, ring = 1f;   // how much of the day is drawn; how far the ring has spread
    private String shown = "", date = "";
    private float[] solar = new float[0], house = new float[0];

    DayGraph(Context c) {
        super(c);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeJoin(Paint.Join.ROUND);
        line.setStrokeCap(Paint.Cap.ROUND);
        fill.setColor(0x24FFD60A);
    }

    /** The day's file; false when there is none, or it is from another day. */
    boolean show(String body) {
        if (body == null || body.isEmpty()) return false;
        if (!body.equals(shown)) try {
            JSONObject d = new JSONObject(body);
            solar = figures(d.optJSONArray("solar"));
            house = figures(d.optJSONArray("house"));
            date = d.optString("date");
            shown = body;
            if (drawn == 1f && isShown()) run(1400, f -> ring = f);   // no ring over a line still being drawn
            invalidate();
        } catch (JSONException e) {
            return false;
        }
        return house.length > 1 && LocalDate.now().toString().equals(date);
    }

    private static float[] figures(JSONArray a) {
        float[] out = new float[a == null ? 0 : a.length()];
        for (int i = 0; i < out.length; i++) out[i] = (float) Math.max(0, a.optDouble(i, 0));
        return out;
    }

    /** Nothing but the baseline until {@link #reveal}. */
    void hold() {
        if (anim != null) anim.cancel();
        drawn = 0f;
        invalidate();
    }

    /** Draw the day again from the left: when the saver opens, and with each new painting. */
    void reveal() {
        drawn = 0f;
        run(2200, f -> drawn = f);
    }

    private interface Step { void at(float f); }

    private void run(int ms, Step step) {
        if (anim != null) anim.end();
        anim = ValueAnimator.ofFloat(0f, 1f).setDuration(ms);
        anim.setInterpolator(HomeTheme.ease());
        anim.addUpdateListener(a -> {
            step.at((float) a.getAnimatedValue());
            invalidate();
        });
        anim.start();
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (anim != null) anim.cancel();
    }

    @Override protected void onDraw(Canvas c) {
        float dp = getResources().getDisplayMetrics().density;
        float base = getHeight() - dp, top = 4 * dp;   // room for the dot at the peak
        float max = 2f;   // kW: a quiet night stays a low line, not a mountain range
        for (float v : solar) max = Math.max(max, v);
        for (float v : house) max = Math.max(max, v);
        line.setStrokeWidth(dp);
        line.setColor(HomeTheme.RIM);
        c.drawLine(0, base, getWidth(), base, line);
        c.save();
        c.clipRect(0, -8 * dp, x(Math.max(solar.length, house.length) - 1) * drawn + (drawn == 1f ? dp : 0), getHeight());
        if (trace(solar, max, top, base)) {
            line.setStrokeWidth(1.5f * dp);
            line.setColor(SOLAR);
            c.drawPath(path, line);
            path.lineTo(x(solar.length - 1), base);
            path.lineTo(0, base);
            path.close();
            c.drawPath(path, fill);
        }
        if (trace(house, max, top, base)) {
            line.setStrokeWidth(1.5f * dp);
            line.setColor(HOUSE);
            c.drawPath(path, line);
        }
        c.restore();
        if (drawn == 1f) {
            now(c, solar, SOLAR, max, top, base, dp);
            now(c, house, HOUSE, max, top, base, dp);
        }
    }

    private void now(Canvas c, float[] v, int color, float max, float top, float base, float dp) {
        if (v.length < 2) return;
        float x = x(v.length - 1), y = base - v[v.length - 1] / max * (base - top);
        dot.setColor(color);
        c.drawCircle(x, y, 2.5f * dp, dot);
        if (ring < 1f) {
            dot.setColor(HomeTheme.withAlpha(color, 0.45f * (1f - ring)));
            c.drawCircle(x, y, (2.5f + 8f * ring) * dp, dot);
        }
    }

    private float x(int slot) {
        return getWidth() * Math.min(1f, slot / (float) SLOTS);
    }

    private boolean trace(float[] v, float max, float top, float base) {
        path.reset();
        for (int i = 0; i < v.length; i++) {
            float y = base - v[i] / max * (base - top);
            if (i == 0) path.moveTo(0, y); else path.lineTo(x(i), y);
        }
        return v.length > 1;
    }
}
