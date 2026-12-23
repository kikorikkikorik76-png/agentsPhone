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
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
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
        root.setPadding(Ui.dp(this, 16), Ui.dp(this, 20), Ui.dp(this, 16), Ui.dp(this, 36));

        TextView name = Ui.text(this, "agentsPhone", 22, Ui.INK);
        name.setTypeface(Ui.NARROW);
        name.setPadding(Ui.dp(this, 4), 0, 0, 0);
        root.addView(name);

        // Главный экран: состояние и одна большая кнопка.
        boolean on = AgentService.running;
        boolean canDraw = Settings.canDrawOverlays(this);
        Viewfinder view = new Viewfinder(this, on);
        TextView state = Ui.text(this, on ? "Агент на связи" : "Агент спит", 30, 0xFFFFFFFF);
        state.setTypeface(Ui.NARROW);
        view.addView(state);
        view.addView(Ui.text(this, on ? "Нажми на кружок поверх любого приложения и спроси."
                : canDraw ? "Запусти окно и разреши показ экрана."
                : "Сначала разреши показывать окно поверх других приложений.", 14, Ui.DIM), Ui.fill(this, 6));
        Button start = Ui.key(this, on ? "Выключить" : canDraw ? "Запустить" : "Дать разрешение",
                on ? Ui.FACE : Ui.SIGNAL, on ? Ui.INK : 0xFFFFFFFF);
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
        view.addView(start, Ui.fill(this, 22));
        root.addView(view, Ui.fill(this, 14));
        if (!canDraw) {
            root.addView(note("Переключатель серый? Настройки → Приложения → agentsPhone → ⋮ → "
                    + "Разрешить ограниченные настройки."), Ui.fill(this, 10));
        }

        LinearLayout ai = card(root, "Чей мозг");
        Provider current = prefs.provider();
        LinearLayout tabs = new LinearLayout(this);
        tabs.setBackground(Ui.shape(this, Ui.SHELL, 12));
        int gap = Ui.dp(this, 3);
        tabs.setPadding(gap, gap, gap, gap);
        for (Provider p : Provider.values()) {
            boolean picked = p == current;
            TextView t = Ui.title(this, p.title, 13, picked ? 0xFFFFFFFF : Ui.MUTED);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, Ui.dp(this, 11), 0, Ui.dp(this, 11));
            if (picked) t.setBackground(Ui.shape(this, Ui.INK, 9));
            t.setOnClickListener(v -> { prefs.setProvider(p); build(); });
            tabs.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        }
        ai.addView(tabs);
        boolean hasKey = !prefs.apiKey(current).isEmpty();
        EditText key = Ui.field(this, hasKey ? "Ключ сохранён. Новый заменит его" : "API-ключ " + current.title);
        key.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        ai.addView(key, Ui.fill(this, 10));
        EditText model = Ui.field(this, "Модель");
        model.setSingleLine(true);
        model.setText(prefs.model(current));
        ai.addView(model, Ui.fill(this, 8));
        LinearLayout actions = new LinearLayout(this);
        Button list = Ui.key(this, "Все модели", Ui.FACE, Ui.INK);
        list.setOnClickListener(v -> pickModel(current));
        actions.addView(list, new LinearLayout.LayoutParams(0, -2, 1));
        Button save = Ui.key(this, "Сохранить", Ui.INK, 0xFFFFFFFF);
        save.setOnClickListener(v -> {
            prefs.setModel(current, model.getText().toString());
            String k = key.getText().toString();
            if (!k.trim().isEmpty() && !prefs.setApiKey(current, k)) toast("Не смог сохранить ключ");
            else { toast("Сохранено"); build(); }
        });
        LinearLayout.LayoutParams right = new LinearLayout.LayoutParams(0, -2, 1);
        right.leftMargin = Ui.dp(this, 8);
        actions.addView(save, right);
        ai.addView(actions, Ui.fill(this, 12));

        LinearLayout w = card(root, "Наблюдение");
        w.addView(Ui.text(this, "Включается в плавающем окне. Gemini получает видео экрана, остальные кадры. "
                + "Агент запоминает увиденное и сам пишет, когда это касается вашего разговора.", 14, Ui.INK));
        w.addView(note("Выключается через 10 минут. Перед банком и паролями выключай."), Ui.fill(this, 10));

        root.addView(note("Всё, что агент видит, уходит выбранному ИИ."), Ui.fill(this, 18));

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Ui.SHELL);
        scroll.setFitsSystemWindows(true);
        scroll.addView(root);
        setContentView(scroll);
    }

    private TextView note(String s) {
        TextView t = Ui.text(this, s, 13, Ui.MUTED);
        t.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
        return t;
    }

    private LinearLayout card(LinearLayout root, String title) {
        LinearLayout card = Ui.column(this);
        card.setBackground(Ui.shape(this, Ui.FACE, 20));
        int pad = Ui.dp(this, 16);
        card.setPadding(pad, pad, pad, pad);
        TextView t = Ui.title(this, title, 17, Ui.INK);
        t.setPadding(0, 0, 0, Ui.dp(this, 12));
        card.addView(t);
        root.addView(card, Ui.fill(this, 14));
        return card;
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

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
}
