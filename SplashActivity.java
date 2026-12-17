package com.sc8.app.ui;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.*;
import android.text.*;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.widget.*;
import com.sc8.app.R;

/** Écran de démarrage : logo, nom SC8 et slogan, affichés environ une seconde. */
public class SplashActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable next = () -> {
        startActivity(new Intent(this, MainActivity.class));
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        finish();
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        int p = Theme.dp(this, 24);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding(p, p, p, p);
        box.setBackgroundColor(getResources().getColor(R.color.sc8_indigo, getTheme()));

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.logo_sc8);
        box.addView(logo, new LinearLayout.LayoutParams(Theme.dp(this, 112), Theme.dp(this, 112)));

        TextView name = new TextView(this);
        name.setText(wordmark());
        name.setTextSize(44);
        name.setTypeface(null, android.graphics.Typeface.BOLD);
        name.setLetterSpacing(0.08f);
        name.setTextColor(Color.WHITE);
        name.setPadding(0, p, 0, 0);
        box.addView(name);

        TextView slogan = new TextView(this);
        slogan.setText("Le plaisir de lire, sans limites.");
        slogan.setTextSize(14);
        slogan.setTextColor(0xFFC9C4FF);
        box.addView(slogan);

        box.setAlpha(0f);
        box.setScaleX(0.9f);
        box.setScaleY(0.9f);
        setContentView(box);
        box.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(600).start();
        handler.postDelayed(next, 1200);
    }

    static CharSequence wordmark() {
        SpannableString s = new SpannableString("SC8");
        s.setSpan(new ForegroundColorSpan(Theme.MINT), 2, 3, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return s;
    }

    @Override protected void onDestroy() {
        handler.removeCallbacks(next);
        super.onDestroy();
    }
}
