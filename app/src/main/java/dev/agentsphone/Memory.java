package dev.agentsphone;

import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.Date;
import java.util.Deque;
import java.util.Locale;

/** Что агент видел и о чём говорили. Только в оперативной памяти: выключил окно и всё забыто. */
final class Memory {
    private static final int NOTES = 40;
    private static final int TALK = 8;

    private final Deque<String> notes = new ArrayDeque<>();
    private final Deque<String> talk = new ArrayDeque<>();

    void see(String note) {
        note = note.trim();
        if (note.isEmpty()) return;
        add(notes, new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date()) + " " + cut(note), NOTES);
    }

    void say(String who, String text) { add(talk, who + ": " + cut(text), TALK); }

    String context() {
        return "Что было на экране раньше:\n" + join(notes) + "\nРазговор:\n" + join(talk);
    }

    private static String cut(String s) { return s.length() > 400 ? s.substring(0, 400) : s; }

    private static void add(Deque<String> q, String s, int max) {
        q.addLast(s);
        while (q.size() > max) q.removeFirst();
    }

    private static String join(Deque<String> q) {
        return q.isEmpty() ? "(пока ничего)\n" : String.join("\n", q) + "\n";
    }
}
