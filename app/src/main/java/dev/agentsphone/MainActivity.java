package dev.agentsphone;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.Manifest;
import android.content.pm.PackageManager;
import android.media.projection.MediaProjectionConfig;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Build;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

public class MainActivity extends Activity {
    private Prefs prefs;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = new Prefs(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        build();
    }

    private void build() {
        LinearLayout root = Ui.column(this);
        root.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 32));

        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(Ui.dp(this, 16), Ui.dp(this, 20), Ui.dp(this, 16), Ui.dp(this, 20));
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{Ui.ACCENT, Ui.MINT});
        bg.setCornerRadius(Ui.dp(this, 24));
        head.setBackground(bg);
        ImageView icon = new ImageView(this);
        icon.setImageResource(R.mipmap.ic_launcher);
        head.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 64), Ui.dp(this, 64)));
        LinearLayout names = Ui.column(this);
        names.setPadding(Ui.dp(this, 14), 0, 0, 0);
        names.addView(Ui.title(this, "agentsPhone", 24));
        names.addView(Ui.text(this, "ИИ, который видит твой экран", 14, Ui.TEXT));
        head.addView(names);
        root.addView(head);

        // 1. Окно. Разрешения просим только здесь, после установки.
        LinearLayout s = card(root, "1. Плавающее окно");
        boolean on = AgentService.running;
        boolean canDraw = Settings.canDrawOverlays(this);
        s.addView(Ui.text(this, on ? "● Включено" : "○ Выключено", 15, on ? Ui.MINT : Ui.RED));
        s.addView(Ui.text(this, canDraw
                ? "Нажми «Запустить» и разреши показ всего экрана. Снимок делается, только когда ты спрашиваешь."
                : "Сначала разреши «Поверх других приложений». Если переключатель серый: Настройки → "
                + "Приложения → agentsPhone → ⋮ → Разрешить ограниченные настройки.",
                13, Ui.MUTED), Ui.fill(this, 6));
        Button start = Ui.button(this, on ? "Выключить" : canDraw ? "Запустить" : "Дать разрешение", Ui.ACCENT);
        start.setOnClickListener(v -> {
            if (on) {
                stopService(new Intent(this, AgentService.class));
                v.postDelayed(this::build, 300);
            } else if (!canDraw) {
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName())));
            } else {
                askCapture();
            }
        });
        s.addView(start, Ui.fill(this, 10));

        // 2. ИИ
        LinearLayout ai = card(root, "2. Агент");
        Provider current = prefs.provider();
        LinearLayout chips = new LinearLayout(this);
        for (Provider p : Provider.values()) {
            Button b = Ui.button(this, p.title, p == current ? Ui.ACCENT : Ui.FIELD);
            b.setTextSize(12);
            b.setPadding(0, 0, 0, 0);
            b.setMinWidth(0);
            b.setMinimumWidth(0);
            b.setOnClickListener(v -> { prefs.setProvider(p); build(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            lp.setMargins(Ui.dp(this, 2), 0, Ui.dp(this, 2), 0);
            chips.addView(b, lp);
        }
        ai.addView(chips);
        boolean hasKey = !prefs.apiKey(current).isEmpty();
        EditText key = Ui.field(this, hasKey ? "Ключ сохранён (вставь новый, чтобы заменить)"
                : "API-ключ " + current.title);
        key.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        ai.addView(key, Ui.fill(this, 10));
        EditText model = Ui.field(this, "Модель");
        model.setSingleLine(true);
        model.setText(prefs.model(current));
        ai.addView(model, Ui.fill(this, 8));
        Button save = Ui.button(this, "Сохранить", Ui.MINT);
        save.setOnClickListener(v -> {
            prefs.setModel(current, model.getText().toString());
            String k = key.getText().toString();
            if (!k.trim().isEmpty() && !prefs.setApiKey(current, k)) toast("Не смог сохранить ключ");
            else { toast("Сохранено"); build(); }
        });
        ai.addView(save, Ui.fill(this, 10));
        Button list = Ui.button(this, "Выбрать модель из списка", Ui.FIELD);
        list.setOnClickListener(v -> pickModel(current));
        ai.addView(list, Ui.fill(this, 8));

        root.addView(Ui.text(this, "Когда ты спрашиваешь, скриншот экрана "
                + "уходит выбранному провайдеру ИИ.", 12, Ui.MUTED), Ui.fill(this, 14));

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Ui.BG);
        scroll.setFitsSystemWindows(true);
        scroll.addView(root);
        setContentView(scroll);
    }

    private void askCapture() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 2);
            return;
        }
        startCapture();
    }

    private void startCapture() {
        MediaProjectionManager m = getSystemService(MediaProjectionManager.class);
        Intent intent = Build.VERSION.SDK_INT >= 34
                ? m.createScreenCaptureIntent(MediaProjectionConfig.createConfigForDefaultDisplay())
                : m.createScreenCaptureIntent();
        startActivityForResult(intent, 1);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        // Уведомление не обязательно: запускаемся при любом ответе.
        if (code == 2) startCapture();
    }

    @Override
    protected void onActivityResult(int code, int result, Intent data) {
        if (code != 1) return;
        if (result != RESULT_OK || data == null) { toast("Без доступа к экрану не запустить"); return; }
        startForegroundService(new Intent(this, AgentService.class)
                .putExtra("code", result).putExtra("data", data));
        moveTaskToBack(true);
    }

    private void pickModel(Provider p) {
        String key = prefs.apiKey(p);
        if (key.isEmpty()) { toast("Сначала сохрани ключ"); return; }
        toast("Загружаю…");
        new Thread(() -> {
            try {
                String[] models = AiClient.models(p, key).toArray(new String[0]);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    new AlertDialog.Builder(this).setTitle("Модели " + p.title)
                            .setItems(models, (d, i) -> { prefs.setModel(p, models[i]); build(); })
                            .show();
                });
            } catch (Exception e) {
                runOnUiThread(() -> toast(e.getMessage()));
            }
        }).start();
    }

    private LinearLayout card(LinearLayout root, String title) {
        LinearLayout card = Ui.column(this);
        card.setBackground(Ui.round(this, Ui.CARD, 20));
        int pad = Ui.dp(this, 16);
        card.setPadding(pad, pad, pad, pad);
        TextView t = Ui.title(this, title, 17);
        t.setPadding(0, 0, 0, Ui.dp(this, 10));
        card.addView(t);
        root.addView(card, Ui.fill(this, 14));
        return card;
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
}
