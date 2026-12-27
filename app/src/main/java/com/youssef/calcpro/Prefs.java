package com.youssef.calcpro;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;

/** Everything the app remembers between launches. */
final class Prefs {

    static final class Entry {
        String expr;
        String result;
        long when;

        Entry(String expr, String result, long when) {
            this.expr = expr;
            this.result = result;
            this.when = when;
        }
    }

    private final SharedPreferences sp;

    Prefs(Context c) {
        sp = c.getSharedPreferences("calcpro", Context.MODE_PRIVATE);
    }

    String theme() {
        return sp.getString("theme", "midnight");
    }

    void setTheme(String id) {
        sp.edit().putString("theme", id).apply();
    }

    String style() {
        return sp.getString("style", "ios");
    }

    void setStyle(String id) {
        sp.edit().putString("style", id).apply();
    }

    int shape() {
        return sp.getInt("shape", 0);
    }

    void setShape(int s) {
        sp.edit().putInt("shape", s).apply();
    }

    /** The language of the exported page: Arabic when the reader chose it, English otherwise. */
    boolean arabicPage() {
        return "ar".equals(sp.getString("lang", "en"));
    }

    void setArabicPage(boolean arabic) {
        sp.edit().putString("lang", arabic ? "ar" : "en").apply();
    }

    boolean degrees() {
        return sp.getBoolean("deg", true);
    }

    void setDegrees(boolean d) {
        sp.edit().putBoolean("deg", d).apply();
    }

    boolean haptics() {
        return sp.getBoolean("haptics", true);
    }

    void setHaptics(boolean h) {
        sp.edit().putBoolean("haptics", h).apply();
    }

    boolean animations() {
        return sp.getBoolean("anim", true);
    }

    void setAnimations(boolean a) {
        sp.edit().putBoolean("anim", a).apply();
    }

    int sig() {
        return sp.getInt("sig", 10);
    }

    void setSig(int s) {
        sp.edit().putInt("sig", s).apply();
    }

    boolean grouping() {
        return sp.getBoolean("group", true);
    }

    void setGrouping(boolean g) {
        sp.edit().putBoolean("group", g).apply();
    }

    boolean sciDefault() {
        return sp.getBoolean("scidefault", false);
    }

    void setSciDefault(boolean s) {
        sp.edit().putBoolean("scidefault", s).apply();
    }

    double memory() {
        return Double.longBitsToDouble(sp.getLong("mem", Double.doubleToRawLongBits(0)));
    }

    void setMemory(double v) {
        sp.edit().putLong("mem", Double.doubleToRawLongBits(v)).apply();
    }

    ArrayList<Entry> history() {
        ArrayList<Entry> out = new ArrayList<Entry>();
        String raw = sp.getString("history", "");
        if (raw == null || raw.length() == 0) {
            return out;
        }
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                out.add(new Entry(o.optString("e"), o.optString("r"), o.optLong("t")));
            }
        } catch (Exception ignored) {
            // a corrupt history is simply dropped
        }
        return out;
    }

    void saveHistory(ArrayList<Entry> list) {
        JSONArray arr = new JSONArray();
        for (int i = 0; i < list.size() && i < 200; i++) {
            try {
                JSONObject o = new JSONObject();
                o.put("e", list.get(i).expr);
                o.put("r", list.get(i).result);
                o.put("t", list.get(i).when);
                arr.put(o);
            } catch (Exception ignored) {
                // skip the entry
            }
        }
        sp.edit().putString("history", arr.toString()).apply();
    }
}
