package com.x.rat;

import android.content.Context;
import android.content.SharedPreferences;

public class Prefs {
    private static final String NAME = "sys";
    public static SharedPreferences get(Context c) {
        return c.getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }
    public static long getOffset(Context c) {
        return get(c).getLong("offset", 0);
    }
    public static void setOffset(Context c, long v) {
        get(c).edit().putLong("offset", v).apply();
    }
}
