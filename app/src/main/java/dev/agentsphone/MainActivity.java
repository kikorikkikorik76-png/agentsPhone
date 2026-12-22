package dev.agentsphone;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;
import java.util.Set;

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

        // 1. Служба
        LinearLayout s = card(root, "1. Плавающее окно");
        boolean on = AgentService.running;
        s.addView(Ui.text(this, on ? "● Включено" : "○ Выключено", 15, on ? Ui.MINT : Ui.RED));
        s.addView(Ui.text(this, "Специальные возможности → agentsPhone → включить. Если пишет «ограниченная "
                + "настройка»: Настройки → Приложения → agentsPhone → ⋮ → Разрешить ограниченные настройки.",
                13, Ui.MUTED), Ui.fill(this, 6));
        Button open = Ui.button(this, "Открыть настройки", Ui.ACCENT);
        open.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        s.addView(open, Ui.fill(this, 10));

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

        // 3. Самоуправление
        LinearLayout c = card(root, "3. Самоуправление (бета)");
        Switch sw = new Switch(this);
        sw.setText("Разрешить агенту нажимать самому");
        sw.setTextColor(Ui.TEXT);
        sw.setChecked(prefs.control());
        sw.setOnCheckedChangeListener((b, value) -> prefs.setControl(value));
        c.addView(sw);
        c.addView(Ui.text(this, "Работает только там, где стоит галочка. В agentsPhone, настройки телефона, "
                + "установщик и шторку агенту нельзя никогда. ИИ может ошибаться, поэтому не включай банки "
                + "и кошельки.", 13, Ui.MUTED), Ui.fill(this, 6));
        addApps(c);

        root.addView(Ui.text(this, "Когда ты спрашиваешь или запускаешь задачу, скриншот и текст с экрана "
                + "уходят выбранному провайдеру ИИ.", 12, Ui.MUTED), Ui.fill(this, 14));

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Ui.BG);
        scroll.setFitsSystemWindows(true);
        scroll.addView(root);
        setContentView(scroll);
    }

    private void addApps(LinearLayout into) {
        PackageManager pm = getPackageManager();
        Intent launcher = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> apps = pm.queryIntentActivities(launcher, 0);
        apps.sort(new ResolveInfo.DisplayNameComparator(pm));
        Set<String> allowed = prefs.allowed();
        LinearLayout list = Ui.column(this);
        list.setVisibility(View.GONE);
        java.util.HashSet<String> seen = new java.util.HashSet<>();
        for (ResolveInfo r : apps) {
            String pkg = r.activityInfo.packageName;
            if (Guard.never(pkg) || !seen.add(pkg)) continue;
            CheckBox box = new CheckBox(this);
            box.setText(r.loadLabel(pm));
            box.setTextColor(Ui.TEXT);
            box.setChecked(allowed.contains(pkg));
            box.setOnCheckedChangeListener((b, value) -> prefs.setAllowed(pkg, value));
            list.addView(box, Ui.fill(this, 2));
        }
        Button toggle = Ui.button(this, "Разрешённые приложения (" + allowed.size() + ")", Ui.FIELD);
        toggle.setOnClickListener(v ->
                list.setVisibility(list.getVisibility() == View.GONE ? View.VISIBLE : View.GONE));
        into.addView(toggle, Ui.fill(this, 10));
        into.addView(list);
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
