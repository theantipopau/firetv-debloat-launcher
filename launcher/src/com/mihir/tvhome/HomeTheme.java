package com.mihir.tvhome;

import android.animation.TimeInterpolator;
import android.graphics.drawable.GradientDrawable;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

/**
 * The home screen's geometry and light, in one place.
 *
 * The launcher and the Home-key cover are two windows onto the same screen: the cover is what the
 * viewer sees for the first few hundred milliseconds of every Home press, so a margin that lives
 * twice drifts, and the screen visibly jumps when the real launcher arrives. Every number below is
 * in dp; callers convert with their own density. Text sizes are in sp and live in {@link Typo}.
 */
final class HomeTheme {
    private HomeTheme() { }

    /**
     * The whole home screen is drawn at 0.8x the TV's density: at Fire OS's own 960x540dp every
     * size read as zoomed in next to the Samsung dashboard (clock 1.5x, lines 1.7x, tiles 1.6x).
     * MainActivity and the Home-key cover both apply it, so every dp and sp below shrinks together
     * and the screen becomes 1200x675dp. The screensaver keeps the TV's own density.
     */
    static final float UI_SCALE = 0.8f;

    // TV-safe area: nothing important sits closer than this to an edge. 60dp at 0.8x is the same
    // 96px the old 48dp was, so the margins do not creep in with the scale.
    static final int SAFE = 60;

    // ---- top-left block: the greeting, the clock, the date, then three or four plain lines
    static final int CLOCK_TOP = 26;
    /** From the greeting's baseline to the clock's cap. */
    static final int GREET_GAP = 6;
    /**
     * The date hangs under the clock inside the line box's own descent, so it costs no height and
     * the card below does not move.
     */
    static final int DATE_TOP = -8;
    /** Gap from the clock's baseline to the first line. */
    static final int CLOCK_GAP = 6;
    static final int LINE_GAP = 6;
    static final int LINE_ICON = 17;
    static final int LINE_ICON_GAP = 8;
    /** The whole block is one focus target; its highlight is a whisper, not a panel. */
    static final int BLOCK_RADIUS = 16;
    static final int BLOCK_PAD_H = 12;
    static final int BLOCK_PAD_V = 6;
    /**
     * The focus highlight is the block's own box, so its bottom edge has to clear the last line by
     * sight, not by an inset: 12dp below the text, which still clears the card row when the bins
     * line is showing and leaves more air when it is not. Text sits at the same place either way.
     */
    static final int BLOCK_PAD_BOTTOM = 12;

    // ---- top-right actions
    static final int ACTION_TOP = 46;
    /** A tight cluster: the chips sit inside one glass bar, so they need less air than circles did. */
    static final int ACTION_GAP = 4;
    static final int ACTION_SIZE = 40;

    // ---- Now Showing card
    /**
     * One gutter for the whole hero, and it is the dock's own: 14dp between the two cards, 14dp from
     * the row down to the dock's glass, the same 14dp the dock keeps between its tiles. Focus never
     * changes it - the card highlights in place instead of growing into the gap, so the row's spacing
     * is identical whether a card is focused or not.
     */
    static final int GUTTER = 14;
    /** Two cards, side by side: (960 - 2*48 - 14) / 2. */
    static final int NOW_W = 425;
    static final int NOW_H = 96;
    /** The gap between the two cards, centred on the screen. */
    static final int NOW_GAP_X = GUTTER;
    static final int NOW_RADIUS = 16;
    /** From the last status line to the card. */
    static final int NOW_GAP = 12;
    static final int NOW_PAD = 16;
    /**
     * The artwork fills the card, Apple TV "Up Next" style, under a scrim that darkens the left
     * where the words sit. A logo or a transparent mark cannot be cropped that way, so it is
     * contained in this much of the card's right end instead; the text stops short of it.
     */
    static final int NOW_MARK_W = 140;
    /** The live progress capsule: 2dp tall, 6dp above the card's foot, with an 8dp band kept
     *  clear under the words so the bar can never cross the meta line. */
    static final int NOW_BAR_H = 2;
    static final int NOW_BAR_BOTTOM = 6;
    static final int NOW_BAR_BAND = 8;

    // ---- dock: one glass pill of banner tiles, name under each
    /** 8dp above the 48dp safe margin: the pill sits lower now that the greeting needs the room. */
    static final int DOCK_BOTTOM = SAFE + 8;
    /**
     * Eight 16:9 tiles, their gaps and the pill's padding fit inside the safe margins of the
     * 1200dp-wide scaled screen (8 * 116 + 7 * 2 + 24 = 966 of 1080dp), centred under the cards.
     */
    static final int DOCK_W = 104;
    static final int DOCK_H = 59;
    static final int DOCK_GAP = 14;
    static final int DOCK_PAD = 12;
    static final int DOCK_NAME = 12;      // sp
    static final int DOCK_NAME_GAP = 5;
    static final int DOCK_ICON_RADIUS = 12;
    /** Tile + 6dp of glow room each side + the name line: one slot's height. */
    static final int DOCK_SLOT_H = DOCK_H + 12 + DOCK_NAME_GAP + 18;
    /** The glass around the slots: its own vertical padding is 8 less because the slots carry it. */
    static final int DOCK_PILL_H = DOCK_SLOT_H + (DOCK_PAD - 8) * 2;
    /**
     * The glass is a rounded bar, not a capsule: a 49dp radius cuts across the corner of a lifted
     * tile at either end, so the glass edge appears to clip it. 26dp keeps the curve clear.
     */
    static final int DOCK_PILL_RADIUS = 26;
    /**
     * Uneven vertical padding inside the glass: the tiles sit 4dp lower than centred, which is what
     * keeps a lifted end tile clear of the glass's top curve instead of hanging over it.
     */
    static final int DOCK_PAD_TOP = 6;
    static final int DOCK_PAD_BOTTOM = 2;
    /**
     * Focus is depth, the way tvOS does it: the tile grows 1.10, rises, casts a shadow onto the
     * wallpaper and a sheen crosses it once. No outline and no glow - a shadow reads on a bright
     * wallpaper and under a white app plate alike. A 1dp light rim on the tile's own edge is all
     * that marks a white plate against a white sky.
     */
    static final float DOCK_FOCUS_SCALE = 1.10f;
    static final int DOCK_FOCUS_LIFT = 4;
    static final int FOCUS_RIM = 0x80FFFFFF;    // 50% white on the tile's edge

    /**
     * The cover's loading line sits on the floor below the pill, not at the pill's own height: at the
     * safe margin the wheel landed on the glass's right end and read as part of the dock.
     */
    static final int LOADING_BOTTOM = 18;

    /** The 16:9 grid cards below the fold keep their old radius. */
    static final int TILE_RADIUS = 14;

    // ---- Continue Watching: hidden at rest, revealed by Down from the dock.
    static final int CW_W = 240;
    static final int CW_H = 135;           // 16:9
    static final int CW_GAP = 16;
    static final int CW_RADIUS = 12;
    static final int CW_HEAD_GAP = 12;
    /** The revealed row sits this far above the pill. */
    static final int CW_TO_DOCK = 22;
    static final int PROGRESS_H = 4;
    static final int PROGRESS_INSET = 12;
    static final float CW_FOCUS_SCALE = 1.06f;
    /** The tile's floor gradient covers the lower 60%: title, metadata and bar all sit on it. */
    static final float CW_SHADE = 0.60f;

    // ---- motion: three speeds, one cadence and two curves, so every movement on the screen agrees
    static final int MS_FOCUS = 160;      // focus arriving and leaving
    static final int MS_REVEAL = 240;     // rows, sheets, panels and the dimming around them
    static final int MS_FADE = 400;       // crossfades: the Now cards and the entrance
    static final int STAGGER = 40;        // between the pieces of one entrance
    /**
     * A sweep is light crossing the glass, not a light show: inside this window a second one is
     * dropped, so holding right along the dock sweeps once instead of firing on every tile.
     */
    static final int SHEEN_QUIET_MS = 450;
    /**
     * The photo leans once per arrival: on a row change, or on a move after this much quiet. A fast
     * pass along the dock is several tiles and one lean, the same rule the sheen follows.
     */
    static final int LEAN_QUIET_MS = 550;
    /** Focus arrives leaning this many degrees the way the cursor travelled, then levels out. */
    static final float TILT = 4f;
    static final int MS_TILT = 320;

    /** Arriving focus overshoots a touch and settles back: the lift reads as a spring, not a slide. */
    static TimeInterpolator settle() {
        return new OvershootInterpolator(0.6f);
    }

    /** Everything else decelerates into place. */
    static TimeInterpolator ease() {
        return new DecelerateInterpolator(1.8f);
    }

    // ---- Home Assistant sheet
    static final int HA_W = 336;           // 35% of a 960dp screen
    static final int HA_MARGIN = 24;
    static final int HA_RADIUS = 24;
    /** 98% #0E0E10 over the sampled blur: nothing behind the sheet reads through it. */
    static final int HA_TINT = 0xFA0E0E10;

    // ---- type
    /** Display sizes track tighter, as Apple's do: Inter Light at 56sp reads loose at 0. */
    static final float CLOCK_TRACKING = -0.02f;
    static final float TITLE_TRACKING = -0.01f;

    /** A value whose sensor has gone quiet: dimmed, but still readable on a bright wallpaper. */
    static final float STALE = 0.55f;

    // ---- glass
    /** The dock pill and the Now Showing card: a 35% black body under a lit top edge and a darker foot. */
    static final int GLASS = 0x59000000;
    static final int GLASS_EDGE = 0x1FFFFFFF;

    // ---- text and alerts
    static final int TEXT_90 = 0xE6FFFFFF;
    static final int TEXT_70 = 0xB3FFFFFF;
    static final int TEXT_60 = 0x99FFFFFF;
    /** The one accent: something needs attention (bins tonight, a warning). */
    static final int ACCENT = 0xFFFFC857;
    static final int RIM = 0x33FFFFFF;

    // ---- battery states
    static final int BAT_GREEN = 0xFF34C759;
    static final int BAT_ORANGE = 0xFFFF9F0A;
    static final int BAT_RED = 0xFFFF453A;
    static final int BAT_IDLE = TEXT_70;

    // ---- backdrop: two gradients, nothing else
    static GradientDrawable leftWash() {
        return leftWash(0);
    }

    /** {@code dark} is the colour the wash fades to; its alpha is ignored. */
    static GradientDrawable leftWash(int dark) {
        int c = dark & 0xFFFFFF;
        return horizontal(new int[]{0x99000000 | c, 0x33000000 | c, c});
    }

    /** The photo's own colour taken nearly to black: shade that belongs to the scene, not grey over it. */
    static int washFor(android.graphics.Bitmap photo) {
        android.graphics.Bitmap one = android.graphics.Bitmap.createScaledBitmap(
                android.graphics.Bitmap.createScaledBitmap(photo, 16, 9, true), 1, 1, true);
        return darken(one.getPixel(0, 0), 0.2f);
    }

    /** Deep enough that the dock and the card text hold up over snow, sky and surf. */
    static GradientDrawable bottomWash() {
        return bottomWash(0);
    }

    static GradientDrawable bottomWash(int dark) {
        int c = dark & 0xFFFFFF;
        return vertical(new int[]{c, 0x4D000000 | c, 0xB3000000 | c});
    }

    /**
     * The glass over a given wallpaper, as tvOS tints its own: the photo's average colour at a fifth
     * of its brightness, 42% strong. Grey glass on a warm sunset is what made the dock look pasted on.
     */
    static int glassFor(int average) {
        return withAlpha(darken(average, 0.2f), 0.42f);
    }

    /** Deeper floor behind a revealed Continue Watching row; drawn in, never at rest. */
    static GradientDrawable revealWash() {
        return vertical(new int[]{0x00000000, 0x99000000, 0xE6000000});
    }

    static GradientDrawable glassPill(int radiusDp, float density) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(radiusDp * density);
        fillGlass(g, GLASS);
        g.setStroke(Math.max(1, Math.round(density)), GLASS_EDGE);
        return g;
    }

    /**
     * A pane, not a fill: a lit upper edge, the tinted body and a shaded foot. A flat fill is what
     * makes the dock read as painted on the photo; a pane has a highlight where the light lands.
     * The tint keeps its own transparency, so a wallpaper that changes colour still moves every
     * surface with one animator - only the light on them changes shape.
     */
    static void fillGlass(GradientDrawable g, int tint) {
        int a = android.graphics.Color.alpha(tint);
        int top = withAlpha(lighten(tint, 0.20f), Math.min(1f, (a + 22) / 255f));
        // A shaded foot alone does nothing to a black tint, and black is the default glass. The
        // extra alpha makes the foot darker than the body on any wallpaper; on a coloured tint
        // the shade adds to it. An opaque pane is already at the alpha limit; the shade still
        // darkens its foot.
        int foot = Math.min(255, a + 20);
        g.setOrientation(GradientDrawable.Orientation.TOP_BOTTOM);
        g.setColors(new int[]{top, tint, withAlpha(shade(tint, 0.70f), foot / 255f)});
    }

    /** Toward white, keeping the alpha. */
    static int lighten(int c, float f) {
        return android.graphics.Color.argb(android.graphics.Color.alpha(c),
                mix(android.graphics.Color.red(c), 255, f),
                mix(android.graphics.Color.green(c), 255, f),
                mix(android.graphics.Color.blue(c), 255, f));
    }

    /** Toward black, keeping the alpha. */
    static int shade(int c, float f) {
        return android.graphics.Color.argb(android.graphics.Color.alpha(c),
                Math.round(android.graphics.Color.red(c) * f),
                Math.round(android.graphics.Color.green(c) * f),
                Math.round(android.graphics.Color.blue(c) * f));
    }

    private static int mix(int from, int to, float f) {
        return Math.round(from + (to - from) * f);
    }

    static GradientDrawable vertical(int[] colors) {
        return new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, colors);
    }

    static GradientDrawable horizontal(int[] colors) {
        return new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, colors);
    }

    static int withAlpha(int c, float a) {
        return android.graphics.Color.argb(Math.round(a * 255),
                android.graphics.Color.red(c), android.graphics.Color.green(c), android.graphics.Color.blue(c));
    }

    /** Toward black; {@code f} is how much of the colour survives. */
    static int darken(int c, float f) {
        int r = (int) (android.graphics.Color.red(c) * f);
        int g = (int) (android.graphics.Color.green(c) * f);
        int b = (int) (android.graphics.Color.blue(c) * f);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    /**
     * The car's mark: the shark emoji drawn into a bitmap the size of the other line marks, so it
     * sits in the same ImageView slot as the sun and the house. Untinted: the emoji keeps its colour.
     */
    static android.graphics.drawable.Drawable sharkMark(android.content.res.Resources res, int px) {
        android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(px, px, android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        p.setTextSize(px * 0.86f);
        p.setTextAlign(android.graphics.Paint.Align.CENTER);
        android.graphics.Paint.FontMetrics fm = p.getFontMetrics();
        new android.graphics.Canvas(b).drawText("\uD83E\uDD88", px / 2f, px / 2f - (fm.ascent + fm.descent) / 2f, p);
        return new android.graphics.drawable.BitmapDrawable(res, b);
    }
}
