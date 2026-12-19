package com.abumuhammad.reminders;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

public class Ui {
    public static final int EMERALD = 0xFF0E7A5F;
    public static final int EMERALD_DARK = 0xFF0A5C47;
    public static final int BG = 0xFFF4F7F5;
    public static final int CARD = 0xFFFFFFFF;
    public static final int TEXT = 0xFF1C2B26;
    public static final int MUTED = 0xFF6B7B73;
    public static final int LINE = 0xFFE1EAE5;

    public static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    public static GradientDrawable rounded(int color, float radiusDp, Context c) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, radiusDp));
        return g;
    }
    public static GradientDrawable roundedStroke(int color, int stroke, float radiusDp, Context c) {
        GradientDrawable g = rounded(color, radiusDp, c);
        g.setStroke(dp(c, 1.5f), stroke);
        return g;
    }

    public static TextView text(Context c, String s, float size, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.START);
        t.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        return t;
    }

    public static Button button(Context c, String s, int bg, int fg) {
        Button b = new Button(c);
        b.setText(s);
        b.setTextSize(15);
        b.setTextColor(fg);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setBackground(rounded(bg, 14, c));
        b.setAllCaps(false);
        b.setPadding(dp(c, 16), dp(c, 10), dp(c, 16), dp(c, 10));
        return b;
    }

    public static LinearLayout card(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(rounded(CARD, 18, c));
        l.setPadding(dp(c, 16), dp(c, 14), dp(c, 16), dp(c, 14));
        l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(c, 14), dp(c, 6), dp(c, 14), dp(c, 6));
        l.setLayoutParams(lp);
        l.setElevation(dp(c, 2));
        return l;
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        return l;
    }

    public static EditText input(Context c, String hint, boolean number) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setTextSize(16);
        e.setTextColor(TEXT);
        e.setHintTextColor(MUTED);
        e.setBackground(roundedStroke(0xFFF9FBFA, LINE, 12, c));
        e.setPadding(dp(c, 14), dp(c, 12), dp(c, 14), dp(c, 12));
        e.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        e.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        if (number) e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        return e;
    }

    public static Spinner spinner(Context c, String[] items) {
        Spinner sp = new Spinner(c);
        ArrayAdapter<String> ad = new ArrayAdapter<>(c, android.R.layout.simple_spinner_item, items);
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        sp.setAdapter(ad);
        sp.setBackground(roundedStroke(0xFFF9FBFA, LINE, 12, c));
        sp.setPadding(dp(c, 10), dp(c, 8), dp(c, 10), dp(c, 8));
        sp.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        return sp;
    }

    public static Switch switchRow(Context c, String label, boolean checked) {
        Switch s = new Switch(c);
        s.setText(label);
        s.setTextSize(15);
        s.setTextColor(TEXT);
        s.setChecked(checked);
        s.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        s.setPadding(dp(c, 4), dp(c, 10), dp(c, 4), dp(c, 10));
        return s;
    }

    public static int darken(int color) {
        float[] hsv = new float[3];
        Color.colorToHSV(color, hsv);
        hsv[2] *= 0.75f;
        return Color.HSVToColor(hsv);
    }
    public static int textOn(int color) {
        double lum = (0.299 * Color.red(color) + 0.587 * Color.green(color) + 0.114 * Color.blue(color)) / 255.0;
        return lum > 0.6 ? TEXT : Color.WHITE;
    }
}
