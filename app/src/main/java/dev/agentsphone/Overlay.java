package dev.agentsphone;

import android.graphics.PixelFormat;
import android.content.Context;
import android.graphics.Rect;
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
import android.widget.Switch;
import android.widget.TextView;

/** Плавающее окно: кружок и панель с вопросом. */
final class Overlay {
    private final AgentService service;
    private final WindowManager wm;
    private View view;
    private WindowManager.LayoutParams params;
    private int x, y;
    private boolean stopShown;
    private boolean stopAtBottom;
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
        stopShown = false;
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
        bubble.setScaleType(ImageView.ScaleType.CENTER_CROP);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Ui.INK);
        bg.setShape(GradientDrawable.OVAL);
        bg.setStroke(Ui.dp(ui, 1), Ui.PAPER);
        bubble.setBackground(bg);
        bubble.setClipToOutline(true);
        bubble.setContentDescription("agentsPhone");
        drag(bubble, () -> showPanel(null));
        int size = Ui.dp(ui, 56);
        show(bubble, size, false);
        params.height = size;
        wm.updateViewLayout(view, params);
    }

    void showPanel(String answer) {
        LinearLayout panel = Ui.column(ui);
        panel.setBackground(Ui.box(ui, Ui.PAPER, Ui.INK));

        LinearLayout head = new LinearLayout(ui);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setBackgroundColor(Ui.INK);
        TextView title = Ui.title(ui, "agentsPhone", 15);
        title.setTextColor(Ui.PAPER);
        title.setPadding(Ui.dp(ui, 14), Ui.dp(ui, 12), 0, Ui.dp(ui, 12));
        head.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        TextView close = Ui.text(ui, "✕", 17, Ui.PAPER);
        close.setPadding(Ui.dp(ui, 16), Ui.dp(ui, 10), Ui.dp(ui, 14), Ui.dp(ui, 10));
        close.setOnClickListener(v -> showBubble());
        head.addView(close);
        drag(title, null);
        panel.addView(head);

        LinearLayout body = Ui.column(ui);
        int pad = Ui.dp(ui, 14);
        body.setPadding(pad, pad, pad, pad);
        panel.addView(body);

        if (answer != null) {
            TextView t = Ui.text(ui, answer, 15, Ui.INK);
            t.setTextIsSelectable(true);
            ScrollView scroll = new ScrollView(ui);
            scroll.addView(t);
            int lines = Math.min(220, 30 + answer.length() / 2);
            body.addView(scroll, new LinearLayout.LayoutParams(-1, Ui.dp(ui, lines)));
        }

        EditText input = Ui.field(ui, "Что не так? Или что сделать?");
        input.setText(question);
        input.setMaxLines(3);
        body.addView(input, Ui.fill(ui, 10));

        Button ask = Ui.button(ui, "Посмотреть и подсказать", Ui.INK, Ui.PAPER);
        ask.setOnClickListener(v -> {
            question = input.getText().toString().trim();
            service.ask(question.isEmpty() ? "Что сейчас на экране не так и что делать?" : question);
        });
        body.addView(ask, Ui.fill(ui, 10));

        Prefs prefs = new Prefs(service);
        Button doIt = Ui.button(ui, "Сделать самому", Ui.ORANGE, Ui.PAPER);
        doIt.setVisibility(prefs.control() ? View.VISIBLE : View.GONE);
        doIt.setOnClickListener(v -> {
            question = input.getText().toString().trim();
            if (question.isEmpty()) input.setError("Напиши задачу");
            else service.act(question);
        });
        body.addView(doIt, Ui.fill(ui, 8));

        Switch control = new Switch(ui);
        control.setText("Самоуправление (бета)");
        control.setTextColor(Ui.MUTED);
        control.setChecked(prefs.control());
        control.setOnCheckedChangeListener((b, on) -> {
            prefs.setControl(on);
            doIt.setVisibility(on ? View.VISIBLE : View.GONE);
        });
        body.addView(control, Ui.fill(ui, 10));

        int screen = wm.getCurrentWindowMetrics().getBounds().width();
        int width = Math.min(Ui.dp(ui, 320), screen - Ui.dp(ui, 16));
        x = Math.max(0, Math.min(x, screen - width));
        show(panel, width, true);
    }

    void showStop(String status) {
        Button stop = Ui.button(ui, "СТОП  " + (status.length() > 36 ? status.substring(0, 36) : status),
                Ui.ORANGE, Ui.PAPER);
        stop.setOnClickListener(v -> service.stop());
        show(stop, -2, false);
        stopShown = true;
        placeStop();
    }

    private void placeStop() {
        params.gravity = (stopAtBottom ? Gravity.BOTTOM : Gravity.TOP) | Gravity.CENTER_HORIZONTAL;
        params.x = 0;
        params.y = Ui.dp(ui, 48);
        wm.updateViewLayout(view, params);
    }

    void moveStopAway(int top, int bottom, int height) {
        if (!stopShown) return;
        stopAtBottom = top < height / 2 && !(top < height / 5 && bottom > height * 4 / 5);
        placeStop();
    }

    boolean isStopAt(int px, int py) {
        if (!stopShown || view == null) return false;
        int[] at = new int[2];
        view.getLocationOnScreen(at);
        Rect r = new Rect(at[0], at[1], at[0] + view.getWidth(), at[1] + view.getHeight());
        int margin = Ui.dp(ui, 12);
        r.inset(-margin, -margin);
        return r.contains(px, py);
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
