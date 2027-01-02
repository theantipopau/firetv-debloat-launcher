package com.mihir.tvhome;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * Home Assistant's snapshot. The ages in it are true when the file is written; if Home Assistant
 * stops writing it (or the network goes) they stand still, and hours-old figures would look
 * current. {@link #aged} adds the time since, so those figures dim like any other stale value.
 */
final class Snapshot {
    private static final String[] TIMED =
            {"temp", "inside", "battery", "solar", "house", "grid", "bins", "ac", "car"};

    private Snapshot() { }

    static JSONObject aged(String body, long extraSec) throws JSONException {
        JSONObject j = new JSONObject(body);
        if (extraSec <= 60) return j;   // it is rewritten every 15 s: under a minute is current
        JSONObject ages = j.optJSONObject("ages");
        if (ages == null) j.put("ages", ages = new JSONObject());
        for (String k : TIMED) ages.put(k, ages.optLong(k, 0) + extraSec);
        return j;
    }

    /** The days after today in one line, for the sheet and the screensaver; empty when there is no forecast. */
    static String week(JSONObject j) {
        org.json.JSONArray a = j.optJSONArray("forecast");
        String[][] days = new String[a == null ? 0 : a.length()][];
        for (int i = 0; i < days.length; i++) {
            JSONObject d = a.optJSONObject(i);
            days[i] = d == null ? null : new String[] {d.optString("day", ""), d.optString("hi", ""), d.optString("lo", "")};
        }
        return Cards.forecastLine(days);
    }

    /** Today's events, a line for each time; empty when the snapshot has no list. */
    static String events(JSONObject j, boolean is24) {
        org.json.JSONArray a = j.optJSONArray("events");
        String[][] all = new String[a == null ? 0 : a.length()][];
        for (int i = 0; i < all.length; i++) {
            JSONObject e = a.optJSONObject(i);
            all[i] = e == null ? null : new String[] {e.optString("when", ""), e.optString("title", "")};
        }
        return Times.eventLines(all, is24);
    }
}
