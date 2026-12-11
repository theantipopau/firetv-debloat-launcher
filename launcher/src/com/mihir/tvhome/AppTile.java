package com.mihir.tvhome;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;

/**
 * The painted part of an app tile: background, art, the glow behind a bare icon and the hairline
 * rim. Shared because the Home-key cover has to draw the dock at exactly the same size and place;
 * only the home screen adds focus, labels and the sheen on top.
 */
final class AppTile {
    private AppTile() { }

    static FrameLayout card(Context c, MainActivity.App app, float d) {
        FrameLayout card = new MainActivity.AspectFrame(c);
        GradientDrawable bg = new GradientDrawable();
        if (app.isBanner) {
            bg.setColor(0xFF1C1C1E);
        } else {   // no banner art (sideloaded apps such as TiviMate): a dark plate, not a colour field
            // The app's own colour used to wash the whole 16:9 plate, and a saturated icon (an
            // orange or a red one) turned the tile into a blank coloured card with a small mark
            // in the middle. The plate stays neutral; the colour lives in the glow behind the
            // icon, so the app still has its identity without owning the whole rectangle.
            bg.setOrientation(GradientDrawable.Orientation.TL_BR);
            bg.setColors(new int[]{0xFF26262B, 0xFF18181C, 0xFF101013});
        }
        bg.setCornerRadius(px(d, HomeTheme.TILE_RADIUS));
        card.setBackground(bg);

        ImageView img = new ImageView(c);
        img.setImageDrawable(app.art);
        if (app.isBanner) {
            img.setScaleType(ImageView.ScaleType.CENTER_CROP);
            card.addView(img, new FrameLayout.LayoutParams(-1, -1));
        } else {
            img.setScaleType(ImageView.ScaleType.FIT_CENTER);
            card.addView(img, new FrameLayout.LayoutParams(-1, -1));
            // The name is not drawn inside the plate: at 10sp it was unreadable from the couch and
            // repeated the caption the card shows under focus. Banner apps never carried one.
            img.setPadding(px(d, 30), px(d, 12), px(d, 30), px(d, 12));
            View glowDisc = new View(c);   // light pooling behind the icon
            GradientDrawable gd = new GradientDrawable();
            gd.setGradientType(GradientDrawable.RADIAL_GRADIENT);
            gd.setGradientRadius(px(d, 90));
            gd.setGradientCenter(0.5f, 0.42f);
            gd.setColors(new int[]{(0x66 << 24) | (0x00FFFFFF & app.color), 0x00000000});
            glowDisc.setBackground(gd);
            card.addView(glowDisc, 0, new FrameLayout.LayoutParams(-1, -1));
            // A package with no icon drawable would otherwise be a blank plate: one letter of
            // its name is enough to tell it apart from its neighbours.
            if (app.art == null) card.addView(monogram(c, app, 34), new FrameLayout.LayoutParams(-1, -1));
        }

        GradientDrawable rim = new GradientDrawable();
        rim.setStroke(Math.max(1, Math.round(d)), HomeTheme.RIM);
        rim.setCornerRadius(px(d, HomeTheme.TILE_RADIUS));
        View edge = new View(c);
        edge.setBackground(rim);
        card.addView(edge, new FrameLayout.LayoutParams(-1, -1));

        // Clipping is part of the tile, not of the screen that shows it: an app banner is a square
        // drawable, so without this the radius exists only in the rim and both docks look square.
        card.setClipToOutline(true);
        card.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), px(d, HomeTheme.TILE_RADIUS));
            }
        });
        return card;
    }

    /**
     * A dock tile: the app's banner filling a 16:9 plate, or its icon centred when it has no banner
     * (sideloaded apps). No name inside - the dock shows one under the focused tile - but the same
     * radius, rim and clip as the rest of the screen. Shared with the Home-key cover.
     */
    static FrameLayout dock(Context c, MainActivity.App app, float d) {
        FrameLayout card = new FrameLayout(c);
        GradientDrawable bg = new GradientDrawable();
        if (app.isBanner) {
            bg.setColor(0xFF1C1C1E);
        } else {
            bg.setOrientation(GradientDrawable.Orientation.TL_BR);
            bg.setColors(new int[]{HomeTheme.darken(app.color, 0.85f),
                    HomeTheme.darken(app.color, 0.42f), 0xFF141417});
        }
        bg.setCornerRadius(px(d, HomeTheme.DOCK_ICON_RADIUS));
        card.setBackground(bg);

        ImageView img = new ImageView(c);
        if (app.isBanner) {
            img.setImageDrawable(app.art);
            img.setScaleType(ImageView.ScaleType.CENTER_CROP);
            card.addView(img, new FrameLayout.LayoutParams(-1, -1));
        } else {
            img.setImageDrawable(app.icon != null ? app.icon : app.art);
            img.setScaleType(ImageView.ScaleType.FIT_CENTER);
            img.setPadding(px(d, 8), px(d, 6), px(d, 8), px(d, 6));
            card.addView(img, new FrameLayout.LayoutParams(-1, -1));
            if (app.icon == null && app.art == null)
                card.addView(monogram(c, app, 22), new FrameLayout.LayoutParams(-1, -1));
        }

        GradientDrawable rim = new GradientDrawable();
        rim.setStroke(Math.max(1, Math.round(d)), HomeTheme.RIM);
        rim.setCornerRadius(px(d, HomeTheme.DOCK_ICON_RADIUS));
        View edge = new View(c);
        edge.setBackground(rim);
        card.addView(edge, new FrameLayout.LayoutParams(-1, -1));

        card.setClipToOutline(true);
        card.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), px(d, HomeTheme.DOCK_ICON_RADIUS));
            }
        });
        return card;
    }

    /**
     * The focused tile's light edge: 1dp on its own rim, laid over the tile. The tile's lift and
     * shadow are the cue; this only keeps a white app plate from melting into a white sky.
     */
    static View focusRim(Context c, float d) {
        GradientDrawable rim = new GradientDrawable();
        rim.setCornerRadius(px(d, HomeTheme.DOCK_ICON_RADIUS));
        rim.setStroke(Math.max(1, Math.round(d)), HomeTheme.FOCUS_RIM);
        View v = new View(c);
        v.setBackground(rim);
        return v;
    }

    /**
     * The dock's last stop, All apps: a square glass plate with the grid mark. The Home-key cover
     * draws the same plate so the pill keeps its width when the launcher arrives.
     */
    static FrameLayout appsMark(Context c, float d) {
        FrameLayout tile = new FrameLayout(c);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(px(d, HomeTheme.DOCK_ICON_RADIUS));
        bg.setColor(0x38FFFFFF);
        bg.setStroke(Math.max(1, Math.round(d)), HomeTheme.RIM);
        tile.setBackground(bg);
        ImageView ic = new ImageView(c);
        ic.setImageResource(R.drawable.ic_apps);
        ic.setImageTintList(android.content.res.ColorStateList.valueOf(0xF2FFFFFF));
        tile.addView(ic, new FrameLayout.LayoutParams(px(d, 22), px(d, 22), Gravity.CENTER));
        return tile;
    }

    /** Room the blur needs around the tile, and how far the shadow falls below it, in dp. */
    static final int SHADOW_PAD = 16;
    static final int SHADOW_DROP = 7;
    private static final java.util.Map<String, Bitmap> SHADOWS = new java.util.HashMap<>();

    /**
     * A focus shadow drawn once and reused as a picture. Elevation shadows are recomputed by the
     * GPU every frame a tile scales or leans, and that was the slow tenth of frames while moving
     * along the dock; fading a cached bitmap costs a texture blit. Add it behind the tile with
     * {@link #shadowParams}, at alpha 0, and fade it with focus.
     */
    static ImageView shadow(Context c, float d, int wDp, int hDp, int radiusDp) {
        String key = wDp + "x" + hDp + "r" + radiusDp + "@" + d;
        Bitmap bm = SHADOWS.get(key);
        if (bm == null) {
            int pad = px(d, SHADOW_PAD);
            bm = Bitmap.createBitmap(px(d, wDp) + pad * 2, px(d, hDp) + pad * 2, Bitmap.Config.ARGB_8888);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(0x99000000);
            p.setMaskFilter(new BlurMaskFilter(px(d, 9), BlurMaskFilter.Blur.NORMAL));
            float r = px(d, radiusDp);
            new Canvas(bm).drawRoundRect(new RectF(pad, pad, pad + px(d, wDp), pad + px(d, hDp)), r, r, p);
            SHADOWS.put(key, bm);
        }
        ImageView v = new ImageView(c);
        v.setImageBitmap(bm);
        v.setScaleType(ImageView.ScaleType.FIT_XY);
        v.setAlpha(0f);
        return v;
    }

    /**
     * The same shadow with a hint of the tile's own colour in it: the light landing on the plate
     * and bouncing onto the photo. Only a saturated tile is worth tinting - a grey or near-black
     * banner keeps the neutral shadow, which is what stops a white plate casting a dirty one. The
     * filter goes on the view, never on the cached bitmap, so there is still one bitmap per size.
     */
    static ImageView shadow(Context c, float d, int wDp, int hDp, int radiusDp, int appColor) {
        ImageView v = shadow(c, d, wDp, hDp, radiusDp);
        int hint = shadowHint(appColor);
        if (hint != 0) v.setColorFilter(hint, PorterDuff.Mode.SRC_IN);
        return v;
    }

    /**
     * The logo's own colour at 55%, so the shadow reads as light from the plate pooling on the
     * photo; a darkened tint (18%, then 45%) vanished against a busy wallpaper. Nothing for a
     * grey, white or near-black plate, which keeps the neutral shadow.
     */
    private static int shadowHint(int c) {
        if (c == 0) return 0;
        float[] hsv = new float[3];
        Color.colorToHSV(c, hsv);
        if (hsv[1] < 0.22f || hsv[2] < 0.12f) return 0;
        return (0x8C << 24) | (c & 0xFFFFFF);
    }

    /** Lays a {@link #shadow} out around a tile that fills its parent, dropped below it. */
    static FrameLayout.LayoutParams shadowParams(float d) {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-1, -1);
        int pad = px(d, SHADOW_PAD), drop = px(d, SHADOW_DROP);
        p.setMargins(-pad, -pad + drop, -pad, -pad - drop);
        return p;
    }

    /** A soft band of light that crosses a tile once when it takes focus; see {@link #sweep}. */
    static View sheen(Context c) {
        View v = new View(c);
        v.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0x00FFFFFF, 0x2EFFFFFF, 0x00FFFFFF}));
        v.setAlpha(0f);
        return v;
    }

    /** When the last sweep started: one piece of light per arrival, not one per keypress. */
    private static long lastSweepAt;

    static void sweep(View sheen, int width) {
        long now = android.os.SystemClock.uptimeMillis();
        if (now - lastSweepAt < HomeTheme.SHEEN_QUIET_MS) {
            // Holding right used to fire a sweep on every tile, which reads as shimmer. The tile
            // still lifts and takes its rim; only the light crossing it is held back.
            sheen.animate().cancel();
            sheen.setAlpha(0f);
            return;
        }
        lastSweepAt = now;
        sheen.animate().cancel();
        sheen.setTranslationX(-width);
        sheen.setAlpha(0.9f);
        sheen.animate().translationX(width).alpha(0f)
                .setInterpolator(new android.view.animation.DecelerateInterpolator(1.4f))
                .setDuration(520).start();
    }

    /** The first letter of a tile's name, for a package whose icon drawable is missing. */
    private static android.widget.TextView monogram(Context c, MainActivity.App app, float sp) {
        android.widget.TextView t = new android.widget.TextView(c);
        String name = app.label == null || app.label.isEmpty() ? "?" : app.label;
        t.setText(name.substring(0, 1).toUpperCase(java.util.Locale.US));
        t.setTextColor(0xE6FFFFFF);
        t.setTypeface(android.graphics.Typeface.create("sans-serif-medium",
                android.graphics.Typeface.NORMAL));
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, sp);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private static int px(float d, int dp) {
        return Math.round(dp * d);
    }
}
