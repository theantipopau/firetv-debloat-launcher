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
}
