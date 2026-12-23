package dev.agentsphone;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

/** Приборный стиль: светлый алюминий, графит и один сигнальный цвет. */
final class Ui {
    static final int SHELL = 0xFFE9E7E2;
    static final int FACE = 0xFFFAF9F6;
    static final int INK = 0xFF1B1C1E;
    static final int DISPLAY = 0xFF232528;
    static final int SIGNAL = 0xFFE5482D;
    static final int MUTED = 0xFF6F6D68;
    static final int DIM = 0xFFA6A8AB;
    static final int EDGE = 0xFFD2CFC8;

    static final Typeface MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    static final Typeface NARROW = Typeface.create("sans-serif-condensed", Typeface.BOLD);

    static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static GradientDrawable shape(Context c, int fill, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(c, radius));
        return d;
    }

    static TextView text(Context c, String s, int sp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setLineSpacing(0, 1.15f);
        return t;
    }

    static TextView title(Context c, String s, int sp, int color) {
        TextView t = text(c, s, sp, color);
        t.setTypeface(MEDIUM);
        return t;
    }

    /** Клавиша: тёмная нижняя кромка даёт ощущение настоящей кнопки. */
    static Button key(Context c, String s, int fill, int color) {
        Button b = new Button(c);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(15);
        b.setTypeface(MEDIUM);
        b.setTextColor(color);
        int lip = fill == SIGNAL ? 0xFFA92F1A : fill == INK ? 0xFF000000 : EDGE;
        android.graphics.drawable.LayerDrawable face = new android.graphics.drawable.LayerDrawable(
                new android.graphics.drawable.Drawable[]{shape(c, lip, 12), shape(c, fill, 12)});
        face.setLayerInset(1, 0, 0, 0, dp(c, 3));
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33888888), face, null));
        b.setStateListAnimator(null);
        b.setMinHeight(dp(c, 52));
        b.setMinimumWidth(0);
        b.setMinWidth(0);
        b.setPadding(dp(c, 14), 0, dp(c, 14), dp(c, 3));
        return b;
    }

    static EditText field(Context c, String hint) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setHintTextColor(0xFF97948D);
        e.setTextColor(INK);
        e.setTextSize(15);
        GradientDrawable bg = shape(c, SHELL, 10);
        e.setBackground(bg);
        e.setPadding(dp(c, 14), dp(c, 13), dp(c, 14), dp(c, 13));
        return e;
    }

    static Switch toggle(Context c, String s, int color) {
        Switch w = new Switch(c);
        w.setText(s);
        w.setTextSize(15);
        w.setTypeface(MEDIUM);
        w.setTextColor(color);
        int[][] states = {{android.R.attr.state_checked}, {}};
        w.setThumbTintList(new ColorStateList(states, new int[]{SIGNAL, 0xFFFFFFFF}));
        w.setTrackTintList(new ColorStateList(states, new int[]{0x66E5482D, 0xFF8D8A84}));
        return w;
    }

    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static LinearLayout.LayoutParams fill(Context c, int topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(c, topDp);
        return p;
    }
}
