package dev.agentsphone;

import android.graphics.PixelFormat;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Плавающее окно: кружок и панель с вопросом. */
final class Overlay {
    private final AgentService service;
    private final WindowManager wm;
    private View view;
    private WindowManager.LayoutParams params;
    private int x, y;
    private String question = "";

    private final Context ui;

    Overlay(AgentService service, Context ui) {
        this.service = service;
        this.ui = ui;
        wm = ui.getSystemService(WindowManager.class);
        x = Ui.dp(ui, 8);
        y = Ui.dp(ui, 160);
    }

    void remove() {
        if (view != null) wm.removeView(view);
        view = null;
    }

    private void show(View v, int width, boolean focusable) {
        remove();
        int flags = focusable ? WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                : WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
        params = new WindowManager.LayoutParams(width, -2,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, flags, PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.START;
        params.x = x;
        params.y = y;
        view = v;
        wm.addView(view, params);
    }

    void showBubble() {
        ImageView bubble = new ImageView(ui);
        bubble.setImageResource(R.drawable.ic_fg);
        bubble.setScaleX(1f);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{Ui.ACCENT, Ui.MINT});
        bg.setShape(GradientDrawable.OVAL);
        bubble.setBackground(bg);
        int size = Ui.dp(ui, 60);
        bubble.setMinimumWidth(size);
        bubble.setMinimumHeight(size);
        bubble.setMaxWidth(size);
        bubble.setMaxHeight(size);
        bubble.setAdjustViewBounds(true);
        bubble.setContentDescription("agentsPhone");
        drag(bubble, () -> showPanel(null));
        show(bubble, size, false);
    }

    void showPanel(String answer) {
        LinearLayout panel = Ui.column(ui);
        GradientDrawable bg = Ui.round(ui, Ui.CARD, 22);
        bg.setStroke(Ui.dp(ui, 1), Ui.ACCENT);
        panel.setBackground(bg);
        int pad = Ui.dp(ui, 14);
        panel.setPadding(pad, pad, pad, pad);

        LinearLayout head = new LinearLayout(ui);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = Ui.title(ui, "⠿ agentsPhone", 16);
        title.setPadding(0, Ui.dp(ui, 8), 0, Ui.dp(ui, 8));
        head.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        TextView close = Ui.title(ui, "✕", 20);
        close.setPadding(Ui.dp(ui, 14), Ui.dp(ui, 6), Ui.dp(ui, 6), Ui.dp(ui, 6));
        close.setOnClickListener(v -> showBubble());
        head.addView(close);
        drag(title, null);
        panel.addView(head);

        if (answer != null) {
            TextView t = Ui.text(ui, answer, 15, Ui.TEXT);
            t.setTextIsSelectable(true);
            ScrollView scroll = new ScrollView(ui);
            scroll.addView(t);
            int lines = Math.min(220, 30 + answer.length() / 2);
            panel.addView(scroll, new LinearLayout.LayoutParams(-1, Ui.dp(ui, lines)));
        }

        EditText input = Ui.field(ui, "Что не так?");
        input.setText(question);
        input.setMaxLines(3);
        panel.addView(input, Ui.fill(ui, 10));

        Button ask = Ui.button(ui, "Посмотри и подскажи", Ui.ACCENT);
        ask.setOnClickListener(v -> {
            question = input.getText().toString().trim();
            service.ask(question.isEmpty() ? "Что сейчас на экране не так и что делать?" : question);
        });
        panel.addView(ask, Ui.fill(ui, 10));

        int screen = wm.getCurrentWindowMetrics().getBounds().width();
        int width = Math.min(Ui.dp(ui, 320), screen - Ui.dp(ui, 16));
        x = Math.max(0, Math.min(x, screen - width));
        show(panel, width, true);
    }

    /** Перетаскивание окна; короткое касание вызывает onTap. */
    private void drag(View handle, Runnable onTap) {
        int slop = ViewConfiguration.get(service).getScaledTouchSlop();
        handle.setOnTouchListener(new View.OnTouchListener() {
            float downX, downY;
            int startX, startY;
            boolean moved;

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = e.getRawX();
                        downY = e.getRawY();
                        startX = params.x;
                        startY = params.y;
                        moved = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx = e.getRawX() - downX, dy = e.getRawY() - downY;
                        if (Math.abs(dx) > slop || Math.abs(dy) > slop) moved = true;
                        if (moved) {
                            x = params.x = Math.max(0, startX + (int) dx);
                            y = params.y = Math.max(0, startY + (int) dy);
                            wm.updateViewLayout(view, params);
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (!moved && onTap != null) onTap.run();
                        return true;
                    default:
                        return false;
                }
            }
        });
    }
}
