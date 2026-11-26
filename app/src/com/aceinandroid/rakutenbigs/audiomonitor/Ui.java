package com.aceinandroid.rakutenbigs.audiomonitor;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.*;

final class Ui {
    static final int BG = Color.rgb(12, 18, 26), CARD = Color.rgb(24, 34, 46), TEXT = Color.rgb(233, 240, 245), MUTED = Color.rgb(158, 177, 193), GREEN = Color.rgb(91, 220, 182), AMBER = Color.rgb(255, 191, 105);
    static int statusColor(AudioSnapshot s) { return s.srcCode().equals("SRC") ? AMBER : s.srcCode().equals("MATCH") ? GREEN : MUTED; }
    static int dp(Context c, float v) { return (int) (v * c.getResources().getDisplayMetrics().density + .5f); }
    static GradientDrawable bg(int color, Context c, int radius) { GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(c, radius)); return d; }
    static LinearLayout column(Context c, int padding) { LinearLayout v = new LinearLayout(c); v.setOrientation(LinearLayout.VERTICAL); v.setPadding(dp(c,padding),dp(c,padding),dp(c,padding),dp(c,padding)); return v; }
    static TextView text(Context c, String s, int size, int color) { TextView t = new TextView(c); t.setText(s); t.setTextSize(size); t.setTextColor(color); t.setLineSpacing(dp(c,3),1); t.setPadding(0,dp(c,3),0,dp(c,3)); return t; }
    static TextView heading(Context c, String s, int size) { TextView t = text(c,s,size,TEXT); t.setTypeface(Typeface.DEFAULT,Typeface.BOLD); return t; }
    static TextView card(LinearLayout parent, String title) {
        Context c = parent.getContext(); LinearLayout v = column(c,16); v.setBackground(bg(CARD,c,18));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1,-2); lp.topMargin = dp(c,12); parent.addView(v,lp);
        v.addView(text(c,title,12,GREEN)); TextView value = text(c,"读取中…",15,TEXT); value.setTextIsSelectable(true); v.addView(value); return value;
    }
    static Button button(LinearLayout parent, String title, View.OnClickListener action) {
        Context c = parent.getContext(); Button b = new Button(c); b.setText(title); b.setAllCaps(false); b.setTextColor(TEXT); b.setTextSize(14); b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(CARD));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1,dp(c,52)); lp.topMargin=dp(c,6); parent.addView(b,lp); b.setOnClickListener(action); return b;
    }
}
