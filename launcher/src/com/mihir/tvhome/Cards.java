package com.mihir.tvhome;

import java.util.Locale;

/**
 * Rules the cards follow, kept free of Android so tests/ can hold them still: which artwork a
 * Continue Watching tile may use, how bins are said in one short line, and when a glance value is
 * too old to look live.
 */
final class Cards {
    static final int NONE = 0, IMAGE = 1, LOGO = 2;

    private Cards() { }

    /**
     * A resume tile shows the 16:9 still the feed already transcoded; only when a title has no
     * still at all does its clearlogo stand in. A portrait poster is never stretched to fill this
     * shape - the feed does not carry one, and cropping it would put a sliver of a face on screen.
     */
    static int art(String image, String logo) {
        if (image != null && !image.isEmpty()) return IMAGE;
        if (logo != null && !logo.isEmpty()) return LOGO;
        return NONE;
    }

    /** "General bins - out tonight" -> "General". */
    static String binsKind(String s) {
        if (s == null || s.isEmpty()) return "";
        String head = s.split("[-\u2013]")[0].replaceAll("(?i)\\s*bins?\\s*", " ").trim();
        return head.isEmpty() ? "Bins" : head;
    }

    /**
     * The day word alone: "tomorrow", "tonight", "today", or empty when the feed names no day.
     * "Tonight" is its own word: a bin put out tonight is not due today, and "Bins today" reads
     * like the truck is already at the kerb.
     */
    static String binsWord(String s) {
        if (s == null) return "";
        String l = s.toLowerCase(Locale.US);
        if (l.contains("tomorrow")) return "tomorrow";
        if (l.contains("tonight")) return "tonight";
        if (l.contains("today")) return "today";
        return "";
    }

    /** The strip's one-line version: "Bins tomorrow", "Bins today", or empty when not due. */
    static String binsGlance(String bins) {
        String word = binsWord(bins);
        return word.isEmpty() ? "" : "Bins " + word;
    }

    /** The tile's one-line version of the day, capitalised; empty when no day is known. */
    static String binsDay(String bins) {
        String word = binsWord(bins);
        return word.isEmpty() ? "" : Character.toUpperCase(word.charAt(0)) + word.substring(1);
    }

    /** Rain that is actually falling, or about to: it keeps its own words and the amber accent. */
    static boolean wetRain(String raw) {
        if (raw == null) return false;
        return raw.startsWith("Raining") || raw.toLowerCase(Locale.US).contains("on the way");
    }

    /**
     * The rain line, from whatever the rain sensors wrote. A dry reading collapses to "No rain expected"
     * only when it carries nothing else: "0.0 mm today - next rain about 2pm" becomes "Next rain about
     * 2pm", because that is the part worth reading on a TV.
     */
    /**
     * The status block's rain line: the headline and the amount, "Rain on the way · 0.8 mm in 3 h".
     * The chance and anything after it stay in the sheet, and "~" is noise at this size.
     */
    static String rainShort(String raw) {
        String[] parts = rainLine(raw).split("\\s*[-\u2013\u2014\u00B7|]\\s+");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length && i < 2; i++) {
            String p = parts[i].replace("~", "").trim();
            if (p.isEmpty()) continue;
            if (sb.length() > 0) sb.append(" · ");
            sb.append(p);
        }
        return sb.toString();
    }

    static String rainLine(String raw) {
        if (raw == null) return "";
        String s = raw.trim();
        if (s.isEmpty()) return "";
        if (wetRain(s)) return s;
        String[] parts = s.split("\\s*[-\u2013\u2014\u00B7|]\\s+", 2);   // hyphen, en/em dash, middle dot
        String tail = parts.length > 1 ? parts[1].trim() : "";
        if (!tail.isEmpty() && tail.toLowerCase(Locale.US).contains("rain")) {
            return Character.toUpperCase(tail.charAt(0)) + tail.substring(1);
        }
        return "No rain expected";
    }

    /**
     * The sheet's weather line, in one sentence: "14 km/h · 62% humidity". Either half can be missing,
     * and the line disappears when Home Assistant sent neither.
     */
    static String weatherLine(String wind, String unit, String humidity) {
        String w = wind == null ? "" : wind.trim();
        String u = unit == null ? "" : unit.trim();
        String h = humidity == null ? "" : humidity.trim();
        String windText = w.isEmpty() ? "" : (u.isEmpty() ? w : w + " " + u);
        String humText = h.isEmpty() ? "" : h + "% humidity";
        if (windText.isEmpty()) return humText;
        return humText.isEmpty() ? windText + " wind" : windText + " \u00B7 " + humText;
    }

    /**
     * The days after today in one line: "Tue 30\u00B0 \u00B7 Wed 32\u00B0 \u00B7 Thu 29\u00B0" (the highs). Today is the
     * hero above it. The sheet is 560dp wide, which fits three days with highs and no more. Each day is {name,
     * high, low}; a missing day, a gap in one, or fewer than four entries gives an empty line.
     */
    static String forecastLine(String[][] days) {
        if (days == null || days.length < 4) return "";
        StringBuilder b = new StringBuilder();
        for (int i = 1; i <= 3; i++) {
            String[] d = days[i];
            if (d == null || d.length < 3 || d[0].trim().isEmpty() || d[1].trim().isEmpty()
                    || d[2].trim().isEmpty()) return "";
            if (i > 1) b.append(" \u00B7 ");
            b.append(d[0].trim()).append(' ').append(d[1].trim()).append('\u00B0');
        }
        return b.toString();
    }

    /**
     * "Sunrise 6:12 AM · Sunset 6:12 PM", from epoch seconds, in the TV's own 12/24-hour setting.
     * Empty when neither time is known.
     */
    static String sunLine(long riseAt, long setAt, boolean is24, java.time.ZoneId zone) {
        String rise = riseAt <= 0 ? "" : "Sunrise " + Times.clockTime(riseAt, is24, zone);
        String set = setAt <= 0 ? "" : "Sunset " + Times.clockTime(setAt, is24, zone);
        if (rise.isEmpty()) return set;
        return set.isEmpty() ? rise : rise + " \u00B7 " + set;
    }

    /**
     * Who is in the house, from the `person` entities: "Matt is home", "Matt & Caitlyn are home",
     * "3 people home", "Nobody home". Names are only used while they agree with the count, so a
     * half-written snapshot can never say somebody is in when they are not. Empty when Home
     * Assistant has no person entities at all, so the line disappears rather than guessing.
     */
    static String peopleLine(String people, String names) {
        int home = count(people);
        if (home < 0) return "";
        if (home == 0) return "Nobody home";
        String[] who = home <= 2 && names != null ? names.split("\\s*(?:&|,|\\band\\b)\\s*") : new String[0];
        if (home == 1 && who.length == 1 && !who[0].trim().isEmpty()) return who[0].trim() + " is home";
        if (home == 2 && who.length == 2 && !who[0].trim().isEmpty() && !who[1].trim().isEmpty())
            return who[0].trim() + " & " + who[1].trim() + " are home";
        return home == 1 ? "1 person home" : home + " people home";
    }

    /**
     * The day's solar, and how long the battery can carry the house: "46.7 kWh today · 8 h 38 m left".
     * Either half can be missing; empty when both are. A sensor that already writes a sentence
     * ("Full in 8 h 8 m" while charging, "Empty in 5 h" while draining) keeps its own words
     * instead of gaining a second "left".
     */
    /**
     * The house is drawing from the grid: over 0.1 kW of import, so the inverter's few watts of
     * standby trickle never turn the figure amber. Blank or unreadable is not on the grid.
     */
    static boolean onGrid(String gridKw) {
        try {
            return Double.parseDouble(gridKw.trim()) > 0.1;
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** The car's charge as the battery line shows it, "82%"; empty when Home Assistant has none. */
    static String carPercent(String raw) {
        try {
            double v = Double.parseDouble(raw.trim());
            return v < 0 || v > 100 ? "" : Math.round(v) + "%";
        } catch (RuntimeException e) {
            return "";
        }
    }

    /** The top of a crop window: a third of the spare height down (heads, not knees), or with the
     *  faces two fifths into it when there are any ({@code faceY} is 0..1, negative for none). */
    static int cropTop(int height, int window, float faceY) {
        int spare = Math.max(0, height - window);
        float top = faceY < 0 ? spare * 0.3f : faceY * height - window * 0.4f;
        return Math.round(Math.max(0, Math.min(spare, top)));
    }

    /** "24 min left" for the last hour of a live programme, otherwise nothing. */
    static String timeLeft(long until, long now) {
        long min = (until - now + 59) / 60;
        return until <= now || min > 60 ? "" : min + " min left";
    }

    /** "53%", and "53% \u26A1" while it charges. */
    static String carLabel(String raw, boolean charging) {
        String pct = carPercent(raw);
        return pct.isEmpty() || !charging ? pct : pct + " \u26A1";
    }

    /** Green while it charges, amber when it is low, otherwise the line's own white. */
    static int carColor(String raw, boolean charging) {
        if (charging) return 0xFF34C759;
        try {
            return Double.parseDouble(raw.trim()) < 25 ? 0xFFFF9F0A : 0xE6FFFFFF;   // HomeTheme.BAT_ORANGE, TEXT_90
        } catch (RuntimeException e) {
            return 0xE6FFFFFF;
        }
    }

    static String solarLine(String todayKwh, String left) {
        String today = todayKwh == null ? "" : todayKwh.trim();
        String span = left == null ? "" : left.trim();
        String first = today.isEmpty() ? "" : today + " kWh today";
        String second = span.isEmpty() ? "" : leftText(span);
        if (first.isEmpty()) {
            if (second.isEmpty()) return "";
            return batteryPhrase(span) ? second : "Battery " + second;
        }
        return second.isEmpty() ? first : first + " \u00B7 " + second;
    }

    /** The battery half of {@link #solarLine}, with the one word a bare span needs. */
    private static String leftText(String span) {
        String l = span.toLowerCase(Locale.US);
        if (l.startsWith("unknown") || l.startsWith("unavailable")) return "";
        // Days away is not a forecast: it is a cloud over the panels for a minute.
        String h = unit(span, "h");
        if (!unit(span, "d").isEmpty() || (!h.isEmpty() && h.length() < 6 && Integer.parseInt(h) >= 24)) return "";
        // The old template stripped "Lasts "; if a sensor still sends it, keep the sentence form.
        if (l.startsWith("lasts ")) return span.substring(6).trim() + " left";
        // A state with no figure in it ("Idle") is not a span: "Battery idle", never "Idle left".
        if (!span.matches(".*\\d.*")) return "Battery " + l;
        return batteryPhrase(span) ? span : span + " left";
    }

    /** True when the sensor's value is already a phrase rather than a bare duration. */
    private static boolean batteryPhrase(String span) {
        String l = span.toLowerCase(Locale.US);
        return !span.matches(".*\\d.*") || l.startsWith("full") || l.startsWith("empty") || l.startsWith("charging")
                || l.startsWith("discharging") || l.startsWith("battery")
                || l.startsWith("until ") || l.startsWith("in ")
                || l.contains(" left") || l.contains(" in ") || l.contains(" until ")
                || l.contains(" to full") || l.contains(" to empty");
    }

    /**
     * The battery's runway, cut to what a 96dp tile label can hold: "29 h 15 m" becomes "29 h".
     * Minutes are dropped above an hour, because the only decision this number feeds is "is there
     * enough for tonight"; below an hour the minutes are the whole story: "45 m". Callers add the
     * word "left", so the same string can also end a sentence.
     */
    static String runway(String span) {
        if (span == null) return "";
        String s = span.trim();
        if (s.isEmpty()) return "";
        String d = unit(s, "d");
        if (!d.isEmpty()) return d + " d";
        String h = unit(s, "h");
        if (!h.isEmpty() && !h.equals("0")) return Integer.parseInt(h) + " h";
        String m = unit(s, "m");
        if (!m.isEmpty()) return Integer.parseInt(m) + " m";
        return "";
    }

    /** The number before the first {@code unit}, or empty when the span carries no such unit. */
    private static String unit(String s, String unit) {
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("(\\d+)\\s*" + unit + "\\b", java.util.regex.Pattern.CASE_INSENSITIVE).matcher(s);
        return m.find() ? m.group(1) : "";
    }

    /** A count from HA, or -1 when the key is missing or is not a number. */
    private static int count(String s) {
        if (s == null) return -1;
        try {
            return Math.max(0, Integer.parseInt(s.trim()));
        } catch (RuntimeException e) {
            return -1;
        }
    }

    /** "Air con cooling to 20\u00B0", the same words on Home and the screensaver; empty when it is off. */
    static String acLine(String mode, String to) {
        String low = mode == null ? "" : mode.trim().toLowerCase(Locale.US);
        if (low.isEmpty() || low.startsWith("off") || low.startsWith("un")) return "";
        String verb = low.startsWith("cool") ? "cooling"
                : low.startsWith("heat") ? "heating"
                : low.startsWith("dry") ? "drying"
                : low.startsWith("fan") ? "fan only" : low;
        return "Air con " + verb + (to == null || to.trim().isEmpty() ? "" : " to " + to.trim() + "\u00B0");
    }

    /** What the day's solar did, under the screensaver's graph: "30.3 kWh today \u00B7 99% self-powered". */
    static String dayLine(String kwh, String selfPowered) {
        StringBuilder b = new StringBuilder();
        double k = figure(kwh), s = figure(selfPowered);
        if (k > 0) join(b, String.format(Locale.US, "%.1f kWh today", k));
        if (s >= 0 && s <= 100) join(b, Math.round(s) + "% self-powered");
        return b.toString();
    }

    /** The words beside the car's charge: "Full in 6 h 45 m" on the plug, otherwise "59 km electric". */
    static String carStatus(boolean charging, String left, String rangeKm) {
        if (charging) {
            if (left == null || !left.matches("\\d{1,2}:[0-5]\\d")) return "Charging";
            int h = Integer.parseInt(left.substring(0, left.indexOf(':')));
            int m = Integer.parseInt(left.substring(left.indexOf(':') + 1));
            if (h + m == 0) return "Charging";
            return "Full in " + (h > 0 ? h + " h" : "") + (h > 0 && m > 0 ? " " : "") + (m > 0 ? m + " m" : "");
        }
        double km = figure(rangeKm);
        return km > 0 ? Math.round(km) + " km electric" : "";
    }

    /** Home Assistant's word for a vacuum, as people say it; empty when it has none. */
    static String vacuumStatus(String state) {
        switch (state == null ? "" : state) {
            case "cleaning": return "Cleaning";
            case "returning": return "Heading home";
            case "paused": return "Paused";
            case "error": return "Needs help";
            case "docked": case "idle": return "Docked";
            default: return "";
        }
    }

    private static void join(StringBuilder b, String part) {
        if (b.length() > 0) b.append(" \u00B7 ");
        b.append(part);
    }

    private static double figure(String raw) {
        try {
            return Double.parseDouble(raw.trim());
        } catch (RuntimeException e) {
            return -1;
        }
    }

    /** Dim a glance value once its entity is older than the staleness limit. */
    static float glanceAlpha(long ageSec) {
        return Times.stale(ageSec) ? 0.4f : 1f;
    }
}
