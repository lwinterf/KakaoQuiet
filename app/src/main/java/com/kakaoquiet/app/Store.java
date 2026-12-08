package com.kakaoquiet.app;
import android.content.Context;
import android.content.SharedPreferences;
import org.json.*;
import java.util.*;

final class Store {
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("quiet", Context.MODE_PRIVATE); }
    static synchronized JSONArray history(Context c) {
        try { return new JSONArray(prefs(c).getString("history", "[]")); }
        catch (JSONException e) { return new JSONArray(); }
    }
    static synchronized boolean record(Context c, String key, String title, String body, String level) {
        JSONArray old = history(c), next = new JSONArray();
        try {
            JSONObject entry = new JSONObject();
            entry.put("key", key).put("title", title).put("body", body).put("level", level).put("time", System.currentTimeMillis());
            next.put(entry);
            for (int i=0; i<old.length() && next.length()<300; i++) {
                JSONObject o = old.optJSONObject(i);
                if (o != null && !key.equals(o.optString("key"))) next.put(o);
            }
            return prefs(c).edit().putString("history", next.toString()).commit();
        } catch (JSONException e) { return false; }
    }
    static synchronized void clear(Context c) { prefs(c).edit().remove("history").commit(); }
}
