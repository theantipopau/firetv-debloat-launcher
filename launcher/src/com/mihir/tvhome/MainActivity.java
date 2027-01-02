package com.mihir.tvhome;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ArgbEvaluator;
import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.media.tv.TvContract;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import android.net.wifi.WifiManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.ViewTreeObserver;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.TextView;

import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The minimalist home screen: the clock and a few plain lines top-left, two words top-right, one
 * Now Showing card, and a single glass pill of app icons at the bottom. Down from the pill reveals
 * Continue Watching; every other app lives in the grid below the fold.
 * Plain framework views only (no AndroidX), no bundled brand art.
 */
public class MainActivity extends Activity {

    // Dock, hidden apps, Live TV and grid width come from res/values/config.xml.
    private String[] dockApps;
    private final Set<String> hidden = new HashSet<>();
    private String liveTvPkg, inputPickerPkg;
    /** Packages that declare only LAUNCHER - the Appstore and the like; see config.xml. */
    private String[] launcherOnlyApps;
    private int cols;

    static final class App {
        String pkg, label;
        ComponentName component;
        /** Banner when the app ships one; the square icon lives in {@code icon} for the dock. */
        Drawable art, icon;
        boolean isBanner;
        int color;
        /** PackageManager's lastUpdateTime: the cache drops the art when the app itself changes. */
        long updated;
    }

    private final Map<String, Integer> colorCache = new HashMap<>();
    /** Tiles by package, so a rebuild reuses the decoded banners instead of loading them again. */
    private final Map<String, App> appCache = new HashMap<>();
    private final List<View> dockCards = new ArrayList<>();
    private final List<View> gridCards = new ArrayList<>();

    private HomeScrollView scroll;
    private LinearLayout content, dockPillRow;
    /** The one screen of home: clock block, Now Showing, the dock pill and the hidden row. */
    private FrameLayout page;
    private LinearLayout grid;
    private View leftWash, bottomWash, cwWash, gridShade;
    private ImageView wallBack, wallFront;
    /** The depth clock's land, and the photo layer it was cut from; see {@link #syncDepth}. */
    private ImageView depth, depthPhoto;
    /** The focused card's own picture over the wallpaper, and the address it came from. */
    private ImageView backdrop;
    private String backdropUrl = "";
    private final Runnable loadBackdrop = this::loadBackdrop;
    private DockLight dockLight;
    /** The photo pixels make-depth.py's masks cover: its REGION's top-left corner. */
    static final int DEPTH_X = 80, DEPTH_Y = 60;
    private final Matrix depthM = new Matrix(), depthLast = new Matrix();
    private final int[] depthAt = new int[2], depthRoot = new int[2];
    private final android.graphics.Rect depthClip = new android.graphics.Rect();
    private int depthTint;
    /** The sun-following wash and the rain over the wallpaper; see {@link TimeOfDay}. */
    private View todVeil;
    private RainView rain;
    private ValueAnimator todAnim;
    private int todColor;
    private boolean fxOn = true;
    private long fxRise, fxSet;
    private String fxCond = "", fxPreview = "";
    private String[] wallpapers = new String[0];
    private int wallIndex = -1;
    private long wallChangedAt;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable rotateWallpaper = this::nextWallpaper;
    static final long WALLPAPER_INTERVAL_MS = 10 * 60 * 1000;
    private TextView clock, greet, dateLine, appsLabel, statusWeather, statusBattery, statusSolar, statusAc,
            statusBins, statusHint;
    private LinearLayout statusBlock, statusLineBox;
    private View statusWeatherRow, statusBatteryRow, statusAcRow, statusBinsRow;
    private LinearLayout statusSolarGroup, statusHouseGroup, statusCarGroup;
    private TextView statusHouse, statusCar;
    private ImageView statusBatteryIcon;
    private View topActions;
    private View actionApps, actionSettings;
    /** Wi-Fi or Ethernet, back where it always was: icon at rest, the network's name on focus. */
    private TextView netChip, aerialChip;
    /** The extra stop past the last app in the dock: All apps, without a trip to the top. */
    private View dockAppsSlot;
    private TextView statusRain;
    private View statusRainRow;
    /** The small house after the battery percentage while the battery is powering it. */
    private ImageView statusBatteryFlow;
    /** The glass colour, tinted by the wallpaper: the dock, the cards and the round buttons share it. */
    private int glassColor = HomeTheme.GLASS;
    private final List<GradientDrawable> glasses = new ArrayList<>();
    private final List<TextView> chips = new ArrayList<>();
    /** The dock as drawn, so the cover can paint the same icons without a package lookup. */
    static volatile List<App> dockSnapshot;
    private String netLabel = "Wi-Fi";
    /** Optional `eth_mbps` from the HA snapshot: only used when the TV cannot read its own rate. */
    private String haEthMbps = "";
    private String cwSig = "";
    private ValueAnimator scrollGlide;
    private boolean haShown;
    /** The photo on screen right now, so the cover borrows it instead of decoding (and showing) an older one. */
    static volatile Bitmap currentWall;
    /** The depth clock's land cut from currentWall, or null: the Home-key cover draws it too. */
    static volatile Bitmap currentLand;
    /** The lines under the clock as last drawn, for the Home-key cover; null until the first stop. */
    static volatile Bitmap linesShot;
    /** True while this window is in front: the Home key then needs no cover to hide Amazon's home. */
    static volatile boolean visible;
    private int lastFocusedId = View.NO_ID;
    /** Package of the app under the cursor, if one is: a rebuild puts the cursor back on it. */
    private String focusPkg;
    /** True while the apps grid's floor is on; the shade follows the cursor, not the scroll. */
    private boolean shaded;
    /** The viewer has pressed a direction/OK: from then on the cursor is theirs, never moved for them. */
    private boolean userNavigated;
    private boolean firstShow = true;
    private int packageSeq;
    private PopupWindow inputsPopup;

    // ---- Home Assistant snapshot panel (JSON written by an HA automation, polled over the LAN)
    static volatile long suppressRedirectUntil;
    /** On screen at least once since this process started: after a boot there is nothing left to take back. */
    static volatile boolean shown;
    private LinearLayout haPanel;
    /** The snapshot on screen; the settings sheet re-applies it when a preference changes. */
    private JSONObject lastHa;
    private Frost haFrost;
    private TextView haBig, haSub, haWeather, haSun, haRain, haNext, haPeople;
    private View haWeatherRow, haSunRow, haRainRow, haNextRow, haPeopleRow;
    /** One wide energy card with a day's sparkline; the old solar/battery/home tiles live here. */
    private LinearLayout haEnergyCard;
    private TextView haEnergyLabel, haEnergyValue, haEnergySub;
    private Spark haSpark;
    private DayGraph haDay;       // the day's file when there is one; the sparkline is the fallback
    private WeekRow haWeek;
    private volatile String dayRaw = "";
    private volatile long dayAt;
    /** The action strip: up to four pressable commands, written into the snapshot by HA. */
    private LinearLayout haActions;
    private String haActionsSig = "";
    private long lastActionAt;
    /** One row of three bigger tiles: inside, air con, bins. */
    private static final String[] HA_KEYS = {"inside", "ac", "bins"};
    private static final String[] HA_LABELS = {"Inside", "Air con", "Bins"};
    private static final int[] HA_ICONS = {R.drawable.ic_thermo, R.drawable.ic_ac, R.drawable.ic_bins};
    private final View[] haTileBox = new View[3];
    private final TextView[] haTileValue = new TextView[3];
    private final TextView[] haTileLabel = new TextView[3];
    private final ImageView[] haTileIcon = new ImageView[3];
    private View haTileRow;
    /** The alert pill in the greeting row. */
    private TextView alertChip;
    private static final long HA_FAST_MS = 3000, HA_SLOW_MS = 15000;
    private static final String HA_HIST = "solar_history";

    /** One quick action from the snapshot, or the built-in PS5 webhook. */
    static final class FeedAction {
        String id, label, sub, url;
        int icon;
        boolean active;
    }
    /** The one accent colour on the home screen, and it only ever means "look at this". */
    private static final int HA_ALERT = 0xFFFFC857;
    private static final int HA_LABEL = 0x99FFFFFF;
    private FrameLayout settingsPage;
    private final Runnable idle = () -> {
        if (hasWindowFocus() && inputsPopup == null) startActivity(new Intent(this, ClockSaverActivity.class));
    };
    private void kickIdle() {
        handler.removeCallbacks(idle);
        handler.postDelayed(idle, saverMinutes() * 60_000L);
    }
    /** Focus ticks, from Settings; read once per resume. */
    private boolean soundsOn = true;
    /** Decorative motion (lean, sheen, parallax, launch zoom) from Settings; read once per resume. */
    private boolean motionFull = true;
    private FrameLayout launchVeil;
    private String familyName, deviceName;
    /** When the Plex keep/new feeds last ran; their clock is five minutes, not the panel's. */
    private static final long FEED_MS = 5 * 60 * 1000L;
    /** Due at once. From 0 it was due five minutes after boot, so a restart showed no cards. */
    private long lastFeedAt = -FEED_MS;
    /** One HA fetch at a time: a slow response must never land on a newer snapshot. */
    private boolean haInFlight;
    private long haRequestSeq, haAppliedSeq;
    /** The last snapshot that arrived, how old its file was, and when (elapsedRealtime). */
    private volatile String haRaw;
    private volatile long haRawAge, haRawAt;
    private final Runnable haPoll = new Runnable() {
        @Override public void run() {
            fetchHa();
            long now = SystemClock.elapsedRealtime();
            if (now - lastFeedAt >= FEED_MS) {
                lastFeedAt = now;
                fetchNow();
                fetchKeep();
            }
            // The sheet is a live control surface: while it is open, a change made on a phone
            // should show up before the viewer looks back up, not fifteen seconds later.
            handler.postDelayed(this, haOpen ? HA_FAST_MS : HA_SLOW_MS);
        }
    };

    private final BroadcastReceiver tick = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { updateClock(); updateWifi(); }
    };
    /** One rebuild for a burst of package events, not one per event. */
    private final Runnable reloadApps = this::buildApps;
    private final BroadcastReceiver packages = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            handler.removeCallbacks(reloadApps);
            handler.postDelayed(reloadApps, 600);
        }
    };

    // ---------------------------------------------------------------- lifecycle

    @Override
    protected void attachBaseContext(Context base) {
        // One scale for the whole screen (see HomeTheme.UI_SCALE): every dp and sp follows it.
        android.content.res.Configuration c =
                new android.content.res.Configuration(base.getResources().getConfiguration());
        c.densityDpi = Math.round(c.densityDpi * HomeTheme.UI_SCALE);
        super.attachBaseContext(base.createConfigurationContext(c));
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        dockApps = getResources().getStringArray(R.array.dock_apps);
        hidden.addAll(Arrays.asList(getResources().getStringArray(R.array.hidden_apps)));
        hidden.add(getPackageName());
        liveTvPkg = getString(R.string.live_tv_package);
        inputPickerPkg = getString(R.string.input_picker_package);
        launcherOnlyApps = getResources().getStringArray(R.array.launcher_only_apps);
        cols = getResources().getInteger(R.integer.columns);
        familyName = getString(R.string.family_name);
        deviceName = getString(R.string.device_name);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        setContentView(buildUi());
        // The root is already black; a window background under it is one more full-screen fill a frame.
        getWindow().setBackgroundDrawable(null);
        seedWallFromCover();
        buildApps();
        // The Home-key cover has done its job the moment this window paints; wait for the frame
        // rather than onResume, which can run before the cover window is even added.
        final View rootView = getWindow().getDecorView();
        rootView.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override public boolean onPreDraw() {
                rootView.getViewTreeObserver().removeOnPreDrawListener(this);
                HomeKeyService.coverGone();
                return true;
            }
        });
        // One place hears every focus move on the screen: the parallax, the backdrop and the dock's light.
        // The grid's floor follows the cursor: it belongs to a grid tile, not to a chip, the block,
        // the dock or a card. Leaving it on dimmed Home after moving back up.
        rootView.getViewTreeObserver().addOnGlobalFocusChangeListener((was, now) -> {
            leanWallpaper(now);
            dimBackdrop(gridCards.contains(now));
            backdropFor(now);
            lightDock(now);
        });

        IntentFilter pf = new IntentFilter();
        pf.addAction(Intent.ACTION_PACKAGE_ADDED);
        pf.addAction(Intent.ACTION_PACKAGE_REMOVED);
        pf.addAction(Intent.ACTION_PACKAGE_CHANGED);
        pf.addDataScheme("package");
        registerReceiver(packages, pf);
    }

    @Override
    protected void onResume() {
        HomeKeyService.coverGone();
        visible = shown = true;
        // Each return home starts fresh. Left true from an earlier visit, it switched off the guards
        // below, so when the Home-key cover let go of the window, focus fell to the first
        // focusable view, the status block, instead of the dock.
        userNavigated = false;
        super.onResume();
        readSwitches();
        applyWeatherFx();
        clearVeil(true);
        kickIdle();
        IntentFilter tf = new IntentFilter(Intent.ACTION_TIME_TICK);
        tf.addAction(Intent.ACTION_TIME_CHANGED);
        tf.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        tf.addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION);
        registerReceiver(tick, tf);
        updateClock();
        updateWifi();
        suppressRedirectUntil = 0;
        handler.postDelayed(this::ensureHomeService, 4000);
        handler.removeCallbacks(haPoll);
        handler.post(haPoll);
        startNowRotation();
        handler.removeCallbacks(reloadApps);   // the changed check below is the one rebuild
        focusNow(homeFocusTarget());
        // Twice: once before the backdrop has loaded and once after, since a cold start can hand
        // the backdrop the first focusable slot and leave the cursor above the dock.
        handler.postDelayed(this::settleFirstFocus, 400);
        handler.postDelayed(this::settleFirstFocus, 1500);
        // Catch installs/removals that happened while another app was in front.
        if (getPackageManager().getChangedPackages(packageSeq) != null) buildApps();
        if (firstShow) {
            firstShow = false;
            playEntrance();
        }
        // New photo on return if the current one has been up for the full interval.
        if (wallIndex < 0 || SystemClock.elapsedRealtime() - wallChangedAt >= WALLPAPER_INTERVAL_MS) nextWallpaper();
        else scheduleWallpaper(WALLPAPER_INTERVAL_MS - (SystemClock.elapsedRealtime() - wallChangedAt));
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        // Fire OS's boot-time "Unable to Detect Your Remote" dialog, or the Home-key cover, can
        // hold the window focus while onResume's focus request is still pending. When it goes,
        // put the cursor back on the app that should greet the viewer. The settle timers are not
        // enough: they run while the window is unfocused and lose the race.
        if (!hasFocus || userNavigated) return;
        View now = getCurrentFocus();
        if (now != null && now.getTag() instanceof App) return;   // a dock or grid app tile
        if (now != null && dockCards.contains(now)) return;
        handler.postDelayed(() -> {
            if (!userNavigated) focusNow(homeFocusTarget());
        }, 150);
    }

    @Override
    protected void onStop() {
        super.onStop();
        clearVeil(false);   // the app is on screen now; coming back must not find the veil
        // The Home-key cover shows these exact lines instead of grey bars. onStop, not onPause, so
        // the few ms of software drawing land after the app has opened, not during its launch.
        int w = statusLineBox == null ? 0 : statusLineBox.getWidth(), h = statusLineBox == null ? 0 : statusLineBox.getHeight();
        if (w > 0 && h > 0) {
            Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            statusLineBox.draw(new Canvas(b));
            linesShot = b;
        }
    }

    @Override
    protected void onPause() {
        visible = false;
        super.onPause();
        // The app under the cursor should greet the viewer on the next cold start.
        View focus = getCurrentFocus();
        if (focus != null && focus.getTag() instanceof App)
            getSharedPreferences("launcher", MODE_PRIVATE).edit()
                    .putString("focus_pkg", ((App) focus.getTag()).pkg).apply();
        handler.removeCallbacks(rotateWallpaper);
        handler.removeCallbacks(reloadApps);
        handler.removeCallbacks(haPoll);
        stopNowRotation();
        handler.removeCallbacks(idle);
        if (rain != null) rain.setRain(false, 0);   // nothing draws while another app is in front
        if (haOpen) {   // never come back to a sheet that was already sliding out
            haOpen = false;
            if (haPanel != null) {
                haPanel.animate().cancel();
                haPanel.setTranslationX(0);
                haPanel.setAlpha(1f);
                haPanel.setVisibility(View.GONE);
                haScrim.animate().cancel();
                haScrim.setAlpha(0f);
                haScrim.setVisibility(View.GONE);
            }
        }
        // Every pause restores the chrome, not only one that closes the sheet: a pause during
        // closeHa()'s fade, or after Home already closed it, could otherwise leave the clock,
        // the actions, the cards and the dock faded for the next visit.
        restoreHomeChrome();
        unregisterReceiver(tick);
        if (scrollGlide != null) scrollGlide.cancel();
        if (inputsPopup != null) inputsPopup.dismiss();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(reloadApps);
        unregisterReceiver(packages);
        super.onDestroy();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        // Preview the mood without waiting for the weather: --es preview rain|pour|night|dawn|golden|dusk|clear
        String pv = intent == null ? null : intent.getStringExtra("preview");
        // Jump to a photo by its place in assets/wallpapers (0-based): --ei wall 8
        int wall = intent == null ? -1 : intent.getIntExtra("wall", -1);
        if (wall >= 0 && wall < wallpapers.length) {
            // nextWallpaper() advances by one, so step back from the requested photo. -1 means
            // "resume the saved photo", which is why --ei wall 0 used to open photo 1.
            wallIndex = Math.floorMod(wall - 1, wallpapers.length);
            nextWallpaper();
        }
        if (pv != null) {
            fxPreview = "clear".equals(pv) ? "" : pv;
            applyWeatherFx();
        }
        // Home pressed while already home: jump back to the first dock app.
        if (inputsPopup != null) inputsPopup.dismiss();
        if (haOpen) closeHa();   // Home must never leave the sheet standing open
        hideContinue();
        hideSettings();
        dimBackdrop(false);
        if (!dockCards.isEmpty()) dockCards.get(0).requestFocus();
        glideTo(0);
    }

    @Override
    public void onBackPressed() {
        // Back closes whatever is open, in order of how recently it opened.
        if (haOpen) { closeHa(); return; }
        if (settingsPage != null && settingsPage.getVisibility() == View.VISIBLE) { hideSettings(); return; }
        if (cwOpen) {
            hideContinue();
            if (!dockCards.isEmpty()) dockCards.get(0).requestFocus();
            return;
        }
        View now = getCurrentFocus();
        boolean away = scroll.getScrollY() > 0 || gridCards.contains(now) || cwCards.contains(now);
        if (away && !dockCards.isEmpty()) {
            dimBackdrop(false);
            dockCards.get(0).requestFocus();
            glideTo(0);
            return;
        }
        // Nothing else for Back to do: stay on home rather than falling through to Amazon's.
    }

    // ---------------------------------------------------------------- layout

    private View buildUi() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);

        // Wallpaper: two stacked layers so a new photo can crossfade in over the old one.
        wallBack = wallpaperLayer();
        wallFront = wallpaperLayer();
        root.addView(wallBack, new FrameLayout.LayoutParams(-1, -1));
        root.addView(wallFront, new FrameLayout.LayoutParams(-1, -1));

        // Two gradients and nothing else: a soft left wash under the text, a floor under the dock.
        // Shown only until a photo with the washes painted in is up: see bakeWashes.
        leftWash = new View(this);
        leftWash.setBackground(HomeTheme.leftWash());
        root.addView(leftWash, new FrameLayout.LayoutParams(-1, -1));
        bottomWash = new View(this);
        bottomWash.setBackground(HomeTheme.bottomWash());
        root.addView(bottomWash, lp(-1, dp(340), Gravity.BOTTOM, 0, 0, 0, 0));
        // The card under the cursor, full screen: see backdropFor. Its washes are painted in.
        backdrop = wallpaperLayer();
        backdrop.setAlpha(0f);
        root.addView(backdrop, new FrameLayout.LayoutParams(-1, -1));
        // Over the wallpaper, under everything else: the time of day, then the weather.
        todVeil = new View(this);
        root.addView(todVeil, new FrameLayout.LayoutParams(-1, -1));
        rain = new RainView(this);
        root.addView(rain, new FrameLayout.LayoutParams(-1, -1));

        // Only ever visible while the apps grid is in view; at rest it is fully transparent.
        gridShade = new View(this);
        gridShade.setBackgroundColor(0x99000000);
        gridShade.setAlpha(0f);
        root.addView(gridShade, new FrameLayout.LayoutParams(-1, -1));
        try {
            wallpapers = getAssets().list("wallpapers");
        } catch (java.io.IOException ignored) { }

        // The depth clock: on a photo with land in the clock's corner, that land is drawn again over
        // the page, clipped to the clock, so a treeline stands in front of the time. Out here, not in
        // the clock's block, so moving it never re-renders the block's cached layer.
        depth = new ImageView(this);
        depth.setScaleType(ImageView.ScaleType.MATRIX);
        depth.setVisibility(View.GONE);
        depth.getViewTreeObserver().addOnPreDrawListener(() -> { syncDepth(); return true; });

        scroll = new HomeScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setFillViewport(true);
        // Focus belongs to what is on screen, never to the container that slides it.
        scroll.setFocusable(false);
        scroll.setFocusableInTouchMode(false);
        root.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        root.addView(depth, new FrameLayout.LayoutParams(-1, -1));

        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setClipChildren(false);
        content.setClipToPadding(false);
        scroll.addView(content, new FrameLayout.LayoutParams(-1, -2));

        // The home screen: one screen tall. Wallpaper behind, the clock block top-left, the Now
        // Showing card under it, the dock pill at the bottom; the apps grid begins below the fold.
        page = new FrameLayout(this);
        page.setClipChildren(false);
        final int screenH = getResources().getDisplayMetrics().heightPixels;
        content.addView(page, new LinearLayout.LayoutParams(-1, screenH));

        // One column: the clock and its lines, then the card. Both read left-aligned at the safe margin.
        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setClipChildren(false);
        left.setClipToPadding(false);
        left.addView(buildStatusBlock());
        // At least NOW_W, wider when a line needs it: battery, sun, house and car on one line
        // ran past the fixed width and cut the car's figure off.
        left.setMinimumWidth(dp(HomeTheme.NOW_W));
        page.addView(left, lp(-2, -2, Gravity.TOP | Gravity.START,
                dp(HomeTheme.SAFE), dp(HomeTheme.CLOCK_TOP), 0, 0));

        // Sat on the dock's glass, one gutter above it, and stretched between the margins as on the
        // Samsung: anchoring to the bottom keeps the gap whatever the screen's height in dp.
        page.addView(buildNowRow(), lp(-1, -2, Gravity.BOTTOM | Gravity.START,
                dp(HomeTheme.SAFE), 0, dp(HomeTheme.SAFE),
                dp(HomeTheme.DOCK_BOTTOM + HomeTheme.DOCK_PILL_H + HomeTheme.GUTTER)));

        topActions = buildTopActions();
        page.addView(topActions, lp(-2, -2, Gravity.TOP | Gravity.END,
                0, dp(HomeTheme.ACTION_TOP), dp(HomeTheme.SAFE), 0));

        page.addView(buildDockPill(), lp(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL,
                0, 0, 0, dp(HomeTheme.DOCK_BOTTOM)));

        // The revealed row is drawn over a deeper floor; both animate in together.
        cwWash = new View(this);
        cwWash.setBackground(HomeTheme.revealWash());
        cwWash.setAlpha(0f);
        cwWash.setVisibility(View.GONE);
        page.addView(cwWash, lp(-1, dp(430), Gravity.BOTTOM, 0, 0, 0, 0));
        cwReveal = buildContinue();
        page.addView(cwReveal, lp(-1, -2, Gravity.BOTTOM, 0, 0, 0,
                dp(HomeTheme.DOCK_BOTTOM + HomeTheme.DOCK_PILL_H + HomeTheme.CW_TO_DOCK)));

        appsLabel = text(Typo.SECTION, "sans-serif-semibold", 0xE6FFFFFF);
        appsLabel.setText("Apps");
        // The safe margin, as the clock block and the dock keep: 48dp put the outer columns of the
        // grid outside it, which is where a TV's overscan can cut them.
        content.addView(appsLabel, llp(-2, -2, dp(HomeTheme.SAFE), dp(24), 0, dp(10)));

        grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setClipChildren(false);
        grid.setClipToPadding(false);
        content.addView(grid, llp(-1, -2, dp(HomeTheme.SAFE), 0, dp(HomeTheme.SAFE), dp(160)));

        // Above the scroll view, so the sheet slides over the dock and the row rather than with them.
        haScrim = new View(this);
        haScrim.setBackgroundColor(0x73000000);
        haScrim.setAlpha(0f);
        haScrim.setVisibility(View.GONE);
        haScrim.setClickable(true);
        haScrim.setOnClickListener(v -> closeHa());
        root.addView(haScrim, new FrameLayout.LayoutParams(-1, -1));
        root.addView(buildHaPanel(), lp(dp(HomeTheme.HA_W), -2, Gravity.END | Gravity.CENTER_VERTICAL,
                0, dp(HomeTheme.HA_MARGIN), dp(HomeTheme.HA_MARGIN), dp(HomeTheme.HA_MARGIN)));

        settingsPage = buildSettingsPage();
        root.addView(settingsPage, new FrameLayout.LayoutParams(-1, -1));

        return root;
    }

    /** Amazon's own network page; falls back to the generic Wi-Fi intent on other builds. */
    private void openWifiSettings() {
        Intent i = new Intent().setComponent(new ComponentName("com.amazon.tv.settings.v2", "com.amazon.tv.settings.v2.tv.network.NetworkActivity"));
        if (!launch(i) && !launch(new Intent(Settings.ACTION_WIFI_SETTINGS))) openFullSettings();
    }

    /** Settings > My Fire TV > About > Check for updates, then the nearest pages above it. */
    private static final String[] UPDATE_ACTIONS = {
            "com.amazon.device.settings.about.action.CHECK_FOR_UPDATES",
            "com.amazon.device.settings.action.ABOUT",
            "android.settings.DEVICE_INFO_SETTINGS"};

    /** CLEAR_TASK: Settings left open on another page would otherwise come forward as it was. */
    private void openSystemUpdate() {
        for (String action : UPDATE_ACTIONS)
            if (launch(new Intent(action).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK))) return;
        openFullSettings();
    }

    /** Amazon's own full-screen Settings grid; falls back to the generic settings intent on other Fire OS builds. */
    private void openFullSettings() {
        Intent i = new Intent().setComponent(new ComponentName("com.amazon.tv.launcher", "com.amazon.tv.launcher.ui.MainSettingsActivity"));
        if (!launch(i)) launch(new Intent(Settings.ACTION_SETTINGS));
    }

    // ---------------------------------------------------------------- Home key service self-heal

    private void ensureHomeService() {
        if (HomeKeyService.running) return;
        HomeKeyService.rearm(this);
    }

    // ---------------------------------------------------------------- status block

    /** Clock, weather, batteries, air con and bins: one focus target, and no panel behind it. */
    private View buildStatusBlock() {
        statusBlock = new LinearLayout(this);
        statusBlock.setOrientation(LinearLayout.VERTICAL);
        statusBlock.setFocusable(true);
        statusBlock.setClickable(true);
        statusBlock.setId(View.generateViewId());
        statusBlock.setClipChildren(false);
        statusBlock.setPadding(dp(HomeTheme.BLOCK_PAD_H), dp(HomeTheme.BLOCK_PAD_V),
                dp(HomeTheme.BLOCK_PAD_H), dp(HomeTheme.BLOCK_PAD_BOTTOM));
        final GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(HomeTheme.BLOCK_RADIUS));
        bg.setColor(Color.TRANSPARENT);
        // The highlight is the block's own box, padding included: an inset edge used to cross the
        // last line whenever a line was hidden, so the glass ended through "Air con off".
        statusBlock.setBackground(bg);
        // A layer: its eight shadowed lines were re-blurred on every frame of every dock move. Now
        // they are drawn once, and again only when a line changes.
        statusBlock.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        // OK on the block opens the detail sheet; the block is the only way in.
        statusBlock.setOnClickListener(v -> openHa());
        statusBlock.setOnFocusChangeListener((v, has) -> {
            bg.setColor(has ? 0x14FFFFFF : Color.TRANSPARENT);
            if (statusHint != null)
                statusHint.animate().alpha(has && (alertChip == null
                        || alertChip.getVisibility() != View.VISIBLE) ? 1f : 0f)
                        .setDuration(HomeTheme.MS_FOCUS).start();
        });

        // The greeting sits above the clock, quiet enough to read as a caption on the wallpaper.
        // 18sp at 70%: a caption to the clock, so the time is plainly the first thing read.
        greet = text(18, "sans-serif-medium", HomeTheme.TEXT_70);
        greet.setSingleLine(true);
        greet.setEllipsize(android.text.TextUtils.TruncateAt.END);
        greet.setIncludeFontPadding(false);
        greet.setShadowLayer(dp(8), 0, dp(1), 0x80000000);
        LinearLayout greetRow = new LinearLayout(this);
        greetRow.setOrientation(LinearLayout.HORIZONTAL);
        greetRow.setGravity(Gravity.CENTER_VERTICAL);
        greetRow.setClipChildren(false);
        greetRow.addView(greet, new LinearLayout.LayoutParams(0, -2, 1f));
        // A single amber pill beside the greeting: bins tonight, the washing, a door. It costs no
        // height, and it is the one accent on screen until the viewer opens the sheet.
        alertChip = text(Typo.CAPTION, "sans-serif-semibold", HA_ALERT);
        alertChip.setSingleLine(true);
        alertChip.setEllipsize(android.text.TextUtils.TruncateAt.END);
        alertChip.setIncludeFontPadding(false);
        alertChip.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable alertBg = new GradientDrawable();
        alertBg.setCornerRadius(dp(14));
        alertBg.setColor(0x3DFFC857);
        alertBg.setStroke(Math.max(1, Math.round(getResources().getDisplayMetrics().density)), 0x59FFC857);
        alertChip.setBackground(alertBg);
        alertChip.setPadding(dp(10), dp(4), dp(11), dp(4));
        // A long alert must not eat the greeting beside it; it gets one ellipsis instead.
        alertChip.setMaxWidth(dp(240));   // "Severe thunderstorm warning" keeps its first words
        alertChip.setOnClickListener(v -> openHa());
        alertChip.setVisibility(View.GONE);
        LinearLayout.LayoutParams alertLp = new LinearLayout.LayoutParams(-2, -2);
        alertLp.leftMargin = dp(10);
        greetRow.addView(alertChip, alertLp);
        // A quiet hint inside the block's own highlight: it says where OK goes without adding a
        // line that would push the clock block into the Now row.
        statusHint = text(14, "sans-serif-medium", HomeTheme.TEXT_60);
        statusHint.setText("Details \u203A");
        statusHint.setSingleLine(true);
        statusHint.setIncludeFontPadding(false);
        statusHint.setShadowLayer(dp(8), 0, dp(1), 0x80000000);
        statusHint.setAlpha(0f);
        LinearLayout.LayoutParams hintLp = new LinearLayout.LayoutParams(-2, -2);
        hintLp.leftMargin = dp(12);
        greetRow.addView(statusHint, hintLp);
        statusBlock.addView(greetRow, llp(-1, -2, 0, 0, 0, dp(HomeTheme.GREET_GAP)));

        clock = text(56, "sans-serif-light", Color.WHITE);
        clock.setLetterSpacing(HomeTheme.CLOCK_TRACKING);
        Typo.numbers(clock);
        clock.setIncludeFontPadding(false);
        clock.setShadowLayer(dp(8), 0, dp(1), 0x80000000);
        statusBlock.addView(clock);
        dateLine = text(18, "sans-serif-medium", 0xCCFFFFFF);
        dateLine.setSingleLine(true);
        dateLine.setIncludeFontPadding(false);
        dateLine.setShadowLayer(dp(8), 0, dp(1), 0x80000000);
        statusBlock.addView(dateLine, llp(-1, -2, 0, dp(HomeTheme.DATE_TOP), 0, 0));

        statusLineBox = new LinearLayout(this);
        statusLineBox.setOrientation(LinearLayout.VERTICAL);
        statusLineBox.setClipChildren(false);
        LinearLayout.LayoutParams box = new LinearLayout.LayoutParams(-1, -2);
        box.topMargin = dp(HomeTheme.CLOCK_GAP);
        statusBlock.addView(statusLineBox, box);

        statusWeather = lineText();
        statusWeatherRow = statusLine(R.drawable.ic_thermo, statusWeather);
        // Rain gets a line only while it is coming; the sheet keeps the whole forecast.
        statusRain = lineText();
        statusRainRow = statusLine(R.drawable.ic_rain, statusRain);
        ((ImageView) ((LinearLayout) statusRainRow).getChildAt(0))
                .setImageTintList(android.content.res.ColorStateList.valueOf(0xFF64D2FF));
        statusBattery = lineText();
        statusBatteryRow = statusLine(R.drawable.ic_battery, statusBattery);
        statusBatteryIcon = (ImageView) ((LinearLayout) statusBatteryRow).getChildAt(0);
        // Charging shows as a bolt in the battery mark; powering the house as this house after
        // the number. Words and marks instead of the old up and down arrows.
        statusBatteryFlow = new ImageView(this);
        statusBatteryFlow.setImageResource(R.drawable.ic_house);
        statusBatteryFlow.setImageTintList(android.content.res.ColorStateList.valueOf(HomeTheme.TEXT_70));
        statusBatteryFlow.setVisibility(View.GONE);
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(
                dp(HomeTheme.LINE_ICON), dp(HomeTheme.LINE_ICON));
        fp.leftMargin = dp(8);
        ((LinearLayout) statusBatteryRow).addView(statusBatteryFlow, fp);
        // Producing solar joins the battery's own line: the two numbers belong together, and the
        // block has no room for a fifth row. Hidden at night, so the line is just the battery.
        statusSolar = lineText();
        statusSolarGroup = energyGroup(R.drawable.ic_solar, 0xFFFFD60A, statusSolar);   // sun yellow
        ((LinearLayout) statusBatteryRow).addView(statusSolarGroup, new LinearLayout.LayoutParams(-2, -2));
        // Then what the house is drawing, as the screensaver shows it: "⌂ 3.1 kW".
        statusHouse = lineText();
        statusHouseGroup = energyGroup(R.drawable.ic_house, HomeTheme.TEXT_70, statusHouse);
        ((LinearLayout) statusBatteryRow).addView(statusHouseGroup, new LinearLayout.LayoutParams(-2, -2));
        // And the car's charge behind a small shark fin, once Home Assistant reports it.
        statusCar = lineText();
        statusCarGroup = energyGroup(R.drawable.ic_shark, HomeTheme.SHARK, statusCar);
        ((LinearLayout) statusBatteryRow).addView(statusCarGroup, new LinearLayout.LayoutParams(-2, -2));
        statusAc = lineText();
        statusAcRow = statusLine(R.drawable.ic_ac, statusAc);
        statusBins = lineText();
        statusBinsRow = statusLine(R.drawable.ic_bins, statusBins);
        return statusBlock;
    }

    /** One plain line: a 14dp mark, then the words. Hidden until the snapshot has something to say. */
    private View statusLine(int iconRes, TextView t) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setImageTintList(android.content.res.ColorStateList.valueOf(HomeTheme.TEXT_70));
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(HomeTheme.LINE_ICON),
                dp(HomeTheme.LINE_ICON));
        ip.rightMargin = dp(HomeTheme.LINE_ICON_GAP);
        row.addView(icon, ip);
        row.addView(t, new LinearLayout.LayoutParams(-2, -2));
        row.setVisibility(View.GONE);
        statusLineBox.addView(row, llp(-1, -2, 0, 0, 0, dp(HomeTheme.LINE_GAP)));
        return row;
    }

    private TextView lineText() {
        TextView t = text(20, "sans-serif", HomeTheme.TEXT_90);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setShadowLayer(dp(8), 0, dp(1), 0x80000000);
        // No font padding: four lines plus the 96dp card have to clear the pill on a 540dp screen.
        t.setIncludeFontPadding(false);
        Typo.numbers(t);
        return t;
    }

    /**
     * Sets one line's words, its colour and its visibility in one place. A line that is already up
     * fades its new value in where it stands; a line that is arriving fades itself in, so the block
     * fills in quietly on the first snapshot instead of appearing all at once.
     */
    private void setStatusLine(View row, TextView value, String text, int color, float alpha) {
        boolean show = text != null && !text.isEmpty();
        boolean was = row.getVisibility() == View.VISIBLE;
        if (!show) {
            row.setVisibility(View.GONE);
            row.setAlpha(1f);
            return;
        }
        value.setTextColor(color);
        row.setVisibility(View.VISIBLE);
        if (was) {
            softText(value, text, alpha);
            return;
        }
        value.setText(text);
        value.setAlpha(alpha);
        if (motion()) {
            row.setAlpha(0f);
            row.animate().alpha(1f).setDuration(HomeTheme.MS_REVEAL).start();
        }
    }

    /**
     * A changed value fades where it stands instead of swapping its characters between two frames.
     * Used for everything a Home Assistant poll can replace; the clock has its own roll, and the
     * sheet's hero is big enough that a fade there would read as a flicker.
     */
    private void softText(TextView t, String s, float alpha) {
        if (s == null) s = "";
        if (s.contentEquals(t.getText())) {
            t.setAlpha(alpha);
            return;
        }
        final String next = s;
        final float to = alpha;
        t.animate().cancel();
        t.animate().alpha(0f).setDuration(90).withEndAction(() -> {
            t.setText(next);
            t.animate().alpha(to).setDuration(160).start();
        }).start();
    }

    private void tintBatteryIcon(int color) {
        if (statusBatteryIcon != null)
            statusBatteryIcon.setImageTintList(android.content.res.ColorStateList.valueOf(color));
    }

    // ---------------------------------------------------------------- top-right actions

    private View buildTopActions() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setClipChildren(false);
        // One quiet glass cluster instead of four loose circles: the chips keep their own focus
        // treatment, but at rest they read as a single control, not four things asking for a look.
        row.setPadding(dp(8), dp(8), dp(8), dp(8));
        row.setClipToPadding(false);
        GradientDrawable cluster = HomeTheme.glassPill(HomeTheme.ACTION_SIZE / 2 + 8,
                getResources().getDisplayMetrics().density);
        glasses.add(cluster);
        row.setBackground(cluster);
        String aerial = getString(R.string.aerial_url);
        if (!aerial.isEmpty()) {
            aerialChip = chip(R.drawable.ic_aerial, () -> "Free-to-air TV", v -> switchToAerial(aerial));
            row.addView(aerialChip, llp(-2, dp(HomeTheme.ACTION_SIZE), 0, 0, dp(HomeTheme.ACTION_GAP), 0));
        }
        // The chip opens the launcher's own Settings sheet, already on Network, instead of
        // throwing the viewer into Amazon's full-screen settings from the home screen.
        netChip = chip(isEthernet() ? R.drawable.ic_ethernet : R.drawable.ic_wifi,
                () -> netLabel, v -> showSettings());
        row.addView(netChip, llp(-2, dp(HomeTheme.ACTION_SIZE), 0, 0, dp(HomeTheme.ACTION_GAP), 0));
        actionApps = chip(R.drawable.ic_apps, () -> "All apps", v -> showAllApps());
        row.addView(actionApps, llp(-2, dp(HomeTheme.ACTION_SIZE), 0, 0, dp(HomeTheme.ACTION_GAP), 0));
        actionSettings = chip(R.drawable.ic_settings, () -> "Settings", v -> showSettings());
        row.addView(actionSettings, llp(-2, dp(HomeTheme.ACTION_SIZE), 0, 0, 0, 0));
        return row;
    }

    /**
     * The top-right controls, drawn the way tvOS draws its own: an icon in a 40dp glass circle at
     * rest, and under the cursor a white capsule with dark ink that says what it does. The network
     * chip's label is the network itself.
     */
    private TextView chip(int iconRes, java.util.function.Supplier<String> label, View.OnClickListener click) {
        final TextView b = text(18, "sans-serif-medium", Color.WHITE);
        b.setGravity(Gravity.CENTER);
        b.setSingleLine(true);
        b.setMinWidth(dp(HomeTheme.ACTION_SIZE));
        b.setFocusable(true);
        b.setId(View.generateViewId());
        b.setTag(iconRes);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(HomeTheme.ACTION_SIZE / 2));
        // Transparent at rest: the cluster behind it carries the glass, so the four icons do not
        // each draw their own ring inside it.
        bg.setColor(Color.TRANSPARENT);
        b.setBackground(bg);
        chips.add(b);
        paintChip(b, iconRes, false, "");
        b.setOnClickListener(click);
        b.setOnFocusChangeListener((v, has) -> {
            paintChip(b, (Integer) v.getTag(), has, label.get());
            // The fill and the label are the cue. The old 1.06 scale fought the cluster's
            // padding, so the white pill overflowed the glass at its top and right edges. The
            // label changes the chip's width, so the cluster must measure again in the same pass.
            if (v.getParent() instanceof View) ((View) v.getParent()).requestLayout();
            b.post(() -> { if (b.getParent() instanceof View) ((View) b.getParent()).requestLayout(); });
            if (has) lastFocusedId = v.getId();
        });
        return b;
    }

    /**
     * The TV's own tuner, through Home Assistant: on the 2020 Samsung only SmartThings can change
     * its input (keys and HDMI-CEC are ignored while an app is in front), and the webhook does that.
     */
    private void switchToAerial(String url) {
        final String target = url + (url.contains("?") ? "&" : "?") + "key=KEY_TV";
        new Thread(() -> {
            boolean ok = false;
            try {
                java.net.HttpURLConnection c =
                        (java.net.HttpURLConnection) new java.net.URL(target).openConnection();
                c.setRequestMethod("POST");
                c.setConnectTimeout(4000);
                c.setReadTimeout(4000);
                c.setDoOutput(true);
                c.getOutputStream().close();
                ok = c.getResponseCode() < 300;
                c.disconnect();
            } catch (java.io.IOException ignored) { }
            final boolean sent = ok;
            runOnUiThread(() -> android.widget.Toast.makeText(this,
                    sent ? "Switching to free-to-air TV" : "Could not reach Home Assistant",
                    android.widget.Toast.LENGTH_SHORT).show());
        }).start();
    }

    private void paintChip(TextView chip, int iconRes, boolean focused, String label) {
        Drawable ic = getDrawable(iconRes).mutate();
        ic.setBounds(0, 0, dp(20), dp(20));
        chip.setCompoundDrawables(ic, null, null, null);
        int ink = focused ? 0xFF111114 : 0xF2FFFFFF;
        chip.setCompoundDrawableTintList(android.content.res.ColorStateList.valueOf(ink));
        chip.setTextColor(ink);
        String text = focused && label != null ? label : "";
        chip.setText(text);
        chip.setCompoundDrawablePadding(text.isEmpty() ? 0 : dp(8));
        chip.setPadding(dp(12), 0, dp(text.isEmpty() ? 12 : 18), 0);
        ((GradientDrawable) chip.getBackground()).setColor(focused ? 0xF2FFFFFF : Color.TRANSPARENT);
    }

    // ---------------------------------------------------------------- Now Showing

    /** One card, two layers: a card-sized crossfade, not a blank frame between items. */
    private static final class NowPane {
        FrameLayout root;
        ImageView art, badge;
        View words, bar, barFill;
        TextView source, title, meta;
    }

    private static final long NOW_EVERY_MS = 10000;
    /** One origin for both cards' timers, so their slots stay half a beat apart forever. */
    private static final long NOW_EPOCH = SystemClock.elapsedRealtime();
    private static final long NOW_FADE_MS = HomeTheme.MS_FADE;
    /** How many frames each card rotates: the guide's next few live events, Plex's newest few titles. */
    private static final int LIVE_MAX = 10, PLEX_MAX = 10;
    /** Card art is decoded whole (1280x720 stills, 960x1440 posters), composed small, then let go. */
    private static final long NOW_PIXELS = 1_500_000;

    /**
     * One rotating card. Home shows two of them side by side - live on the left, new on Plex on the
     * right - so each card owns its list, its artwork and its own timer instead of the screen
     * keeping six sets of fields for one of them.
     */
    private final class Deck {
        final boolean live;
        final FrameLayout root;
        final NowPane[] panes = new NowPane[2];
        final List<Feed.Item> items = new ArrayList<>();
        final List<Bitmap> images = new ArrayList<>(), badges = new ArrayList<>();
        int front, cur;
        String sig = "";
        final Runnable tick = this::advance;

        Deck(boolean live) {
            this.live = live;
            root = buildDeck(this);
        }

        boolean showing() {
            return root.getVisibility() == View.VISIBLE && !items.isEmpty();
        }

        void advance() {
            handler.removeCallbacks(tick);
            if (items.size() < 2 || root.isFocused()) return;
            // A full-card crossfade landing under a focus move was the slow tenth of frames:
            // while the remote is in use, wait for a pause instead of turning mid-move.
            if (SystemClock.uptimeMillis() - lastKeyAt < KEY_QUIET_MS) {
                handler.postDelayed(tick, KEY_QUIET_MS);
                return;
            }
            int next = nextFrame();
            if (next < 0) return;
            render(next);
            arm();
        }

        /** The next item that has not finished; -1 when every live programme has ended. */
        int nextFrame() {
            int n = items.size();
            for (int i = 1; i < n; i++) {
                int cand = (cur + i) % n;
                if (!expired(items.get(cand))) return cand;
            }
            return -1;
        }

        /** Live turns on the beat, Plex half a beat later: the row never changes both sides at once. */
        long phase() {
            return live ? 0 : NOW_EVERY_MS / 2;
        }

        /**
         * Both cards sit on one 10s grid instead of each running a 10s countdown of its own. A
         * countdown restarts whenever the deck is re-armed - new feed data, focus leaving, the
         * screen waking - and two restarts a moment apart silently put the cards back in step.
         * On a shared grid a re-arm lands on that card's own slot, so live stays at :00 and Plex
         * at :05 however often either is restarted.
         */
        void arm() {
            long now = SystemClock.elapsedRealtime();
            long at = NOW_EPOCH + phase();
            if (at < now) at += ((now - at) / NOW_EVERY_MS + 1) * NOW_EVERY_MS;
            handler.postDelayed(tick, Math.max(150, at - now));
        }

        void start() {
            handler.removeCallbacks(tick);
            if (items.size() > 1 && !root.isFocused()) arm();
        }

        void open() {
            if (cur < 0 || cur >= items.size()) return;
            Feed.Item it = items.get(cur);
            if (expired(it)) return;
            openItem(it);
        }

        /** What moves with the clock: the elapsed bar and, in the last hour, the minutes left. */
        private void showTime(NowPane p, Feed.Item it, boolean badged) {
            long now = System.currentTimeMillis() / 1000L;
            // The live programme's elapsed share: a 2dp capsule inside the bottom edge. A card
            // with no start and end (every Plex card) keeps it hidden.
            double prog = it.liveProgress(now);
            int cardW = root.getWidth() > 0 ? root.getWidth() : dp(HomeTheme.NOW_W);
            int w = Math.round((float) ((cardW - 2 * dp(HomeTheme.NOW_PAD)) * prog));
            if (p.barFill.getLayoutParams().width != w) {
                p.barFill.getLayoutParams().width = w;
                p.barFill.requestLayout();
            }
            p.bar.setVisibility(prog > 0 && prog < 1 ? View.VISIBLE : View.GONE);
            String meta = nowMeta(it);
            if (badged && !it.channel.isEmpty() && meta.startsWith(it.channel))
                meta = meta.substring(it.channel.length()).replaceFirst("^\\s*\u00B7\\s*", "\u00B7 ");
            String left = it.live() ? Cards.timeLeft(it.until, now) : "";
            if (!left.isEmpty()) meta += (meta.isEmpty() ? "" : " \u00B7 ") + left;
            if (!meta.contentEquals(p.meta.getText())) p.meta.setText(meta);
            p.meta.setVisibility(meta.isEmpty() ? View.GONE : View.VISIBLE);
        }

        /** Once a minute: a finished programme leaves, focused or not (OK on it would do nothing). */
        void minute() {
            if (!showing()) return;
            if (!expired(items.get(cur))) {
                showTime(panes[front], items.get(cur), panes[front].badge.getVisibility() == View.VISIBLE);
                return;
            }
            int next = nextFrame();
            if (next >= 0) render(next);
            else hideDeck(this);
        }

        /** One card-sized crossfade: two panes, so there is never a blank frame between items. */
        void render(int i) {
            if (i < 0 || i >= items.size()) return;
            int back = 1 - front;
            NowPane p = panes[back], out = panes[front];
            Feed.Item it = items.get(i);
            Bitmap badge = i < badges.size() ? badges.get(i) : null;
            // Already card-shaped, whatever the feed sent: see CardArt.
            p.art.setImageBitmap(images.get(i));
            // A pane left pushed-in by focus must come back at its own size.
            p.art.animate().cancel();
            p.art.setScaleX(1f);
            p.art.setScaleY(1f);
            boolean still = it.isStill();
            int cardW = root.getWidth() > 0 ? root.getWidth() : dp(HomeTheme.NOW_W);
            // The words stop short of the picture's subject, or of a channel's mark.
            FrameLayout.LayoutParams wlp = (FrameLayout.LayoutParams) p.words.getLayoutParams();
            int clear = still ? Math.round(cardW * 0.32f) : dp(HomeTheme.NOW_MARK_W);
            wlp.rightMargin = clear;
            p.words.setLayoutParams(wlp);
            boolean isLive = it.live();
            // One chip names the source: LIVE for the guide, NEW ON PLEX for the marquee. It reads
            // from the couch where the old 8dp dot did not, and the chip's colour still does the
            // work the dot's did.
            p.source.setText(isLive ? "LIVE" : "NEW ON PLEX");
            p.source.setTextColor(isLive ? 0xFFFFFFFF : 0xFF1A1200);
            GradientDrawable chip = new GradientDrawable();
            chip.setCornerRadius(dp(5));
            chip.setColor(isLive ? 0xFFFF453A : 0xFFE5A00D);
            p.source.setBackground(chip);
            // A long title steps down before it is cut, the way the hero title does. The floor is
            // the card's own 16sp, so the caption and the title still share one scale.
            android.graphics.Paint tp = new android.graphics.Paint();
            tp.setTypeface(Typo.semibold(MainActivity.this));
            int titleAvail = cardW - dp(HomeTheme.NOW_PAD) - clear - dp(2);
            float titleSp = TitleFit.size(it.title, 20f, 16f, titleAvail, (text, size) -> {
                tp.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, size,
                        getResources().getDisplayMetrics()));
                return tp.measureText(text);
            });
            p.title.setText(it.title);
            p.title.setTextSize(TypedValue.COMPLEX_UNIT_SP, titleSp);
            // A live card's channel mark stands where the channel's name was: "7AFL \u00B7 until 21:39"
            // becomes the EPG logo and the time. The name is still the fallback when the guide has no icon.
            if (isLive && badge != null) {
                // A mark drawn for a white page disappears on the card's glass; those get a light
                // plate behind them, the same treatment a light logo needs nowhere.
                boolean plate = CardArt.dark(badge);
                int markH = 18;   // inside the 22dp box, 2dp of air above and below
                int markW = Math.max(8, Math.min(104,
                        Math.round(markH * badge.getWidth() / (float) badge.getHeight())));
                LinearLayout.LayoutParams blp =
                        (LinearLayout.LayoutParams) p.badge.getLayoutParams();
                blp.width = dp(markW + (plate ? 8 : 0));
                blp.height = dp(22);
                p.badge.setLayoutParams(blp);
                p.badge.setPadding(dp(plate ? 4 : 0), dp(2), dp(plate ? 4 : 0), dp(2));
                p.badge.setBackground(plate ? markPlate() : null);
                p.badge.setImageBitmap(badge);
                p.badge.setVisibility(View.VISIBLE);
            } else {
                p.badge.setImageDrawable(null);
                p.badge.setVisibility(View.GONE);
            }
            showTime(p, it, isLive && badge != null);

            p.root.animate().cancel();
            out.root.animate().cancel();
            p.root.setAlpha(0f);
            // On a layer: a full-bleed still fading over glass is otherwise redrawn every frame.
            p.root.animate().alpha(1f).setDuration(NOW_FADE_MS).withLayer().start();
            // The old card leaves quickly so two titles never sit on top of each other.
            out.root.animate().alpha(0f).setDuration(HomeTheme.MS_FOCUS).withLayer().start();
            front = back;
            cur = i;
            if (root.isFocused()) backdropFor(root);   // the programme under the cursor ended
        }
    }

    private Deck liveDeck, plexDeck;

    /** Both cards, left to right: whatever is on screen gets the same treatment. */
    private List<Deck> decks() {
        List<Deck> out = new ArrayList<>(2);
        if (liveDeck != null) out.add(liveDeck);
        if (plexDeck != null) out.add(plexDeck);
        return out;
    }

    /** The two cards as one row: evenly spaced either side of the screen's centre line. */
    private View buildNowRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setClipChildren(false);
        row.setClipToPadding(false);
        liveDeck = new Deck(true);
        plexDeck = new Deck(false);
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, dp(HomeTheme.NOW_H), 1f);
        lp1.rightMargin = dp(HomeTheme.NOW_GAP_X);
        row.addView(liveDeck.root, lp1);
        row.addView(plexDeck.root, new LinearLayout.LayoutParams(0, dp(HomeTheme.NOW_H), 1f));
        return row;
    }

    private FrameLayout buildDeck(final Deck deck) {
        FrameLayout card = new FrameLayout(this);
        card.setId(View.generateViewId());
        card.setFocusable(true);
        card.setClickable(true);
        card.setClipChildren(false);
        card.setClipToPadding(false);
        card.setVisibility(View.GONE);
        final GradientDrawable glass = HomeTheme.glassPill(HomeTheme.NOW_RADIUS,
                getResources().getDisplayMetrics().density);
        glasses.add(glass);
        card.setBackground(glass);

        for (int i = 0; i < 2; i++) {
            NowPane p = nowPane();
            p.root.setAlpha(i == 0 ? 1f : 0f);
            deck.panes[i] = p;
            card.addView(p.root, new FrameLayout.LayoutParams(-1, -1));
        }

        // Over the panes, not under them: the artwork fills the card and would hide it.
        final GradientDrawable halo = new GradientDrawable();
        halo.setCornerRadius(dp(HomeTheme.NOW_RADIUS));
        halo.setStroke(dp(2), 0x00FFFFFF);
        View rim = new View(this);
        rim.setBackground(halo);
        card.addView(rim, new FrameLayout.LayoutParams(-1, -1));

        card.setOnClickListener(v -> deck.open());
        card.setOnFocusChangeListener((v, has) -> {
            // Highlighted in place: the rim and a deeper glass, no size change, so the 14dp gutter
            // between the cards (and down to the dock) is the same gap, focused or not.
            halo.setStroke(dp(2), has ? 0xB3FFFFFF : 0x00FFFFFF);
            // Keep the pane in both states: setColor would flatten the gradient the card arrived
            // with, so a card that has been focused once lost its lit edge for the rest of the evening.
            HomeTheme.fillGlass(glass, has ? 0x7A101014 : glassColor);
            // The still drifts closer while the card is focused, the tvOS top shelf's slow push-in.
            // A transform on the image's own render node: nothing is redrawn as it moves.
            View art = deck.panes[deck.front].art;
            art.animate().cancel();
            if (has && motionFull) art.animate().scaleX(1.06f).scaleY(1.06f).setDuration(9000)
                    .setInterpolator(new android.view.animation.LinearInterpolator()).start();
            else art.animate().scaleX(1f).scaleY(1f).setDuration(HomeTheme.MS_FOCUS).start();
            // Focus is the pause: OK must open exactly what is on screen.
            handler.removeCallbacks(deck.tick);
            if (!has) deck.start();   // back on its own slot, not on whichever moment focus left
        });
        return card;
    }

    /** Artwork across the whole card, the words over its darkened left: Apple TV's Up Next. */
    private NowPane nowPane() {
        NowPane p = new NowPane();
        FrameLayout root = new FrameLayout(this);
        p.root = root;

        FrameLayout artFrame = new FrameLayout(this);
        artFrame.setClipToOutline(true);
        artFrame.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), dp(HomeTheme.NOW_RADIUS));
            }
        });
        ImageView art = new ImageView(this);
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        artFrame.addView(art, new FrameLayout.LayoutParams(-1, -1));
        root.addView(artFrame, new FrameLayout.LayoutParams(-1, -1));
        p.art = art;

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_VERTICAL);
        // The words sit above the bar's band, not over it.
        col.setPadding(0, 0, 0, dp(HomeTheme.NOW_BAR_BAND));

        // One chip names the source: red LIVE, amber NEW ON PLEX. A chip reads at couch distance
        // where the old 8dp dot did not.
        LinearLayout eyebrow = new LinearLayout(this);
        eyebrow.setOrientation(LinearLayout.HORIZONTAL);
        eyebrow.setGravity(Gravity.CENTER_VERTICAL);
        // 12sp without font padding: at 14sp the chip pressed against the card's top edge.
        TextView source = text(12, "sans-serif-semibold", Color.WHITE);
        source.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        source.setLetterSpacing(0.1f);
        source.setSingleLine(true);
        source.setIncludeFontPadding(false);
        source.setPadding(dp(6), dp(3), dp(6), dp(3));
        eyebrow.addView(source, new LinearLayout.LayoutParams(-2, -2));
        col.addView(eyebrow, new LinearLayout.LayoutParams(-1, -2));

        TextView title = text(20, "sans-serif-semibold", Color.WHITE);
        title.setLetterSpacing(HomeTheme.TITLE_TRACKING);
        title.setSingleLine(true);
        // The font's own padding pushed the chip against the card's top edge.
        title.setIncludeFontPadding(false);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        col.addView(title, llp(-1, -2, 0, dp(5), 0, 0));
        TextView meta = text(Typo.CAPTION, "sans-serif", HomeTheme.TEXT_70);
        meta.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);   // the card's one step below the floor
        meta.setSingleLine(true);
        meta.setIncludeFontPadding(false);
        meta.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout metaRow = new LinearLayout(this);
        metaRow.setOrientation(LinearLayout.HORIZONTAL);
        metaRow.setGravity(Gravity.BOTTOM);
        ImageView badge = new ImageView(this);
        // Sized from the mark's own aspect in render(), so FIT_CENTER never letterboxes a wide logo
        // into a square box or a portrait one into a sliver.
        badge.setScaleType(ImageView.ScaleType.FIT_CENTER);
        badge.setVisibility(View.GONE);
        // Sits on the caption's baseline, like a glyph: 4dp is the 16sp line's own descent.
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(24), dp(22));
        blp.rightMargin = dp(7);
        blp.bottomMargin = dp(4);
        metaRow.addView(badge, blp);
        metaRow.addView(meta, new LinearLayout.LayoutParams(0, -2, 1f));
        col.addView(metaRow, llp(-1, -2, 0, dp(4), 0, 0));
        root.addView(col, lp(-1, -2, Gravity.CENTER_VERTICAL,
                dp(HomeTheme.NOW_PAD), 0, dp(HomeTheme.NOW_MARK_W), 0));
        // The live programme's progress: a 2dp capsule inside the card's bottom edge. The track is
        // the card's full inside width; the fill is scaled in render().
        FrameLayout track = new FrameLayout(this);
        GradientDrawable tg = new GradientDrawable();
        tg.setCornerRadius(dp(1));
        tg.setColor(0x33FFFFFF);
        track.setBackground(tg);
        track.setVisibility(View.GONE);
        View fill = new View(this);
        GradientDrawable fg = new GradientDrawable();
        fg.setCornerRadius(dp(1));
        fg.setColor(0xCCFFFFFF);
        fill.setBackground(fg);
        track.addView(fill, new FrameLayout.LayoutParams(0, -1));
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(-1, dp(HomeTheme.NOW_BAR_H));
        tlp.gravity = Gravity.BOTTOM;
        tlp.leftMargin = dp(HomeTheme.NOW_PAD);
        tlp.rightMargin = dp(HomeTheme.NOW_PAD);
        tlp.bottomMargin = dp(HomeTheme.NOW_BAR_BOTTOM);
        root.addView(track, tlp);
        p.words = col;
        p.bar = track;
        p.barFill = fill;
        p.badge = badge;
        p.source = source;
        p.title = title;
        p.meta = meta;
        return p;
    }

    /** Reads both halves of the feed once: what is live now, and what is new on Plex. */
    private void fetchNow() {
        final String url = getString(R.string.new_json_url);
        if (url.isEmpty()) return;
        new Thread(() -> {
            String body = Net.text(url, 4000, 4000, Net.MAX_JSON_BYTES);
            List<Feed.Item> all = Feed.parse(body);
            if (all.isEmpty() && (body == null || !body.trim().endsWith("}"))) {
                // No answer, or half a file: keep the cards that are up and ask again shortly. This
                // used to clear both cards until the next feed, five minutes later.
                runOnUiThread(() -> lastFeedAt = SystemClock.elapsedRealtime() - FEED_MS + 30_000);
                return;
            }
            List<Feed.Item> live = new ArrayList<>(), fresh = new ArrayList<>();
            for (Feed.Item it : all) {
                if (it.live()) {
                    if (live.size() < LIVE_MAX && !expired(it)) live.add(it);
                } else if (fresh.size() < PLEX_MAX) {   // the feed writes Plex newest first
                    fresh.add(it);
                }
            }
            final List<Feed.Item> liveList = live, freshList = fresh;
            if (liveList.isEmpty() && freshList.isEmpty()) {
                runOnUiThread(this::hideNow);
                return;
            }
            // Each card goes up as soon as its own pictures are in, not when both are.
            long began = SystemClock.elapsedRealtime();
            java.util.Set<String> used = java.util.concurrent.ConcurrentHashMap.newKeySet();
            final List<Bitmap> liveArt = art(liveList, used);
            final List<Bitmap> liveBadges = badges(liveList);
            runOnUiThread(() -> {
                showDeck(liveDeck, liveList, liveArt, liveBadges);
                wireFocus();
            });
            final List<Bitmap> freshArt = art(freshList, used);
            artCache.keySet().retainAll(used);
            Log.i("TvHome", "cards: " + used.size() + " pictures in "
                    + (SystemClock.elapsedRealtime() - began) + "ms");
            runOnUiThread(() -> {
                showDeck(plexDeck, freshList, freshArt, new ArrayList<Bitmap>());
                wireFocus();
            });
        }).start();
    }

    /** Composed pictures by address: a feed that changed one title fetches one picture, not twenty. */
    private final java.util.Map<String, Bitmap> artCache = new java.util.concurrent.ConcurrentHashMap<>();

    private List<Bitmap> art(List<Feed.Item> items, java.util.Set<String> used) {
        // Side by side: one at a time, a cold start waited on every picture in the feed.
        Bitmap[] out = new Bitmap[items.size()];
        java.util.stream.IntStream.range(0, out.length).parallel().forEach(i -> {
            Feed.Item it = items.get(i);
            boolean mark = !it.isStill() || it.image.isEmpty();
            String url = mark && !it.logo.isEmpty() ? it.logo : it.image;
            String key = mark + url;
            used.add(key);
            Bitmap b = artCache.get(key);
            if (b == null && !url.isEmpty()) {
                Bitmap raw = Net.image(url, 4000, 4000, 1, NOW_PIXELS);
                if (raw != null) {
                    b = CardArt.compose(raw, mark);
                    raw.recycle();
                }
                if (b != null) artCache.put(key, b);
            }
            out[i] = b;
        });
        return Arrays.asList(out);
    }

    /** Channel marks for the caption line: EPG icons are a couple of hundred pixels wide. */
    private List<Bitmap> badges(List<Feed.Item> items) {
        List<Bitmap> out = new ArrayList<>();
        for (Feed.Item it : items) {
            Bitmap b = it.badge.isEmpty() ? null
                    : Net.image(it.badge, 4000, 4000, 1, 60_000);
            out.add(b == null ? null : trimMark(b));
        }
        return out;
    }

    /**
     * Strip the transparent surround from a channel mark. EPG icons are padded very differently -
     * one of this guide's puts its whole logo in 33 of 150 rows - and the caption shows the mark,
     * not its margins. Returns the original when there is nothing worth cutting.
     */
    private static Bitmap trimMark(Bitmap b) {
        int w = b.getWidth(), h = b.getHeight();
        if (w < 4 || h < 4) return b;
        int[] px = new int[w * h];
        b.getPixels(px, 0, w, 0, 0, w, h);
        int left = w, right = -1, top = h, bottom = -1;
        for (int y = 0; y < h; y++) {
            int row = y * w;
            for (int x = 0; x < w; x++) {
                if ((px[row + x] >>> 24) < 24) continue;
                if (x < left) left = x;
                if (x > right) right = x;
                if (y < top) top = y;
                if (y > bottom) bottom = y;
            }
        }
        if (right <= left || bottom <= top) return b;
        if (left == 0 && top == 0 && right == w - 1 && bottom == h - 1) return b;
        return Bitmap.createBitmap(b, left, top, right - left + 1, bottom - top + 1);
    }

    /** A light plate behind a channel mark: EPG logos are drawn for white pages, not for glass. */
    private GradientDrawable markPlate() {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(6));
        g.setColor(0xF2FFFFFF);
        return g;
    }

    /** One deck at a time; an unchanged list keeps the frame that is already showing. */
    private void showDeck(Deck deck, List<Feed.Item> items, List<Bitmap> imgs,
                          List<Bitmap> badges) {
        if (deck == null) return;
        if (items.isEmpty()) {
            hideDeck(deck);
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (Bitmap b : imgs) sb.append(b == null ? '0' : '1');   // a late picture is a change too
        for (Feed.Item it : items) {
            sb.append(it.title).append('|').append(it.sub).append('|')
                    .append(it.start).append('|').append(it.image).append('|')
                    .append(it.logo).append('|').append(it.badge).append('|')
                    .append(it.until).append('|');
        }
        String next = sb.toString();
        deck.root.setVisibility(View.VISIBLE);
        if (next.equals(deck.sig)) {   // same list on screen: re-rendering would restart the crossfade
            deck.start();
            return;
        }
        deck.sig = next;
        deck.items.clear();
        deck.items.addAll(items);
        deck.images.clear();
        deck.images.addAll(imgs);
        deck.badges.clear();
        deck.badges.addAll(badges);
        deck.front = 0;
        deck.cur = 0;
        deck.render(0);
        deck.start();
    }

    private void stopNowRotation() {
        for (Deck dk : decks()) if (dk != null) handler.removeCallbacks(dk.tick);
    }

    /** Reads the resume feed; the row stays hidden until Down from the pill asks for it. */
    private void fetchKeep() {
        final String keepUrl = getString(R.string.keep_json_url);
        if (keepUrl.isEmpty()) return;
        new Thread(() -> {
            List<Feed.Item> items = Feed.continueWatching(
                    Feed.parse(Net.text(keepUrl, 4000, 4000, Net.MAX_JSON_BYTES)));
            runOnUiThread(() -> showContinue(items));
        }).start();
    }

    /**
     * The line under the title: the caption the feed already writes ("Sky Sport 2 · until 21:30",
     * "S6 · E4 · New episode"). Only when a live item has no caption is it built from channel and end.
     */
    private String nowMeta(Feed.Item it) {
        if (!it.sub.isEmpty()) return it.sub;
        if (!it.live()) return "";
        StringBuilder sb = new StringBuilder();
        if (!it.channel.isEmpty()) sb.append(it.channel);
        if (it.until > 0) {
            if (sb.length() > 0) sb.append(" \u00B7 ");
            sb.append("until ").append(Times.clockTime(it.until,
                    android.text.format.DateFormat.is24HourFormat(this),
                    java.time.ZoneId.systemDefault()));
        }
        return sb.toString();
    }

    private boolean expired(Feed.Item it) {
        return it.until > 0 && it.until <= System.currentTimeMillis() / 1000L;
    }

    private void startNowRotation() {
        for (Deck d : decks()) if (d != null) d.start();
    }

    /** Fade both cards together: they are a row, not two independent things. */
    private void fadeCards(float alpha, long ms) {
        for (Deck d : decks()) if (d != null) d.root.animate().alpha(alpha).setDuration(ms).withLayer().start();
    }

    private void hideNow() {
        for (Deck d : decks()) hideDeck(d);
    }

    private void hideDeck(Deck d) {
        d.sig = "";
        d.items.clear();
        d.images.clear();
        d.badges.clear();
        handler.removeCallbacks(d.tick);
        boolean had = d.root.isFocused();
        d.root.setVisibility(View.GONE);
        // A view that goes takes the cursor with it, to the first focusable: the status block.
        if (had && !dockCards.isEmpty()) dockCards.get(0).requestFocus();
        wireFocus();
    }

    // ---------------------------------------------------------------- dock pill

    /** One glass pill of real app icons; the cursor starts on the first, as it always has. */
    private View buildDockPill() {
        dockPillRow = new LinearLayout(this);
        dockPillRow.setOrientation(LinearLayout.HORIZONTAL);
        dockPillRow.setGravity(Gravity.CENTER_VERTICAL);
        dockPillRow.setClipChildren(false);
        dockPillRow.setClipToPadding(false);
        // The slots already carry 8dp of glow room above and below, so the pill's own vertical pad
        // is 8 less: the glass reads as 14dp of air while the pill stays 92dp tall.
        dockPillRow.setPadding(dp(HomeTheme.DOCK_PAD), dp(HomeTheme.DOCK_PAD_TOP),
                dp(HomeTheme.DOCK_PAD), dp(HomeTheme.DOCK_PAD_BOTTOM));
        GradientDrawable pillGlass = HomeTheme.glassPill(HomeTheme.DOCK_PILL_RADIUS,
                getResources().getDisplayMetrics().density);
        glasses.add(pillGlass);
        dockLight = new DockLight(getResources().getDisplayMetrics().density, HomeTheme.DOCK_PILL_RADIUS);
        dockPillRow.setBackground(new android.graphics.drawable.LayerDrawable(
                new Drawable[]{pillGlass, dockLight}));
        return dockPillRow;
    }

    /**
     * A dock slot: a 16:9 banner tile with the app's name under it, inside the glass pill. The
     * holder, not the tile, is the focus target, so the 1.08 lift never clips the glow.
     */
    private View dockTile(App app) {
        FrameLayout holder = new FrameLayout(this);
        holder.setId(View.generateViewId());
        holder.setFocusable(true);
        holder.setClickable(true);
        holder.setLongClickable(true);
        holder.setClipChildren(false);
        holder.setClipToPadding(false);
        // 3dp above, 9 below: the card sits lower in its slot, clear of the glass's top curve.
        holder.setPadding(dp(6), dp(3), dp(6), dp(9));
        holder.setTag(app);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setClipChildren(false);
        col.setClipToPadding(false);
        FrameLayout frame = new FrameLayout(this);
        frame.setClipChildren(false);
        final float density = getResources().getDisplayMetrics().density;
        // The tile carries the elevation: its rounded outline is what casts the focus shadow.
        final ImageView shadow = AppTile.shadow(this, density, HomeTheme.DOCK_W, HomeTheme.DOCK_H,
                HomeTheme.DOCK_ICON_RADIUS, app.color);
        frame.addView(shadow, AppTile.shadowParams(density));
        final FrameLayout tile = AppTile.dock(this, app, density);
        final View sheen = AppTile.sheen(this);
        tile.addView(sheen, new FrameLayout.LayoutParams(-1, -1));
        frame.addView(tile, new FrameLayout.LayoutParams(-1, -1));
        final View rim = AppTile.focusRim(this, density);
        rim.setAlpha(0f);
        frame.addView(rim, new FrameLayout.LayoutParams(-1, -1));
        col.addView(frame, new LinearLayout.LayoutParams(dp(HomeTheme.DOCK_W), dp(HomeTheme.DOCK_H)));

        TextView name = text(Typo.CAPTION, "sans-serif-medium", 0xCCFFFFFF);
        // setTextSize, not text(): the caption floor is 18sp and a dock label must stay a label.
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, HomeTheme.DOCK_NAME);
        name.setText(app.label);
        name.setSingleLine(true);
        name.setGravity(Gravity.CENTER);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        name.setShadowLayer(dp(6), 0, dp(1), 0x99000000);
        name.setTextColor(Color.WHITE);
        // tvOS names only the app under the cursor; the line keeps its height so nothing moves.
        name.setAlpha(0f);
        col.addView(name, llp(dp(HomeTheme.DOCK_W + 12), -2, 0, dp(HomeTheme.DOCK_NAME_GAP), 0, 0));

        holder.addView(col, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));

        holder.setOnFocusChangeListener((v, has) -> {
            lift(v, has, HomeTheme.DOCK_FOCUS_SCALE);
            shadow.animate().alpha(has ? 1f : 0f).setDuration(HomeTheme.MS_FOCUS).start();
            rim.animate().alpha(has ? 1f : 0f).setDuration(HomeTheme.MS_FOCUS).start();
            name.animate().alpha(has ? 1f : 0f).setDuration(HomeTheme.MS_FOCUS).start();
            if (has && motion())
                AppTile.sweep(sheen, tile.getWidth() > 0 ? tile.getWidth() : dp(HomeTheme.DOCK_W));
            else { sheen.animate().cancel(); sheen.setAlpha(0f); }
            if (!has) return;
            lastFocusedId = v.getId();
            focusPkg = app.pkg;
            glideTo(0);
        });
        holder.setOnClickListener(v -> {
            pressDip(v, HomeTheme.DOCK_FOCUS_SCALE);
            getSharedPreferences("launches", MODE_PRIVATE).edit()
                    .putLong(app.pkg, System.currentTimeMillis()).apply();
            zoomOpen(tile, app);
            boolean opened = openApp(app);
            if (!opened) { pressUndo(v, HomeTheme.DOCK_FOCUS_SCALE); clearVeil(true); }
        });
        holder.setOnLongClickListener(v -> { showAppMenu(v, app); return true; });
        return holder;
    }

    private View dockAppsSlot() {
        FrameLayout holder = new FrameLayout(this);
        holder.setId(View.generateViewId());
        holder.setFocusable(true);
        holder.setClickable(true);
        holder.setClipChildren(false);
        holder.setClipToPadding(false);
        holder.setPadding(dp(6), dp(3), dp(6), dp(9));   // the app slots' own shift

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setClipChildren(false);
        col.setClipToPadding(false);
        FrameLayout frame = new FrameLayout(this);
        frame.setClipChildren(false);
        final float density = getResources().getDisplayMetrics().density;
        final ImageView shadow = AppTile.shadow(this, density, HomeTheme.DOCK_H, HomeTheme.DOCK_H,
                HomeTheme.DOCK_ICON_RADIUS);
        frame.addView(shadow, AppTile.shadowParams(density));
        frame.addView(AppTile.appsMark(this, density), new FrameLayout.LayoutParams(-1, -1));
        final View rim = AppTile.focusRim(this, density);
        rim.setAlpha(0f);
        frame.addView(rim, new FrameLayout.LayoutParams(-1, -1));
        col.addView(frame, new LinearLayout.LayoutParams(dp(HomeTheme.DOCK_H), dp(HomeTheme.DOCK_H)));

        final TextView name = text(Typo.CAPTION, "sans-serif-medium", Color.WHITE);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, HomeTheme.DOCK_NAME);
        name.setText("All apps");
        name.setSingleLine(true);
        name.setGravity(Gravity.CENTER);
        name.setShadowLayer(dp(6), 0, dp(1), 0x99000000);
        name.setAlpha(0f);
        col.addView(name, llp(dp(HomeTheme.DOCK_H + 12), -2, 0, dp(HomeTheme.DOCK_NAME_GAP), 0, 0));
        holder.addView(col, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));

        holder.setOnFocusChangeListener((v, has) -> {
            lift(v, has, HomeTheme.DOCK_FOCUS_SCALE);
            shadow.animate().alpha(has ? 1f : 0f).setDuration(HomeTheme.MS_FOCUS).start();
            rim.animate().alpha(has ? 1f : 0f).setDuration(HomeTheme.MS_FOCUS).start();
            name.animate().alpha(has ? 1f : 0f).setDuration(HomeTheme.MS_FOCUS).start();
            if (has) lastFocusedId = v.getId();
        });
        holder.setOnClickListener(v -> {
            pressDip(v, HomeTheme.DOCK_FOCUS_SCALE);
            showAllApps();
        });
        return holder;
    }

    /** "All apps" is the grid that has always lived below the fold; this just takes you there. */
    private void showAllApps() {
        if (gridCards.isEmpty()) return;
        gridCards.get(0).requestFocus();
        // Land on the section, not on a card halfway down the page: the "Apps" heading stays
        // above the first row, so the grid reads as a page of apps, not a strip of cards that
        // starts nowhere. The focus listener has already asked for its own row; this wins.
        glideTo(Math.max(0, appsLabel.getTop() - dp(56)));
    }

    /** Opens a Plex item's own URI when the app accepts it, otherwise the app itself. */
    private void openItem(Feed.Item it) {
        if (!it.uri.isEmpty()) {
            Intent in = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(it.uri));
            if (!it.pkg.isEmpty()) in.setPackage(it.pkg);
            if (launch(in)) return;
        }
        if (!it.pkg.isEmpty()) openPackage(it.pkg);
    }

    // ---------------------------------------------------------------- continue watching

    private LinearLayout cwReveal, cwRow;
    private android.widget.HorizontalScrollView cwScroll;
    private final List<View> cwCards = new ArrayList<>();
    private boolean cwOpen;

    /**
     * The row above the pill: what is part-watched, side-scrolling, hidden at rest. Down from the
     * dock slides it up over a deeper floor; Up or Back puts it away and nothing else moves.
     */
    private LinearLayout buildContinue() {
        cwReveal = new LinearLayout(this);
        cwReveal.setOrientation(LinearLayout.VERTICAL);
        cwReveal.setClipChildren(false);
        cwReveal.setVisibility(View.GONE);

        TextView head = text(Typo.SECTION, "sans-serif-semibold", 0xF2FFFFFF);
        head.setText("Continue Watching");
        head.setShadowLayer(dp(10), 0, dp(1), 0x99000000);
        cwReveal.addView(head, llp(-2, -2, dp(HomeTheme.SAFE), 0, 0, dp(HomeTheme.CW_HEAD_GAP)));

        cwScroll = new android.widget.HorizontalScrollView(this);
        cwScroll.setHorizontalScrollBarEnabled(false);
        cwScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        cwScroll.setClipToPadding(false);
        cwScroll.setPadding(dp(HomeTheme.SAFE), 0, dp(HomeTheme.SAFE), 0);
        cwScroll.setFocusable(false);
        cwScroll.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
        cwRow = new LinearLayout(this);
        cwRow.setOrientation(LinearLayout.HORIZONTAL);
        cwRow.setClipChildren(false);   // or the focused tile's 1.06 scale is cut back to its slot
        cwScroll.addView(cwRow, new FrameLayout.LayoutParams(-2, -2));
        cwReveal.addView(cwScroll, llp(-1, dp(HomeTheme.CW_H), 0, 0, 0, 0));
        return cwReveal;
    }

    private void revealContinue() {
        if (cwOpen || cwCards.isEmpty()) return;
        cwOpen = true;
        cwReveal.setVisibility(View.VISIBLE);
        cwReveal.setTranslationY(dp(36));
        cwReveal.setAlpha(0f);
        cwReveal.animate().translationY(0f).alpha(1f)
                .setDuration(HomeTheme.MS_REVEAL)
                .setInterpolator(HomeTheme.ease()).withLayer().start();
        cwWash.setVisibility(View.VISIBLE);
        cwWash.animate().alpha(1f).setDuration(HomeTheme.MS_REVEAL).start();
        // The row is a layer, not a neighbour: the clock and the card fade back so nothing shows
        // through the tiles.
        if (statusBlock != null) statusBlock.animate().alpha(0.12f).setDuration(HomeTheme.MS_REVEAL).start();
        if (topActions != null) topActions.animate().alpha(0.12f).setDuration(HomeTheme.MS_REVEAL).start();
        fadeCards(0.12f, HomeTheme.MS_REVEAL);
        cwCards.get(0).requestFocus();
    }

    private void hideContinue() {
        if (!cwOpen) return;
        cwOpen = false;
        cwReveal.animate().translationY(dp(36)).alpha(0f).setDuration(HomeTheme.MS_REVEAL).withLayer()
                .withEndAction(() -> { if (!cwOpen) cwReveal.setVisibility(View.GONE); }).start();
        cwWash.animate().alpha(0f).setDuration(HomeTheme.MS_REVEAL)
                .withEndAction(() -> { if (!cwOpen) cwWash.setVisibility(View.GONE); }).start();
        if (statusBlock != null) statusBlock.animate().alpha(1f).setDuration(HomeTheme.MS_REVEAL).start();
        if (topActions != null) topActions.animate().alpha(1f).setDuration(HomeTheme.MS_REVEAL).start();
        fadeCards(1f, HomeTheme.MS_REVEAL);
    }

    /** Rebuilds only when the list really changed: every rebuild downloads its artwork again. */
    private void showContinue(List<Feed.Item> items) {
        if (items.isEmpty()) {
            hideContinue();
            cwRow.removeAllViews();
            cwCards.clear();
            cwSig = "";
            cwReveal.setVisibility(View.GONE);
            rememberCwCount(0);
            wireFocus();
            return;
        }
        StringBuilder sig = new StringBuilder();
        for (Feed.Item it : items) {
            sig.append(it.title).append('|').append(it.sub).append('|')
                    .append(it.image).append('|').append(it.progress).append('|');
        }
        if (sig.toString().equals(cwSig)) return;
        cwSig = sig.toString();
        cwRow.removeAllViews();
        cwCards.clear();
        for (int i = 0; i < items.size(); i++) {
            View tile = cwTile(items.get(i));
            // 16:9, not the image's own height: a MATCH_PARENT image inside a wrap-content frame
            // measures as tall as its source and drags the whole home screen up with it.
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                    dp(HomeTheme.CW_W), dp(HomeTheme.CW_H));
            p.setMargins(i == 0 ? 0 : dp(HomeTheme.CW_GAP), 0, 0, 0);
            cwRow.addView(tile, p);
            cwCards.add(tile);
        }
        rememberCwCount(items.size());
        wireFocus();
    }

    /** The cover draws skeletons only when the last known row was not empty. */
    private void rememberCwCount(int n) {
        getSharedPreferences("launcher", MODE_PRIVATE).edit().putInt("cw_count", n).apply();
    }

    /** Plex's own installed icon; no bundled brand file. Null when Plex is not installed. */
    private static Drawable plexIcon;

    private Drawable plexBadge() {
        if (plexIcon == null) {
            try {
                plexIcon = getPackageManager().getApplicationIcon("com.plexapp.android");
            } catch (Exception e) {
                return null;
            }
        }
        return plexIcon;
    }

    /** A 16:9 resume tile: backdrop, title, the one metadata line, and how far through. */
    private View cwTile(Feed.Item it) {
        // The rim belongs to a holder two dp larger than the artwork, so focus can never paint over
        // the progress bar at the bottom of the tile.
        FrameLayout holder = new FrameLayout(this);
        holder.setId(View.generateViewId());
        holder.setFocusable(true);
        holder.setClickable(true);
        holder.setTag(it);
        holder.setClipChildren(false);
        holder.setClipToPadding(false);
        holder.setPadding(dp(2), dp(2), dp(2), dp(2));
        final GradientDrawable rim = new GradientDrawable();
        rim.setCornerRadius(dp(HomeTheme.CW_RADIUS + 2));
        rim.setStroke(dp(1), HomeTheme.RIM);
        holder.setBackground(rim);

        FrameLayout card = new FrameLayout(this);
        card.setClipToOutline(true);
        card.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), dp(HomeTheme.CW_RADIUS));
            }
        });
        card.setBackgroundColor(0xFF14161C);
        final float density = getResources().getDisplayMetrics().density;
        final ImageView shadow = AppTile.shadow(this, density, HomeTheme.CW_W, HomeTheme.CW_H,
                HomeTheme.CW_RADIUS);
        holder.addView(shadow, AppTile.shadowParams(density));
        holder.addView(card, new FrameLayout.LayoutParams(-1, -1));

        int art = Cards.art(it.image, it.logo);
        if (art == Cards.IMAGE) {
            ImageView still = new ImageView(this);
            still.setScaleType(ImageView.ScaleType.CENTER_CROP);
            card.addView(still, new FrameLayout.LayoutParams(-1, -1));
            loadArt(still, it.image);
        } else if (art == Cards.LOGO) {   // no still: the show's own mark, contained
            ImageView mark = new ImageView(this);
            mark.setScaleType(ImageView.ScaleType.FIT_CENTER);
            mark.setPadding(dp(28), dp(12), dp(28), dp(36));
            mark.setAlpha(0.92f);
            card.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                    new int[]{0xFF2A2E38, 0xFF101116}));
            card.addView(mark, new FrameLayout.LayoutParams(-1, -1));
            loadArt(mark, it.logo);
        } else {
            card.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                    new int[]{HomeTheme.darken(0xFFE5A00D, 0.4f), 0xFF14161C}));
        }

        // Who it resumes in: Plex's own installed icon, top-left, with a shadow so it reads on any still.
        Drawable plex = plexBadge();
        if (plex != null) {
            FrameLayout badge = new FrameLayout(this);
            GradientDrawable bb = new GradientDrawable();
            bb.setCornerRadius(dp(8));
            bb.setColor(0x99000000);
            badge.setBackground(bb);
            badge.setElevation(dp(3));
            ImageView mark = new ImageView(this);
            mark.setImageDrawable(plex);
            mark.setScaleType(ImageView.ScaleType.FIT_CENTER);
            badge.addView(mark, new FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER));
            // Top-right: the title and metadata own the bottom-left of the tile.
            card.addView(badge, lp(dp(22), dp(22), Gravity.TOP | Gravity.END,
                    0, dp(10), dp(10), 0));
        }

        // The lower 55% only: enough for two lines of text over any still, no black band up top.
        View shade = new View(this);
        shade.setBackground(HomeTheme.vertical(
                new int[]{0x00000000, 0xB3000000, 0xD9000000}));
        card.addView(shade, lp(-1, (int) (dp(HomeTheme.CW_H) * HomeTheme.CW_SHADE),
                Gravity.BOTTOM, 0, 0, 0, 0));

        LinearLayout lines = new LinearLayout(this);
        lines.setOrientation(LinearLayout.VERTICAL);
        TextView title = text(Typo.BODY, "sans-serif-semibold", Color.WHITE);
        title.setText(it.title);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        title.setShadowLayer(dp(6), 0, dp(1), 0x99000000);   // a white still can still fight the gradient
        lines.addView(title);
        TextView meta = text(Typo.CAPTION, "sans-serif", 0xC7FFFFFF);
        meta.setText(it.sub);
        meta.setSingleLine(true);
        meta.setEllipsize(android.text.TextUtils.TruncateAt.END);
        lines.addView(meta);
        // Clear of the 4dp bar and its 12dp inset: the metadata is never printed over the progress.
        int below = HomeTheme.PROGRESS_INSET + HomeTheme.PROGRESS_H + 4;
        card.addView(lines, lp(-1, -2, Gravity.BOTTOM, dp(12), 0, dp(12), dp(below)));

        if (it.progress > 0) {
            int track = dp(HomeTheme.CW_W) - dp(HomeTheme.PROGRESS_INSET) * 2;
            View groove = new View(this);
            GradientDrawable gg = new GradientDrawable();
            gg.setCornerRadius(dp(2));
            gg.setColor(0x40FFFFFF);
            groove.setBackground(gg);
            card.addView(groove, lp(track, dp(HomeTheme.PROGRESS_H), Gravity.BOTTOM,
                    dp(HomeTheme.PROGRESS_INSET), 0, dp(HomeTheme.PROGRESS_INSET), dp(HomeTheme.PROGRESS_INSET)));
            View bar = new View(this);
            GradientDrawable fb = new GradientDrawable();
            fb.setCornerRadius(dp(2));
            fb.setColor(0xFFFFFFFF);
            bar.setBackground(fb);
            card.addView(bar, lp(Math.max(dp(4), (int) (track * Math.min(1.0, it.progress))),
                    dp(HomeTheme.PROGRESS_H), Gravity.BOTTOM | Gravity.START,
                    dp(HomeTheme.PROGRESS_INSET), 0, 0, dp(HomeTheme.PROGRESS_INSET)));
        }

        // The dock's focus language: a light 1dp edge, a dropped shadow and one sheen across.
        final View sheen = AppTile.sheen(this);
        card.addView(sheen, new FrameLayout.LayoutParams(-1, -1));
        holder.setOnFocusChangeListener((v, has) -> {
            rim.setStroke(dp(1), has ? HomeTheme.FOCUS_RIM : HomeTheme.RIM);
            // A property animator on the holder never showed inside the scroll view (the rim moved,
            // the tile did not), so the scale is stepped by hand - but stepped at MS_FOCUS, not cut:
            // this row used to snap where the dock springs, and beside it that reads as another app.
            float s = has ? HomeTheme.CW_FOCUS_SCALE : 1f;
            if (motion()) {
                springScale(v, s);
            } else {
                v.setScaleX(s);
                v.setScaleY(s);
            }
            shadow.animate().alpha(has ? 1f : 0f).setDuration(HomeTheme.MS_FOCUS).start();
            if (has && motion())
                AppTile.sweep(sheen, card.getWidth() > 0 ? card.getWidth() : dp(HomeTheme.CW_W));
            else { sheen.animate().cancel(); sheen.setAlpha(0f); }
            if (has) {
                lastFocusedId = v.getId();
                cwScroll.smoothScrollTo(Math.max(0, v.getLeft() - dp(HomeTheme.SAFE)), 0);
            }
        });
        holder.setOnClickListener(v -> openItem(it));
        return holder;
    }

    /** Artwork arrives off the main thread; a missing image costs the picture, not the row. */
    private void loadArt(ImageView into, String url) {
        if (url.isEmpty()) return;
        new Thread(() -> {
            final Bitmap bm = Net.image(url, 4000, 4000, 1, Net.MAX_PANEL_PIXELS);
            if (bm != null) runOnUiThread(() -> fadeInto(into, bm));
        }).start();
    }

    /**
     * A picture that arrives after its view does fades in. It used to be assigned between two
     * frames, which on a Plex still is the most visible jolt left on the screen.
     */
    private void fadeInto(ImageView into, Bitmap bm) {
        float target = into.getAlpha() > 0f ? into.getAlpha() : 1f;   // a logo may carry its own
        into.animate().cancel();
        into.setAlpha(0f);
        into.setImageBitmap(bm);
        into.animate().alpha(target).setDuration(HomeTheme.MS_REVEAL).withLayer().start();
    }

    // ---------------------------------------------------------------- full-screen settings

    // ---------------------------------------------------------------- settings

    private final List<View> settingsRows = new ArrayList<>();
    /** The scrolling Settings list, so a focused row can be lifted clear of the sheet's foot. */
    private android.widget.ScrollView settingsScroll;
    /** The Network row's second line, kept live so the sheet does not show a stale name. */
    private TextView settingsNet;

    private FrameLayout buildSettingsPage() {
        FrameLayout page = new FrameLayout(this);
        // The photo still shows a little behind the sheet, so the glass has something to sit on.
        page.setBackgroundColor(0x9E000000);
        page.setVisibility(View.GONE);
        page.setClickable(true);
        page.setOnClickListener(v -> hideSettings());

        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setPadding(dp(28), dp(24), dp(28), dp(20));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(24));
        // The same lit pane as the dock and the Home Assistant sheet: a highlight on the top
        // edge, a tinted body and a shaded foot, not one flat dark rectangle.
        HomeTheme.fillGlass(bg, 0xF00E0E10);
        bg.setStroke(dp(1), 0x14FFFFFF);
        sheet.setBackground(bg);
        sheet.setClickable(true);   // a click on the sheet is not a click outside it
        sheet.setOnClickListener(v -> { });

        TextView title = text(28, "sans-serif-light", Color.WHITE);
        title.setText("Settings");
        sheet.addView(title);
        TextView hint = text(Typo.CAPTION, "sans-serif", HomeTheme.TEXT_60);
        hint.setText((deviceName.isEmpty() ? "" : deviceName + " \u00b7 ") + "TV Home " + version());
        sheet.addView(hint, llp(-2, -2, 0, dp(2), 0, dp(18)));
        // A quiet rule marks where the fixed header ends and the scrolling list begins, so a
        // half-row at the top reads as a list edge rather than as a clipped row.
        View listRule = new View(this);
        listRule.setBackgroundColor(0x14FFFFFF);
        sheet.addView(listRule, llp(-1, dp(1), 0, 0, 0, dp(8)));

        LinearLayout rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        settingsRows.clear();
        settingsValues.clear();

        rows.addView(settingsHeader("TV and network"), llp(-1, -2, dp(16), dp(14), dp(16), dp(2)));
        View netRow = settingsRow(isEthernet() ? R.drawable.ic_ethernet : R.drawable.ic_wifi,
                "Network", netLabel, "", v -> openWifiSettings());
        settingsNet = (TextView) ((ViewGroup) ((ViewGroup) netRow).getChildAt(1)).getChildAt(1);
        rows.addView(netRow);
        if (hasPassthroughInputs()) {
            rows.addView(settingsRow(R.drawable.ic_aerial, "Inputs", "Switch HDMI source", "", v -> {
                hideSettings();
                showInputs(v);
            }));
        }
        rows.addView(settingsHeader("Home screen"), llp(-1, -2, dp(16), dp(14), dp(16), dp(2)));
        rows.addView(choiceRow(R.drawable.ic_scene, WALLPAPER_ROW, "OK for the next photo",
                () -> (Math.max(0, wallIndex) + 1) + " of " + wallpapers.length, this::nextWallpaper));
        rows.addView(resetRow());
        rows.addView(choiceRow(R.drawable.ic_house, "Back up settings", "Main row and switches",
                this::backupAge, this::backUp));
        rows.addView(restoreRow());
        rows.addView(choiceRow(R.drawable.ic_rain, "Weather and time of day", "Rain, dusk and night over the photo",
                () -> onOff(fxOn), () -> {
                    fxOn = !fxOn;
                    savePref("weather_fx", fxOn);
                    applyWeatherFx();
                }));
        rows.addView(choiceRow(R.drawable.ic_wind, "Motion", "Tilt, parallax and launch zoom",
                () -> motionFull ? "Full" : "Reduced", () -> {
                    motionFull = !motionFull;
                    savePref("motion_full", motionFull);
                    if (!motionFull && wallFront != null) {   // put the photo back before it stops following
                        wallFront.setTranslationX(0f);
                        wallFront.setTranslationY(0f);
                    }
                }));
        rows.addView(choiceRow(R.drawable.ic_bell, "Navigation sounds", "A tick as the cursor moves",
                () -> onOff(soundsOn), () -> {
                    soundsOn = !soundsOn;
                    savePref("nav_sounds", soundsOn);
                    if (soundsOn) Clicks.select();
                }));
        rows.addView(choiceRow(R.drawable.ic_battery, "Battery power sign", "What a positive figure means",
                () -> batteryPositive() ? "Charging" : "Discharging", () -> {
                    savePref("bat_positive_charging", !batteryPositive());
                    // Re-read the snapshot so the line changes under the cursor, not on the next poll.
                    if (lastHa != null) applyStatus(lastHa, lastHa.optJSONObject("ages"));
                }));
        rows.addView(settingsHeader("Rest"), llp(-1, -2, dp(16), dp(14), dp(16), dp(2)));
        rows.addView(choiceRow(R.drawable.ic_calendar, "Screensaver", "When Home sits idle",
                () -> "After " + saverMinutes() + " min", () -> {
                    int m = saverMinutes();
                    getSharedPreferences("launcher", MODE_PRIVATE).edit()
                            .putInt("saver_min", m < 5 ? 5 : m < 10 ? 10 : m < 20 ? 20 : 3).apply();
                    kickIdle();
                }));
        rows.addView(settingsRow(R.drawable.ic_play, "Start screensaver", "Show the paintings now", "", v -> {
            hideSettings();
            startActivity(new Intent(this, ClockSaverActivity.class));
        }));
        rows.addView(choiceRow(R.drawable.ic_light, "Dim at night", "Screensaver, 10 pm to 6 am",
                () -> onOff(saverDims(this)), () -> savePref("saver_dim", !saverDims(this))));
        rows.addView(choiceRow(R.drawable.ic_wind, "Soundscape", "Background sound",
                () -> Noise.KINDS[Soundscape.current()],
                () -> Soundscape.play((Soundscape.current() + 1) % Noise.KINDS.length)));
        rows.addView(settingsRow(R.drawable.ic_power, "Screen dark", "Sound keeps playing", "", v -> {
            hideSettings();
            startActivity(new Intent(this, DarkActivity.class));
        }));
        rows.addView(settingsHeader("Amazon"), llp(-1, -2, dp(16), dp(14), dp(16), dp(2)));
        rows.addView(settingsRow(R.drawable.ic_home, "Check for updates", "Fire OS software", "",
                v -> openSystemUpdate()));
        rows.addView(settingsRow(R.drawable.ic_settings, "Amazon settings", "Display, apps, device", "",
                v -> openFullSettings()));
        // Ten rows are taller than a 1080p screen: the list scrolls under a fixed title, and the
        // ScrollView brings the focused row into view by itself.
        android.widget.ScrollView rowsScroll = new android.widget.ScrollView(this);
        rowsScroll.setVerticalScrollBarEnabled(false);
        rowsScroll.setFocusable(false);
        // Air above the first row and below the last: a focused row at either end used to sit
        // flush against the scroll window and read as cut off.
        rowsScroll.setClipToPadding(false);
        // Air below the last row, so a focused row scrolls clear of the sheet's foot. No fade:
        // the dark band at the bottom read as a shadow, not as a hint.
        rowsScroll.setPadding(0, dp(4), 0, dp(28));
        rowsScroll.addView(rows, new FrameLayout.LayoutParams(-1, -2));
        sheet.addView(rowsScroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        settingsScroll = rowsScroll;
        wireSettingsFocus();

        page.addView(sheet, lp(dp(540), -1, Gravity.CENTER, 0, dp(28), 0, dp(28)));
        return page;
    }

    /** A quiet group name in the Settings list. It takes no focus, so the D-pad steps over it. */
    private View settingsHeader(String label) {
        TextView t = text(Typo.CAPTION, "sans-serif-medium", HomeTheme.TEXT_60);
        t.setText(label.toUpperCase(Locale.US));
        t.setLetterSpacing(0.08f);
        t.setFocusable(false);
        return t;
    }

    /** One row: its mark, its name over a line that says what it does, and its value at the right. */
    private View settingsRow(int icon, String label, String sub, String value, View.OnClickListener click) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setFocusable(true);
        row.setClickable(true);
        row.setId(View.generateViewId());
        row.setPadding(dp(16), dp(10), dp(16), dp(10));
        final GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(12));
        bg.setColor(Color.TRANSPARENT);
        row.setBackground(bg);
        ImageView mark = new ImageView(this);
        mark.setImageResource(icon);
        mark.setImageTintList(android.content.res.ColorStateList.valueOf(HomeTheme.TEXT_70));
        row.addView(mark, llp(dp(22), dp(22), 0, 0, dp(16), 0));
        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        TextView t = text(20, "sans-serif-medium", Color.WHITE);
        t.setText(label);
        t.setSingleLine(true);
        words.addView(t);
        TextView s = text(Typo.CAPTION, "sans-serif", HomeTheme.TEXT_60);
        s.setText(sub);
        s.setSingleLine(true);
        s.setEllipsize(android.text.TextUtils.TruncateAt.END);
        words.addView(s, llp(-1, -2, 0, dp(2), 0, 0));
        row.addView(words, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView val = text(Typo.CAPTION, "sans-serif-medium", HomeTheme.TEXT_70);
        val.setSingleLine(true);
        showValue(val, value);
        row.addView(val, llp(-2, -2, dp(16), 0, 0, 0));
        row.setTag(val);
        row.setOnFocusChangeListener((v, has) -> {
            // A quiet fill, no outline: the hairline read as a box drawn around the row.
            bg.setColor(has ? 0x2BFFFFFF : Color.TRANSPARENT);
            mark.setImageTintList(android.content.res.ColorStateList.valueOf(has ? Color.WHITE : HomeTheme.TEXT_70));
            // Choosing a photo needs to see it: the dark behind the sheet lifts on that row alone.
            if (settingsPage != null) settingsPage.setBackgroundColor(
                    has && WALLPAPER_ROW.equals(label) ? 0x26000000 : 0x9E000000);
            if (has) keepSettingsRowVisible(row);
        });
        row.setOnClickListener(click);
        settingsRows.add(row);
        return row;
    }

    private static final String WALLPAPER_ROW = "Wallpaper";

    /** On is a lit pill and Off a dark one, so a switch reads from the couch; any other value is words. */
    private void showValue(TextView v, String value) {
        v.setText(value);
        boolean on = "On".equals(value), pill = on || "Off".equals(value);
        GradientDrawable bg = null;
        if (pill) {
            bg = new GradientDrawable();
            bg.setCornerRadius(dp(14));
            bg.setColor(on ? 0xFF2E9E4F : 0x24FFFFFF);
        }
        v.setBackground(bg);
        v.setPadding(dp(pill ? 12 : 0), dp(pill ? 3 : 0), dp(pill ? 12 : 0), dp(pill ? 3 : 0));
        v.setTextColor(on ? Color.WHITE : HomeTheme.TEXT_70);
    }

    /** A row whose value OK steps through; what it shows is always read back, never assumed. */
    private View choiceRow(int icon, String label, String sub,
                           java.util.function.Supplier<String> value, Runnable next) {
        View row = settingsRow(icon, label, sub, value.get(), v -> {
            next.run();
            showValue((TextView) v.getTag(), value.get());
        });
        settingsValues.add(() -> showValue((TextView) row.getTag(), value.get()));
        return row;
    }

    /** The main row and hidden apps, back as they came. OK twice: it throws away the viewer's own order. */
    private View resetRow() {
        final long[] armed = new long[1];
        return choiceRow(R.drawable.ic_apps, "Main row", "Bring back the default apps", () -> {
            if (layoutPrefs(this).getAll().isEmpty()) return "Default";
            return SystemClock.elapsedRealtime() < armed[0] ? "OK again to reset" : "Yours";
        }, () -> {
            if (layoutPrefs(this).getAll().isEmpty()) return;
            if (SystemClock.elapsedRealtime() >= armed[0]) {
                armed[0] = SystemClock.elapsedRealtime() + 4000;
                handler.postDelayed(this::refreshSettingsValues, 4100);
                return;
            }
            armed[0] = 0;
            View here = getCurrentFocus();
            layoutPrefs(this).edit().clear().commit();
            buildApps();
            if (here != null) here.requestFocus();   // the rebuild puts the cursor on the dock
        });
    }

    private static final int ASK_STORAGE = 7;

    private String backupAge() {
        long at = Backup.savedAt();
        return at == 0 ? "Never" : new java.text.SimpleDateFormat("d MMM yyyy", Locale.US).format(new java.util.Date(at));
    }

    private void backUp() {
        String write = android.Manifest.permission.WRITE_EXTERNAL_STORAGE;
        String read = android.Manifest.permission.READ_EXTERNAL_STORAGE;   // writing needs both
        if (checkSelfPermission(write) != PackageManager.PERMISSION_GRANTED
                || checkSelfPermission(read) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[] {read, write}, ASK_STORAGE);
            return;
        }
        say(Backup.save(this) ? "Saved to Download/TVHome" : "Could not save the settings");
        refreshSettingsValues();   // the row below stops saying there is no backup
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] asked, int[] granted) {
        if (code != ASK_STORAGE) return;
        if (granted.length > 1 && granted[0] == PackageManager.PERMISSION_GRANTED
                && granted[1] == PackageManager.PERMISSION_GRANTED) backUp();
        else say("Allow storage to back up the settings");
        refreshSettingsValues();
    }

    private void say(String words) {
        android.widget.Toast.makeText(this, words, android.widget.Toast.LENGTH_LONG).show();
    }

    /** OK twice, like the reset: it replaces what is on the screen now. */
    private View restoreRow() {
        final long[] armed = new long[1];
        return choiceRow(R.drawable.ic_calendar, "Restore settings", "From the last backup", () -> {
            if (Backup.savedAt() == 0) return "No backup";
            return SystemClock.elapsedRealtime() < armed[0] ? "OK again to restore" : "";
        }, () -> {
            if (Backup.savedAt() == 0) return;
            if (SystemClock.elapsedRealtime() >= armed[0]) {
                armed[0] = SystemClock.elapsedRealtime() + 4000;
                handler.postDelayed(this::refreshSettingsValues, 4100);
                return;
            }
            armed[0] = 0;
            if (!Backup.restore(this)) { say("Could not read the backup"); return; }
            readSwitches();
            applyWeatherFx();
            kickIdle();
            wallIndex = getPreferences(MODE_PRIVATE).getInt("wallpaper", 0) - 1;   // the next one is the saved one
            if (wallIndex < 0) wallIndex = wallpapers.length - 1;
            nextWallpaper();
            if (lastHa != null) applyStatus(lastHa, lastHa.optJSONObject("ages"));
            View here = getCurrentFocus();
            buildApps();
            if (here != null) here.requestFocus();   // the rebuild puts the cursor on the dock
            refreshSettingsValues();
            say("Settings restored");
        });
    }

    private void readSwitches() {
        SharedPreferences p = getSharedPreferences("launcher", MODE_PRIVATE);
        soundsOn = p.getBoolean("nav_sounds", true);
        motionFull = p.getBoolean("motion_full", true);
        fxOn = p.getBoolean("weather_fx", true);
    }

    private final List<Runnable> settingsValues = new ArrayList<>();

    private void refreshSettingsValues() {
        for (Runnable r : settingsValues) r.run();
    }

    private static String onOff(boolean on) {
        return on ? "On" : "Off";
    }

    private void savePref(String key, boolean value) {
        getSharedPreferences("launcher", MODE_PRIVATE).edit().putBoolean(key, value).apply();
    }

    private boolean batteryPositive() {
        return getSharedPreferences("launcher", MODE_PRIVATE)
                .getBoolean("bat_positive_charging", Batteries.DEFAULT_POSITIVE_IS_CHARGING);
    }

    private int saverMinutes() {
        return getSharedPreferences("launcher", MODE_PRIVATE).getInt("saver_min", 3);
    }

    static boolean saverDims(Context c) {
        return c.getSharedPreferences("launcher", MODE_PRIVATE).getBoolean("saver_dim", true);
    }

    private String version() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return "";
        }
    }

    /**
     * The mood of the home screen: a wash over the wallpaper that follows the sun, and rain while it
     * is raining. A colour change takes four seconds, so dusk arrives rather than switches on.
     */
    private void applyWeatherFx() {
        if (todVeil == null) return;
        long now = System.currentTimeMillis() / 1000L;
        long rise = fxRise, set = fxSet;
        String cond = fxCond;
        switch (fxPreview) {
            case "night":  rise = now + 6 * 3600; set = now + 18 * 3600; break;
            case "dawn":   rise = now + 900;      set = now + 14 * 3600; break;
            case "golden": rise = now + 14 * 3600; set = now + 1500;     break;
            case "dusk":   rise = now + 14 * 3600; set = now + 60;       break;
            case "rain":   cond = "rainy"; break;
            case "pour":   cond = "pouring"; break;
            case "storm":  cond = "lightning rainy"; break;
            default: break;
        }
        int target = fxOn ? TimeOfDay.tint(now, rise, set) : 0;
        if (target != todColor) {
            if (todAnim != null) todAnim.cancel();
            final int from = todColor;
            todColor = target;
            if (!visible) {
                todVeil.setBackgroundColor(target);
            } else {
                todAnim = ValueAnimator.ofObject(new ArgbEvaluator(), from, target);
                todAnim.setDuration(4000);
                todAnim.addUpdateListener(a -> todVeil.setBackgroundColor((Integer) a.getAnimatedValue()));
                todAnim.start();
            }
        }
        boolean wet = fxOn && visible && TimeOfDay.raining(cond);
        rain.setRain(wet, TimeOfDay.drops(cond));
        rain.setStorm(wet && TimeOfDay.stormy(cond));
    }

    private void showSettings() {
        if (settingsPage == null) return;
        hideContinue();
        settingsShown = true;
        refreshSettingsValues();
        // A list left at its foot from the last visit must greet the viewer at the top again.
        if (settingsScroll != null) settingsScroll.scrollTo(0, 0);
        settingsPage.setVisibility(View.VISIBLE);
        settingsPage.setAlpha(0f);
        settingsPage.animate().alpha(1f).setDuration(HomeTheme.MS_REVEAL).withLayer().start();
        // The sheet rises into place a beat behind the dark, like a tvOS sheet, not a light switch.
        View sheet = settingsPage.getChildAt(0);
        sheet.setTranslationY(dp(36));
        sheet.animate().translationY(0).setInterpolator(HomeTheme.settle())
                .setDuration(HomeTheme.MS_REVEAL + 80).start();
        scroll.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        if (!settingsRows.isEmpty()) settingsRows.get(0).requestFocus();
    }

    /**
     * One D-pad chain down the Settings list. The ScrollView's own focus search can leave the
     * last row out, and its reveal scroll stops at the physical edge: the focused row then sits
     * half under the sheet's foot. This keeps the cursor in the list and gives every row air.
     */
    private void wireSettingsFocus() {
        for (int i = 0; i < settingsRows.size(); i++) {
            View row = settingsRows.get(i);
            row.setNextFocusUpId(i > 0 ? settingsRows.get(i - 1).getId() : row.getId());
            row.setNextFocusDownId(i + 1 < settingsRows.size() ? settingsRows.get(i + 1).getId() : row.getId());
            row.setNextFocusLeftId(row.getId());
            row.setNextFocusRightId(row.getId());
        }
    }

    /** Scrolls a focused Settings row fully inside the list, with the list's own air below it. */
    private void keepSettingsRowVisible(View row) {
        if (settingsScroll == null) return;
        settingsScroll.post(() -> {
            View child = settingsScroll.getChildAt(0);
            int h = settingsScroll.getHeight();
            if (child == null || h <= 0 || row.getHeight() <= 0) return;
            int padTop = settingsScroll.getPaddingTop();
            int padBottom = settingsScroll.getPaddingBottom();
            int max = Math.max(0, child.getHeight() + padTop + padBottom - h);
            int top = row.getTop() + child.getTop();
            int bottom = top + row.getHeight();
            int y = settingsScroll.getScrollY();
            int target = y;
            if (top - dp(6) < y + padTop) {
                target = top - padTop - dp(6);
            } else if (bottom + dp(6) > y + h - padBottom) {
                target = bottom - h + padBottom + dp(6);
            }
            target = Math.max(0, Math.min(max, target));
            if (target != y) settingsScroll.smoothScrollTo(0, target);
        });
    }

    /** False from the moment Settings starts closing, so a quick reopen survives the fade. */
    private boolean settingsShown;

    private void hideSettings() {
        if (settingsPage == null || settingsPage.getVisibility() != View.VISIBLE) return;
        // Sinks and fades; GONE only at the end, but focus comes home at once.
        settingsShown = false;
        settingsPage.getChildAt(0).animate().translationY(dp(24)).setInterpolator(HomeTheme.ease())
                .setDuration(HomeTheme.MS_FOCUS).start();
        settingsPage.animate().alpha(0f).setDuration(HomeTheme.MS_FOCUS).withLayer()
                .withEndAction(() -> { if (!settingsShown) settingsPage.setVisibility(View.GONE); }).start();
        scroll.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
        if (actionSettings != null) actionSettings.requestFocus();   // back to where it was opened
    }

    // ---------------------------------------------------------------- Home Assistant panel

    private static final int HA_PANEL_W_DP = HomeTheme.HA_W;   // 35% of a 960dp screen
    private boolean haOpen;
    private View haScrim;

    /** The detail panel: a glass sheet that slides in from the right, over the home screen. */
    private View buildHaPanel() {
        haPanel = new LinearLayout(this);
        haPanel.setOrientation(LinearLayout.VERTICAL);
        // The vertical padding is deliberately uneven: the hero's cap leaves more air above it than
        // its digits occupy, so an even 16/16 reads as a block sitting high in the glass.
        haPanel.setPadding(dp(24), dp(18), dp(24), dp(6));
        haFrost = new Frost(haPanel, dp(24), Math.max(1, dp(1)));
        haPanel.setBackground(haFrost);
        // No elevation: on API 28 the shadow of a rounded sheet is drawn as a plain rectangle, which
        // showed up as a hard dark strip down the panel's left edge (and never matched the corners).
        haPanel.setFocusable(true);
        haPanel.setClickable(true);
        haPanel.setId(View.generateViewId());
        haPanel.setVisibility(View.GONE);
        haPanel.setOnClickListener(v -> closeHa());

        haBig = text(Typo.HERO, "sans-serif-light", Color.WHITE);   // the screen's ceiling
        Typo.numbers(haBig);
        haPanel.addView(haBig);

        haSub = text(Typo.BODY, "sans-serif-medium", 0xE6FFFFFF);
        haSub.setSingleLine(true);
        haSub.setEllipsize(android.text.TextUtils.TruncateAt.END);
        haPanel.addView(haSub);
        haWeek = new WeekRow(this, 16f, Typo.CAPTION, false);
        haPanel.addView(haWeek, llp(-1, -2, 0, dp(10), 0, 0));

        View rule = new View(this);
        rule.setBackgroundColor(0x1FFFFFFF);
        haPanel.addView(rule, llp(-1, dp(1), 0, dp(10), 0, dp(8)));

        // Quick actions: up to four pressable commands from the snapshot (plus the PS5 webhook).
        // The strip is empty and hidden until the snapshot actually offers something to press.
        haActions = new LinearLayout(this);
        haActions.setOrientation(LinearLayout.VERTICAL);
        haActions.setClipChildren(false);
        haActions.setVisibility(View.GONE);
        haPanel.addView(haActions, llp(-1, -2, 0, 0, 0, dp(8)));

        haEnergyCard = buildEnergyCard();
        // Wrap the card around its contents: a two-line energy line plus the spark strip is
        // taller than a fixed 108dp on some font scales, and a clipped curve reads as a bug.
        haPanel.addView(haEnergyCard, llp(-1, -2, 0, 0, 0, dp(8)));

        // One row of three bigger tiles instead of six small ones: inside, air con, bins.
        final float[] weights = {1f, 0.9f, 1.45f};
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        for (int c = 0; c < 3; c++) {
            View tile = haTile(c);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, weights[c]);
            p.setMargins(c == 0 ? 0 : dp(8), 0, 0, 0);
            row.addView(tile, p);
        }
        haTileRow = row;
        haPanel.addView(row, llp(-1, -2, 0, 0, 0, dp(8)));

        // The weather outside, in the sheet's own line style: wind and humidity, then the sun.
        haWeather = text(Typo.CAPTION, "sans-serif", 0xF2FFFFFF);
        haWeatherRow = haLine(R.drawable.ic_wind, haWeather, 1);
        haPanel.addView(haWeatherRow, llp(-1, -2, 0, dp(4), 0, 0));
        haSun = text(Typo.CAPTION, "sans-serif", 0xF2FFFFFF);
        haSunRow = haLine(R.drawable.ic_sun, haSun, 1);
        haPanel.addView(haSunRow, llp(-1, -2, 0, dp(4), 0, 0));
        haRain = text(Typo.CAPTION, "sans-serif", 0xF2FFFFFF);
        haRainRow = haLine(R.drawable.ic_rain, haRain, 2);
        haPanel.addView(haRainRow, llp(-1, -2, 0, dp(4), 0, 0));
        haNext = text(Typo.CAPTION, "sans-serif", 0xF2FFFFFF);
        haNextRow = haLine(R.drawable.ic_calendar, haNext, 1);   // one line: the ellipsis, not a wrap
        haPanel.addView(haNextRow, llp(-1, -2, 0, dp(4), 0, 0));
        haPeople = text(Typo.CAPTION, "sans-serif", 0xF2FFFFFF);
        haPeopleRow = haLine(R.drawable.ic_person, haPeople, 1);
        haPanel.addView(haPeopleRow, llp(-1, -2, 0, dp(4), 0, 0));
        return haPanel;
    }

    /**
     * One wide energy card: what the roof is making now, the battery and the house beside it, and
     * the day's generation underneath. A sparkline of the last day runs through the glass; the
     * first hours after a boot simply have no line until enough readings exist.
     */
    private LinearLayout buildEnergyCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(16));
        bg.setColor(0x1FFFFFFF);
        bg.setStroke(Math.max(1, Math.round(getResources().getDisplayMetrics().density)), 0x24FFFFFF);
        card.setBackground(bg);
        card.setPadding(dp(12), dp(7), dp(12), dp(5));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        haEnergyLabel = text(Typo.CAPTION, "sans-serif-medium", HA_LABEL);
        top.addView(haEnergyLabel);
        haEnergyValue = text(26, "sans-serif-semibold", Color.WHITE);
        Typo.numbers(haEnergyValue);
        haEnergyValue.setSingleLine(true);
        haEnergyValue.setEllipsize(android.text.TextUtils.TruncateAt.END);
        // The headline has the whole row now: the day's total moved to the lines below, where it
        // cannot touch the live figure.
        LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(0, -2, 1f);
        vp.leftMargin = dp(8);
        top.addView(haEnergyValue, vp);
        card.addView(top);

        // The curve gets its own strip under the words, so it is a shape to read at a glance
        // instead of a faint scratch through the numbers.
        haEnergySub = text(Typo.CAPTION, "sans-serif", HA_LABEL);
        haEnergySub.setMaxLines(2);
        haEnergySub.setEllipsize(android.text.TextUtils.TruncateAt.END);
        card.addView(haEnergySub, llp(-1, -2, 0, dp(2), 0, 0));
        haSpark = new Spark(this);
        card.addView(haSpark, llp(-1, dp(22), 0, dp(2), 0, 0));
        haDay = new DayGraph(this);
        haDay.setVisibility(View.GONE);
        card.addView(haDay, llp(-1, dp(40), 0, dp(4), 0, dp(4)));
        return card;
    }

    /** One cell of the sheet: icon over a big value over its label. */
    private View haTile(int i) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        ImageView icon = new ImageView(this);
        icon.setImageResource(HA_ICONS[i]);
        icon.setImageTintList(android.content.res.ColorStateList.valueOf(HA_LABEL));
        box.addView(icon, new LinearLayout.LayoutParams(dp(18), dp(18)));
        TextView value = text(22, "sans-serif-semibold", Color.WHITE);
        value.setGravity(Gravity.CENTER);
        value.setSingleLine(true);
        value.setEllipsize(android.text.TextUtils.TruncateAt.END);
        value.setIncludeFontPadding(false);
        Typo.numbers(value);
        LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(-1, -2);
        vp.setMargins(0, dp(3), 0, 0);
        box.addView(value, vp);
        TextView label = text(Typo.CAPTION, "sans-serif", HA_LABEL);
        label.setSingleLine(true);
        label.setEllipsize(android.text.TextUtils.TruncateAt.END);
        label.setGravity(Gravity.CENTER);
        label.setIncludeFontPadding(false);
        label.setText(HA_LABELS[i]);
        box.addView(label, new LinearLayout.LayoutParams(-1, -2));
        haTileBox[i] = box;
        haTileValue[i] = value;
        haTileLabel[i] = label;
        haTileIcon[i] = icon;
        return box;
    }

    /** OK on the status block opens the sheet; it takes focus so the D-pad cannot wander behind it. */
    private void openHa() {
        if (haPanel == null || haOpen) return;
        haOpen = true;
        // A panel that can be acted on is worth polling quickly: one change on a phone should show
        // here before the viewer looks back up.
        handler.removeCallbacks(haPoll);
        handler.post(haPoll);
        stopNowRotation();
        hideContinue();
        haScrim.setVisibility(View.VISIBLE);
        haScrim.animate().alpha(1f).setDuration(HomeTheme.MS_REVEAL).start();
        // The clock and the card would otherwise be legible through the sheet's top edge.
        if (statusBlock != null) statusBlock.animate().alpha(0f).setDuration(HomeTheme.MS_REVEAL).start();
        if (topActions != null) topActions.animate().alpha(0f).setDuration(HomeTheme.MS_REVEAL).start();
        fadeCards(0f, HomeTheme.MS_REVEAL);
        if (dockPillRow != null) dockPillRow.animate().alpha(0.15f).setDuration(HomeTheme.MS_REVEAL).start();
        haPanel.setVisibility(View.VISIBLE);
        haPanel.requestLayout();   // lines that came or went while it was closed need a fresh measure
        haPanel.setTranslationX(dp(HA_PANEL_W_DP));
        haPanel.setAlpha(0f);
        haPanel.animate().translationX(0).alpha(1f)
                .setInterpolator(HomeTheme.ease()).setDuration(HomeTheme.MS_REVEAL).withLayer().start();
        if (motion()) {
            // The rows follow the panel in, top to bottom, and the day draws itself once it is there.
            for (int i = 0; i < haPanel.getChildCount(); i++) {
                View row = haPanel.getChildAt(i);
                row.setAlpha(0f);
                row.setTranslationX(dp(16));
                row.animate().alpha(1f).translationX(0).setStartDelay(60 + i * HomeTheme.STAGGER)
                        .setInterpolator(HomeTheme.ease()).setDuration(HomeTheme.MS_REVEAL).start();
            }
            haDay.hold();
            handler.postDelayed(haDay::reveal, HomeTheme.MS_REVEAL + 160);
        }
        // With actions on the sheet, start on the first one: the panel is a remote, and OK should
        // do something. With no actions it keeps its old role, and OK closes it.
        View first = firstActionView();
        if (first != null) first.requestFocus();
        else haPanel.requestFocus();
    }

    /** Puts back everything openHa() fades, with no animation: used when a pause closes the sheet. */
    private void restoreHomeChrome() {
        if (statusBlock != null) { statusBlock.animate().cancel(); statusBlock.setAlpha(1f); }
        if (topActions != null) { topActions.animate().cancel(); topActions.setAlpha(1f); }
        for (Deck d : decks()) if (d != null) { d.root.animate().cancel(); d.root.setAlpha(1f); }
        if (dockPillRow != null) { dockPillRow.animate().cancel(); dockPillRow.setAlpha(1f); }
    }

    private void closeHa() {
        if (!haOpen) return;
        haOpen = false;
        haPanel.animate().translationX(dp(HA_PANEL_W_DP)).alpha(0f).setDuration(HomeTheme.MS_REVEAL).withLayer()
                .withEndAction(() -> {
                    if (!haOpen) haPanel.setVisibility(View.GONE);
                }).start();
        haScrim.animate().alpha(0f).setDuration(HomeTheme.MS_REVEAL).withEndAction(() -> {
            if (!haOpen) haScrim.setVisibility(View.GONE);
        }).start();
        if (statusBlock != null) {
            statusBlock.animate().alpha(1f).setDuration(HomeTheme.MS_REVEAL).start();
            statusBlock.requestFocus();
        }
        if (topActions != null) topActions.animate().alpha(1f).setDuration(HomeTheme.MS_REVEAL).start();
        fadeCards(1f, HomeTheme.MS_REVEAL);
        if (dockPillRow != null) dockPillRow.animate().alpha(1f).setDuration(HomeTheme.MS_REVEAL).start();
        startNowRotation();
    }

    private View haLine(int iconRes, TextView t, int lines) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setImageTintList(android.content.res.ColorStateList.valueOf(HA_LABEL));
        row.addView(icon, new LinearLayout.LayoutParams(dp(20), dp(20)));
        t.setMaxLines(lines);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        // Seven possible lines inside 492dp of TV: the font's own leading is enough, and the
        // extra half-line Android adds around it is what pushed the last row off the sheet.
        t.setIncludeFontPadding(false);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1f);
        p.setMargins(dp(8), 0, 0, 0);
        row.addView(t, p);
        return row;
    }

    private void fetchHa() {
        final String url = getString(R.string.ha_json_url);
        if (url.isEmpty() || haInFlight) return;
        haInFlight = true;
        final long seq = ++haRequestSeq;
        new Thread(() -> {
            long[] age = new long[1];
            String body = Net.text(url, 4000, 4000, Net.MAX_JSON_BYTES, age);
            long at = SystemClock.elapsedRealtime();
            String dayUrl = getString(R.string.day_json_url);
            if (!dayUrl.isEmpty() && (dayAt == 0 || at - dayAt > 300_000)) {   // it is rewritten every ten minutes
                String day = Net.text(dayUrl, 4000, 4000, Net.MAX_JSON_BYTES);
                if (day != null) {
                    dayRaw = day;
                    dayAt = at;
                }
            }
            // No answer: the last snapshot again, that much older, so its figures dim in time.
            String use = body != null ? body : haRaw;
            long extra = body != null ? age[0] : haRawAge + (at - haRawAt) / 1000;
            JSONObject parsed = null;
            try {
                if (use != null) parsed = Snapshot.aged(use, extra);
            } catch (org.json.JSONException ignored) { }
            final JSONObject j = parsed;
            runOnUiThread(() -> {
                haInFlight = false;
                // A newer request, if one ever ran, wins; an old body never repaints the panel.
                if (j == null || seq < haAppliedSeq) return;
                haAppliedSeq = seq;
                if (body != null) {
                    // For the Home-key cover. Written only when it says something new.
                    if (!body.equals(haRaw)) getSharedPreferences("launcher", MODE_PRIVATE).edit()
                            .putString("ha_json", body).apply();
                    haRaw = body;
                    haRawAge = age[0];
                    haRawAt = at;
                }
                showHa(j);
            });
        }).start();
    }

    private void setLine(TextView t, String s) {
        boolean show = s != null && !s.isEmpty();
        t.setVisibility(show ? View.VISIBLE : View.GONE);
        if (show) softText(t, s, 1f);
    }

    /** Still used by the Home-key cover, which keeps its own compact copy of the panel. */
    static String weatherEmoji(String c) {
        c = c.toLowerCase(Locale.US);
        if (c.contains("thunder") || c.contains("lightning")) return "\u26C8\uFE0F";
        if (c.contains("pour") || c.contains("rain")) return "\uD83C\uDF27\uFE0F";
        if (c.contains("snow") || c.contains("hail")) return "\u2744\uFE0F";
        if (c.contains("fog")) return "\uD83C\uDF2B\uFE0F";
        if (c.contains("wind")) return "\uD83D\uDCA8";
        if (c.contains("partly")) return "\u26C5";
        if (c.contains("cloud")) return "\u2601\uFE0F";
        if (c.contains("night")) return "\uD83C\uDF19";
        if (c.contains("sunny") || c.contains("clear")) return "\u2600\uFE0F";
        return "\uD83C\uDF21\uFE0F";
    }

    private void setHaTile(int i, String value, String raw, JSONObject ages, String label) {
        boolean has = !raw.isEmpty() && !raw.startsWith("unknown") && !raw.startsWith("unavailable");
        // Gone, not invisible: a row with a missing tile spreads the rest across it instead of
        // leaving a hole at its end (Inside and AC with no bins left the right third empty).
        haTileBox[i].setVisibility(has ? View.VISIBLE : View.GONE);
        if (!has) return;
        softText(haTileValue[i], value, 1f);
        long age = ages == null ? 0 : ages.optLong(HA_KEYS[i], 0);
        boolean stale = Times.stale(age);
        haTileBox[i].setAlpha(stale ? HomeTheme.STALE : 1f);
        haTileLabel[i].setText(stale ? Times.updatedAgo(age) : label);
    }

    /** The one accent, used only where something needs attention. */
    private void alertTile(int i, boolean alert) {
        haTileValue[i].setTextColor(alert ? HA_ALERT : Color.WHITE);
        haTileIcon[i].setImageTintList(android.content.res.ColorStateList.valueOf(alert ? HA_ALERT : HA_LABEL));
    }

    private static String capitalise(String s) {
        if (s == null || s.isEmpty()) return "";
        return Character.toUpperCase(s.charAt(0)) + s.substring(1).toLowerCase(Locale.getDefault());
    }

    private static SpannableStringBuilder coloured(SpannableStringBuilder sb, String t, int color) {
        int st = sb.length();
        sb.append(t);
        sb.setSpan(new ForegroundColorSpan(color), st, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return sb;
    }

    private void setSpan(TextView t, SpannableStringBuilder sb) {
        t.setText(sb);
        t.setVisibility(sb.length() == 0 ? View.GONE : View.VISIBLE);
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

    /**
     * The plain lines under the clock. Each is hidden when the snapshot has nothing for it, and a
     * value that has not updated in 15 minutes is dimmed exactly as the sheet dims its own tile.
     */
    private void applyStatus(JSONObject j, JSONObject ages) {
        fxRise = j.optLong("sunrise_at", 0);
        fxSet = j.optLong("sunset_at", 0);
        fxCond = j.optString("condition", "");
        applyWeatherFx();
        String temp = j.optString("temp", "");
        String cond = j.optString("condition", "");
        String inside = j.optString("inside", "");
        StringBuilder weather = new StringBuilder();
        if (!temp.isEmpty()) weather.append(temp).append("\u00B0");
        if (!cond.isEmpty()) {
            if (weather.length() > 0) weather.append(' ');
            weather.append(capitalise(cond));
        }
        if (!inside.isEmpty()) {
            if (weather.length() > 0) weather.append("  \u00B7  ");
            weather.append(Times.deg(inside)).append("\u00B0 inside");
        }
        setStatusLine(statusWeatherRow, statusWeather, weather.toString(), HomeTheme.TEXT_90,
                Batteries.alpha(Times.staleWeather(age(ages, "temp"))));
        String rain = Cards.rainShort(j.optString("rain", ""));
        boolean coming = !rain.isEmpty() && !rain.toLowerCase(Locale.US).startsWith("no rain");
        setStatusLine(statusRainRow, statusRain, coming ? rain : "", HomeTheme.TEXT_90, 1f);

        String bat = j.optString("battery", "");
        if (bat.isEmpty()) {
            statusBatteryRow.setVisibility(View.GONE);
        } else {
            double soc = number(bat, 0);
            // Optional: signed watts. Until Home Assistant sends it the line shows the charge and
            // an idle state, rather than inventing a direction from the solar figure.
            double watts = number(j.optString("bat_power", "0"), 0);
            boolean posCharge = getSharedPreferences("launcher", MODE_PRIVATE)
                    .getBoolean("bat_positive_charging", Batteries.DEFAULT_POSITIVE_IS_CHARGING);
            int state = Batteries.state(soc, watts, posCharge);
            boolean stale = Times.stale(age(ages, "battery"));
            String name = j.optString("battery_name", "Battery");
            // The words stay white like every other line; the mark carries the state, so a
            // charging battery is green and a draining one orange without tinting the sentence.
            setStatusLine(statusBatteryRow, statusBattery, Batteries.label(name, soc),
                    HomeTheme.TEXT_90, Batteries.alpha(stale));
            statusBatteryIcon.setImageResource(state == Batteries.CHARGING && !stale
                    ? R.drawable.ic_battery_charging : R.drawable.ic_battery_level);
            statusBatteryIcon.setImageLevel(Batteries.level(soc));
            tintBatteryIcon(stale ? Batteries.GREY : Batteries.color(state));
            String house = j.optString("house", "");
            boolean hasHouse = !house.isEmpty() && number(house, 0) > 0.01;
            statusHouseGroup.setVisibility(hasHouse ? View.VISIBLE : View.GONE);
            if (hasHouse) {
                statusHouse.setText(Times.kw(house) + " kW");
                statusHouseGroup.setAlpha(Times.stale(age(ages, "house")) ? HomeTheme.STALE : 1f);
                // Amber while the house is pulling from the grid; white while sun and battery cover it.
                int c = Cards.onGrid(j.optString("grid", "")) && !Times.stale(age(ages, "grid"))
                        ? HomeTheme.BAT_ORANGE : HomeTheme.TEXT_70;
                statusHouse.setTextColor(c == HomeTheme.BAT_ORANGE ? c : HomeTheme.TEXT_90);
                ((ImageView) statusHouseGroup.getChildAt(0)).setImageTintList(android.content.res.ColorStateList.valueOf(c));
            }
            // The small house after the battery says it is powering the house; with the load on
            // the line that would be a second house, and the orange mark already says it.
            statusBatteryFlow.setVisibility(state == Batteries.DISCHARGING && !stale && !hasHouse
                    ? View.VISIBLE : View.GONE);
            // "Battery 66% ↑  ☀ 5.3 kW" while the roof is producing; the sun mark is the same
            // one the sheet's Solar tile uses. At night the whole segment is gone, not a "0 kW".
            String solar = j.optString("solar", "");
            boolean producing = !solar.isEmpty() && number(solar, 0) > 0.05;
            statusSolarGroup.setVisibility(producing ? View.VISIBLE : View.GONE);
            if (producing) {
                statusSolar.setText(Times.kw(solar) + " kW");
                statusSolarGroup.setAlpha(Times.stale(age(ages, "solar")) ? HomeTheme.STALE : 1f);
            }
            String car = j.optString("car", "");
            String carPct = Cards.carPercent(car);
            statusCarGroup.setVisibility(carPct.isEmpty() ? View.GONE : View.VISIBLE);
            if (!carPct.isEmpty()) {
                boolean charging = "1".equals(j.optString("car_charging", ""));
                statusCar.setText(Cards.carLabel(car, charging));
                statusCar.setTextColor(Cards.carColor(car, charging));
                // The car reports when it wakes, not every minute: dim it only after a day.
                statusCarGroup.setAlpha(age(ages, "car") > 86400 ? HomeTheme.STALE : 1f);
            }
        }

        String ac = j.optString("ac", "");
        String acText = "";
        int acMark = R.drawable.ic_ac;
        if (!ac.isEmpty()) {
            acText = Cards.acLine(ac, j.optString("ac_to", ""));
            if (acText.isEmpty()) {
                // Off is no news: the line carries the day's solar and the battery's runway instead.
                String kwh = j.optString("energy_today", "");
                acText = Cards.solarLine(kwh.isEmpty() ? "" : Times.kw(kwh), j.optString("battery_left", ""));
                if (acText.isEmpty()) acText = "Air con off";
                else acMark = R.drawable.ic_sun;
            }
        }
        ((ImageView) ((ViewGroup) statusAcRow).getChildAt(0)).setImageResource(acMark);
        setStatusLine(statusAcRow, statusAc, acText, HomeTheme.TEXT_90, Batteries.alpha(false));

        String bins = Cards.binsGlance(j.optString("bins", ""));
        setStatusLine(statusBinsRow, statusBins, bins, HomeTheme.ACCENT,
                Batteries.alpha(Times.stale(age(ages, "bins"))));
    }

    private void showHa(JSONObject j) {
        long now = System.currentTimeMillis() / 1000L;
        boolean is24 = android.text.format.DateFormat.is24HourFormat(this);
        JSONObject ages = j.optJSONObject("ages");
        lastHa = j;   // so the battery-sign setting can re-render without waiting for a poll

        // The wired pill may have been waiting for this poll before it could say its speed.
        String eth = j.optString("eth_mbps", "");
        if (!eth.equals(haEthMbps)) {
            haEthMbps = eth;
            if (isEthernet()) updateWifi();
        }

        applyStatus(j, ages);

        pulseIfChanged(haBig, j.optString("temp", "--") + "\u00B0");
        String cond = capitalise(j.optString("condition", ""));
        String feels = j.optString("feels", "");
        String condition = cond.isEmpty() ? "" : feels.isEmpty() ? cond : cond + " \u00B7 Feels " + feels + "\u00B0";
        setLine(haSub, condition);

        // The energy card carries solar, battery and house in one shape, with the day's curve.
        String solar = j.optString("solar", "");
        String battery = j.optString("battery", "");
        String house = j.optString("house", "");
        String runway = Cards.runway(j.optString("battery_left", ""));
        String todayKwh = j.optString("energy_today", "");
        updateEnergy(j, solar, battery, house, todayKwh, runway, ages, now);

        String inside = j.optString("inside", "");
        setHaTile(0, inside.isEmpty() ? "" : Times.deg(inside) + "\u00B0", inside, ages, HA_LABELS[0]);
        String ac = j.optString("ac", "");
        // "Cool 20\u00B0": what it is doing and what it is set to, while it runs.
        String acTo = Cards.acLine(ac, "").isEmpty() ? "" : j.optString("ac_to", "");
        setHaTile(1, ac.isEmpty() ? "" : capitalise(ac) + (acTo.isEmpty() ? "" : " " + acTo + "\u00B0"),
                ac, ages, HA_LABELS[1]);
        // One word of value, one line of label: "Tomorrow" over "General bins", never a wrapped cell.
        String bins = j.optString("bins", "");
        String due = Cards.binsDay(bins);
        String kind = Cards.binsKind(bins);
        setHaTile(2, due, due.isEmpty() ? "" : bins, ages,
                kind.isEmpty() ? "Bins" : kind + " bins");
        alertTile(2, !due.isEmpty());

        boolean anyTile = false;
        for (int c = 0; c < 3; c++) anyTile |= haTileBox[c].getVisibility() == View.VISIBLE;
        haTileRow.setVisibility(anyTile ? View.VISIBLE : View.GONE);

        // The bins due tonight become one amber pill beside the greeting, instead of both a pill
        // and a line. Any other one-off alert from the snapshot uses the same pill.
        boolean binsTonight = "Tonight".equalsIgnoreCase(due) || "Today".equalsIgnoreCase(due);
        String alert = j.optString("alert", "").trim();
        if (alert.isEmpty() && binsTonight) {
            // Short enough for the greeting row: the sheet's tile already names the bin kind.
            alert = "Bins " + due.toLowerCase(Locale.US);
        }
        setAlert(alert);
        // Only when the pill is the bins: a storm warning in it must not cost the reminder.
        if (alert.startsWith("Bins ")) setStatusLine(statusBinsRow, statusBins, "", HomeTheme.ACCENT, 1f);

        renderActions(j);

        // Outside, from the same weather entity the hero reads: wind, humidity, then the sun.
        String weather = Cards.weatherLine(j.optString("wind", ""), j.optString("wind_unit", ""),
                j.optString("humidity", ""));
        // The sheet is all but full height: a row of actions takes the place of these two lines.
        boolean tight = haActions.getVisibility() == View.VISIBLE;
        haWeatherRow.setVisibility(weather.isEmpty() || tight ? View.GONE : View.VISIBLE);
        haWeather.setText(weather);
        haWeek.show(j.optJSONArray("forecast"));
        long riseAt = j.optLong("sunrise_at", 0), setAt = j.optLong("sunset_at", 0);
        String sun = Cards.sunLine(riseAt, setAt, is24, java.time.ZoneId.systemDefault());
        haSunRow.setVisibility(sun.isEmpty() || tight ? View.GONE : View.VISIBLE);
        haSun.setText(sun);

        String rainRaw = j.optString("rain", "");
        String rain = Cards.rainLine(rainRaw);
        haRainRow.setVisibility(rain.isEmpty() ? View.GONE : View.VISIBLE);
        haRain.setText(rain);
        haRain.setTextColor(Cards.wetRain(rainRaw) ? HA_ALERT : 0xF2FFFFFF);

        // Codes stripped, the typed-in time put in the house format, "Next:" dropped and the
        // distance in words appended - all in one place, so this line matches the clock above it.
        String next = Times.calendarLine(j.optString("next", ""),
                is24, j.optLong("next_at", 0), now);
        haNextRow.setVisibility(next.isEmpty() ? View.GONE : View.VISIBLE);
        haNext.setText(next);
        // "in 47 min" is the first thing to go when the line will not fit: the time and the event
        // are the news, and an ellipsis through the event's name says neither.
        final String nextShort = Times.calendarLine(j.optString("next", ""), is24, 0, now);
        haNext.post(() -> {
            android.text.Layout l = haNext.getLayout();
            if (l != null && l.getLineCount() > 0 && l.getEllipsisCount(0) > 0) haNext.setText(nextShort);
        });

        // Who is in, named when the snapshot names them. Silent when there are no person entities.
        String people = Cards.peopleLine(j.optString("people", ""), j.optString("people_names", ""));
        haPeopleRow.setVisibility(people.isEmpty() ? View.GONE : View.VISIBLE);
        haPeople.setText(people);
    }

    /**
     * The one wide energy card. Solar is the headline while the snapshot has it, then the battery,
     * then the house. Two short lines below carry the other live values, the day's total and the
     * runway; a separate strip under them draws the last day of solar readings, from the snapshot's
     * optional {@code spark} or the TV's own samples.
     */
    private void updateEnergy(JSONObject j, String solar, String battery, String house,
                              String todayKwh, String runway, JSONObject ages, long now) {
        String label = null, value = null;
        boolean stale = false;
        if (!solar.isEmpty()) {
            label = "Solar";
            value = Times.kw(solar) + " kW";
            stale = Times.stale(age(ages, "solar"));
        } else if (!battery.isEmpty()) {
            label = "Battery";
            value = battery + "%";
            stale = Times.stale(age(ages, "battery"));
        } else if (!house.isEmpty()) {
            label = "Home";
            value = Times.kw(house) + " kW";
            stale = Times.stale(age(ages, "house"));
        } else if (!todayKwh.isEmpty()) {
            label = "Solar today";
            value = Times.kw(todayKwh) + " kWh";
        }
        haEnergyCard.setVisibility(label == null ? View.GONE : View.VISIBLE);
        if (label == null) return;

        haEnergyLabel.setText(label);
        if (stale) {
            haEnergyLabel.setAlpha(HomeTheme.STALE);
            haEnergyValue.setAlpha(HomeTheme.STALE);
            haEnergyValue.setText(value);
        } else {
            haEnergyLabel.setAlpha(1f);
            haEnergyValue.setAlpha(1f);
            pulseIfChanged(haEnergyValue, value);
        }

        final String low = label.toLowerCase(Locale.US);
        // Two deliberate lines: the day's total and the battery above, the house and the runway
        // below. The total used to sit beside the 26sp headline and touched it at 81 kWh.
        String todayTxt = "solar today".equals(low) || todayKwh.isEmpty() ? ""
                : Times.kw(todayKwh) + " kWh today";
        String batteryTxt = "battery".equals(low) || battery.isEmpty() ? ""
                : "Battery " + battery + "%";
        String houseTxt = "home".equals(low) || house.isEmpty() ? ""
                : "Home " + Times.kw(house) + " kW";
        String live = joinDot(todayTxt, batteryTxt);
        String left = joinDot(houseTxt, runway.isEmpty() ? "" : runway + " left");
        String sub = live + (live.isEmpty() || left.isEmpty() ? "" : "\n") + left;
        haEnergySub.setText(sub);
        haEnergySub.setVisibility(sub.isEmpty() ? View.GONE : View.VISIBLE);
        boolean day = haDay.show(dayRaw);
        haDay.setVisibility(day ? View.VISIBLE : View.GONE);
        haSpark.setVisibility(day ? View.GONE : View.VISIBLE);
        float[] samples = sparkValues(j, now);   // kept up either way, for the day the file stops
        if (!day) haSpark.setValues(samples);
    }

    /** A value that changed under a 3-second poll gets a soft pulse; identical text does nothing. */
    private void pulseIfChanged(TextView t, String s) {
        if (s == null) s = "";
        if (s.contentEquals(t.getText())) return;
        t.setText(s);
        if (!motion()) return;
        t.animate().cancel();
        t.setAlpha(0.45f);
        t.animate().alpha(1f).setDuration(220).start();
    }

    /** One amber pill in the greeting row: bins tonight, the washing, a door, anything urgent. */
    private void setAlert(String text) {
        boolean show = text != null && !text.isEmpty();
        // The "Details" hint is invisible at rest but still measures; hiding it gives the greeting
        // its full width back while the amber pill sits beside it.
        if (statusHint != null) {
            statusHint.setVisibility(show ? View.GONE : View.VISIBLE);
            if (show) statusHint.setAlpha(0f);
        }
        if (!show) {
            alertChip.setVisibility(View.GONE);
            return;
        }
        boolean changed = !text.contentEquals(alertChip.getText());
        alertChip.setText(text);
        int icon = text.toLowerCase(Locale.US).contains("bin") ? R.drawable.ic_bins : R.drawable.ic_bell;
        Drawable d = getDrawable(icon).mutate();
        d.setBounds(0, 0, dp(15), dp(15));
        alertChip.setCompoundDrawables(d, null, null, null);
        alertChip.setCompoundDrawableTintList(android.content.res.ColorStateList.valueOf(HA_ALERT));
        alertChip.setCompoundDrawablePadding(dp(6));
        alertChip.setVisibility(View.VISIBLE);
        if (changed && motion()) {
            alertChip.animate().cancel();
            alertChip.setScaleX(1.06f);
            alertChip.setScaleY(1.06f);
            alertChip.animate().scaleX(1f).scaleY(1f)
                    .setInterpolator(HomeTheme.settle()).setDuration(HomeTheme.MS_FOCUS + 80).start();
        }
    }

    private static String joinDot(String... parts) {
        StringBuilder out = new StringBuilder();
        for (String p : parts) {
            if (p == null || p.isEmpty()) continue;
            if (out.length() > 0) out.append(" \u00B7 ");
            out.append(p);
        }
        return out.toString();
    }

    /**
     * Builds the action strip from the snapshot's optional {@code actions} array, plus the PS5
     * webhook when the profile sets one. The list only rebuilds when its content changes, so a
     * focused chip survives the 3-second polls.
     */
    private void renderActions(JSONObject j) {
        if (haActions == null) return;
        List<FeedAction> list = new ArrayList<>();
        String actionUrl = getString(R.string.ha_action_url).trim();
        org.json.JSONArray arr = j.optJSONArray("actions");
        if (arr != null && !actionUrl.isEmpty()) {
            for (int i = 0; i < arr.length() && list.size() < 4; i++) {
                org.json.JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String id = o.optString("id", "").trim();
                if (id.isEmpty()) continue;
                FeedAction a = new FeedAction();
                a.id = id;
                a.label = o.optString("label", id);
                a.sub = o.optString("sub", "");
                a.icon = actionIcon(o.optString("icon", ""));
                // A template in HA can land as a real boolean or as the word "True"; both mean on.
                a.active = o.optBoolean("active", false)
                        || "true".equalsIgnoreCase(o.optString("active", ""));
                a.url = actionUrl;
                list.add(a);
            }
        }
        String ps5 = getString(R.string.ps5_url).trim();
        if (!ps5.isEmpty() && list.size() < 4) {
            boolean seen = false;
            for (FeedAction a : list) seen |= "ps5".equals(a.id);
            if (!seen) {
                FeedAction a = new FeedAction();
                a.id = "ps5";
                a.label = "PS5";
                a.sub = "Wake";
                a.icon = R.drawable.ic_gamepad;
                a.url = ps5;
                list.add(a);
            }
        }

        StringBuilder sig = new StringBuilder();
        for (FeedAction a : list) sig.append(a.id).append('|').append(a.label).append('|')
                .append(a.icon).append('|').append(a.active).append(';');
        if (sig.toString().equals(haActionsSig)) return;
        haActionsSig = sig.toString();

        String focusedId = null;
        View f = getCurrentFocus();
        if (f != null && f.getTag() instanceof FeedAction) focusedId = ((FeedAction) f.getTag()).id;
        haActions.removeAllViews();
        if (list.isEmpty()) {
            haActions.setVisibility(View.GONE);
            if (haOpen && focusedId != null) haPanel.requestFocus();
            return;
        }
        haActions.setVisibility(View.VISIBLE);
        // Two columns: four labels fit at 18sp without the ellipsis a single row needed.
        List<View> chips = new ArrayList<>();
        for (int i = 0; i < list.size(); i += 2) {
            LinearLayout actionRow = new LinearLayout(this);
            actionRow.setOrientation(LinearLayout.HORIZONTAL);
            for (int k = i; k < Math.min(i + 2, list.size()); k++) {
                FeedAction a = list.get(k);
                View chip = actionChip(a);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(46), 1f);
                if (k > i) lp.leftMargin = dp(8);
                actionRow.addView(chip, lp);
                chips.add(chip);
            }
            // A lone chip keeps its half of the grid; without the spacer it would stretch into a
            // full-width bar, which reads as a banner rather than a button.
            if (Math.min(i + 2, list.size()) - i == 1) {
                actionRow.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
            }
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
            if (i + 2 < list.size()) rlp.bottomMargin = dp(6);
            haActions.addView(actionRow, rlp);
        }
        // Focus stays inside the grid: left/right inside a row, up/down between rows, edges hold.
        int n = chips.size();
        for (int i = 0; i < n; i++) {
            View v = chips.get(i);
            int rowStart = (i / 2) * 2, rowEnd = Math.min(rowStart + 1, n - 1);
            v.setNextFocusLeftId(chips.get(i % 2 == 0 ? i : rowStart).getId());
            v.setNextFocusRightId(chips.get(i % 2 == 0 ? rowEnd : i).getId());
            v.setNextFocusUpId(chips.get(i >= 2 ? i - 2 : i).getId());
            v.setNextFocusDownId(chips.get(i + 2 < n ? i + 2 : i).getId());
        }
        if (haOpen && focusedId != null) {
            View again = findActionView(focusedId);
            if (again != null) again.requestFocus();
        }
    }

    private View firstActionView() {
        if (haActions == null) return null;
        for (int r = 0; r < haActions.getChildCount(); r++) {
            View child = haActions.getChildAt(r);
            if (child instanceof ViewGroup && ((ViewGroup) child).getChildCount() > 0)
                return ((ViewGroup) child).getChildAt(0);
        }
        return null;
    }

    private View findActionView(String id) {
        if (haActions == null) return null;
        for (int r = 0; r < haActions.getChildCount(); r++) {
            View child = haActions.getChildAt(r);
            if (!(child instanceof ViewGroup)) continue;
            ViewGroup row = (ViewGroup) child;
            for (int i = 0; i < row.getChildCount(); i++) {
                View v = row.getChildAt(i);
                if (v.getTag() instanceof FeedAction && id.equals(((FeedAction) v.getTag()).id)) return v;
            }
        }
        return null;
    }

    private int actionIcon(String name) {
        switch (name.toLowerCase(Locale.US)) {
            case "light": case "lights": case "bulb": return R.drawable.ic_light;
            case "ac": case "climate": case "air": return R.drawable.ic_ac;
            case "garage": case "door": case "gate": return R.drawable.ic_garage;
            case "scene": case "movie": case "star": return R.drawable.ic_scene;
            case "lock": case "security": return R.drawable.ic_settings;
            case "power": case "plug": return R.drawable.ic_power;
            case "ps5": case "game": case "gamepad": return R.drawable.ic_gamepad;
            default: return R.drawable.ic_power;
        }
    }

    /** One pressable glass chip: icon over its name, with an amber edge while the thing is on. */
    private View actionChip(final FeedAction a) {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setGravity(Gravity.CENTER);
        b.setFocusable(true);
        b.setClickable(true);
        b.setId(View.generateViewId());
        b.setPadding(dp(4), dp(5), dp(4), dp(4));
        b.setTag(a);
        final int on = a.active ? 0x33FFC857 : 0x1FFFFFFF;
        final int edge = a.active ? 0x80FFC857 : 0x2EFFFFFF;
        final GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(12));
        bg.setColor(on);
        bg.setStroke(Math.max(1, Math.round(getResources().getDisplayMetrics().density)), edge);
        b.setBackground(bg);

        final ImageView icon = new ImageView(this);
        icon.setImageResource(a.icon);
        icon.setImageTintList(android.content.res.ColorStateList.valueOf(a.active ? HA_ALERT : 0xF2FFFFFF));
        b.addView(icon, new LinearLayout.LayoutParams(dp(16), dp(16)));
        final TextView label = text(18, "sans-serif-medium", a.active ? HA_ALERT : 0xF2FFFFFF);
        label.setSingleLine(true);
        label.setEllipsize(android.text.TextUtils.TruncateAt.END);
        label.setGravity(Gravity.CENTER);
        label.setIncludeFontPadding(false);
        label.setText(a.label);
        b.addView(label, llp(-1, -2, 0, dp(2), 0, 0));
        b.setContentDescription(a.sub.isEmpty() ? a.label : a.label + ", " + a.sub);

        b.setOnClickListener(v -> sendAction(a, b));
        b.setOnFocusChangeListener((v, has) -> {
            bg.setColor(has ? 0xF2FFFFFF : on);
            bg.setStroke(Math.max(1, Math.round(getResources().getDisplayMetrics().density)),
                    has ? 0xFFFFFFFF : edge);
            int ink = has ? 0xFF111114 : (a.active ? HA_ALERT : 0xF2FFFFFF);
            label.setTextColor(ink);
            icon.setImageTintList(android.content.res.ColorStateList.valueOf(ink));
            v.animate().scaleX(has ? 1.04f : 1f).scaleY(has ? 1.04f : 1f)
                    .setInterpolator(has ? HomeTheme.settle() : HomeTheme.ease())
                    .setDuration(HomeTheme.MS_FOCUS).start();
        });
        return b;
    }

    /** POST the action id to the HA webhook. The body carries it, so a webhook trigger can read
     *  {@code trigger.json.id} without parsing a query string. */
    private void sendAction(FeedAction a, View chip) {
        long now = SystemClock.uptimeMillis();
        if (now - lastActionAt < 1200) return;   // a held OK is one action, not a burst
        lastActionAt = now;
        chip.animate().cancel();
        chip.setAlpha(0.55f);
        chip.animate().alpha(1f).setDuration(260).start();
        final String body = "{\"id\":\"" + a.id.replace("\\", "").replace("\"", "") + "\"}";
        new Thread(() -> {
            final boolean ok = Net.postJson(a.url, body);
            runOnUiThread(() -> {
                if (!ok) android.widget.Toast.makeText(this, "Could not reach Home Assistant",
                        android.widget.Toast.LENGTH_SHORT).show();
                handler.postDelayed(this::fetchHa, ok ? 900 : 2500);
            });
        }).start();
    }

    /** The snapshot's own spark array if it has one, otherwise the TV's last day of samples. */
    private float[] sparkValues(JSONObject j, long now) {
        org.json.JSONArray a = j.optJSONArray("spark");
        if (a != null && a.length() >= 2) {
            int n = Math.min(a.length(), 96);
            List<Float> vals = new ArrayList<>(n);
            for (int i = a.length() - n; i < a.length(); i++) {
                double v = a.optDouble(i, Double.NaN);
                if (!Double.isNaN(v)) vals.add((float) Math.max(0, v));
            }
            if (vals.size() >= 2) {
                float[] out = new float[vals.size()];
                for (int i = 0; i < out.length; i++) out[i] = vals.get(i);
                return out;
            }
        }
        String solar = j.optString("solar", "");
        if (!solar.isEmpty()) recordSolar(number(solar, 0), now);
        return solarHistory();
    }

    /** One solar sample a minute, kept for a rolling day: 1440 points, about a day of shape. */
    private void recordSolar(double value, long now) {
        SharedPreferences p = getSharedPreferences("launcher", MODE_PRIVATE);
        String raw = p.getString(HA_HIST, "");
        StringBuilder out = new StringBuilder();
        long last = 0;
        if (raw != null) {
            for (String part : raw.split(";")) {
                int cut = part.indexOf(':');
                if (cut <= 0) continue;
                try {
                    long t = Long.parseLong(part.substring(0, cut));
                    float v = Float.parseFloat(part.substring(cut + 1));
                    if (now - t > 86400) continue;
                    if (out.length() > 0) out.append(';');
                    out.append(t).append(':').append(v);
                    last = t;
                } catch (RuntimeException ignored) { }
            }
        }
        if (last == 0 || now - last >= 60) {
            if (out.length() > 0) out.append(';');
            out.append(now).append(':').append((float) Math.max(0, value));
            p.edit().putString(HA_HIST, out.toString()).apply();
        }
    }

    private float[] solarHistory() {
        String raw = getSharedPreferences("launcher", MODE_PRIVATE).getString(HA_HIST, "");
        if (raw == null || raw.isEmpty()) return null;
        List<Float> vals = new ArrayList<>();
        for (String part : raw.split(";")) {
            int cut = part.indexOf(':');
            if (cut <= 0) continue;
            try {
                vals.add(Float.parseFloat(part.substring(cut + 1)));
            } catch (RuntimeException ignored) { }
        }
        if (vals.size() < 2) return null;
        int from = Math.max(0, vals.size() - 360);   // the last six hours at one a minute
        float[] out = new float[vals.size() - from];
        for (int i = 0; i < out.length; i++) out[i] = vals.get(from + i);
        return out;
    }

    // ---------------------------------------------------------------- apps

    private void buildApps() {
        PackageManager pm = getPackageManager();
        android.content.pm.ChangedPackages changed = pm.getChangedPackages(packageSeq);
        if (changed != null) packageSeq = changed.getSequenceNumber();
        Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
        Map<String, App> byPkg = new HashMap<>();
        for (ResolveInfo ri : pm.queryIntentActivities(q, 0)) {
            ActivityInfo ai = ri.activityInfo;
            if (hidden.contains(ai.packageName) || userHidden().contains(ai.packageName) || byPkg.containsKey(ai.packageName)) continue;
            byPkg.put(ai.packageName, appFrom(ri, pm));
        }
        // The Appstore and a few other Fire TV apps declare only a phone LAUNCHER activity, so the
        // leanback query above never sees them. Add each configured one through its own launcher.
        for (String p : launcherOnlyApps) {
            if (p.isEmpty() || hidden.contains(p) || userHidden().contains(p) || byPkg.containsKey(p)) continue;
            List<ResolveInfo> found = pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER).setPackage(p), 0);
            // Installed is enough: a build that exposes the Appstore only through its store screen
            // still gets a tile, and openApp() knows the ways in.
            App a = found.isEmpty() ? appFromPackage(p, pm) : appFrom(found.get(0), pm);
            if (a != null) byPkg.put(p, a);
        }

        List<App> dock = new ArrayList<>();
        for (String p : dockOrder()) if (byPkg.containsKey(p)) dock.add(byPkg.remove(p));
        List<App> rest = new ArrayList<>(byPkg.values());
        final android.content.SharedPreferences lp = getSharedPreferences("launches", MODE_PRIVATE);
        Collections.sort(rest, (x, y) -> {   // most recently opened first, then A-Z
            int c = Long.compare(lp.getLong(y.pkg, 0), lp.getLong(x.pkg, 0));
            return c != 0 ? c : x.label.compareToIgnoreCase(y.label);
        });

        // Asked before the tiles go: a focused view that is removed hands the cursor to the first
        // focusable on the screen, the clock, and that would pass for the viewer's own choice.
        View last = getCurrentFocus();
        boolean onAppsSlot = last != null && last == dockAppsSlot;
        dockPillRow.removeAllViews();
        grid.removeAllViews();
        dockCards.clear();
        gridCards.clear();
        dockSnapshot = Collections.unmodifiableList(new ArrayList<>(dock));

        for (int i = 0; i < dock.size(); i++) {
            View slot = dockTile(dock.get(i));
            dockCards.add(slot);   // the pill's slots are the dock's focus targets
            // The slot's 6dp of glow room counts toward the gap, and it has a fixed size: a
            // wrap-content slot holding a match-parent glow measures as large as its parent.
            int gap = Math.max(0, dp(HomeTheme.DOCK_GAP) - dp(12));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                    dp(HomeTheme.DOCK_W + 12), dp(HomeTheme.DOCK_SLOT_H));
            p.setMargins(i == 0 ? 0 : gap, 0, i == dock.size() - 1 ? 0 : gap, 0);
            dockPillRow.addView(slot, p);
        }
        // Past the last app, one more stop: All apps, so the far right of the row reaches it
        // without a trip to the top buttons. Square, so it reads as a control, not an app.
        dockAppsSlot = dockAppsSlot();
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(
                dp(HomeTheme.DOCK_H + 12), dp(HomeTheme.DOCK_SLOT_H));
        ap.leftMargin = Math.max(0, dp(HomeTheme.DOCK_GAP) - dp(12));
        dockPillRow.addView(dockAppsSlot, ap);

        LinearLayout row = null;
        for (int i = 0; i < rest.size(); i++) {
            if (i % cols == 0) {
                row = new LinearLayout(this);
                row.setClipChildren(false);
                row.setClipToPadding(false);
                grid.addView(row, llp(-1, -2, 0, 0, 0, dp(26)));
            }
            View tile = tile(rest.get(i));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1f);
            p.setMargins(i % cols == 0 ? 0 : dp(10), 0, i % cols == cols - 1 ? 0 : dp(10), 0);
            row.addView(tile, p);
        }
        // Pad the last row so tiles keep their width.
        if (row != null) for (int i = rest.size() % cols; i != 0 && i < cols; i++) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, 1, 1f);
            p.setMargins(dp(10), 0, i == cols - 1 ? 0 : dp(10), 0);
            row.addView(new View(this), p);
        }
        appsLabel.setVisibility(rest.isEmpty() ? View.GONE : View.VISIBLE);
        wireFocus();

        // A rebuilt app view is never the right place to land; a chip, a card or the block still is
        // after the viewer has moved there. Otherwise put the cursor back on the app it was on,
        // found by package (ids do not survive a rebuild): the one just moved, or the one that had
        // it. A cold start has no choice yet: the framework focuses the backdrop or the clock first,
        // and keeping that is why Home used to open on the clock after the dock was built.
        if (onAppsSlot) last = dockAppsSlot;
        if (!userNavigated) last = null;
        if (last != null && last.getTag() instanceof App) last = null;
        if (last == null && pendingFocusPkg != null) last = appTile(pendingFocusPkg);
        if (last == null && focusPkg != null) last = appTile(focusPkg);
        if (last == null) {
            View saved = appTile(getSharedPreferences("launcher", MODE_PRIVATE).getString("focus_pkg", null));
            if (saved != null && dockCards.contains(saved)) last = saved;
        }
        pendingFocusPkg = null;
        focusNow(last != null ? last : (dockCards.isEmpty() ? null : dockCards.get(0)));
    }

    /** One app tile's data from a resolved launcher activity. */
    private App appFrom(ResolveInfo ri, PackageManager pm) {
        ActivityInfo ai = ri.activityInfo;
        long updated = updatedAt(pm, ai.packageName);
        App cached = appCache.get(ai.packageName);
        if (cached != null && cached.updated == updated && cached.component != null
                && cached.component.getClassName().equals(ai.name)) return cached;
        App a = new App();
        a.pkg = ai.packageName;
        a.label = String.valueOf(ri.loadLabel(pm));
        // TiviMate's own name says nothing about what it is for. On the couch it is where
        // live TV lives; the package is a setting, so a reinstall keeps the plain name.
        if (!liveTvPkg.isEmpty() && a.pkg.equals(liveTvPkg)) a.label = "Live TV";
        a.component = new ComponentName(ai.packageName, ai.name);
        Drawable banner = ai.loadBanner(pm);
        if (banner == null) banner = ai.applicationInfo.loadBanner(pm);
        a.icon = ri.loadIcon(pm);
        // A banner that is one flat colour is not artwork: Fire TV Troubleshooting ships a
        // solid orange rectangle, which read as a blank orange tile. Treat it as no banner, so
        // the app's own icon and the neutral plate show instead.
        a.isBanner = banner != null && !flatBanner(banner);
        a.art = a.isBanner ? banner : a.icon;
        a.color = sampleColor(a.pkg, a.art);
        a.updated = updated;
        appCache.put(a.pkg, a);
        return a;
    }

    /** When the package was last replaced: the cache key for its tile and its decoded art. */
    private static long updatedAt(PackageManager pm, String pkg) {
        try {
            return pm.getPackageInfo(pkg, 0).lastUpdateTime;
        } catch (PackageManager.NameNotFoundException e) {
            return 0;
        }
    }

    /** A tile for a launcher-only package that exposes no LAUNCHER activity at all. */
    private App appFromPackage(String pkg, PackageManager pm) {
        try {
            android.content.pm.ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            long updated = updatedAt(pm, pkg);
            App cached = appCache.get(pkg);
            if (cached != null && cached.updated == updated && cached.component == null) return cached;
            App a = new App();
            a.pkg = pkg;
            a.label = String.valueOf(pm.getApplicationLabel(ai));
            a.icon = ai.loadIcon(pm);
            Drawable banner = ai.loadBanner(pm);
            a.isBanner = banner != null && !flatBanner(banner);
            a.art = a.isBanner ? banner : a.icon;
            a.color = sampleColor(pkg, a.art);
            a.updated = updated;
            appCache.put(pkg, a);
            return a;
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }

    private static final String APPSTORE = "com.amazon.venezia";
    /** The store's real home. On Fire OS 8 its launcher entry opens Amazon's apps grid instead. */
    private static final String APPSTORE_HOME = "com.amazon.venezia.ade.ADEHomeActivity";
    /** Amazon's documented store link, for a build that renamed or hid that screen. */
    private static final String APPSTORE_LINK = "amzn://apps/android";

    /**
     * Opens a tile's app. A normal app opens through the activity the leanback query found. The
     * Appstore is not normal: it has no leanback entry, and on Fire OS 8 its phone launcher entry
     * starts Amazon's home with its apps grid - a window this launcher covers at once, so the tile
     * would look dead. The store's own home is tried first, then Amazon's store link, then its
     * launch intent, then the entry the query found.
     */
    private boolean openApp(App app) {
        if (APPSTORE.equals(app.pkg)) {
            if (launch(new Intent().setComponent(new ComponentName(app.pkg, APPSTORE_HOME)))) return true;
            if (launch(new Intent(Intent.ACTION_VIEW, Uri.parse(APPSTORE_LINK)).setPackage(app.pkg))) return true;
            if (openPackage(app.pkg)) return true;
        }
        if (app.component == null) return openPackage(app.pkg);
        return launch(new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
                .setComponent(app.component)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED));
    }

    /** A 16:9 card with the app's banner; the name shows under it while focused. Grid only now:
     *  the dock draws square icons through {@link #dockIcon}. */
    private View tile(App app) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setClipChildren(false);
        box.setClipToPadding(false);

        // Painting lives in AppTile, shared with the Home-key cover: same background, same art
        // padding, same rim, so the cover's dock cannot drift away from this one.
        FrameLayout card = AppTile.card(this, app, getResources().getDisplayMetrics().density);
        card.setId(View.generateViewId());
        card.setFocusable(true);
        card.setClickable(true);
        card.setTag(app);
        // The radius and its clip live in AppTile, so the cover's dock gets them too.

        View sheen = new View(this);
        sheen.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0x00FFFFFF, 0x24FFFFFF, 0x00FFFFFF}));
        sheen.setAlpha(0f);
        card.addView(sheen, new FrameLayout.LayoutParams(-1, -1));

        box.addView(card, new LinearLayout.LayoutParams(-1, -2));

        TextView label = text(11, "sans-serif-medium", Color.WHITE);
        label.setText(app.label);
        label.setSingleLine(true);
        label.setGravity(Gravity.CENTER);
        // The name stays under every tile, quiet at rest and bright under the cursor. The grid
        // used to be icon-only, so telling two similar apps apart took a press per tile.
        label.setAlpha(0.7f);
        box.addView(label, llp(-1, -2, 0, dp(10), 0, 0));

        card.setLongClickable(true);
        card.setOnLongClickListener(v -> { showAppMenu(v, app); return true; });
        card.setOnClickListener(v -> {
            pressDip(v, HomeTheme.DOCK_FOCUS_SCALE);
            getSharedPreferences("launches", MODE_PRIVATE).edit().putLong(app.pkg, System.currentTimeMillis()).apply();
            zoomOpen(v, app);
            boolean opened = openApp(app);
            if (!opened) { pressUndo(v, HomeTheme.DOCK_FOCUS_SCALE); clearVeil(true); }
        });
        card.setOnFocusChangeListener((v, has) -> {
            lift(v, has, HomeTheme.DOCK_FOCUS_SCALE);
            v.animate().translationZ(has ? dp(10) : 0).setDuration(HomeTheme.MS_FOCUS).start();
            // One sheen sweep on focus, not a permanent glow: it reads as light passing over glass.
            if (has && motion()) {
                AppTile.sweep(sheen, card.getWidth() > 0 ? card.getWidth() : dp(120));
            } else {
                sheen.animate().cancel();
                sheen.setAlpha(0f);
            }
            label.animate().alpha(has ? 1f : 0.7f).setDuration(HomeTheme.MS_FOCUS).start();
            if (!has) return;
            lastFocusedId = v.getId();
            focusPkg = app.pkg;
            scrollToRow(box);
        });

        gridCards.add(card);
        return box;
    }

    /**
     * Explicit D-pad targets: one row per press. The dock's ends wrap: left from the first tile
     * lands on the All apps plate, and right from it lands back on the first tile. Down from the
     * pill opens the hidden resume row instead of moving the cursor (see dispatchKeyEvent), so the
     * dock's own down target only matters once that row is open.
     */
    private void wireFocus() {
        int d = dockCards.size(), g = gridCards.size(), c = cwCards.size();
        boolean hasLive = liveDeck != null && liveDeck.showing();
        boolean hasPlex = plexDeck != null && plexDeck.showing();
        // Down from the top bar lands on the right-hand card, which is what sits under it.
        int cardId = hasPlex ? plexDeck.root.getId()
                : hasLive ? liveDeck.root.getId() : View.NO_ID;
        int firstId = d > 0 ? dockCards.get(0).getId() : View.NO_ID;

        if (statusBlock != null) {
            statusBlock.setNextFocusUpId(statusBlock.getId());
            statusBlock.setNextFocusLeftId(statusBlock.getId());
            statusBlock.setNextFocusRightId(aerialChip != null ? aerialChip.getId()
                    : netChip == null ? statusBlock.getId() : netChip.getId());
            statusBlock.setNextFocusDownId(cardId == View.NO_ID ? firstId : cardId);
        }
        if (netChip != null) {
            netChip.setNextFocusLeftId(aerialChip != null ? aerialChip.getId()
                    : statusBlock == null ? netChip.getId() : statusBlock.getId());
            if (aerialChip != null) {
                aerialChip.setNextFocusLeftId(statusBlock == null ? aerialChip.getId() : statusBlock.getId());
                aerialChip.setNextFocusRightId(netChip.getId());
                aerialChip.setNextFocusUpId(aerialChip.getId());
                aerialChip.setNextFocusDownId(cardId == View.NO_ID ? firstId : cardId);
            }
            netChip.setNextFocusRightId(actionApps == null ? netChip.getId() : actionApps.getId());
            netChip.setNextFocusUpId(netChip.getId());
            netChip.setNextFocusDownId(cardId == View.NO_ID ? firstId : cardId);
        }
        if (actionApps != null) {
            actionApps.setNextFocusLeftId(netChip == null
                    ? (statusBlock == null ? actionApps.getId() : statusBlock.getId()) : netChip.getId());
            actionApps.setNextFocusRightId(actionSettings == null ? actionApps.getId() : actionSettings.getId());
            actionApps.setNextFocusUpId(actionApps.getId());
            actionApps.setNextFocusDownId(cardId == View.NO_ID ? firstId : cardId);
        }
        if (actionSettings != null) {
            actionSettings.setNextFocusLeftId(actionApps == null ? actionSettings.getId() : actionApps.getId());
            actionSettings.setNextFocusRightId(actionSettings.getId());
            actionSettings.setNextFocusUpId(actionSettings.getId());
            actionSettings.setNextFocusDownId(cardId == View.NO_ID ? firstId : cardId);
        }
        if (hasLive) {
            int id = liveDeck.root.getId();
            liveDeck.root.setNextFocusUpId(statusBlock == null ? id : statusBlock.getId());
            liveDeck.root.setNextFocusLeftId(id);
            liveDeck.root.setNextFocusRightId(hasPlex ? plexDeck.root.getId() : id);
            liveDeck.root.setNextFocusDownId(firstId);
        }
        if (hasPlex) {
            int id = plexDeck.root.getId();
            plexDeck.root.setNextFocusUpId(actionSettings == null ? id : actionSettings.getId());
            plexDeck.root.setNextFocusLeftId(hasLive ? liveDeck.root.getId() : id);
            plexDeck.root.setNextFocusRightId(id);
            plexDeck.root.setNextFocusDownId(d > 0 ? dockCards.get(d - 1).getId() : firstId);
        }
        for (int i = 0; i < d; i++) {
            View card = dockCards.get(i);
            // Left half of the pill rises to the live card, right half to the Plex card.
            boolean leftSide = i * 2 < d;
            int up = leftSide && hasLive ? liveDeck.root.getId()
                    : !leftSide && hasPlex ? plexDeck.root.getId()
                    : cardId != View.NO_ID ? cardId
                    : statusBlock == null ? firstId : statusBlock.getId();
            card.setNextFocusUpId(up);
            card.setNextFocusLeftId(i == 0
                    ? (dockAppsSlot != null ? dockAppsSlot.getId() : card.getId())
                    : dockCards.get(i - 1).getId());
            card.setNextFocusRightId(i < d - 1 ? dockCards.get(i + 1).getId()
                    : dockAppsSlot != null ? dockAppsSlot.getId() : card.getId());
            card.setNextFocusDownId(c > 0 && cwOpen
                    ? cwCards.get(Math.min(i, c - 1)).getId()
                    : g > 0 ? gridCards.get(Math.min(i, g - 1)).getId() : card.getId());
        }
        if (dockAppsSlot != null) {
            int id = dockAppsSlot.getId();
            dockAppsSlot.setNextFocusLeftId(d > 0 ? dockCards.get(d - 1).getId() : id);
            dockAppsSlot.setNextFocusRightId(d > 0 ? dockCards.get(0).getId() : id);
            dockAppsSlot.setNextFocusUpId(hasPlex ? plexDeck.root.getId()
                    : cardId != View.NO_ID ? cardId : statusBlock == null ? id : statusBlock.getId());
            dockAppsSlot.setNextFocusDownId(g > 0 ? gridCards.get(Math.min(cols - 1, g - 1)).getId() : id);
        }
        for (int i = 0; i < c; i++) {
            View tile = cwCards.get(i);
            tile.setNextFocusUpId(d > 0 ? dockCards.get(Math.min(i, d - 1)).getId() : tile.getId());
            tile.setNextFocusLeftId(i == 0 ? tile.getId() : cwCards.get(i - 1).getId());
            tile.setNextFocusRightId(i == c - 1 ? tile.getId() : cwCards.get(i + 1).getId());
            tile.setNextFocusDownId(tile.getId());
        }
        int lastRow = (g - 1) / cols;
        for (int j = 0; j < g; j++) {
            View card = gridCards.get(j);
            int r = j / cols, col = j % cols;
            card.setNextFocusUpId(r == 0
                    ? d > 0 ? dockCards.get(Math.min(col, d - 1)).getId()
                      : statusBlock == null ? card.getId() : statusBlock.getId()
                    : gridCards.get(j - cols).getId());
            card.setNextFocusDownId(j + cols < g ? gridCards.get(j + cols).getId()
                    : r < lastRow ? gridCards.get(g - 1).getId() : card.getId());
            // Each grid row loops: left from its first tile lands on its last, and right from
            // the last lands on the first. A short last row wraps within its own tiles.
            int rowStart = r * cols, rowEnd = Math.min(rowStart + cols - 1, g - 1);
            card.setNextFocusLeftId(col == 0 ? gridCards.get(rowEnd).getId() : gridCards.get(j - 1).getId());
            card.setNextFocusRightId(j == rowEnd ? gridCards.get(rowStart).getId() : gridCards.get(j + 1).getId());
        }
    }

    private void focusNow(View v) {
        if (v != null) v.requestFocus();
    }

    /**
     * Cold start lands on the app the viewer left off on, or the first dock tile. The backdrop is
     * the first focusable view in the tree, so a cold start can hand it the cursor - and then the
     * first OK opens a live channel instead of the app under the viewer's eye. Only runs while
     * they have pressed nothing themselves.
     */
    /** The app the cursor belongs on after Home or a cold start: the one it was on, a saved dock
     *  app, or the first dock tile. A grid app is not restored: Home opens on the clock and the
     *  dock, not on a scrolled app list. */
    private View homeFocusTarget() {
        View last = lastFocusedId == View.NO_ID ? null : findViewById(lastFocusedId);
        if (last == null || last.getParent() == null) last = appTile(focusPkg);
        if (last == null) {
            View saved = appTile(getSharedPreferences("launcher", MODE_PRIVATE).getString("focus_pkg", null));
            if (saved != null && dockCards.contains(saved)) last = saved;
        }
        if (last == null && !dockCards.isEmpty()) last = dockCards.get(0);
        return last;
    }

    private void settleFirstFocus() {
        if (userNavigated || dockCards.isEmpty()) return;
        View now = getCurrentFocus();
        if (now != null && now.getTag() instanceof App) return;   // the restored app tile
        if (dockCards.contains(now)) return;
        dockCards.get(0).requestFocus();
    }

    /** The tile of a package, dock first, or null when it is hidden or gone. */
    private View appTile(String pkg) {
        if (pkg == null) return null;
        for (View c : dockCards) if (((App) c.getTag()).pkg.equals(pkg)) return c;
        for (View c : gridCards) if (((App) c.getTag()).pkg.equals(pkg)) return c;
        return null;
    }

    private void scrollToRow(View tileBox) {
        View row = (View) tileBox.getParent();
        int y = grid.getTop() + row.getTop();
        int screenH = getResources().getDisplayMetrics().heightPixels;
        // First grid row: slide the home screen up just enough to show it under the dock;
        // later rows centre on screen.
        int target = grid.indexOfChild(row) == 0 ? y - dp(250) : y - (int) (screenH * 0.42f);
        glideTo(target);
    }

    /** ScrollView.smoothScrollTo runs a fixed ~250 ms whatever the distance, so a five-row jump reads as a
     *  teleport. This scales the duration with the distance travelled (220 ms for one row, capped at 430)
     *  and eases out; a second call mid-glide continues from where the scroll actually is. */
    private void glideTo(int y) {
        int max = Math.max(0, content.getHeight() - scroll.getHeight());
        int target = Math.max(0, Math.min(y, max));
        int from = scroll.getScrollY();
        if (target == from) return;
        if (scrollGlide != null) scrollGlide.cancel();
        View firstRow = grid.getChildCount() > 0 ? grid.getChildAt(0) : null;
        int rowPx = firstRow != null && firstRow.getHeight() > 0 ? firstRow.getHeight() : dp(150);
        int rows = Math.max(1, Math.round(Math.abs(target - from) / (float) rowPx));
        ValueAnimator a = ValueAnimator.ofInt(from, target);
        a.setDuration(Math.min(430L, 220L + 55L * (rows - 1)));
        a.setInterpolator(new DecelerateInterpolator(1.8f));
        a.addUpdateListener(anim -> scroll.scrollTo(0, (int) anim.getAnimatedValue()));
        scrollGlide = a;
        a.start();
    }

    /** Half a press before the launch. The gap between OK and the app's first frame is a few hundred ms,
     *  and without this the remote gets no acknowledgement at all in that time. */
    /** OK pressed: the tile gives under the press, then springs back to its focused size. */
    private void pressDip(View v, float base) {
        v.animate().scaleX(base * 0.94f).scaleY(base * 0.94f).setDuration(90)
                .setInterpolator(new DecelerateInterpolator())
                .withEndAction(() -> v.animate().scaleX(base).scaleY(base)
                        .setInterpolator(HomeTheme.settle()).setDuration(HomeTheme.MS_REVEAL).start())
                .start();
    }

    /** Only if nothing opened: the tile would otherwise stay slightly small until focus moves. */
    private void pressUndo(View v, float base) {
        v.animate().scaleX(base).scaleY(base).setDuration(160)
                .setInterpolator(new DecelerateInterpolator()).start();
    }

    // ---------------------------------------------------------------- inputs

    private String pendingFocusPkg;

    /**
     * The viewer's own arrangement: the main row and the hidden apps. It has a file to itself, saved
     * before the press is over, because "launcher" is rewritten with every Home Assistant snapshot.
     */
    static android.content.SharedPreferences layoutPrefs(Context c) {
        android.content.SharedPreferences p = c.getSharedPreferences("layout", MODE_PRIVATE);
        android.content.SharedPreferences old = c.getSharedPreferences("launcher", MODE_PRIVATE);
        if (old.contains("dock_order") || old.contains("hidden")) {   // up to 1.7.10
            boolean moved = p.edit().putString("dock_order", old.getString("dock_order", null))
                    .putStringSet("hidden", old.getStringSet("hidden", null)).commit();
            if (moved) old.edit().remove("dock_order").remove("hidden").commit();
        }
        return p;
    }

    private List<String> dockOrder() {
        String saved = layoutPrefs(this).getString("dock_order", null);
        return saved != null ? new ArrayList<>(Arrays.asList(saved.split(","))) : new ArrayList<>(Arrays.asList(dockApps));
    }

    private void saveDock(List<String> order, String focusPkg) {
        StringBuilder sb = new StringBuilder();
        for (String o : order) sb.append(sb.length() == 0 ? "" : ",").append(o);
        layoutPrefs(this).edit().putString("dock_order", sb.toString()).commit();
        pendingFocusPkg = focusPkg;
        buildApps();
    }

    private Set<String> userHidden() {
        return new HashSet<>(layoutPrefs(this).getStringSet("hidden", new HashSet<>()));
    }

    /** Long-press (hold OK) on an app: hide it, open its info page, or uninstall it. */
    private void showAppMenu(View anchor, App app) {
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(8), dp(8), dp(8), dp(8));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(16));
        bg.setColor(0xF02A2A2E);
        bg.setStroke(dp(1), 0x26FFFFFF);
        list.setBackground(bg);
        PopupWindow pw = new PopupWindow(list, dp(220), -2, true);
        List<TextView> rows = new ArrayList<>();
        List<String> cur = new ArrayList<>();
        for (View c : dockCards) cur.add(((App) c.getTag()).pkg);
        int at = cur.indexOf(app.pkg);
        if (at >= 0) {
            if (at > 0) rows.add(inputRow("Move left", () -> { Collections.swap(cur, at, at - 1); saveDock(cur, app.pkg); }));
            if (at < cur.size() - 1) rows.add(inputRow("Move right", () -> { Collections.swap(cur, at, at + 1); saveDock(cur, app.pkg); }));
            rows.add(inputRow("Move to apps list", () -> {
                cur.remove(app.pkg);   // the cursor stays in the row, on the neighbour
                saveDock(cur, cur.isEmpty() ? app.pkg : cur.get(Math.min(at, cur.size() - 1)));
            }));
        } else {
            rows.add(inputRow("Add to main row", () -> {
                if (cur.size() >= 8) { android.widget.Toast.makeText(this, "Main row is full - move one out first", android.widget.Toast.LENGTH_LONG).show(); return; }
                cur.add(app.pkg);
                saveDock(cur, app.pkg);
            }));
        }
        rows.add(inputRow("Hide from Home", () -> {
            Set<String> h = userHidden();
            h.add(app.pkg);
            layoutPrefs(this).edit().putStringSet("hidden", h).commit();
            buildApps();
        }));
        rows.add(inputRow("App info", () -> openAppPage(app.pkg)));
        try {
            if ((getPackageManager().getApplicationInfo(app.pkg, 0).flags & android.content.pm.ApplicationInfo.FLAG_SYSTEM) == 0)
                rows.add(inputRow("Uninstall", () -> uninstall(app.pkg)));
        } catch (PackageManager.NameNotFoundException ignored) { }
        for (TextView r : rows) {
            r.setOnClickListener(v -> { pw.dismiss(); ((Runnable) v.getTag()).run(); });
            list.addView(r, new LinearLayout.LayoutParams(-1, dp(36)));
        }
        for (int i = 0; i < rows.size(); i++) {
            TextView r = rows.get(i);
            r.setNextFocusUpId(rows.get(Math.max(0, i - 1)).getId());
            r.setNextFocusDownId(rows.get(Math.min(rows.size() - 1, i + 1)).getId());
            r.setNextFocusLeftId(r.getId());
            r.setNextFocusRightId(r.getId());
        }
        pw.setOutsideTouchable(true);
        pw.setElevation(dp(16));
        pw.setOnDismissListener(() -> { inputsPopup = null; anchor.requestFocus(); });
        inputsPopup = pw;
        list.measure(View.MeasureSpec.makeMeasureSpec(dp(220), View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED);
        int[] loc = new int[2];
        anchor.getLocationOnScreen(loc);
        int screenH = getResources().getDisplayMetrics().heightPixels;
        int y = loc[1] + anchor.getHeight() + dp(6);
        if (y + list.getMeasuredHeight() > screenH - dp(16)) y = Math.max(dp(8), loc[1] - list.getMeasuredHeight() - dp(6));
        pw.showAtLocation(anchor, Gravity.TOP | Gravity.START, Math.max(dp(8), loc[0]), y);
        rows.get(0).requestFocus();
    }

    /** Amazon's app page carries the only Uninstall that works: Fire OS accepts ACTION_DELETE from a
     *  third-party caller and then drops it, so the installer never appears. On other devices the
     *  normal uninstall dialog is used, with the app page as the fallback. */
    private void uninstall(String pkg) {
        if (!"Amazon".equalsIgnoreCase(Build.MANUFACTURER)
                && launch(new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + pkg)))) return;
        android.widget.Toast.makeText(this, "Press Uninstall on this screen", android.widget.Toast.LENGTH_LONG).show();
        openAppPage(pkg);
    }

    private void openAppPage(String pkg) {
        if (!launch(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + pkg))))
            openFullSettings();
    }

    private boolean hasPassthroughInputs() {
        TvInputManager tim = (TvInputManager) getSystemService(TV_INPUT_SERVICE);
        if (tim == null) return false;
        for (TvInputInfo t : tim.getTvInputList()) if (t.isPassthroughInput() && !t.isHidden(this) && !t.getId().startsWith("com.amazon.") && !t.getId().toLowerCase().contains("arcinput")) return true;
        return false;
    }

    private void showInputs(View anchor) {
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(8), dp(8), dp(8), dp(8));
        // The sheet's own glass, not a grey phone menu: near-black, a hairline, an 18dp corner.
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(18));
        bg.setColor(0xFA0E0E10);
        bg.setStroke(Math.max(1, dp(1)), 0x33FFFFFF);
        list.setBackground(bg);

        PopupWindow pw = new PopupWindow(list, dp(232), -2, true);
        List<TextView> rows = new ArrayList<>();

        TvInputManager tim = (TvInputManager) getSystemService(TV_INPUT_SERVICE);
        List<TvInputInfo> inputs = new ArrayList<>();
        if (tim != null) for (TvInputInfo t : tim.getTvInputList()) {
            if (t.isPassthroughInput() && !t.isHidden(this) && !t.getId().startsWith("com.amazon.") && !t.getId().toLowerCase().contains("arcinput")) inputs.add(t);
        }
        Collections.sort(inputs, (x, y) -> inputLabel(x).compareToIgnoreCase(inputLabel(y)));
        for (TvInputInfo t : inputs) rows.add(inputRow(inputLabel(t), () -> switchInput(t)));
        if (isInstalled(liveTvPkg)) rows.add(inputRow("Live TV", () -> openPackage(liveTvPkg)));
        if (inputs.isEmpty() && isInstalled(inputPickerPkg)) rows.add(inputRow("All sources…", () -> openPackage(inputPickerPkg)));

        if (rows.isEmpty()) rows.add(inputRow("Settings", () -> launch(new Intent(Settings.ACTION_SETTINGS))));
        for (TextView r : rows) {
            r.setOnClickListener(v -> { pw.dismiss(); ((Runnable) v.getTag()).run(); });
            list.addView(r, new LinearLayout.LayoutParams(-1, dp(44)));   // a TV row, not a phone row
        }
        for (int i = 0; i < rows.size(); i++) {
            TextView r = rows.get(i);
            r.setNextFocusUpId(rows.get(Math.max(0, i - 1)).getId());
            r.setNextFocusDownId(rows.get(Math.min(rows.size() - 1, i + 1)).getId());
            r.setNextFocusLeftId(r.getId());
            r.setNextFocusRightId(r.getId());
        }
        pw.setOutsideTouchable(true);
        pw.setElevation(dp(16));
        pw.setOnDismissListener(() -> {
            inputsPopup = null;
            if (actionSettings != null) actionSettings.requestFocus();   // back to the pill that opened it
        });
        inputsPopup = pw;
        // Anchor to the pill, never to the row that asked: the Settings sheet is hidden by the time
        // this opens, and a popup anchored to a hidden view lands on its stale coordinates - in the
        // middle of the home screen. (That is exactly how the Cube showed it.)
        View pill = actionSettings != null && actionSettings.isAttachedToWindow() ? actionSettings : anchor;
        if (pill.isAttachedToWindow()) pw.showAsDropDown(pill, 0, dp(8), Gravity.END);
        else pw.showAtLocation(page, Gravity.TOP | Gravity.END, dp(HomeTheme.SAFE), dp(HomeTheme.ACTION_TOP + 60));
        rows.get(0).requestFocus();
    }

    /**
     * Hands a passthrough input to whichever app tunes it. Fire OS's player can still refuse it
     * ("No tune target found", which is what the Cube does for its phantom HDMI1): the intent
     * starts, nothing appears, and the screen is ours again. So look again once it has had its
     * chance and say out loud that the input did not come up.
     */
    private void switchInput(TvInputInfo info) {
        Intent i = new Intent(Intent.ACTION_VIEW, TvContract.buildChannelUriForPassthroughInput(info.getId()));
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (!launch(i)) {
            if (inputPickerPkg.isEmpty() || !openPackage(inputPickerPkg))
                android.widget.Toast.makeText(this, inputLabel(info) + " can't be opened from here",
                        android.widget.Toast.LENGTH_LONG).show();
            return;
        }
        final String label = inputLabel(info);
        handler.postDelayed(() -> {
            if (hasWindowFocus())
                android.widget.Toast.makeText(this, label + " isn't available on this device",
                        android.widget.Toast.LENGTH_LONG).show();
        }, 1800);
    }

    private String inputLabel(TvInputInfo t) {
        CharSequence c = t.loadCustomLabel(this);
        if (c == null || c.length() == 0) c = t.loadLabel(this);
        return String.valueOf(c);
    }

    private TextView inputRow(String label, Runnable action) {
        TextView r = text(Typo.CAPTION, "sans-serif", Color.WHITE);   // nothing on this screen is below a caption
        r.setText(label);
        r.setTag(action);
        r.setId(View.generateViewId());
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(14), 0, dp(14), 0);
        r.setFocusable(true);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(12));
        bg.setColor(Color.TRANSPARENT);
        r.setBackground(bg);
        // The same focus as the Settings rows: a lighter pane of the same glass, never an inverted
        // white bar (which is what made a one-row popup look like a search box).
        r.setOnFocusChangeListener((v, has) -> {
            bg.setColor(has ? 0x1FFFFFFF : Color.TRANSPARENT);
            r.setTextColor(Color.WHITE);
        });
        return r;
    }

    private void updateClock() {
        // Digits only, in the device's own zone: the meridian is noise on a screen this quiet.
        long now = System.currentTimeMillis() / 1000L;
        java.time.ZoneId zone = java.time.ZoneId.systemDefault();
        rollClock(Times.clockDigits(now, android.text.format.DateFormat.is24HourFormat(this), zone));
        if (greet != null) greet.setText(Typo.hello(Times.greeting(now, zone), familyName));
        if (dateLine != null) dateLine.setText(Times.dateLine(now, zone));
        applyWeatherFx();   // the sun moves a little every minute
        for (Deck d : decks()) d.minute();
    }

    /**
     * What the pill can honestly say about a wired link.
     *
     * The negotiated rate lives in /sys/class/net/<iface>/speed, which Fire OS 7 denies to apps and
     * the shell alike (measured on the Cube: EACCES); a firmware that allows it gets "Link 1 Gbps".
     * Next is a rate the snapshot supplies (eth_mbps, e.g. the router's port). Fire OS's own network
     * agent advertises a flat 100 Mbps for every Ethernet link, so that number is a floor and only a
     * higher one is printed. A recognised USB adapter is a rating, not a negotiated link - an RTL8153
     * on a 100 Mbps switch is still a "gigabit adapter", and the Cube's USB 2.0 port carries about
     * 300 Mbps whatever the adapter - so it says so: "Gigabit adapter".
     */
    private String ethernetDetail() {
        int direct = ethernetMbpsSysfs();
        if (direct > 0) return "Link " + linkRate(direct);
        int fromHa = (int) number(haEthMbps, 0);
        if (fromHa > 0) return "Link " + linkRate(fromHa);
        int usb = usbEthernetMbps();
        if (usb > 0) return (usb == 1000 ? "Gigabit" : linkRate(usb)) + " adapter";
        int capability = ethernetMbpsCapability();
        return capability > 100 ? "Link " + linkRate(capability) : "";
    }

    /** What the Ethernet network agent advertises, in Mbps. Often a floor; see {@link #ethernetMbps}. */
    private int ethernetMbpsCapability() {
        try {
            android.net.ConnectivityManager cm =
                    (android.net.ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            if (cm != null) {
                for (android.net.Network n : cm.getAllNetworks()) {
                    android.net.NetworkCapabilities nc = cm.getNetworkCapabilities(n);
                    if (nc == null || !nc.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET))
                        continue;
                    int kbps = Math.max(nc.getLinkDownstreamBandwidthKbps(),
                            nc.getLinkUpstreamBandwidthKbps());
                    if (kbps > 0) return Math.max(1, Math.round(kbps / 1000f));
                }
            }
        } catch (RuntimeException ignored) { }
        return 0;
    }

    /**
     * A wired USB adapter's own class, from its vendor/product ids. No permission is needed to
     * enumerate devices, and the ids are what the kernel matches drivers on, so this is stable
     * across names and firmware. Only parts faster than the advertised 100 Mbps are listed.
     */
    private int usbEthernetMbps() {
        try {
            android.hardware.usb.UsbManager um =
                    (android.hardware.usb.UsbManager) getSystemService(USB_SERVICE);
            if (um == null) return 0;
            int best = 0;
            for (android.hardware.usb.UsbDevice dev : um.getDeviceList().values()) {
                int vendor = dev.getVendorId(), product = dev.getProductId();
                if (vendor == 0x0BDA) {                          // Realtek
                    if (product == 0x8153) best = Math.max(best, 1000);   // RTL8153 gigabit
                    else if (product == 0x8156) best = Math.max(best, 2500);   // RTL8156 2.5G
                } else if (vendor == 0x0B95 && product == 0x1790) {   // ASIX AX88179
                    best = Math.max(best, 1000);
                }
            }
            return best;
        } catch (RuntimeException ignored) {
            return 0;
        }
    }

    /** "1 Gbps", "2.5 Gbps", "866 Mbps": a link rate the way a router prints it. */
    private static String linkRate(int mbps) {
        if (mbps < 1000) return mbps + " Mbps";
        if (mbps % 1000 == 0) return (mbps / 1000) + " Gbps";
        return String.format(Locale.US, "%.1f Gbps", mbps / 1000f);
    }

    /** The interface's own /sys speed, where the firmware lets an app read it. */
    private static int ethernetMbpsSysfs() {
        try {
            java.util.Enumeration<java.net.NetworkInterface> all = java.net.NetworkInterface.getNetworkInterfaces();
            while (all != null && all.hasMoreElements()) {
                java.net.NetworkInterface iface = all.nextElement();
                String name = iface.getName();
                if (name == null || !name.startsWith("eth") || !iface.isUp()) continue;
                java.io.BufferedReader r = new java.io.BufferedReader(
                        new java.io.FileReader("/sys/class/net/" + name + "/speed"));
                try {
                    int mbps = Integer.parseInt(r.readLine().trim());
                    if (mbps > 0) return mbps;
                } catch (Exception ignored) {
                } finally {
                    try { r.close(); } catch (Exception ignored) { }
                }
            }
        } catch (Exception ignored) { }
        return 0;
    }

    private boolean isEthernet() {
        android.net.ConnectivityManager cm =
                (android.net.ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        android.net.NetworkInfo ni = cm == null ? null : cm.getActiveNetworkInfo();
        return ni != null && ni.isConnected()
                && ni.getType() == android.net.ConnectivityManager.TYPE_ETHERNET;
    }

    private void setNet(String label) {
        netLabel = label;
        if (settingsNet != null) settingsNet.setText(label);
        if (netChip == null) return;
        int icon = isEthernet() ? R.drawable.ic_ethernet : R.drawable.ic_wifi;
        netChip.setTag(icon);
        paintChip(netChip, icon, netChip.isFocused(), netLabel);
    }

    private void updateWifi() {
        String name = "Wi-Fi";
        android.net.ConnectivityManager cm = (android.net.ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        android.net.NetworkInfo ni = cm == null ? null : cm.getActiveNetworkInfo();
        if (ni != null && ni.isConnected() && ni.getType() == android.net.ConnectivityManager.TYPE_ETHERNET) {
            String detail = ethernetDetail();
            setNet(detail.isEmpty() ? "Ethernet" : "Ethernet  \u00B7  " + detail);
            return;
        }
        try {
            WifiManager wm = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
            if (wm != null && wm.getConnectionInfo() != null) {
                String s = wm.getConnectionInfo().getSSID();
                if (s != null && !s.contains("unknown ssid")) name = s.replace("\"", "");
                if (wm.getConnectionInfo().getNetworkId() == -1) name = "Offline";
                else if (wm.getConnectionInfo().getLinkSpeed() > 0)
                    name += "  \u00B7  Link " + wm.getConnectionInfo().getLinkSpeed() + " Mbps";
            }
        } catch (SecurityException ignored) { }
        setNet(name);
    }

    /** The apps grid sits over the busiest part of the photo; browsing it deserves a floor. */
    private void dimBackdrop(boolean dim) {
        if (dim == shaded) return;
        shaded = dim;
        gridShade.animate().alpha(dim ? 1f : 0f).setDuration(HomeTheme.MS_REVEAL).start();
    }

    // ---------------------------------------------------------------- wallpaper

    private ImageView wallpaperLayer() {
        ImageView v = new ImageView(this);
        v.setScaleType(ImageView.ScaleType.CENTER_CROP);
        return v;
    }

    /** Decode the next photo off the main thread, then crossfade it in over the current one. */
    private void nextWallpaper() {
        handler.removeCallbacks(rotateWallpaper);
        if (wallpapers.length == 0) return;
        if (wallIndex < 0) wallIndex = getPreferences(MODE_PRIVATE).getInt("wallpaper", -1);
        wallIndex = (wallIndex + 1) % wallpapers.length;
        getPreferences(MODE_PRIVATE).edit().putInt("wallpaper", wallIndex).apply();
        wallChangedAt = SystemClock.elapsedRealtime();
        String name = "wallpapers/" + wallpapers[wallIndex];
        new Thread(() -> {
            Bitmap bm = null, tint = null, frost = null, land = null;
            try (java.io.InputStream in = getAssets().open(name)) {
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inPreferredConfig = Bitmap.Config.RGB_565;
                o.inMutable = true;
                bm = BitmapFactory.decodeStream(in, null, o);
            } catch (java.io.IOException ignored) { }
            if (bm != null) {
                // The glass tint and the frosted panel sample the photo as it is, before its washes.
                tint = Bitmap.createScaledBitmap(bm, 16, 9, true);
                frost = Blur.frost(bm, 160, 90);
                bakeWashes(bm);
                land = depthFor(name, bm);
            }
            Bitmap result = bm, t = tint, f = frost, l = land;
            runOnUiThread(() -> showWallpaper(result, t, f, l));
        }).start();
        scheduleWallpaper(WALLPAPER_INTERVAL_MS);
    }

    /** The minute turns over like the Lock Screen's: the old time lifts away, the new one rises in. */
    private void rollClock(String digits) {
        CharSequence was = clock.getText();
        if (digits.contentEquals(was)) return;
        if (was.length() == 0 || !clock.isShown()) {
            clock.setText(digits);
            return;
        }
        clock.animate().alpha(0f).translationY(-dp(4)).setDuration(HomeTheme.MS_FOCUS)
                .setInterpolator(HomeTheme.ease()).withLayer().withEndAction(() -> {
                    clock.setText(digits);
                    clock.setTranslationY(dp(4));
                    clock.animate().alpha(1f).translationY(0).setDuration(HomeTheme.MS_REVEAL)
                            .setInterpolator(HomeTheme.ease()).withLayer().start();
                }).start();
    }

    /**
     * The glass takes a little of the photo's colour (see {@link HomeTheme#glassFor}) and eases over
     * with the photo's own crossfade. The colour is saved so the Home-key cover's dock matches.
     */
    private void tintGlass(Bitmap bm) {
        Bitmap small = Bitmap.createScaledBitmap(bm, 16, 9, true);
        long r = 0, g = 0, b = 0;
        for (int y = 0; y < 9; y++) for (int x = 0; x < 16; x++) {
            int p = small.getPixel(x, y);
            r += Color.red(p); g += Color.green(p); b += Color.blue(p);
        }
        if (small != bm) small.recycle();
        int to = HomeTheme.glassFor(Color.rgb((int) (r / 144), (int) (g / 144), (int) (b / 144)));
        getSharedPreferences("launcher", MODE_PRIVATE).edit().putInt("glass", to).apply();
        ValueAnimator a = ValueAnimator.ofArgb(glassColor, to);
        a.setDuration(2000);
        a.addUpdateListener(an -> {
            glassColor = (int) an.getAnimatedValue();
            for (GradientDrawable gd : glasses) HomeTheme.fillGlass(gd, glassColor);
            for (TextView c : chips)
                if (!c.isFocused()) ((GradientDrawable) c.getBackground()).setColor(glassColor);
        });
        a.start();
    }

    /**
     * Paints the left and bottom washes into the photo itself, so a frame draws one full-screen
     * image instead of an image and two full-screen gradients: the gradients alone took the
     * Stick's dock moves from 18% to 76% janky frames. Drawn through the inverse of CENTER_CROP,
     * so they land where the wash views did. Off the UI thread, on a mutable bitmap.
     */
    private void bakeWashes(Bitmap bm) {
        android.util.DisplayMetrics m = getResources().getDisplayMetrics();
        int vw = m.widthPixels, vh = m.heightPixels;
        float s = Math.max(vw / (float) bm.getWidth(), vh / (float) bm.getHeight());
        Canvas c = new Canvas(bm);
        c.translate(bm.getWidth() / 2f, bm.getHeight() / 2f);
        c.scale(1 / s, 1 / s);
        c.translate(-vw / 2f, -vh / 2f);
        int dark = HomeTheme.washFor(bm);
        GradientDrawable left = HomeTheme.leftWash(dark), bottom = HomeTheme.bottomWash(dark);
        left.setDither(true);     // the photo is RGB_565: dither or the dark end bands
        bottom.setDither(true);
        left.setBounds(0, 0, vw, vh);
        left.draw(c);
        bottom.setBounds(0, vh - dp(340), vw, vh);
        bottom.draw(c);
    }

    /**
     * The land in front of the clock, for photos make-depth.py found a skyline in: that corner of
     * the washed photo, cut to the mask. Null for the rest. Off the UI thread.
     */
    private Bitmap depthFor(String photo, Bitmap washed) {
        String base = photo.substring(photo.lastIndexOf('/') + 1).replace(".jpg", "");
        try (java.io.InputStream in = getAssets().open("depth/" + base + ".png")) {
            Bitmap mask = BitmapFactory.decodeStream(in);
            if (mask == null) return null;
            Bitmap fg = Bitmap.createBitmap(mask.getWidth(), mask.getHeight(), Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(fg);
            c.drawBitmap(washed, -DEPTH_X, -DEPTH_Y, null);
            Paint p = new Paint();
            p.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN));
            c.drawBitmap(mask, 0, 0, p);
            mask.recycle();
            return fg;
        } catch (java.io.IOException e) {
            return null;   // no land behind the clock in this photo
        }
    }

    private void setDepth(ImageView photo, Bitmap fg) {
        if (depth == null) return;
        depthPhoto = fg == null ? null : photo;
        depth.setImageBitmap(fg);
        currentLand = fg;
        depthLast.reset();
    }

    /**
     * Every frame: lays the land exactly over its own photo (the photo's centre-crop, slow zoom,
     * parallax and crossfade) and gives it the time-of-day veil the photo has under it. Hidden
     * while the page is scrolled or the block is focused, when the photo under the clock changes.
     */
    /**
     * How far down the clock the land may start: it covers the digits' bottom 30% at most, so the
     * time always reads. A photo whose land rises higher shows a level edge on the digits there.
     */
    static int landTop(TextView clock) {
        android.graphics.Rect r = new android.graphics.Rect();
        clock.getPaint().getTextBounds("0", 0, 1, r);
        return clock.getBaseline() - Math.round(r.height() * 0.3f);
    }

    private void syncDepth() {
        ImageView photo = depthPhoto;
        boolean show = photo != null && scroll.getScrollY() == 0 && !statusBlock.isFocused()
                && gridShade.getAlpha() == 0f;
        int vis = show ? View.VISIBLE : View.GONE;
        if (depth.getVisibility() != vis) depth.setVisibility(vis);
        if (!show) return;
        ((View) depth.getParent()).getLocationInWindow(depthRoot);
        clock.getLocationInWindow(depthAt);
        // Down to the digits' baseline (they have no descenders): the box below it reaches the date.
        int cx = depthAt[0] - depthRoot[0], cy = depthAt[1] - depthRoot[1];
        int top = landTop(clock), ch = clock.getBaseline() + dp(1);
        if (depthClip.left != cx || depthClip.top != cy + top || depthClip.width() != clock.getWidth()
                || depthClip.bottom != cy + ch) {
            depthClip.set(cx, cy + top, cx + clock.getWidth(), cy + ch);
            depth.setClipBounds(depthClip);
        }
        depthM.set(photo.getImageMatrix());
        // Drawable units, not bitmap pixels: at the 0.8 UI density a drawable is 0.8 of its bitmap.
        Drawable pd = photo.getDrawable();
        float k = pd instanceof BitmapDrawable
                ? pd.getIntrinsicWidth() / (float) ((BitmapDrawable) pd).getBitmap().getWidth() : 1f;
        depthM.preTranslate(DEPTH_X * k, DEPTH_Y * k);
        depthM.postScale(photo.getScaleX(), photo.getScaleY(), photo.getPivotX(), photo.getPivotY());
        depthM.postTranslate(photo.getLeft() + photo.getTranslationX(), photo.getTop() + photo.getTranslationY());
        if (!depthM.equals(depthLast)) {
            depthLast.set(depthM);
            depth.setImageMatrix(depthM);
        }
        // The photo's fade, and the block's: dimmed for Continue Watching, the land dims with it.
        float a = photo.getAlpha() * statusBlock.getAlpha() * (1f - backdrop.getAlpha());
        if (depth.getAlpha() != a) depth.setAlpha(a);
        int tint = todVeil.getBackground() instanceof android.graphics.drawable.ColorDrawable
                ? ((android.graphics.drawable.ColorDrawable) todVeil.getBackground()).getColor() : 0;
        if (tint != depthTint) {
            depthTint = tint;
            if ((tint >>> 24) == 0) depth.clearColorFilter();
            else depth.setColorFilter(tint, android.graphics.PorterDuff.Mode.SRC_ATOP);
        }
    }

    /** A mark and a value that sit on the battery line: the roof's output, the house's load. */
    private LinearLayout energyGroup(int icon, int tint, TextView value) {
        LinearLayout g = new LinearLayout(this);
        g.setOrientation(LinearLayout.HORIZONTAL);
        g.setGravity(Gravity.CENTER_VERTICAL);
        g.setVisibility(View.GONE);
        ImageView mark = new ImageView(this);
        mark.setImageResource(icon);
        mark.setImageTintList(android.content.res.ColorStateList.valueOf(tint));
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(dp(HomeTheme.LINE_ICON), dp(HomeTheme.LINE_ICON));
        mp.leftMargin = dp(14);
        mp.rightMargin = dp(HomeTheme.LINE_ICON_GAP);
        g.addView(mark, mp);
        g.addView(value, new LinearLayout.LayoutParams(-2, -2));
        return g;
    }

    /** The wash views are only for a photo that has not had its washes painted in yet. */
    private void washViews(boolean on) {
        leftWash.setVisibility(on ? View.VISIBLE : View.GONE);
        bottomWash.setVisibility(on ? View.VISIBLE : View.GONE);
    }

    private void showWallpaper(Bitmap bm, Bitmap tint, Bitmap frost, Bitmap land) {
        if (bm == null || isDestroyed()) return;
        // Swap roles: the old front becomes the back, the new photo fades in on top.
        ImageView old = wallFront;
        wallFront = wallBack;
        wallBack = old;
        ViewGroup root = (ViewGroup) wallFront.getParent();
        root.removeView(wallFront);
        root.addView(wallFront, 1, new FrameLayout.LayoutParams(-1, -1));
        wallFront.setImageBitmap(bm);
        currentWall = bm;
        setDepth(wallFront, land);
        tintGlass(tint);
        if (haFrost != null) haFrost.setBlur(frost);
        wallFront.setAlpha(0f);
        // 1.03, not 1: the parallax needs a few dp of slack to lean into, and the drift still ends
        // at 1.09, so the photo moves as slowly as it always did.
        wallFront.setScaleX(1.03f);
        wallFront.setScaleY(1.03f);
        wallFront.setTranslationX(0f);
        wallFront.setTranslationY(0f);
        // The slow zoom moves the photo about 0.2px a second, so it steps once a second instead of
        // animating every frame: a per-frame animator redrew the whole screen 60 times a second at
        // idle (measured on the Cube) and left focus moves no GPU headroom. Stops with its photo.
        final ImageView kb = wallFront;
        final long driftFrom = SystemClock.elapsedRealtime();
        handler.post(new Runnable() {
            @Override public void run() {
                if (kb != wallFront || isDestroyed()) return;
                float t = Math.min(1f, (SystemClock.elapsedRealtime() - driftFrom)
                        / (float) (WALLPAPER_INTERVAL_MS + 4000));
                kb.setScaleX(1.03f + 0.06f * t);
                kb.setScaleY(1.03f + 0.06f * t);
                if (t < 1f) handler.postDelayed(this, 1000);
            }
        });
        wallFront.animate().alpha(1f).setDuration(firstWallpaper ? 600 : 2000).withEndAction(() -> {
            wallBack.setImageDrawable(null); // release the previous photo
            root.setBackground(null);        // the opaque photo covers it: black would be a wasted fill
            washViews(false);                // this photo has its washes painted in
        }).start();
        firstWallpaper = false;
        // A new photo starts centred, and may lean to wherever the cursor is on its first frame.
        lastFocusRegion = -1;
        lastFocusAt = 0;
        leanWallpaper(getCurrentFocus());
    }

    private boolean firstWallpaper = true;

    private void scheduleWallpaper(long delay) {
        handler.removeCallbacks(rotateWallpaper);
        handler.postDelayed(rotateWallpaper, Math.max(1000, delay));
    }

    /**
     * The photo the Home-key cover was already showing becomes the launcher's first frame, instead
     * of the launcher decoding the same file again while its black root shows through. The cover
     * holds a full decode of it in this same process, so this costs one reference, not one bitmap.
     */
    private void seedWallFromCover() {
        if (wallFront == null || wallpapers.length == 0) return;
        Bitmap photo = HomeKeyService.coverBitmap();
        int saved = getPreferences(MODE_PRIVATE).getInt("wallpaper", -1);
        int idx = saved < 0 ? -1 : ((saved % wallpapers.length) + wallpapers.length) % wallpapers.length;
        if (photo == null || idx < 0 || idx != HomeKeyService.coverBitmapIndex()) return;
        // The front layer, not the back: the first rotation swaps the two, so the seeded photo
        // becomes the layer the new one fades in over - instead of being replaced behind an empty
        // view, which is how the first fade would otherwise cross a black frame.
        wallFront.setImageBitmap(photo);
        ((View) wallFront.getParent()).setBackground(null);   // the photo covers the black
        // The cover's photo is shared and bare, so the wash views show over it until a copy with
        // the washes painted in is ready; that swap changes no pixel.
        final ImageView front = wallFront;
        new Thread(() -> {
            Bitmap copy = photo.copy(Bitmap.Config.RGB_565, true);
            if (copy == null) return;
            bakeWashes(copy);
            Bitmap land = depthFor(wallpapers[idx], copy);
            runOnUiThread(() -> {
                if (front != wallFront || !(front.getDrawable() instanceof BitmapDrawable)
                        || ((BitmapDrawable) front.getDrawable()).getBitmap() != photo) return;
                front.setImageBitmap(copy);
                currentWall = copy;
                washViews(false);
                setDepth(front, land);
            });
        }).start();
    }

    /**
     * The parallax: the photo moves a few dp against the cursor, so the glass and the type read as
     * sitting in front of it rather than on it. Eight dp across and five down stay well inside the
     * 3% the drift keeps spare, and only the one image view moves. The sheet, the settings page
     * and a launch all own the screen while they are up, so the photo holds still.
     */
    private void leanWallpaper(View focus) {
        if (wallFront == null || focus == null || !motion()) return;
        if (haOpen || launchVeil != null
                || (settingsPage != null && settingsPage.getVisibility() == View.VISIBLE)) return;
        int w = wallFront.getWidth(), h = wallFront.getHeight();
        if (w == 0 || h == 0) return;
        // Once per arrival, not once per keypress: a row change, or the first move after a pause.
        // Holding right along the dock is several tiles and one lean; letting go and pressing again
        // is a second one, which is what makes it read as the photo answering the cursor.
        long now = SystemClock.uptimeMillis();
        int region = focusRegion(focus);
        boolean moved = region != lastFocusRegion || now - lastFocusAt >= HomeTheme.LEAN_QUIET_MS;
        lastFocusRegion = region;
        lastFocusAt = now;
        if (!moved) return;
        int[] at = new int[2];
        focus.getLocationInWindow(at);
        float cx = (at[0] + focus.getWidth() / 2f) / w;      // 0 at the left edge, 1 at the right
        int dx = Math.round(-(cx - 0.5f) * 2f * dp(8));
        int dy = at[1] + focus.getHeight() / 2 > h * 0.6f ? -dp(5) : 0;   // a lower row pulls it up
        // An ObjectAnimator, not view.animate(): that one animator also owns the photo's crossfade,
        // and starting it here would cut the fade short every time the cursor moved.
        ObjectAnimator a = ObjectAnimator.ofPropertyValuesHolder(wallFront,
                PropertyValuesHolder.ofFloat(View.TRANSLATION_X, dx),
                PropertyValuesHolder.ofFloat(View.TRANSLATION_Y, dy));
        a.setDuration(HomeTheme.MS_TILT);
        a.setInterpolator(HomeTheme.ease());
        a.start();
    }

    // ---------------------------------------------------------------- backdrop and dock light

    /**
     * Resting on a card puts its picture behind the whole screen, as the tvOS top shelf does; any
     * other row brings the wallpaper back. It waits for the cursor to settle, so passing over a
     * card loads nothing.
     */
    private void backdropFor(View focus) {
        Feed.Item it = null;
        for (Deck d : decks()) if (d != null && d.root == focus && d.cur < d.items.size()) it = d.items.get(d.cur);
        if (focus != null && focus.getTag() instanceof Feed.Item) it = (Feed.Item) focus.getTag();
        String url = it == null || !it.isStill() ? "" : it.image;
        if (url.equals(backdropUrl)) return;
        backdropUrl = url;
        handler.removeCallbacks(loadBackdrop);
        if (url.isEmpty()) clearBackdrop();
        else handler.postDelayed(loadBackdrop, 400);
    }

    private void loadBackdrop() {
        final String url = backdropUrl;
        new Thread(() -> {
            Bitmap raw = Net.image(url, 4000, 4000, 1, NOW_PIXELS), made = null;
            // A portrait poster would be a strip of itself, blown up: those keep the wallpaper.
            if (raw != null && raw.getWidth() > raw.getHeight() * 1.3f) try {
                made = raw.copy(Bitmap.Config.ARGB_8888, true);
                if (made != null) {
                    bakeWashes(made);
                    Canvas c = new Canvas(made);
                    c.drawColor(0x40000000);   // artwork is busier than the wallpapers: the words come first
                    GradientDrawable left = HomeTheme.leftWash();
                    left.setBounds(0, 0, made.getWidth(), made.getHeight());
                    left.draw(c);
                    made.prepareToDraw();
                }
            } catch (OutOfMemoryError e) {
                made = null;
            }
            final Bitmap bm = made;
            runOnUiThread(() -> {
                if (!url.equals(backdropUrl) || isDestroyed()) return;
                if (bm == null) clearBackdrop();
                else showBackdrop(new BitmapDrawable(getResources(), bm));
            });
        }).start();
    }

    private void showBackdrop(Drawable next) {
        Drawable was = backdrop.getDrawable();
        if (was instanceof android.graphics.drawable.TransitionDrawable)
            was = ((android.graphics.drawable.TransitionDrawable) was).getDrawable(1);
        if (was != null && backdrop.getAlpha() > 0.5f) {   // card to card: one picture into the next
            android.graphics.drawable.TransitionDrawable t =
                    new android.graphics.drawable.TransitionDrawable(new Drawable[]{was, next});
            backdrop.setImageDrawable(t);
            t.startTransition(HomeTheme.MS_FADE);
        } else {
            backdrop.setImageDrawable(next);
            float from = motion() ? 1.05f : 1f;   // it settles into place as it arrives
            backdrop.setScaleX(from);
            backdrop.setScaleY(from);
        }
        backdrop.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(HomeTheme.MS_FADE * 2)
                .setInterpolator(HomeTheme.ease()).withEndAction(null).start();
    }

    private void clearBackdrop() {
        backdrop.animate().alpha(0f).setDuration(HomeTheme.MS_FADE).withEndAction(() -> {
            if (backdropUrl.isEmpty()) backdrop.setImageDrawable(null);   // let the picture go
        }).start();
    }

    private void lightDock(View focus) {
        if (focus == null || focus != dockAppsSlot && !dockCards.contains(focus)) {
            dockLight.off(true);
            return;
        }
        final int color = focus.getTag() instanceof App ? ((App) focus.getTag()).color : 0;
        // Posted: on the first focus of a start the tile has no place yet.
        focus.post(() -> {
            if (focus.isFocused()) dockLight.to(focus.getLeft() + focus.getWidth() / 2f, color, motion());
        });
    }

    /** The screen's rows, so a move within one can be told from a move between two. */
    private int focusRegion(View v) {
        if (dockCards.contains(v) || v == dockAppsSlot) return 1;
        if (cwCards.contains(v)) return 2;
        if (gridCards.contains(v)) return 3;
        if (chips.contains(v)) return 4;
        if (liveDeck != null && v == liveDeck.root) return 5;
        if (plexDeck != null && v == plexDeck.root) return 6;
        if (settingsRows.contains(v)) return 7;
        if (v == statusBlock) return 8;
        if (v == haPanel) return 9;
        return 0;
    }

    /**
     * Decorative motion: the lean, the sheen, the parallax and the launch zoom. Off leaves fades
     * only - the focus cue stays, because it is how the screen is read, not how it is decorated.
     * Android's own "remove animations" switch is honoured as well.
     */
    private boolean motion() {
        return motionFull && ValueAnimator.areAnimatorsEnabled();
    }

    /**
     * True when a banner has no artwork in it: one flat colour, a smooth gradient, or mostly
     * transparent. A whole-picture range is not enough to tell - Fire TV Troubleshooting's
     * banner is an orange gradient, which has range but nothing to look at. Local contrast is
     * the test: a logo or a wordmark has many sharp neighbour steps, a gradient has none.
     */
    private static boolean flatBanner(Drawable d) {
        try {
            final int w = 32, h = 18;
            Bitmap bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bm);
            d.setBounds(0, 0, w, h);
            d.draw(c);
            int opaque = 0;
            int[] luma = new int[w * h];
            for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
                int p = bm.getPixel(x, y);
                luma[y * w + x] = Color.alpha(p) < 200 ? -1
                        : (299 * Color.red(p) + 587 * Color.green(p) + 114 * Color.blue(p)) / 1000;
                if (luma[y * w + x] >= 0) opaque++;
            }
            bm.recycle();
            if (opaque < w * h * 0.6f) return true;
            int edges = 0;
            for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
                int a = luma[y * w + x];
                if (a < 0) continue;
                if (x + 1 < w && luma[y * w + x + 1] >= 0
                        && Math.abs(a - luma[y * w + x + 1]) > 24) edges++;
                if (y + 1 < h && luma[(y + 1) * w + x] >= 0
                        && Math.abs(a - luma[(y + 1) * w + x]) > 24) edges++;
            }
            return edges < 10;
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Average the banner's vivid pixels, then push saturation so the glow reads as a colour. */
    private static float averageLuma(Drawable d) {
        try {
            Bitmap bm = Bitmap.createBitmap(24, 14, Bitmap.Config.ARGB_8888);
            bm.eraseColor(Color.TRANSPARENT);
            Canvas c = new Canvas(bm);
            d.setBounds(0, 0, 24, 14);
            d.draw(c);
            float sum = 0, n = 0;
            for (int x = 0; x < 24; x++) for (int y = 0; y < 14; y++) {
                int px = bm.getPixel(x, y);
                float a = Color.alpha(px) / 255f;
                float l = (0.299f * Color.red(px) + 0.587f * Color.green(px) + 0.114f * Color.blue(px)) / 255f;
                sum += l * a + 0f * (1 - a);   // transparent counts as dark: the tile background is dark there
                n++;
            }
            return sum / n;
        } catch (RuntimeException e) { return 0f; }
    }

    private int sampleColor(String pkg, Drawable d) {
        Integer cached = colorCache.get(pkg);
        if (cached != null) return cached;
        int color = 0xFF3A3A3A;
        try {
            Bitmap bm = Bitmap.createBitmap(24, 14, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bm);
            d.setBounds(0, 0, 24, 14);
            d.draw(c);
            float[] hsv = new float[3];
            double r = 0, g = 0, b = 0, w = 0;
            for (int y = 0; y < 14; y++) for (int x = 0; x < 24; x++) {
                int p = bm.getPixel(x, y);
                if (Color.alpha(p) < 128) continue;
                Color.colorToHSV(p, hsv);
                double weight = 0.05 + hsv[1] * hsv[2];
                r += Color.red(p) * weight; g += Color.green(p) * weight; b += Color.blue(p) * weight; w += weight;
            }
            bm.recycle();
            if (w > 0) {
                Color.colorToHSV(Color.rgb((int) (r / w), (int) (g / w), (int) (b / w)), hsv);
                if (hsv[1] > 0.12f) { hsv[1] = Math.max(hsv[1], 0.75f); hsv[2] = 0.85f; }
                else { hsv[1] = 0f; hsv[2] = 0.45f; }
                color = Color.HSVToColor(hsv);
            }
        } catch (RuntimeException ignored) { }
        colorCache.put(pkg, color);
        return color;
    }

    // ---------------------------------------------------------------- entrance

    /**
     * Top to bottom, one beat apart: the clock, the actions, each card, the glass, then the dock's
     * tiles left to right. Object animators, not view.animate(): a start delay set there sticks to
     * the view and would hold back every focus lift that follows.
     */
    private void playEntrance() {
        int beat = 0;
        if (statusBlock != null) rise(statusBlock, dp(8), beat++);
        if (topActions != null) rise(topActions, dp(8), beat++);
        for (Deck dk : decks()) if (dk != null && dk.showing()) rise(dk.root, dp(8), beat++);
        if (dockPillRow != null) rise(dockPillRow, dp(16), beat++);
        // Tiles fade only: the focused one is already lifted, and its lift is a translation.
        for (int i = 0; i < dockCards.size(); i++)
            rise(dockCards.get(i), 0, beat + i * 0.5f);
        if (dockAppsSlot != null) rise(dockAppsSlot, 0, beat + dockCards.size() * 0.5f);
    }

    private void rise(View v, float fromY, float beat) {
        v.setAlpha(0f);
        ObjectAnimator a = fromY == 0
                ? ObjectAnimator.ofFloat(v, View.ALPHA, 0f, 1f)
                : ObjectAnimator.ofPropertyValuesHolder(v,
                        PropertyValuesHolder.ofFloat(View.ALPHA, 0f, 1f),
                        PropertyValuesHolder.ofFloat(View.TRANSLATION_Y, fromY, 0f));
        a.setStartDelay(Math.round(beat * HomeTheme.STAGGER));
        a.setDuration(HomeTheme.MS_FADE);
        a.setInterpolator(HomeTheme.ease());
        final int layer = v.getLayerType();   // the status block keeps its layer for good
        a.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationStart(Animator an) { v.setLayerType(View.LAYER_TYPE_HARDWARE, null); }
            @Override public void onAnimationEnd(Animator an) { v.setLayerType(layer, null); }
        });
        a.start();
    }

    /** Last horizontal D-pad step, -1 left or +1 right: which way a newly focused tile leans. */
    private int lastStep;
    /** When focus last moved, and which region it was in: the photo leans once per arrival. */
    private long lastFocusAt;
    private int lastFocusRegion = -1;
    /** When the remote was last pressed, and how long the cards wait after it before turning. */
    private long lastKeyAt;
    private static final long KEY_QUIET_MS = 1200;

    /**
     * The focus lift the dock and the apps grid share: a small overshoot in, an ease out, and on a
     * sideways move a lean of {@link HomeTheme#TILT} degrees that levels out behind it.
     */
    private void lift(View v, boolean has, float scale) {
        v.animate().scaleX(has ? scale : 1f).scaleY(has ? scale : 1f)
                .translationY(has ? -dp(HomeTheme.DOCK_FOCUS_LIFT) : 0)
                .setInterpolator(has ? HomeTheme.settle() : HomeTheme.ease())
                .setDuration(HomeTheme.MS_FOCUS).start();
        if (has && lastStep != 0 && motion()) {
            v.setCameraDistance(8000 * getResources().getDisplayMetrics().density);
            ObjectAnimator t = ObjectAnimator.ofFloat(v, View.ROTATION_Y, -lastStep * HomeTheme.TILT, 0f);
            t.setDuration(HomeTheme.MS_TILT);
            t.setInterpolator(HomeTheme.ease());
            t.start();
        } else if (!has) {
            v.setRotationY(0f);
        }
    }

    /** The dock's spring, for a view the framework will not animate inside a scroll view. */
    private void springScale(View v, float to) {
        ValueAnimator a = ValueAnimator.ofFloat(v.getScaleX(), to);
        a.setDuration(HomeTheme.MS_FOCUS);
        a.setInterpolator(to > 1f ? HomeTheme.settle() : HomeTheme.ease());
        a.addUpdateListener(an -> {
            float s = (float) an.getAnimatedValue();
            v.setScaleX(s);
            v.setScaleY(s);
        });
        a.start();
    }

    // ---------------------------------------------------------------- helpers

    private boolean launch(Intent i) {
        Soundscape.stop();   // an app has its own sound
        try {
            if (!i.hasCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private boolean isInstalled(String pkg) {
        if (pkg == null || pkg.isEmpty()) return false;
        try {
            getPackageManager().getPackageInfo(pkg, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    private boolean openPackage(String pkg) {
        Intent i = getPackageManager().getLeanbackLaunchIntentForPackage(pkg);
        if (i == null) i = getPackageManager().getLaunchIntentForPackage(pkg);
        return i != null && launch(i);
    }

    private TextView text(float sp, String family, int color) {
        TextView t = new TextView(this);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, Typo.atLeastCaption(sp));
        t.setTypeface(Typo.family(this, family));
        t.setTextColor(color);
        return t;
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private static FrameLayout.LayoutParams lp(int w, int h, int gravity, int l, int t, int r, int b) {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(w, h, gravity);
        p.setMargins(l, t, r, b);
        return p;
    }

    private static LinearLayout.LayoutParams llp(int w, int h, int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.setMargins(l, t, r, b);
        return p;
    }

    private static int withAlpha(int c, float a) {
        return Color.argb(Math.round(a * 255), Color.red(c), Color.green(c), Color.blue(c));
    }

    private static int darken(int c, float f) {
        return Color.rgb((int) (Color.red(c) * f), (int) (Color.green(c) * f), (int) (Color.blue(c) * f));
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        View before = getCurrentFocus();
        boolean handled = routeKey(e);
        if (soundsOn && e.getAction() == KeyEvent.ACTION_DOWN) {
            int k = e.getKeyCode();
            if ((k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER) && e.getRepeatCount() == 0) {
                if (before != null && before.isClickable()) Clicks.select();
            } else if ((k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT
                    || k == KeyEvent.KEYCODE_DPAD_UP || k == KeyEvent.KEYCODE_DPAD_DOWN)
                    && getCurrentFocus() != before) {
                Clicks.move(k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_UP ? -1 : 1);
            }
        }
        bumpAtEdge(e, before);
        return handled;
    }

    /**
     * Pressing past the end of a row nudges the tile that way and back, as tvOS does, so the
     * remote never seems to have done nothing. Once per press: a held key does not shake it.
     */
    private void bumpAtEdge(KeyEvent e, View before) {
        int k = e.getKeyCode();
        if (e.getAction() != KeyEvent.ACTION_DOWN || e.getRepeatCount() != 0 || before == null
                || getCurrentFocus() != before || !motion()) return;
        if (k != KeyEvent.KEYCODE_DPAD_LEFT && k != KeyEvent.KEYCODE_DPAD_RIGHT) return;
        if (!(before.getTag() instanceof App) && before != dockAppsSlot && !cwCards.contains(before)) return;
        float dx = (k == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1) * dp(7);
        ObjectAnimator b = ObjectAnimator.ofFloat(before, View.TRANSLATION_X, 0f, dx, -dx * 0.3f, 0f);
        b.setDuration(260);
        b.setInterpolator(HomeTheme.ease());
        b.start();
    }

    private boolean routeKey(KeyEvent e) {
        kickIdle();
        if (e.getAction() == KeyEvent.ACTION_DOWN) {
            int k = e.getKeyCode();
            lastStep = k == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : k == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : 0;
            lastKeyAt = SystemClock.uptimeMillis();
            if (k == KeyEvent.KEYCODE_DPAD_UP || k == KeyEvent.KEYCODE_DPAD_DOWN
                    || k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT
                    || k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER) userNavigated = true;
            View now = getCurrentFocus();
            // Down from the pill opens the hidden row. Routed here, not by nextFocusDownId, because
            // the row is GONE at rest and focus search cannot find a view that is not there.
            if (e.getKeyCode() == KeyEvent.KEYCODE_DPAD_DOWN && dockCards.contains(now)
                    && !cwCards.isEmpty()) {
                revealContinue();
                return true;
            }
            // Up from a resume tile puts the row away and lands back on the pill.
            if (e.getKeyCode() == KeyEvent.KEYCODE_DPAD_UP && cwCards.contains(now)) {
                hideContinue();
                if (!dockCards.isEmpty()) dockCards.get(0).requestFocus();
                return true;
            }
            // The dock's ends wrap even if focus search ignores the explicit ids.
            if (k == KeyEvent.KEYCODE_DPAD_LEFT && !dockCards.isEmpty()
                    && now == dockCards.get(0) && dockAppsSlot != null) {
                dockAppsSlot.requestFocus();
                return true;
            }
            if (k == KeyEvent.KEYCODE_DPAD_RIGHT && now == dockAppsSlot && !dockCards.isEmpty()) {
                dockCards.get(0).requestFocus();
                return true;
            }
            // Up from the pill lands on the card directly above it, not in the status block.
            if (e.getKeyCode() == KeyEvent.KEYCODE_DPAD_UP && dockCards.contains(now)) {
                int i = dockCards.indexOf(now);
                Deck up = i * 2 < dockCards.size()
                        ? (liveDeck != null && liveDeck.showing() ? liveDeck : plexDeck)
                        : (plexDeck != null && plexDeck.showing() ? plexDeck : liveDeck);
                if (up != null && up.showing()) {
                    up.root.requestFocus();
                    return true;
                }
            }
        }
        if (e.getKeyCode() == KeyEvent.KEYCODE_SETTINGS && e.getAction() == KeyEvent.ACTION_UP) {
            showSettings();
            return true;
        }
        // The remote's menu button: the focused app's menu (the same as holding OK), or Settings
        // anywhere else on Home.
        if (e.getKeyCode() == KeyEvent.KEYCODE_MENU) {
            if (e.getAction() == KeyEvent.ACTION_UP) {
                View f = getCurrentFocus();
                if (f != null && f.getTag() instanceof App) showAppMenu(f, (App) f.getTag());
                else if (settingsPage == null || settingsPage.getVisibility() != View.VISIBLE) showSettings();
                else hideSettings();
            }
            return true;
        }
        return super.dispatchKeyEvent(e);
    }

    // ---------------------------------------------------------------- open and idle

    /**
     * OK on a tile: a copy of it grows toward the middle of the screen and dissolves into black,
     * so the app arrives out of the tile instead of by a cut. The app starts at the same moment;
     * the veil only covers the second or so Fire OS takes to draw it, and leaves on stop.
     */
    private void zoomOpen(View from, App app) {
        clearVeil(false);
        if (!motion()) return;   // reduced motion: the app arrives by a plain cut, as it always could
        if (from.getWidth() == 0) return;
        ViewGroup decor = (ViewGroup) getWindow().getDecorView();
        float density = getResources().getDisplayMetrics().density;
        float s = 1f;   // the tile's on-screen scale: its own and every parent's lift
        for (View v = from; v != null && v != decor; v = v.getParent() instanceof View ? (View) v.getParent() : null)
            s *= v.getScaleX();
        int[] at = new int[2];
        from.getLocationInWindow(at);
        int w = from.getWidth(), h = from.getHeight();
        FrameLayout veil = new FrameLayout(this);
        View black = new View(this);
        black.setBackgroundColor(Color.BLACK);
        black.setAlpha(0f);
        veil.addView(black, new FrameLayout.LayoutParams(-1, -1));
        FrameLayout copy = AppTile.dock(this, app, density);
        copy.setPivotX(0);
        copy.setPivotY(0);
        copy.setScaleX(s);
        copy.setScaleY(s);
        copy.setTranslationX(at[0]);
        copy.setTranslationY(at[1]);
        veil.addView(copy, new FrameLayout.LayoutParams(w, h));
        decor.addView(veil, new FrameLayout.LayoutParams(-1, -1));
        launchVeil = veil;

        int sw = decor.getWidth(), sh = decor.getHeight();
        float end = sw * 0.7f / w;
        copy.animate().scaleX(end).scaleY(end)
                .translationX((sw - w * end) / 2f).translationY((sh - h * end) / 2f)
                .setInterpolator(HomeTheme.ease()).setDuration(340).withLayer().start();
        ObjectAnimator fade = ObjectAnimator.ofFloat(copy, View.ALPHA, 1f, 0f);
        fade.setStartDelay(140);
        fade.setDuration(220);
        fade.start();
        black.animate().alpha(1f).setDuration(300).start();
    }

    /** Takes the launch veil away: at once when the app has the screen, gently on a return. */
    private void clearVeil(boolean fade) {
        final FrameLayout v = launchVeil;
        if (v == null) return;
        launchVeil = null;
        final ViewGroup decor = (ViewGroup) getWindow().getDecorView();
        if (!fade) { decor.removeView(v); return; }
        v.animate().alpha(0f).setDuration(HomeTheme.MS_REVEAL).withEndAction(() -> decor.removeView(v)).start();
    }

    /** 16:9 container. */
    static final class AspectFrame extends FrameLayout {
        AspectFrame(Context c) { super(c); }
        @Override protected void onMeasure(int w, int h) {
            int width = MeasureSpec.getSize(w);
            super.onMeasure(w, MeasureSpec.makeMeasureSpec(width * 9 / 16, MeasureSpec.EXACTLY));
        }
    }

    /** ScrollView that never auto-scrolls to the focused child; the activity scrolls it by row. */
    static final class HomeScrollView extends android.widget.ScrollView {
        HomeScrollView(Context c) { super(c); }
        @Override protected int computeScrollDeltaToGetChildRectOnScreen(android.graphics.Rect r) { return 0; }
    }


}
