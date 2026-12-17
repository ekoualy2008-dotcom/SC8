package com.sc8.app.ui;

import android.app.Activity;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.View;

/** Identité visuelle SC8 : indigo profond, violet électrique, menthe. */
final class Theme {
    static final int MINT = 0xFF2DD4A7;

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("sc8", 0); }

    /** 0 = automatique, 1 = lumineux, 2 = sombre. */
    static boolean dark(Context c) {
        int m = prefs(c).getInt("theme", 0);
        if (m != 0) return m == 2;
        return (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    static void apply(Activity a) {
        a.setTheme(dark(a) ? android.R.style.Theme_Material_NoActionBar
                : android.R.style.Theme_Material_Light_NoActionBar);
    }

    /** Couleurs des barres système ; à appeler après setContentView. */
    static void chrome(Activity a) {
        a.getWindow().setStatusBarColor(bg(a));
        a.getWindow().setNavigationBarColor(bg(a));
        View v = a.getWindow().getDecorView();
        int f = v.getSystemUiVisibility();
        int light = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                | (Build.VERSION.SDK_INT >= 26 ? View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0);
        v.setSystemUiVisibility(dark(a) ? f & ~light : f | light);
    }

    static int bg(Context c) { return dark(c) ? 0xFF0E0D1C : 0xFFF7F6FB; }
    static int surface(Context c) { return dark(c) ? 0xFF1A1933 : 0xFFFFFFFF; }
    static int fg(Context c) { return dark(c) ? 0xFFEDEBFA : 0xFF1B1A2E; }
    static int muted(Context c) { return dark(c) ? 0xFF9C99BD : 0xFF6B6985; }
    static int accent(Context c) { return dark(c) ? 0xFF8B7CFF : 0xFF5B4BEA; }
    static int onAccent(Context c) { return dark(c) ? 0xFF0E0D1C : 0xFFFFFFFF; }

    static GradientDrawable round(int color, int radiusDp, Context c) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, radiusDp));
        return g;
    }

    static int dp(Context c, int v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }
}
