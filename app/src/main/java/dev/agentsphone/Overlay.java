package dev.agentsphone;

import android.graphics.PixelFormat;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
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
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean panelOpen;
    private View toast;
    private final Runnable hideToast = this::removeToast;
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
        panelOpen = false;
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
        bg.setColor(service.watching ? Ui.SIGNAL : Ui.DISPLAY);
        bg.setShape(GradientDrawable.OVAL);
        bg.setStroke(Ui.dp(ui, 2), Ui.FACE);
        bubble.setBackground(bg);
        bubble.setClipToOutline(true);
        bubble.setContentDescription(service.watching ? "agentsPhone смотрит за экраном" : "agentsPhone");
        drag(bubble, () -> showPanel(null));
        int size = Ui.dp(ui, 58);
        show(bubble, size, false);
        params.height = size;
        wm.updateViewLayout(view, params);
    }

    void showPanel(String answer) {
        LinearLayout panel = Ui.column(ui);
        panel.setBackground(Ui.shape(ui, Ui.FACE, 22));
        int edge = Ui.dp(ui, 6);
        panel.setPadding(edge, edge, edge, Ui.dp(ui, 14));

        LinearLayout head = new LinearLayout(ui);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setBackground(Ui.shape(ui, Ui.DISPLAY, 17));
        TextView title = Ui.text(ui, service.watching ? "Смотрю за экраном" : "agentsPhone", 17, 0xFFFFFFFF);
        title.setTypeface(Ui.NARROW);
        title.setPadding(Ui.dp(ui, 16), Ui.dp(ui, 14), 0, Ui.dp(ui, 14));
        head.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        TextView close = Ui.text(ui, "✕", 17, Ui.DIM);
        close.setContentDescription("Свернуть");
        close.setPadding(Ui.dp(ui, 18), Ui.dp(ui, 12), Ui.dp(ui, 16), Ui.dp(ui, 12));
        close.setOnClickListener(v -> showBubble());
        head.addView(close);
        drag(title, null);
        panel.addView(head);

        LinearLayout body = Ui.column(ui);
        body.setPadding(Ui.dp(ui, 8), 0, Ui.dp(ui, 8), 0);
        panel.addView(body);

        if (answer != null) {
            TextView t = Ui.text(ui, answer, 15, Ui.INK);
            t.setTextIsSelectable(true);
            ScrollView scroll = new ScrollView(ui);
            scroll.addView(t);
            int lines = Math.min(220, 30 + answer.length() / 2);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, Ui.dp(ui, lines));
            p.topMargin = Ui.dp(ui, 12);
            body.addView(scroll, p);
        }

        EditText input = Ui.field(ui, "Что не так?");
        input.setText(question);
        input.setMaxLines(3);
        body.addView(input, Ui.fill(ui, 12));

        Button ask = Ui.key(ui, "Посмотреть и подсказать", Ui.SIGNAL, 0xFFFFFFFF);
        ask.setOnClickListener(v -> {
            question = input.getText().toString().trim();
            service.ask(question.isEmpty() ? "Что сейчас на экране не так и что делать?" : question);
        });
        body.addView(ask, Ui.fill(ui, 10));

        Prefs prefs = new Prefs(service);
        Switch watch = Ui.toggle(ui, "Смотреть за экраном", Ui.INK);
        watch.setChecked(service.watching);
        watch.setOnCheckedChangeListener((button, on) -> {
            service.watch(on);
            title.setText(service.watching ? "Смотрю за экраном" : "agentsPhone");
        });
        body.addView(watch, Ui.fill(ui, 14));
        body.addView(Ui.text(ui, prefs.provider() == Provider.GEMINI
                ? "Gemini получает видео экрана."
                : prefs.provider().title + " получает кадры, видео только у Gemini.",
                12, Ui.MUTED), Ui.fill(ui, 4));

        int screen = wm.getCurrentWindowMetrics().getBounds().width();
        int width = Math.min(Ui.dp(ui, 320), screen - Ui.dp(ui, 16));
        x = Math.max(0, Math.min(x, screen - width));
        removeToast();
        show(panel, width, true);
        panelOpen = true;
    }

    boolean panelOpen() { return panelOpen; }

    void setWatching(boolean on) {
        if (!panelOpen) showBubble();
    }

    /** Реплика агента во время наблюдения: не перехватывает ввод, сама исчезает. */
    void showToast(String message) {
        removeToast();
        TextView t = Ui.text(ui, message.length() > 220 ? message.substring(0, 220) + "…" : message, 14, Ui.INK);
        t.setBackground(Ui.shape(ui, Ui.FACE, 16));
        int pad = Ui.dp(ui, 12);
        t.setPadding(pad, pad, pad, pad);
        t.setOnClickListener(v -> showPanel(message));
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                wm.getCurrentWindowMetrics().getBounds().width() - Ui.dp(ui, 24), -2,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        p.y = Ui.dp(ui, 40);
        toast = t;
        wm.addView(toast, p);
        handler.postDelayed(hideToast, 9000);
    }

    private void removeToast() {
        handler.removeCallbacks(hideToast);
        if (toast != null) wm.removeView(toast);
        toast = null;
    }

    void destroy() {
        removeToast();
        remove();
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
