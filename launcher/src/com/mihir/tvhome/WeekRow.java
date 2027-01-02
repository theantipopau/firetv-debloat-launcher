package com.mihir.tvhome;

import android.content.Context;
import android.content.res.ColorStateList;
import android.util.TypedValue;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

/** Five narrow columns, nothing round them: the day, its sky, the high and, with room, a quieter low. */
final class WeekRow extends LinearLayout {
    private final float small, big;
    private final boolean lows;
    private String shown = "";

    WeekRow(Context c, float smallSp, float bigSp, boolean lows) {
        super(c);
        small = smallSp;
        big = bigSp;
        this.lows = lows;
        setVisibility(GONE);
    }

    /** The snapshot's {@code forecast}; empty or missing hides the row. */
    void show(JSONArray days) {
        String now = days == null ? "" : days.toString();
        if (now.equals(shown)) return;
        shown = now;
        removeAllViews();
        for (int i = 0; days != null && i < Math.min(5, days.length()); i++) {
            JSONObject d = days.optJSONObject(i);
            if (d == null || d.optString("hi", "").isEmpty()) continue;
            LinearLayout col = new LinearLayout(getContext());
            col.setOrientation(VERTICAL);
            col.addView(text(i == 0 ? "Today" : d.optString("day", ""), small, HomeTheme.TEXT_70, false));
            ImageView sky = new ImageView(getContext());
            sky.setImageResource(sky(d.optString("cond", "")));
            sky.setImageTintList(ColorStateList.valueOf(HomeTheme.TEXT_90));
            LayoutParams ip = new LayoutParams(dp(20), dp(20));
            ip.topMargin = ip.bottomMargin = dp(6);
            col.addView(sky, ip);
            LinearLayout temps = new LinearLayout(getContext());
            temps.addView(text(d.optString("hi", "") + "\u00B0", big, HomeTheme.TEXT_90, true));
            if (lows) {
                LayoutParams lp = new LayoutParams(-2, -2);
                lp.leftMargin = dp(4);
                temps.addView(text(d.optString("lo", "") + "\u00B0", small, HomeTheme.TEXT_60, false), lp);
            }
            col.addView(temps);
            addView(col, new LayoutParams(0, -2, 1f));
        }
        setVisibility(getChildCount() == 0 ? GONE : VISIBLE);
    }

    private TextView text(String words, float sp, int color, boolean strong) {
        TextView t = new TextView(getContext());
        t.setText(words);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTypeface(strong ? Typo.medium(getContext()) : Typo.regular(getContext()));
        t.setTextColor(color);
        t.setShadowLayer(14, 0, 2, 0xCC000000);
        t.setIncludeFontPadding(false);
        t.setSingleLine(true);
        return t;
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private static int sky(String condition) {
        if (TimeOfDay.stormy(condition)) return R.drawable.ic_storm;
        if (TimeOfDay.raining(condition)) return R.drawable.ic_rain;
        if (condition.contains("partly")) return R.drawable.ic_partly;
        if (condition.contains("wind")) return R.drawable.ic_wind;
        return condition.contains("sunny") || condition.contains("clear") ? R.drawable.ic_sun : R.drawable.ic_cloud;
    }
}
