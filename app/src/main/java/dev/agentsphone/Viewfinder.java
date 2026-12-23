package dev.agentsphone;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.widget.LinearLayout;

/** Тёмный экранчик с уголками видоискателя и лампочкой состояния. */
final class Viewfinder extends LinearLayout {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final boolean live;

    Viewfinder(Context c, boolean live) {
        super(c);
        this.live = live;
        setOrientation(VERTICAL);
        setBackground(Ui.shape(c, Ui.DISPLAY, 20));
        int pad = Ui.dp(c, 30);
        setPadding(pad, pad, pad, pad);
        setWillNotDraw(false);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float m = Ui.dp(getContext(), 14), len = Ui.dp(getContext(), 18);
        float w = getWidth(), h = getHeight();
        paint.setColor(0xFF6B6E73);
        paint.setStrokeWidth(Ui.dp(getContext(), 2));
        for (int i = 0; i < 4; i++) {
            float x = i % 2 == 0 ? m : w - m, y = i < 2 ? m : h - m;
            canvas.drawLine(x, y, x + (i % 2 == 0 ? len : -len), y, paint);
            canvas.drawLine(x, y, x, y + (i < 2 ? len : -len), paint);
        }
        paint.setColor(live ? Ui.SIGNAL : 0xFF55585D);
        canvas.drawCircle(w - Ui.dp(getContext(), 34), Ui.dp(getContext(), 38), Ui.dp(getContext(), 6), paint);
    }
}
