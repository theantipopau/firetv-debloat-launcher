package com.mihir.tvhome;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/**
 * The focused app's colour as light in the dock's glass: a soft pool under the tile and a brighter
 * stretch of the glass's own edge. It glides from tile to tile, changing colour on the way.
 */
final class DockLight extends Drawable {
    private static final int POOL = 0x6B, EDGE = 0xE6;

    private final Paint pool = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RadialGradient light;
    private final Matrix at = new Matrix();
    private final RectF box = new RectF();
    private final float radius;
    private float x, fromX, toX, glow, fromGlow, toGlow;
    private int color = Color.WHITE, fromColor, toColor;
    private ValueAnimator glide;

    DockLight(float density, int radiusDp) {
        radius = radiusDp * density;
        light = new RadialGradient(0, 0, 120 * density, new int[]{0xFFFFFFFF, 0x66FFFFFF, 0x00FFFFFF},
                new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP);
        pool.setShader(light);
        edge.setShader(light);
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(1.5f * density);
    }

    /** To the tile centred at {@code cx}, in its colour; a colourless tile gives a faint white. */
    void to(float cx, int appColor, boolean animate) {
        float[] hsv = new float[3];
        Color.colorToHSV(appColor, hsv);
        boolean grey = hsv[1] < 0.22f;
        int c = grey ? Color.WHITE : appColor | 0xFF000000;
        if (glow == 0f) {   // arriving from another row: it comes up in place, it does not fly in
            x = cx;
            color = c;
        }
        run(cx, c, grey ? 0.45f : 1f, animate);
    }

    void off(boolean animate) {
        run(x, color, 0f, animate);
    }

    private void run(float cx, int c, float g, boolean animate) {
        if (glide != null) glide.cancel();
        fromX = x;
        fromColor = color;
        fromGlow = glow;
        toX = cx;
        toColor = c;
        toGlow = g;
        if (!animate) {
            step(1f);
            return;
        }
        glide = ValueAnimator.ofFloat(0f, 1f);
        glide.setDuration(HomeTheme.MS_REVEAL);
        glide.setInterpolator(HomeTheme.ease());
        glide.addUpdateListener(a -> step((float) a.getAnimatedValue()));
        glide.start();
    }

    private void step(float t) {
        x = fromX + (toX - fromX) * t;
        glow = fromGlow + (toGlow - fromGlow) * t;
        color = (int) new android.animation.ArgbEvaluator().evaluate(t, fromColor, toColor);
        invalidateSelf();
    }

    @Override
    public void draw(Canvas c) {
        if (glow <= 0f) return;
        box.set(getBounds());
        at.setTranslate(box.left + x, box.bottom);
        light.setLocalMatrix(at);
        PorterDuffColorFilter tint = new PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN);
        pool.setColorFilter(tint);
        edge.setColorFilter(tint);
        pool.setAlpha(Math.round(POOL * glow));
        edge.setAlpha(Math.round(EDGE * glow));
        c.drawRoundRect(box, radius, radius, pool);
        float in = edge.getStrokeWidth() / 2f;
        box.inset(in, in);
        c.drawRoundRect(box, radius - in, radius - in, edge);
    }

    @Override public void setAlpha(int alpha) { }
    @Override public void setColorFilter(ColorFilter f) { }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
