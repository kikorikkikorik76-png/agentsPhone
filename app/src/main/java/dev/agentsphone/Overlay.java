package dev.agentsphone;

import android.graphics.PixelFormat;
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

/** Плавающее окно: кружок, панель с вопросом и кнопка «Стоп» во время самоуправления. */
final class Overlay {
    private final AgentService service;
    private final WindowManager wm;
    private View view;
    private WindowManager.LayoutParams params;
    private boolean stopShown;
    private boolean stopAtBottom;
    private int x, y;
    private String question = "";

    Overlay(AgentService service) {
        this.service = service;
        wm = service.getSystemService(WindowManager.class);
        x = Ui.dp(service, 8);
        y = Ui.dp(service, 160);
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
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, flags, PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.START;
        params.x = x;
        params.y = y;
        view = v;
        wm.addView(view, params);
    }

    void showBubble() {
        ImageView bubble = new ImageView(service);
        bubble.setImageResource(R.drawable.ic_fg);
        bubble.setScaleX(1f);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{Ui.ACCENT, Ui.MINT});
        bg.setShape(GradientDrawable.OVAL);
        bubble.setBackground(bg);
        int size = Ui.dp(service, 60);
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
        LinearLayout panel = Ui.column(service);
        GradientDrawable bg = Ui.round(service, Ui.CARD, 22);
        bg.setStroke(Ui.dp(service, 1), Ui.ACCENT);
        panel.setBackground(bg);
        int pad = Ui.dp(service, 14);
        panel.setPadding(pad, pad, pad, pad);

        LinearLayout head = new LinearLayout(service);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = Ui.title(service, "⠿ agentsPhone", 16);
        title.setPadding(0, Ui.dp(service, 8), 0, Ui.dp(service, 8));
        head.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        TextView close = Ui.title(service, "✕", 20);
        close.setPadding(Ui.dp(service, 14), Ui.dp(service, 6), Ui.dp(service, 6), Ui.dp(service, 6));
        close.setOnClickListener(v -> showBubble());
        head.addView(close);
        drag(title, null);
        panel.addView(head);

        if (answer != null) {
            TextView t = Ui.text(service, answer, 15, Ui.TEXT);
            t.setTextIsSelectable(true);
            ScrollView scroll = new ScrollView(service);
            scroll.addView(t);
            int lines = Math.min(220, 30 + answer.length() / 2);
            panel.addView(scroll, new LinearLayout.LayoutParams(-1, Ui.dp(service, lines)));
        }

        EditText input = Ui.field(service, "Что не так? Или что сделать?");
        input.setText(question);
        input.setMaxLines(3);
        panel.addView(input, Ui.fill(service, 10));

        Prefs prefs = new Prefs(service);
        Button ask = Ui.button(service, "Посмотри и подскажи", Ui.ACCENT);
        ask.setOnClickListener(v -> {
            question = input.getText().toString().trim();
            service.ask(question.isEmpty() ? "Что сейчас на экране не так и что делать?" : question);
        });
        panel.addView(ask, Ui.fill(service, 10));

        Button doIt = Ui.button(service, "Сделай сам (бета)", Ui.MINT);
        doIt.setVisibility(prefs.control() ? View.VISIBLE : View.GONE);
        doIt.setOnClickListener(v -> {
            question = input.getText().toString().trim();
            if (question.isEmpty()) input.setError("Напиши задачу");
            else service.act(question);
        });
        panel.addView(doIt, Ui.fill(service, 8));

        Switch control = new Switch(service);
        control.setText("Самоуправление (бета)");
        control.setTextColor(Ui.MUTED);
        control.setChecked(prefs.control());
        control.setOnCheckedChangeListener((b, on) -> {
            prefs.setControl(on);
            doIt.setVisibility(on ? View.VISIBLE : View.GONE);
        });
        panel.addView(control, Ui.fill(service, 10));

        int screen = wm.getCurrentWindowMetrics().getBounds().width();
        int width = Math.min(Ui.dp(service, 320), screen - Ui.dp(service, 16));
        x = Math.max(0, Math.min(x, screen - width));
        show(panel, width, true);
    }

    void showStop(String status) {
        Button stop = Ui.button(service, "■ СТОП · " + (status.length() > 40 ? status.substring(0, 40) : status), Ui.RED);
        stop.setOnClickListener(v -> service.stop());
        show(stop, -2, false);
        stopShown = true;
        placeStop();
    }

    /** На время скриншота окно убирается совсем. */
    void hideStop() { remove(); }

    private void placeStop() {
        params.gravity = (stopAtBottom ? Gravity.BOTTOM : Gravity.TOP) | Gravity.CENTER_HORIZONTAL;
        params.x = 0;
        params.y = Ui.dp(service, 48);
        wm.updateViewLayout(view, params);
    }

    void moveStopAway(float top, float bottom, int height) {
        if (!stopShown) return;
        stopAtBottom = top < height / 2f;
        // Жест через весь экран: на эту долю секунды кнопку убираем в ту половину, где он дальше от края.
        if (top < height * 0.2f && bottom > height * 0.8f) stopAtBottom = false;
        placeStop();
    }

    boolean isStopAt(int px, int py) {
        if (!stopShown || view == null) return false;
        int[] at = new int[2];
        view.getLocationOnScreen(at);
        Rect r = new Rect(at[0], at[1], at[0] + view.getWidth(), at[1] + view.getHeight());
        int margin = Ui.dp(service, 12);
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
