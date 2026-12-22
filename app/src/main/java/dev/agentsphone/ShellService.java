package dev.agentsphone;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

/** Работает в процессе Shizuku. Умеет только три вещи: узнать, что открыто, нажать и провести. */
public class ShellService extends IShell.Stub {
    public ShellService() { }

    @Override
    public void destroy() { System.exit(0); }

    @Override
    public String foreground() {
        StringBuilder out = new StringBuilder();
        collect(out, "dumpsys", "window", "displays");
        collect(out, "dumpsys", "activity", "activities");
        return out.toString();
    }

    @Override
    public boolean tap(int x, int y) {
        return input("tap", String.valueOf(x), String.valueOf(y));
    }

    @Override
    public boolean swipe(int x, int y, int x2, int y2, int ms) {
        return input("swipe", String.valueOf(x), String.valueOf(y),
                String.valueOf(x2), String.valueOf(y2), String.valueOf(ms));
    }

    private static boolean input(String... args) {
        String[] cmd = new String[args.length + 1];
        cmd[0] = "input";
        System.arraycopy(args, 0, cmd, 1, args.length);
        try {
            return new ProcessBuilder(cmd).start().waitFor() == 0;
        } catch (IOException | InterruptedException e) {
            return false;
        }
    }

    /** Оставляет только строки про активные окна. */
    private static void collect(StringBuilder out, String... cmd) {
        try {
            Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                for (String line; (line = r.readLine()) != null; ) {
                    if (line.contains("mCurrentFocus") || line.contains("ResumedActivity")) {
                        out.append(line).append('\n');
                    }
                }
            }
            p.waitFor();
        } catch (IOException | InterruptedException ignored) {
            // Пустой ответ означает «нельзя».
        }
    }
}
