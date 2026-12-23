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
        root.setPadding(Ui.dp(this, 20), Ui.dp(this, 24), Ui.dp(this, 20), Ui.dp(this, 40));

        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Ui.title(this, "agentsPhone", 30), new LinearLayout.LayoutParams(0, -2, 1));
        head.addView(Ui.rule(this, Ui.ORANGE), new LinearLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 22)));
        root.addView(head);
        root.addView(Ui.text(this, "Спроси, что не так на экране.", 15, Ui.MUTED), Ui.fill(this, 4));

        LinearLayout s = section(root, "01", "Окно");
        boolean on = AgentService.running;
        boolean canDraw = Settings.canDrawOverlays(this);
        s.addView(Ui.text(this, on ? "Включено" : canDraw
                ? "Выключено. Нажми «Запустить» и разреши показ экрана."
                : "Разреши «Поверх других приложений». Если переключатель серый: Настройки → Приложения → "
                + "agentsPhone → ⋮ → Разрешить ограниченные настройки.", 14, on ? Ui.INK : Ui.MUTED));
        Button start = Ui.button(this, on ? "Выключить" : canDraw ? "Запустить" : "Дать разрешение",
                on ? Ui.PAPER : Ui.INK, on ? Ui.INK : Ui.PAPER);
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
        s.addView(start, Ui.fill(this, 12));

        LinearLayout ai = section(root, "02", "Модель");
        Provider current = prefs.provider();
        LinearLayout tabs = new LinearLayout(this);
        for (Provider p : Provider.values()) {
            boolean picked = p == current;
            Button b = Ui.button(this, p.title, picked ? Ui.INK : Ui.PAPER, picked ? Ui.PAPER : Ui.INK);
            b.setTextSize(12);
            b.setPadding(0, 0, 0, 0);
            b.setOnClickListener(v -> { prefs.setProvider(p); build(); });
            tabs.addView(b, new LinearLayout.LayoutParams(0, -2, 1));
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
        Button save = Ui.button(this, "Сохранить", Ui.INK, Ui.PAPER);
        save.setOnClickListener(v -> {
            prefs.setModel(current, model.getText().toString());
            String k = key.getText().toString();
            if (!k.trim().isEmpty() && !prefs.setApiKey(current, k)) toast("Не смог сохранить ключ");
            else { toast("Сохранено"); build(); }
        });
        ai.addView(save, Ui.fill(this, 10));
        Button list = Ui.button(this, "Список моделей", Ui.PAPER, Ui.INK);
        list.setOnClickListener(v -> pickModel(current));
        ai.addView(list, Ui.fill(this, 8));

        LinearLayout w = section(root, "03", "Наблюдение");
        w.addView(Ui.text(this, "Открой кружок и включи «Смотреть за экраном». С Gemini агент получает видео экрана "
                + "кусками от 6 секунд, с остальными кадр раз в 5 секунд. Он запоминает увиденное и пишет сам, когда это касается вашего разговора.",
                14, Ui.INK));
        w.addView(Ui.text(this, "Выключается через 10 минут. Память стирается, когда выключаешь окно. "
                + "Перед банком и паролями выключай.", 14, Ui.MUTED), Ui.fill(this, 8));

        root.addView(Ui.label(this, "Скриншот уходит выбранному ИИ."), Ui.fill(this, 28));

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Ui.PAPER);
        scroll.setFitsSystemWindows(true);
        scroll.addView(root);
        setContentView(scroll);
    }

    private LinearLayout section(LinearLayout root, String number, String title) {
        root.addView(Ui.rule(this, Ui.INK), new LinearLayout.LayoutParams(-1, Ui.dp(this, 1)));
        ((LinearLayout.LayoutParams) root.getChildAt(root.getChildCount() - 1).getLayoutParams())
                .topMargin = Ui.dp(this, 28);
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(Ui.label(this, number));
        TextView t = Ui.title(this, title, 18);
        t.setPadding(Ui.dp(this, 12), 0, 0, 0);
        row.addView(t);
        root.addView(row, Ui.fill(this, 12));
        LinearLayout body = Ui.column(this);
        root.addView(body, Ui.fill(this, 12));
        return body;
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
