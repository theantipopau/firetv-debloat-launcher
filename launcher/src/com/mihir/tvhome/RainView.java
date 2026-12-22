package com.mihir.tvhome;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.View;

/**
 * Rain over the wallpaper, as a camera sees it: each drop is a soft streak that fades at both ends
 * and is as long as the drop falls in one frame, so the eye joins the frames into a fall rather
 * than a flicker of drawn lines. Most drops are far off (thin, faint, slow) and a few are near. All
 * share one small texture, so a frame is a few dozen tiny quads, 30 times a second, and only while
 * it is raining and Home is showing.
 */
final class RainView extends View {
    private static final float FRAME = 1 / 30f;
    private final float density;
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final android.graphics.RectF at = new android.graphics.RectF();
    private final java.util.Random rng = new java.util.Random();
    /** Across, down, and how near (0 far, 1 at the glass). */
    private float[] x = new float[0], y = new float[0], near = new float[0];
    private static android.graphics.Bitmap streak;
    private boolean on, storm;
    /** Lightning: the flash's brightness (0-1) and when the next one comes. */
    private float flash;
    private long nextFlash;
    private long last;

    RainView(Context c) {
        super(c);
        setClickable(false);
        setFocusable(false);
        setWillNotDraw(false);
        density = c.getResources().getDisplayMetrics().density;
        if (streak == null) streak = streak();
        setVisibility(GONE);
    }

    /** One drop: soft across, a long faint tail above and a short brighter head below. */
    private static android.graphics.Bitmap streak() {
        int w = 8, h = 64;
        int[] px = new int[w * h];
        for (int j = 0; j < h; j++) {
            float t = (j + 0.5f) / h;
            float along = t < 0.8f ? (float) Math.pow(t / 0.8f, 1.6) : (1 - t) / 0.2f;
            for (int i = 0; i < w; i++) {
                float c = (i + 0.5f) / w * 2 - 1;
                px[j * w + i] = Math.round(255 * along * (1 - c * c) * (1 - c * c)) << 24 | 0xE9EFF7;
            }
        }
        return android.graphics.Bitmap.createBitmap(px, w, h, android.graphics.Bitmap.Config.ARGB_8888);
    }

    /** Turns rain on with this many streaks, or off. */
    void setStorm(boolean s) {
        if (s && !storm) nextFlash = SystemClock.uptimeMillis() + 4000 + rng.nextInt(8000);
        storm = s;
    }

    void setRain(boolean wet, int count) {
        if (wet == on && (!wet || count == x.length)) return;
        on = wet;
        if (!wet) {
            setVisibility(GONE);
            return;
        }
        x = new float[count];
        y = new float[count];
        near = new float[count];
        for (int i = 0; i < count; i++) {
            x[i] = rng.nextFloat();
            y[i] = rng.nextFloat();
            near[i] = (float) Math.pow(rng.nextFloat(), 2.2);   // most of a shower is far away
        }
        last = SystemClock.uptimeMillis();
        setVisibility(VISIBLE);
        postInvalidateOnAnimation();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (!on) return;
        long now = SystemClock.uptimeMillis();
        float dt = Math.min(0.05f, (now - last) / 1000f);
        last = now;
        int w = getWidth(), h = getHeight();
        // The wind breathes: the whole fall leans between about 6 and 10 degrees, never sharply.
        float lean = 8f + 2f * (float) Math.sin(now / 5300.0);
        float side = h * 0.18f;   // room for the lean, so neither edge runs dry
        canvas.save();
        canvas.rotate(lean, w / 2f, 0);
        for (int i = 0; i < x.length; i++) {
            float z = near[i], speed = 1.1f + 1.3f * z;   // screens a second
            y[i] += speed * dt;
            if (y[i] > 1.15f) {
                y[i] = -0.15f * rng.nextFloat();
                x[i] = rng.nextFloat();
            }
            float px = x[i] * (w + 2 * side) - side, py = y[i] * h;
            float wide = (1.1f + 1.9f * z) * density / 2, tall = speed * FRAME * h * (1.2f + 0.5f * z);
            at.set(px - wide, py - tall, px + wide, py);
            paint.setAlpha((int) (70 + 85 * z));
            canvas.drawBitmap(streak, null, at, paint);
        }
        canvas.restore();
        if (storm && now >= nextFlash) {
            // A strike is two flickers a beat apart, then 8-25 seconds of dark.
            flash = flash > 0.05f ? 0.75f : 1f;
            nextFlash = flash == 0.75f ? now + 8000 + rng.nextInt(17000) : now + 140;
        }
        if (flash > 0.01f) {
            canvas.drawColor(((int) (flash * 70) << 24) | 0xE8EEFF);
            flash *= (float) Math.pow(0.02, dt / 0.6);   // gone in about 0.6 s
        }
        postInvalidateDelayed(33);   // about 30 fps
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        on = false;
    }
}
