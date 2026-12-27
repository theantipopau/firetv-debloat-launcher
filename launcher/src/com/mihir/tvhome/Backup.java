package com.mihir.tvhome;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Environment;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The viewer's own choices in one readable file, Download/TVHome/settings.json, which outlives an uninstall.
 * Only the choices: the Home Assistant snapshot, the launch history and anything secret stay out of it.
 * Any app with storage access can write there, so {@link #restore} takes nothing it does not recognise.
 */
final class Backup {
    private Backup() { }

    private static final String[] SWITCHES = {"weather_fx", "motion_full", "nav_sounds", "bat_positive_charging", "saver_dim"};
    private static final int MAX_BYTES = 64 * 1024, MAX_ROW = 8;

    private static File file() {
        return new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "TVHome/settings.json");
    }

    /** When the backup was made, or 0 when there is none. */
    static long savedAt() {
        return file().lastModified();
    }

    static boolean save(Context c) {
        try {
            SharedPreferences main = c.getSharedPreferences("launcher", Context.MODE_PRIVATE);
            SharedPreferences layout = MainActivity.layoutPrefs(c);
            JSONObject j = new JSONObject().put("version", 1);
            for (String k : SWITCHES) if (main.contains(k)) j.put(k, main.getBoolean(k, false));
            if (main.contains("saver_min")) j.put("saver_min", main.getInt("saver_min", 3));
            j.put("wallpaper", c.getSharedPreferences("MainActivity", Context.MODE_PRIVATE).getInt("wallpaper", 0));
            String row = layout.getString("dock_order", null);
            if (row != null) j.put("dock_order", new JSONArray(row.split(",")));
            j.put("hidden", new JSONArray(layout.getStringSet("hidden", new HashSet<>())));
            File f = file(), tmp = new File(f.getParentFile(), "settings.json.tmp");
            f.getParentFile().mkdirs();
            Files.write(tmp.toPath(), j.toString(2).getBytes(StandardCharsets.UTF_8));
            Files.move(tmp.toPath(), f.toPath(), StandardCopyOption.REPLACE_EXISTING);   // never half a file
            return true;
        } catch (Exception e) {
            Log.w("TVHome", "backup: " + e);
            return false;
        }
    }

    /** Puts the choices back; a choice the file does not name returns to its default. */
    static boolean restore(Context c) {
        try {
            File f = file();
            if (f.length() == 0 || f.length() > MAX_BYTES) return false;
            JSONObject j = new JSONObject(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
            if (j.optInt("version") != 1) return false;
            SharedPreferences.Editor main = c.getSharedPreferences("launcher", Context.MODE_PRIVATE).edit();
            for (String k : SWITCHES) {
                if (j.opt(k) instanceof Boolean) main.putBoolean(k, j.getBoolean(k)); else main.remove(k);
            }
            int min = j.optInt("saver_min", 3);
            main.putInt("saver_min", min == 5 || min == 10 || min == 20 ? min : 3);
            SharedPreferences.Editor layout = MainActivity.layoutPrefs(c).edit();
            List<String> row = packages(j.optJSONArray("dock_order"));
            if (row.isEmpty()) layout.remove("dock_order");
            else layout.putString("dock_order", String.join(",", row.subList(0, Math.min(MAX_ROW, row.size()))));
            Set<String> hidden = new HashSet<>(packages(j.optJSONArray("hidden")));
            if (hidden.isEmpty()) layout.remove("hidden"); else layout.putStringSet("hidden", hidden);
            SharedPreferences.Editor wall = c.getSharedPreferences("MainActivity", Context.MODE_PRIVATE).edit()
                    .putInt("wallpaper", Math.max(0, j.optInt("wallpaper", 0)));
            return layout.commit() & main.commit() & wall.commit();
        } catch (Exception e) {
            Log.w("TVHome", "restore: " + e);
            return false;
        }
    }

    private static List<String> packages(JSONArray a) {
        List<String> out = new ArrayList<>();
        for (int i = 0; a != null && i < a.length(); i++) {
            String p = a.optString(i);
            if (p.matches("[A-Za-z0-9_.]{1,200}") && !out.contains(p)) out.add(p);
        }
        return out;
    }
}
