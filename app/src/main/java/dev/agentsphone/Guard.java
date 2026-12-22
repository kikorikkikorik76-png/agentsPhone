package dev.agentsphone;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Что агенту можно. Вся проверка безопасности собрана здесь. */
final class Guard {
    /** Нельзя никогда: отсюда можно менять права и ставить приложения. */
    private static final Set<String> NEVER = new HashSet<>(Arrays.asList(
            "dev.agentsphone", "moe.shizuku.privileged.api", "android",
            "com.android.settings", "com.android.systemui", "com.android.shell",
            "com.android.packageinstaller", "com.google.android.packageinstaller",
            "com.android.permissioncontroller", "com.google.android.permissioncontroller",
            "com.miui.securitycenter", "com.miui.packageinstaller",
            "com.samsung.android.packageinstaller", "com.samsung.android.permissioncontroller",
            "com.coloros.safecenter", "com.huawei.systemmanager"));

    private static final Pattern COMPONENT = Pattern.compile("\\su\\d+\\s+([A-Za-z0-9_.]+)/");

    static boolean never(String pkg) { return NEVER.contains(pkg); }

    static boolean allowed(String pkg, Set<String> userAllowed) {
        return pkg != null && !never(pkg) && userAllowed.contains(pkg);
    }

    /**
     * Разбирает строки из dumpsys. Возвращает null, если всё открытое разрешено,
     * иначе то, из-за чего нельзя. Всё непонятное (шторка, всплывающее окно) запрещено.
     */
    static String blocker(String dump, Set<String> userAllowed) {
        boolean focus = false;
        for (String line : dump.split("\n")) {
            boolean current = line.contains("mCurrentFocus");
            if (!current && !line.contains("ResumedActivity")) continue;
            Matcher m = COMPONENT.matcher(line);
            if (!m.find()) {
                if (current && !line.contains("=null")) return "системное окно";
                continue;
            }
            if (!allowed(m.group(1), userAllowed)) return m.group(1);
            if (current) focus = true;
        }
        return focus ? null : "неизвестный экран";
    }

    /** Одно действие агента. Координаты 0..1000 относительно скриншота. */
    static final class Action {
        String type;
        int x, y, x2, y2, ms;
        String say;
    }

    static Action parse(String reply) throws JSONException {
        int from = reply.indexOf('{'), to = reply.lastIndexOf('}');
        if (from < 0 || to < from) throw new JSONException("нет JSON");
        JSONObject o = new JSONObject(reply.substring(from, to + 1));
        Action a = new Action();
        a.type = o.getString("action");
        a.say = o.optString("say");
        a.ms = o.optInt("ms", 0);
        switch (a.type) {
            case "swipe":
                a.x2 = coord(o, "x2");
                a.y2 = coord(o, "y2");
                // fall through
            case "tap":
            case "long_press":
                a.x = coord(o, "x");
                a.y = coord(o, "y");
                break;
            case "wait":
            case "done":
                break;
            default:
                throw new JSONException("неизвестное действие " + a.type);
        }
        return a;
    }

    private static int coord(JSONObject o, String name) throws JSONException {
        int v = o.getInt(name);
        if (v < 0 || v > 1000) throw new JSONException("координата вне экрана");
        return v;
    }

    /** Самые края не трогаем: там шторка и системные жесты. */
    static boolean nearEdge(int x, int y) {
        return x < 30 || x > 970 || y < 50 || y > 955;
    }
}
