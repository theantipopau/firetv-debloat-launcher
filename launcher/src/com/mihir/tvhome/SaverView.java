package com.mihir.tvhome;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

import java.io.InputStream;
import java.util.Date;
import java.util.Random;

/**
 * Screensaver content: a slow-drifting painting, the big clock, the weather and the house's energy.
 *
 * The home screen rotates the landscape photographs; the saver deliberately shows the other half
 * of the collection - the paintings - so resting the TV is a gallery rather than another photo.
 * It doubles as the house's dashboard: a heading, and the day's solar and load drawn on the right.
 * Late at night all of that goes, leaving the clock, the painting and any weather warning.
 * A quiet caption names the canvas for a few seconds after each change, then fades away.
 * The type and margins are the home screen's own ({@link Typo}, {@link HomeTheme}), scaled the same
 * way, so the saver reads as that screen dimmed rather than as a second app.
 */
public class SaverView extends FrameLayout {
    private static final String ART_DIR = "art";
    private static final float WALL_ALPHA = 0.82f;
    private static final int DAY_W = 312;   // dp: the graph, and what the block on the left must leave clear

    private final Handler h = new Handler(Looper.getMainLooper());
    private final Random rnd = new Random();
    private final TextView clock, meridian, date, weather, warning, energyToday, next, credit;
    private final TextView title, forecast, air, dayFigures;
    private final WeekRow week;
    private final TextView[][] status = new TextView[2][];   // the car, the vacuum: {name, words}
    private final ImageView[] statusMark = new ImageView[2];
    private final DayGraph graph;
    private final LinearLayout day;
    private final TextView batteryValue, solarValue, houseValue, carValue;
    private final ImageView batteryMark, solarMark, houseMark;
    private final LinearLayout block, clockRow, energyRow, batteryItem, solarItem, houseItem, carItem;
    private ImageView wall, wallBack;
    private final View wash;
    private final RainView rain;
    private String[] walls = new String[0];
    private String wallDir = ART_DIR;
    private int wallIndex = -1;
    /** The weather when it was last heard, so the next painting can suit it. */
    private String condition = "";
    private Runnable tick;
    private final Runnable creditFade;
    private boolean running;
    private Bitmap currentWall;
    private boolean late;
    /** The last snapshot that arrived, how old its file was, and when (elapsedRealtime). */
    private volatile String raw;
    private volatile long rawAge, rawAt;

    public SaverView(Context c) {
        super(c);
        setBackgroundColor(Color.BLACK);
        // Two layers, so one painting dissolves into the next instead of through black.
        wallBack = wallLayer(c);
        wall = wallLayer(c);
        addView(vignette(c), new LayoutParams(-1, -1));
        rain = new RainView(c);   // over the painting, under the words
        addView(rain, new LayoutParams(-1, -1));

        // The paintings are brighter than the photographs were. A soft floor under the type keeps
        // white legible on a wheatfield or a sunset without hiding the canvas above it.
        wash = new View(c);
        wash.setBackground(HomeTheme.bottomWash());
        addView(wash, new LayoutParams(-1, dp(360), Gravity.BOTTOM));

        block = new LinearLayout(c);
        block.setOrientation(LinearLayout.VERTICAL);
        clock = label(Typo.CLOCK, Typo.light(c), Color.WHITE);
        // A clock is never an ellipsis. The block used to wrap to its widest line, which on some
        // minute widths was narrower than "08:26" and truncated the minutes to "08:...".
        clock.setEllipsize(null);
        clock.setLetterSpacing(HomeTheme.CLOCK_TRACKING);
        Typo.numbers(clock);
        meridian = label(26, Typo.medium(c), HomeTheme.TEXT_70);
        meridian.setEllipsize(null);
        meridian.setVisibility(GONE);
        clockRow = new LinearLayout(c);
        clockRow.setOrientation(LinearLayout.HORIZONTAL);
        // Baseline alignment puts the small meridian on the clock's own baseline; a vertical
        // gravity here would win over that and bottom-align the two boxes instead.
        clockRow.setGravity(Gravity.START);
        clockRow.addView(clock);
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(-2, -2);
        mp.leftMargin = dp(10);
        clockRow.addView(meridian, mp);
        block.addView(clockRow, new LinearLayout.LayoutParams(-1, -2));

        date = label(Typo.BODY, Typo.regular(c), HomeTheme.TEXT_70);
        block.addView(date, top(HomeTheme.DATE_TOP));

        weather = label(Typo.CAPTION, Typo.regular(c), HomeTheme.TEXT_90);
        // The same mark the home screen's weather line carries, so the two lines read as one.
        lead(weather, R.drawable.ic_thermo);
        weather.setVisibility(GONE);   // an empty line must not leave its thermometer mark alone
        block.addView(weather, top(18));

        air = label(Typo.CAPTION, Typo.regular(c), HomeTheme.TEXT_90);
        lead(air, R.drawable.ic_ac);
        air.setVisibility(GONE);
        block.addView(air, top(10));

        forecast = label(Typo.CAPTION, Typo.regular(c), HomeTheme.TEXT_70);
        forecast.setVisibility(GONE);
        block.addView(forecast, top(8));

        // A Bureau warning, in the amber of Home's pill, under the weather it is about.
        warning = label(Typo.CAPTION, Typo.medium(c), HomeTheme.BAT_ORANGE);
        warning.setVisibility(GONE);
        block.addView(warning, top(8));

        // The house's three moving numbers, on one quiet line: battery, roof, load. No words: the
        // marks are the labels, and a row of three reads at a glance from across the room.
        energyRow = new LinearLayout(c);
        energyRow.setOrientation(LinearLayout.HORIZONTAL);
        energyRow.setGravity(Gravity.CENTER_VERTICAL);
        batteryValue = energyValue();
        batteryMark = mark(R.drawable.ic_battery, HomeTheme.TEXT_70);
        batteryItem = energyItem(batteryMark, batteryValue);
        solarValue = energyValue();
        solarMark = mark(R.drawable.ic_solar, 0xFFFFD60A);   // the sheet's sun yellow
        solarItem = energyItem(solarMark, solarValue);
        houseValue = energyValue();
        houseMark = mark(R.drawable.ic_house, HomeTheme.TEXT_70);
        houseItem = energyItem(houseMark, houseValue);
        energyRow.addView(batteryItem);
        energyRow.addView(solarItem);
        carValue = energyValue();
        carItem = energyItem(mark(R.drawable.ic_shark, HomeTheme.SHARK), carValue);
        energyRow.addView(houseItem);
        energyRow.addView(carItem);
        energyRow.setVisibility(GONE);
        block.addView(energyRow, top(10));

        // The day's solar and the battery's runway, quieter than the live row above it.
        energyToday = label(Typo.CAPTION, Typo.regular(c), HomeTheme.TEXT_70);
        energyToday.setVisibility(GONE);
        block.addView(energyToday, top(8));

        next = label(Typo.CAPTION, Typo.regular(c), HomeTheme.ACCENT);
        next.setVisibility(GONE);
        next.setSingleLine(false);   // one line for each kind of event, "All week" apart from "17:00"
        next.setMaxLines(3);
        next.setLineSpacing(dp(4), 1f);
        block.addView(next, top(12));

        // A gallery label, not a HUD: the title and painter fade in when the canvas changes and
        // leave before they can sit on the panel all evening.
        credit = label(15f, Typo.regular(c), HomeTheme.TEXT_90);
        credit.setGravity(Gravity.END);
        credit.setShadowLayer(dp(6), 0, dp(1), 0xCC000000);
        // A gallery label over a bright canvas: a soft dark capsule keeps it legible on a
        // wheatfield as well as on a night scene. It fades with the label, so it never sits there.
        GradientDrawable creditBg = new GradientDrawable();
        creditBg.setCornerRadius(dp(20));
        creditBg.setColor(0x66000000);
        credit.setBackground(creditBg);
        credit.setPadding(dp(12), dp(4), dp(12), dp(4));
        credit.setAlpha(0f);
        credit.setVisibility(GONE);
        creditFade = () -> credit.animate().alpha(0f).setDuration(1200).withLayer().start();

        // Full width between the home screen's own margins, not a wrap to the longest line: the
        // clock must keep its own measure however wide the next event happens to be. 60dp at the
        // home screen's 0.8 scale is the same 96px the photographs use.
        int safe = dp(HomeTheme.SAFE * HomeTheme.UI_SCALE);
        LayoutParams bp = new LayoutParams(-1, -2, Gravity.START | Gravity.BOTTOM);
        bp.setMargins(safe, 0, safe, dp(HomeTheme.DOCK_BOTTOM * HomeTheme.UI_SCALE));
        addView(block, bp);

        // The right-hand corner: the day as a graph, on the painting itself. No card, no box.
        day = new LinearLayout(c);
        day.setOrientation(LinearLayout.VERTICAL);
        LinearLayout key = new LinearLayout(c);
        TextView solarKey = label(15f, Typo.medium(c), DayGraph.SOLAR);
        solarKey.setText("Solar");
        key.addView(solarKey);
        TextView houseKey = label(15f, Typo.medium(c), DayGraph.HOUSE);
        houseKey.setText("House");
        LinearLayout.LayoutParams kp = new LinearLayout.LayoutParams(-2, -2);
        kp.leftMargin = dp(16);
        key.addView(houseKey, kp);
        week = new WeekRow(c, 14f, 16f, true);
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(-1, -2);
        wp.bottomMargin = dp(24);
        day.addView(week, wp);
        day.addView(key);
        graph = new DayGraph(c);
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(-1, dp(48));
        gp.topMargin = dp(8);
        day.addView(graph, gp);
        dayFigures = label(16f, Typo.regular(c), HomeTheme.TEXT_90);
        Typo.numbers(dayFigures);
        day.addView(dayFigures, top(12));
        // The car and the vacuum side by side, each a mark with two small lines.
        LinearLayout pair = new LinearLayout(c);
        for (int i = 0; i < 2; i++) pair.addView(statusItem(i), new LinearLayout.LayoutParams(0, -2, 1f));
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-1, -2);
        pp.topMargin = dp(18);
        day.addView(pair, pp);
        day.setVisibility(GONE);
        LayoutParams dyp = new LayoutParams(dp(DAY_W), -2, Gravity.END | Gravity.BOTTOM);
        dyp.setMargins(0, 0, safe, dp(HomeTheme.DOCK_BOTTOM * HomeTheme.UI_SCALE));
        addView(day, dyp);

        title = label(Typo.SECTION, Typo.medium(c), HomeTheme.TEXT_90);
        title.setText(R.string.saver_title);
        LayoutParams tp = new LayoutParams(-2, -2, Gravity.TOP | Gravity.START);
        tp.setMargins(safe, safe, safe, 0);
        addView(title, tp);

        LayoutParams cp = new LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
        cp.setMargins(safe, dp(HomeTheme.SAFE * HomeTheme.UI_SCALE), safe, 0);
        addView(credit, cp);

        try {
            String[] art = c.getAssets().list(ART_DIR);
            if (art != null && art.length > 0) {
                walls = art;
            } else {
                wallDir = "wallpapers";
                String[] photos = c.getAssets().list(wallDir);
                walls = photos == null ? new String[0] : photos;
            }
        } catch (java.io.IOException ignored) { }
    }

    private ImageView wallLayer(Context c) {
        ImageView v = new ImageView(c);
        v.setScaleType(ImageView.ScaleType.CENTER_CROP);
        v.setAlpha(0f);
        addView(v, new LayoutParams(-1, -1));
        return v;
    }

    private boolean lateNow() {
        return MainActivity.saverDims(getContext())
                && TimeOfDay.lateNight(java.time.LocalTime.now().getHour());
    }

    /** The painting's brightness: half as much late at night, when the room is dark. */
    private float wallAlpha() {
        return late ? WALL_ALPHA * 0.5f : WALL_ALPHA;
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    /**
     * A vignette, drawn once and stretched: a square radial gradient becomes an ellipse on a 16:9
     * screen, which is how a projected image falls off at its edges. The paintings are brighter
     * than the photographs were, and the corners are where the credit and the frame fight.
     */
    private View vignette(Context c) {
        int n = 384;
        Bitmap bm = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
        Paint p = new Paint();
        p.setShader(new RadialGradient(n / 2f, n / 2f, n * 0.62f,
                new int[]{0x00000000, 0x00000000, 0x66000000},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        new Canvas(bm).drawRect(0, 0, n, n, p);
        ImageView v = new ImageView(c);
        v.setScaleType(ImageView.ScaleType.FIT_XY);
        v.setImageBitmap(bm);
        return v;
    }

    private TextView label(float sp, Typeface face, int color) {
        TextView t = new TextView(getContext());
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTypeface(face);
        t.setTextColor(color);
        t.setShadowLayer(14, 0, 2, 0xCC000000);
        t.setIncludeFontPadding(false);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }

    private TextView energyValue() {
        TextView t = label(Typo.CAPTION, Typo.regular(getContext()), HomeTheme.TEXT_90);
        t.setEllipsize(null);
        Typo.numbers(t);
        return t;
    }

    /** A small mark before the words, in the line's own quiet white. */
    private void lead(TextView t, int res) {
        Drawable d = getContext().getDrawable(res).mutate();
        int px = dp(18);
        d.setBounds(0, 0, px, px);
        t.setCompoundDrawables(d, null, null, null);
        t.setCompoundDrawablePadding(px / 2);
        t.setCompoundDrawableTintList(ColorStateList.valueOf(HomeTheme.TEXT_70));
    }

    private ImageView mark(int res, int tint) {
        ImageView v = new ImageView(getContext());
        v.setImageResource(res);
        v.setImageTintList(ColorStateList.valueOf(tint));
        return v;
    }

    private LinearLayout energyItem(ImageView icon, TextView value) {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(icon, new LinearLayout.LayoutParams(dp(18), dp(18)));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.leftMargin = dp(8);
        row.addView(value, p);
        row.setVisibility(GONE);
        return row;
    }

    private View statusItem(int i) {
        LinearLayout row = new LinearLayout(getContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        statusMark[i] = mark(i == 0 ? R.drawable.ic_shark : R.drawable.ic_vacuum,
                i == 0 ? HomeTheme.SHARK : HomeTheme.TEXT_70);
        row.addView(statusMark[i], new LinearLayout.LayoutParams(dp(22), dp(22)));
        LinearLayout words = new LinearLayout(getContext());
        words.setOrientation(LinearLayout.VERTICAL);
        status[i] = new TextView[] {label(16f, Typo.regular(getContext()), HomeTheme.TEXT_90),
                label(14f, Typo.regular(getContext()), HomeTheme.TEXT_70)};
        words.addView(status[i][0], top(0));   // as wide as its own words, not as the line below
        words.addView(status[i][1], top(4));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.leftMargin = dp(10);
        row.addView(words, p);
        return row;
    }

    /** {@code name} empty hides the item. */
    private void status(int i, String name, String words) {
        ((View) statusMark[i].getParent()).setVisibility(name.isEmpty() ? GONE : VISIBLE);
        say(status[i][0], name);
        say(status[i][1], words);
        status[i][1].setVisibility(words.isEmpty() ? GONE : VISIBLE);
    }

    /** New words dissolve in place of the old ones; the first words, and unchanged ones, just stand. */
    private static void say(TextView t, String words) {
        String was = t.getTag() == null ? "" : (String) t.getTag();
        if (words.equals(was)) return;
        t.setTag(words);
        if (was.isEmpty() || words.isEmpty() || !t.isShown()) {
            t.animate().cancel();
            t.setAlpha(1f);
            t.setText(words);
            return;
        }
        t.animate().alpha(0f).setDuration(220).withEndAction(() -> {
            t.setText((String) t.getTag());
            t.animate().alpha(1f).setDuration(420).withEndAction(null).start();
        }).start();
    }

    private LinearLayout.LayoutParams top(int value) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.topMargin = dp(value);
        return p;
    }

    public void start() {
        if (running) return;
        running = true;
        late = lateNow();
        // The words arrive after the painting: the heading, then the clock and its lines rising a little.
        title.setAlpha(0f);
        title.animate().alpha(1f).setStartDelay(300).setDuration(900).start();
        block.setAlpha(0f);
        block.setTranslationY(dp(10));
        block.animate().alpha(late ? 0.7f : 1f).translationY(0).setStartDelay(500).setDuration(1100)
                .setInterpolator(HomeTheme.settle()).start();
        loadWall();
        fetchInfo();
        tick = new Runnable() {
            int n;
            @Override public void run() {
                if (!running) return;
                update();
                n++;
                if (n > 1 && n % 30 == 0) shift();
                if (n % 600 == 0) loadWall();
                if (n % 60 == 0) fetchInfo();
                h.postDelayed(this, 1000);
            }
        };
        h.post(tick);
    }

    public void stop() {
        running = false;
        rain.setRain(false, 0);
        h.removeCallbacksAndMessages(null);
    }

    private void update() {
        Date now = new Date();
        long sec = now.getTime() / 1000L;
        java.time.ZoneId zone = java.time.ZoneId.systemDefault();
        boolean is24 = android.text.format.DateFormat.is24HourFormat(getContext());
        String digits = Times.clockDigits(sec, is24, zone);
        if (digits.equals(clock.getTag())) return;   // once a minute, not sixty layouts
        say(clock, digits);
        boolean night = lateNow();
        if (night != late) {
            late = night;
            wall.animate().alpha(wallAlpha()).setDuration(8000).start();
            block.animate().alpha(late ? 0.7f : 1f).setStartDelay(0).setDuration(8000).start();
            fetchInfo();   // the dashboard leaves late at night and is back in the morning
        }
        // The home screen leaves the meridian off deliberately. The saver is the one screen that
        // can be read many hours later, so 9:00 there should not be a guess between morning and night.
        String mer = Times.meridian(sec, is24, zone);
        meridian.setText(mer);
        meridian.setVisibility(mer.isEmpty() ? GONE : VISIBLE);
        date.setText(Times.dateLine(sec, zone));
    }

    /**
     * A small drift around the corner rather than a new random spot: the block stays composed the
     * way the home screen is, and the pixels still move enough that nothing sits fixed all night.
     */
    private void shift() {
        int span = dp(48);
        float x = rnd.nextInt(span) - span / 2f, y = rnd.nextInt(span) - span / 2f;
        for (View v : new View[]{block, day, title}) {   // together, so they never drift into each other
            v.animate().translationX(x).translationY(y).setStartDelay(0).setDuration(4000).start();
        }
    }

    /**
     * The slow zoom, one step a second for as long as the painting is up: about a fifth of a pixel
     * a step, as on Home. The saver runs all night, so frames are watts, and a picture that stops
     * after two minutes is a still one for the other eight.
     */
    private void drift() {
        final long from = android.os.SystemClock.elapsedRealtime();
        final Bitmap mine = currentWall;
        final ImageView v = wall;
        // Towards a different part of the canvas each time, so no two showings move alike.
        v.setPivotX(getWidth() * (0.2f + 0.6f * rnd.nextFloat()));
        v.setPivotY(getHeight() * (0.2f + 0.6f * rnd.nextFloat()));
        h.post(new Runnable() {
            @Override public void run() {
                if (!running || mine != currentWall) return;
                float t = Math.min(1f, (android.os.SystemClock.elapsedRealtime() - from) / 600_000f);
                v.setScaleX(1f + 0.12f * t);
                v.setScaleY(1f + 0.12f * t);
                if (t < 1f) h.postDelayed(this, 1000);
            }
        });
    }

    private void loadWall() {
        if (walls.length == 0) return;
        // Another painting, never the one already on screen: with two dozen canvases, a random
        // repeat would be noticed long before the ten minutes are up.
        int index = rnd.nextInt(walls.length);
        // Half the time one that suits the moment: a nocturne at night, Turner's rain in the rain.
        String[] mood = TimeOfDay.paintings(java.time.LocalTime.now().getHour(), condition);
        if (mood.length > 0 && rnd.nextBoolean()) {
            int m = java.util.Arrays.asList(walls).indexOf(mood[rnd.nextInt(mood.length)]);
            if (m >= 0) index = m;
        }
        if (walls.length > 1 && index == wallIndex) index = (index + 1) % walls.length;
        wallIndex = index;
        final String name = wallDir + "/" + walls[index];
        final String creditText = artCredit(walls[index]);
        new Thread(() -> {
            try (InputStream is = getContext().getAssets().open(name)) {
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inPreferredConfig = Bitmap.Config.ARGB_8888;
                final Bitmap bm = BitmapFactory.decodeStream(is, null, o);
                if (bm == null) return;
                final int dark = HomeTheme.washFor(bm);
                h.post(() -> {
                    if (!running) {
                        bm.recycle();
                        return;
                    }
                    currentWall = bm;
                    wash.setBackground(HomeTheme.bottomWash(dark));
                    final ImageView old = wall;
                    wall = wallBack;
                    wallBack = old;
                    wall.animate().cancel();
                    old.animate().cancel();
                    wall.setImageBitmap(bm);
                    wall.setAlpha(0f);
                    wall.animate().alpha(wallAlpha()).setDuration(4000).withEndAction(null).start();
                    old.animate().alpha(0f).setDuration(4000)
                            .withEndAction(() -> old.setImageDrawable(null)).start();
                    drift();
                    // Not while the corner is still fading in: it draws its own graph as it arrives.
                    if (day.getVisibility() == VISIBLE && day.getAlpha() == 1f) graph.reveal();
                    h.removeCallbacks(creditFade);
                    credit.animate().cancel();
                    if (creditText.isEmpty()) {
                        credit.setVisibility(GONE);
                    } else {
                        credit.setText(creditText);
                        credit.setVisibility(VISIBLE);
                        credit.setAlpha(0f);
                        credit.setTranslationY(dp(4));
                        credit.animate().alpha(1f).translationY(0).setDuration(700).setStartDelay(300)
                                .withLayer().start();
                        h.postDelayed(creditFade, 12_000);
                    }
                });
            } catch (Exception ignored) { }
        }).start();
    }

    /**
     * A long event shrinks rather than being cut: 18sp down to 14sp, then the ellipsis is the last
     * resort. The line starts at the safe margin, so the screen less two margins is what it has.
     */
    private void fitNext(String text) {
        int avail = getResources().getDisplayMetrics().widthPixels
                - 2 * dp(HomeTheme.SAFE * HomeTheme.UI_SCALE)
                - (day.getVisibility() == VISIBLE ? dp(DAY_W + 24) : 0);
        next.setTextSize(TypedValue.COMPLEX_UNIT_SP, Typo.CAPTION);
        float width = 0;
        for (String line : text.split("\n")) width = Math.max(width, next.getPaint().measureText(line));
        if (avail > 0 && width > avail) {
            float sp = Math.max(14f, (float) Math.floor(Typo.CAPTION * avail / width));
            next.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        }
    }

    /**
     * The same snapshot the home screen reads: weather, inside, battery, solar, house load, the
     * day's generation and the battery's runway. Every value is optional and hides its own marks.
     */
    private void fetchInfo() {
        new Thread(() -> {
            final long[] age = new long[1];
            String got = Net.text(getContext().getString(R.string.ha_json_url),
                    2500, 3500, Net.MAX_JSON_BYTES, age);
            long at = android.os.SystemClock.elapsedRealtime();
            if (got != null) {
                raw = got;
                rawAge = age[0];
                rawAt = at;
            }
            if (raw == null) return;
            final String dayUrl = getContext().getString(R.string.day_json_url);
            final String dayBody = dayUrl.isEmpty() ? null : Net.text(dayUrl, 2500, 3500, Net.MAX_JSON_BYTES);
            try {
                // Not answering: the same figures, that much older, so they dim in time.
                final JSONObject j = Snapshot.aged(raw, rawAge + (at - rawAt) / 1000);
                final JSONObject ages = j.optJSONObject("ages");
                final String line = weatherLine(j);
                final String today = Snapshot.events(j, android.text.format.DateFormat.is24HourFormat(getContext()));
                final String nextEvent = today.isEmpty()
                        ? Times.cleanCalendar(clean(j.optString("next", ""))) : today;
                final String cond = j.optString("condition", "");
                final String days = Snapshot.week(j);
                final String alert = clean(j.optString("alert", ""));
                final boolean fx = getContext().getSharedPreferences("launcher", Context.MODE_PRIVATE)
                        .getBoolean("weather_fx", true);

                h.post(() -> {
                    if (!running) return;
                    condition = cond;
                    weather.setText(line);
                    warning.setText(alert);
                    warning.setVisibility(alert.isEmpty() ? GONE : VISIBLE);
                    boolean wet = fx && TimeOfDay.raining(cond);
                    rain.setRain(wet, TimeOfDay.drops(cond));
                    rain.setStorm(wet && TimeOfDay.stormy(cond));
                    applyDay(dayBody, j);
                    title.setVisibility(late ? GONE : VISIBLE);
                    if (late) {   // a dark room wants a clock, not a dashboard; the warning above stays
                        for (View v : new View[]{weather, air, forecast, energyRow, energyToday, next}) v.setVisibility(GONE);
                        return;
                    }
                    weather.setVisibility(line.isEmpty() ? GONE : VISIBLE);
                    String ac = Cards.acLine(clean(j.optString("ac", "")), j.optString("ac_to", ""));
                    say(air, ac);
                    air.setVisibility(ac.isEmpty() ? GONE : VISIBLE);
                    forecast.setText(days);
                    // The columns on the right say it better; the line is for a saver without them.
                    forecast.setVisibility(days.isEmpty() || day.getVisibility() == VISIBLE ? GONE : VISIBLE);
                    weather.setAlpha(Times.staleWeather(age(ages, "temp")) ? HomeTheme.STALE : 1f);
                    applyEnergy(j, ages);
                    say(next, nextEvent);
                    next.setVisibility(nextEvent.isEmpty() ? GONE : VISIBLE);
                    if (!nextEvent.isEmpty()) fitNext(nextEvent);
                });
            } catch (Exception ignored) { }
        }).start();
    }

    /** Today's graph and its two lines. Yesterday's file, or none, hides the corner. */
    private void applyDay(String body, JSONObject j) {
        boolean show = !late && graph.show(body);
        boolean arriving = show && day.getVisibility() != VISIBLE;
        day.setVisibility(show ? VISIBLE : GONE);
        if (arriving) {
            day.setAlpha(0f);
            day.animate().alpha(1f).setStartDelay(900).setDuration(900).start();
            h.postDelayed(graph::reveal, 1100);
            graph.hold();
        }
        LayoutParams p = (LayoutParams) block.getLayoutParams();
        int right = dp(HomeTheme.SAFE * HomeTheme.UI_SCALE) + (show ? dp(DAY_W + 24) : 0);
        if (p.rightMargin != right) {
            p.rightMargin = right;
            block.setLayoutParams(p);
        }
        if (!show) return;
        week.show(j.optJSONArray("forecast"));
        String figures = Cards.dayLine(j.optString("energy_today", ""), j.optString("self_powered", ""));
        say(dayFigures, figures);
        dayFigures.setVisibility(figures.isEmpty() ? GONE : VISIBLE);
        String car = clean(j.optString("car", ""));
        boolean charging = "1".equals(j.optString("car_charging", ""));
        String label = Cards.carPercent(car);   // no bolt: the words under it say it is charging
        status(0, label.isEmpty() ? "" : "Shark " + label,
                Cards.carStatus(charging, j.optString("car_left", ""), j.optString("car_range", "")));
        String vacuum = Cards.vacuumStatus(j.optString("vacuum", ""));
        status(1, vacuum.isEmpty() ? "" : "Vacuum", vacuum);
    }

    private String weatherLine(JSONObject j) {
        String t = clean(j.optString("temp", ""));
        String cond = clean(j.optString("condition", ""));
        if (!cond.isEmpty()) cond = Character.toUpperCase(cond.charAt(0)) + cond.substring(1);
        String inside = clean(j.optString("inside", ""));
        StringBuilder w = new StringBuilder();
        if (!t.isEmpty()) w.append(t).append("\u00B0");
        if (!cond.isEmpty()) {
            if (w.length() > 0) w.append(' ');   // "22\u00B0 Rainy", as Home says it
            w.append(cond);
        }
        if (!inside.isEmpty()) {
            if (w.length() > 0) w.append("  \u00B7  ");
            w.append(Times.deg(inside)).append("\u00B0 inside");
        }
        return w.toString();
    }

    private void applyEnergy(JSONObject j, JSONObject ages) {
        String battery = clean(j.optString("battery", ""));
        boolean hasBattery = !battery.isEmpty();
        batteryItem.setVisibility(hasBattery ? VISIBLE : GONE);
        if (hasBattery) {
            double soc = number(battery, 0);
            // Optional signed watts; until HA sends it the mark stays neutral rather than guessing
            // a direction from the solar figure.
            double watts = number(j.optString("bat_power", "0"), 0);
            boolean posCharge = getContext().getSharedPreferences("launcher", Context.MODE_PRIVATE)
                    .getBoolean("bat_positive_charging", Batteries.DEFAULT_POSITIVE_IS_CHARGING);
            int state = Batteries.state(soc, watts, posCharge);
            boolean stale = Times.stale(age(ages, "battery"));
            say(batteryValue, Math.round(soc) + "%");
            batteryMark.setImageResource(state == Batteries.CHARGING && !stale
                    ? R.drawable.ic_battery_charging : R.drawable.ic_battery_level);
            batteryMark.setImageLevel(Batteries.level(soc));
            batteryMark.setImageTintList(ColorStateList.valueOf(
                    stale ? Batteries.GREY : Batteries.color(state)));
            batteryItem.setAlpha(stale ? HomeTheme.STALE : 1f);
        }

        String solar = clean(j.optString("solar", ""));
        boolean producing = !solar.isEmpty() && number(solar, 0) > 0.05;
        solarItem.setVisibility(producing ? VISIBLE : GONE);
        if (producing) {
            say(solarValue, Times.kw(solar) + " kW");
            solarItem.setAlpha(Times.stale(age(ages, "solar")) ? HomeTheme.STALE : 1f);
        }

        String house = clean(j.optString("house", ""));
        boolean hasHouse = !house.isEmpty();
        houseItem.setVisibility(hasHouse ? VISIBLE : GONE);
        if (hasHouse) {
            say(houseValue, Times.kw(house) + " kW");
            houseItem.setAlpha(Times.stale(age(ages, "house")) ? HomeTheme.STALE : 1f);
            // Amber while the house is pulling from the grid, as on Home.
            boolean grid = Cards.onGrid(j.optString("grid", "")) && !Times.stale(age(ages, "grid"));
            houseMark.setImageTintList(ColorStateList.valueOf(grid ? HomeTheme.BAT_ORANGE : HomeTheme.TEXT_70));
        }

        String car = clean(j.optString("car", ""));
        String carPct = Cards.carPercent(car);
        // With the right-hand corner up, the car has its own place there.
        carItem.setVisibility(carPct.isEmpty() || day.getVisibility() == VISIBLE ? GONE : VISIBLE);
        if (!carPct.isEmpty()) {
            boolean charging = "1".equals(j.optString("car_charging", ""));
            carValue.setText(Cards.carLabel(car, charging));
            carValue.setTextColor(Cards.carColor(car, charging));
            carItem.setAlpha(age(ages, "car") > 86400 ? HomeTheme.STALE : 1f);
        }

        boolean any = hasBattery || producing || hasHouse || !carPct.isEmpty();
        energyRow.setVisibility(any ? VISIBLE : GONE);
        spaceEnergyRow();

        String today = clean(j.optString("energy_today", ""));
        String left = clean(j.optString("battery_left", ""));
        // The graph's own line says what the day made; here it would be the same figure twice.
        boolean told = today.isEmpty() || day.getVisibility() == VISIBLE;
        String detail = Cards.solarLine(told ? "" : Times.kw(today), left);
        energyToday.setText(detail);
        energyToday.setVisibility(detail.isEmpty() ? GONE : VISIBLE);
    }

    /** Gives the first visible energy item no gap and every later one the same quiet gutter. */
    private void spaceEnergyRow() {
        int gap = dp(24);
        boolean first = true;
        for (int i = 0; i < energyRow.getChildCount(); i++) {
            View v = energyRow.getChildAt(i);
            LinearLayout.LayoutParams p = (LinearLayout.LayoutParams) v.getLayoutParams();
            boolean visible = v.getVisibility() == VISIBLE;
            p.leftMargin = visible && !first ? gap : 0;
            v.setLayoutParams(p);
            if (visible) first = false;
        }
    }

    /** The canvases are fixed, so their labels are too; a new file without a case has no caption. */
    private static String artCredit(String file) {
        if (file == null) return "";
        switch (file) {
            case "14.jpg": return "Wheatfield with Crows \u00B7 Van Gogh";
            case "16.jpg": return "Nocturne in Blue and Silver \u00B7 Whistler";
            case "18.jpg": return "The Fighting Temeraire \u00B7 Turner";
            case "20.jpg": return "The Hay Wain \u00B7 Constable";
            case "25.jpg": return "Starry Night over the Rh\u00F4ne \u00B7 Van Gogh";
            case "26.jpg": return "Impression, Sunrise \u00B7 Monet";
            case "27.jpg": return "The Great Wave off Kanagawa \u00B7 Hokusai";
            case "28.jpg": return "Rain, Steam and Speed \u00B7 Turner";
            case "29.jpg": return "The Oxbow \u00B7 Thomas Cole";
            case "30.jpg": return "Among the Sierra Nevada \u00B7 Bierstadt";
            case "31.jpg": return "Moonrise by the Sea \u00B7 Friedrich";
            case "32.jpg": return "Water Lily Pond \u00B7 Monet";
            case "40.jpg": return "Stacks of Wheat \u00B7 Monet";
            case "41.jpg": return "Poppy Field \u00B7 Monet";
            case "42.jpg": return "La Grande Jatte \u00B7 Seurat";
            case "43.jpg": return "Louveciennes in Snow \u00B7 Pissarro";
            case "44.jpg": return "The Crystal Palace \u00B7 Pissarro";
            case "45.jpg": return "The Seine at Port-Marly \u00B7 Sisley";
            case "46.jpg": return "The Herring Net \u00B7 Homer";
            case "47.jpg": return "Mishima: Morning Mist \u00B7 Hiroshige";
            case "48.jpg": return "Landscape with Cottages \u00B7 Constable";
            case "49.jpg": return "The Home of the Heron \u00B7 Inness";
            case "50.jpg": return "Snow at Benzaiten Shrine \u00B7 Hiroshige";
            case "51.jpg": return "Cotopaxi \u00B7 Church";
            case "52.jpg": return "Golden Summer, Eaglemont \u00B7 Streeton";
            case "53.jpg": return "Early Summer, Gorse in Bloom \u00B7 Streeton";
            case "54.jpg": return "Still Glides the Stream \u00B7 Streeton";
            case "56.jpg": return "Violet and Gold \u00B7 McCubbin";
            case "57.jpg": return "The Camp, Sirius Cove \u00B7 Roberts";
            case "58.jpg": return "Pink Terraces \u00B7 Blomfield";
            case "59.jpg": return "The Flood in the Darling \u00B7 Piguenit";
            case "60.jpg": return "The Storm \u00B7 Withers";
            case "62.jpg": return "Evening Shadows \u00B7 Johnstone";
            default: return "";
        }
    }

    private static String clean(String s) {
        if (s == null) return "";
        String v = s.trim();
        if (v.startsWith("unknown") || v.startsWith("unavailable")) return "";
        return v;
    }

    private static long age(JSONObject ages, String key) {
        return ages == null ? 0 : ages.optLong(key, 0);
    }

    private static double number(String raw, double fallback) {
        try {
            return Double.parseDouble(raw.trim());
        } catch (RuntimeException e) {
            return fallback;
        }
    }
}
