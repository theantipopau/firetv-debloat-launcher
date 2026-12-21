package com.mihir.tvhome;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PointF;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.media.FaceDetector;

/**
 * Composes a Now card's picture, off the main thread, into one bitmap of the card's own shape: the
 * artwork at the right end, melting into a dark tone of its own colours where the words sit. The
 * view then only ever draws one plain image, whatever the feed sent: a still, a portrait poster or
 * a channel's mark.
 */
final class CardArt {
    /** The card is 567x102 px at 720p, 850x153 at 1080p; a little over, for the focus push-in. */
    static final int W = 900, H = 162;
    /** A still takes this much of the card's width, so its window is taller than a full-width crop. */
    private static final float STILL_W = 0.74f;

    private CardArt() { }

    static Bitmap compose(Bitmap src, boolean mark) {
        try {
            Bitmap out = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(out);
            int tone = tone(src);
            c.drawColor(tone);
            if (mark) mark(c, src);
            else picture(c, src, tone);
            return out;
        } catch (Throwable t) {   // out of memory: the card keeps its words on plain glass
            return null;
        }
    }

    private static void picture(Canvas c, Bitmap src, int tone) {
        int sw = src.getWidth(), sh = src.getHeight();
        boolean poster = sh > sw * 0.9f;
        int w = Math.round(W * (poster ? 0.42f : STILL_W));
        int winH = Math.min(sh, Math.round(sw * H / (float) w));
        int top = Cards.cropTop(sh, winH, faceY(src));
        int left = W - w;
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
        c.drawBitmap(src, new Rect(0, top, sw, top + winH), new Rect(left, 0, W, H), p);
        // The join: the tone runs solid to the picture's edge, then clears across half of it.
        Paint g = new Paint(Paint.DITHER_FLAG);
        g.setShader(new LinearGradient(left, 0, left + w * 0.6f, 0,
                new int[]{tone, HomeTheme.withAlpha(tone, 0.88f), HomeTheme.withAlpha(tone, 0f)},
                new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(left, 0, W, H, g);
    }

    /** A channel's mark, whole, at the right end; a dark one stands on a light plate. */
    private static void mark(Canvas c, Bitmap src) {
        float maxW = W * 0.24f, maxH = H * 0.62f;
        float s = Math.min(maxW / src.getWidth(), maxH / src.getHeight());
        float w = src.getWidth() * s, h = src.getHeight() * s;
        float right = W - 30f;
        RectF at = new RectF(right - w, (H - h) / 2f, right, (H + h) / 2f);
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
        if (dark(src)) {
            RectF plate = new RectF(at);
            plate.inset(-14f, -10f);
            p.setColor(0xF2FFFFFF);
            c.drawRoundRect(plate, 14f, 14f, p);
            p.setColor(0xFFFFFFFF);
        }
        c.drawBitmap(src, null, at, p);
    }

    /** The picture's average colour, held dark enough that white words always read on it. */
    private static int tone(Bitmap src) {
        Bitmap small = Bitmap.createScaledBitmap(src, 16, 16, true);
        long r = 0, g = 0, b = 0, n = 0;
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            int px = small.getPixel(x, y);
            if (Color.alpha(px) < 128) continue;
            r += Color.red(px); g += Color.green(px); b += Color.blue(px); n++;
        }
        if (small != src) small.recycle();
        if (n == 0) return 0xFF16181C;
        float[] hsv = new float[3];
        Color.RGBToHSV((int) (r / n), (int) (g / n), (int) (b / n), hsv);
        hsv[1] = Math.min(0.6f, hsv[1]);
        hsv[2] = Math.max(0.10f, Math.min(0.24f, hsv[2] * 0.5f));
        return Color.HSVToColor(hsv);
    }

    /** Where the faces are, as a share of the height, or -1. Android's own small detector. */
    private static float faceY(Bitmap src) {
        try {
            int w = 320, h = Math.max(2, src.getHeight() * w / src.getWidth());
            Bitmap small = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565);   // all it accepts
            new Canvas(small).drawBitmap(src, null, new Rect(0, 0, w, h), new Paint(Paint.FILTER_BITMAP_FLAG));
            FaceDetector.Face[] found = new FaceDetector.Face[6];
            int n = new FaceDetector(w, h, found.length).findFaces(small, found);
            small.recycle();
            float sum = 0, weight = 0;
            PointF mid = new PointF();
            for (int i = 0; i < n; i++) {
                if (found[i].confidence() < 0.45f) continue;
                found[i].getMidPoint(mid);
                float size = found[i].eyesDistance();   // the largest face leads
                sum += mid.y / h * size;
                weight += size;
            }
            return weight == 0 ? -1f : sum / weight;
        } catch (Throwable t) {
            return -1f;
        }
    }

    /**
     * True when a mark's own pixels are too dark to read on a dark card. Only opaque pixels are
     * sampled, every third one: a transparent surround must not brighten a dark logo.
     */
    static boolean dark(Bitmap b) {
        long sum = 0;
        int n = 0;
        for (int y = 0; y < b.getHeight(); y += 3) {
            for (int x = 0; x < b.getWidth(); x += 3) {
                int c = b.getPixel(x, y);
                if ((c >>> 24) < 40) continue;
                sum += (299 * ((c >> 16) & 255) + 587 * ((c >> 8) & 255) + 114 * (c & 255)) / 1000;
                n++;
            }
        }
        return n > 0 && sum / n < 110;   // under ~43% brightness
    }
}
