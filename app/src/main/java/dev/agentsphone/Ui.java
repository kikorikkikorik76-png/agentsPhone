package dev.agentsphone;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Белое, чёрное и один оранжевый. Прямые углы, тонкие линии, никаких градиентов. */
final class Ui {
    static final int PAPER = 0xFFFFFFFF;
    static final int INK = 0xFF111111;
    static final int ORANGE = 0xFFFF4F00;
    static final int MUTED = 0xFF6B6B6B;
    static final int LINE = 0xFFDDDDDD;

    static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static GradientDrawable box(Context c, int fill, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(c, 2));
        d.setStroke(dp(c, 1), stroke);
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

    static TextView title(Context c, String s, int sp) {
        TextView t = text(c, s, sp, INK);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    static TextView label(Context c, String s) {
        TextView t = text(c, s, 12, MUTED);
        t.setTypeface(Typeface.MONOSPACE);
        return t;
    }

    static Button button(Context c, String s, int fill, int color) {
        Button b = new Button(c);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(15);
        b.setTextColor(color);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33888888),
                box(c, fill, fill == PAPER ? INK : fill), null));
        b.setStateListAnimator(null);
        b.setMinHeight(dp(c, 48));
        b.setMinimumWidth(0);
        b.setMinWidth(0);
        b.setPadding(dp(c, 12), 0, dp(c, 12), 0);
        return b;
    }

    static EditText field(Context c, String hint) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setHintTextColor(MUTED);
        e.setTextColor(INK);
        e.setTextSize(15);
        e.setBackground(box(c, PAPER, LINE));
        e.setPadding(dp(c, 12), dp(c, 12), dp(c, 12), dp(c, 12));
        return e;
    }

    static View rule(Context c, int color) {
        View v = new View(c);
        v.setBackgroundColor(color);
        return v;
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
