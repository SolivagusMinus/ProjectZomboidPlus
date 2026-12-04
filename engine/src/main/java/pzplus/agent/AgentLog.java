package pzplus.agent;

import java.io.BufferedWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Простой лог: ~/Zomboid/pzplus/agent.log + дублирование в консоль игры. */
public final class AgentLog {
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("HH:mm:ss.SSS");
    private static BufferedWriter out;

    private AgentLog() {}

    static synchronized void init(Path file) {
        try {
            out = Files.newBufferedWriter(file, StandardCharsets.UTF_8);
        } catch (Exception e) {
            System.err.println("[PZPlus] cannot open log " + file + ": " + e);
        }
    }

    public static void info(String msg) { write("INFO", msg); }
    public static void warn(String msg) { write("WARN", msg); }

    public static void error(String msg, Throwable t) {
        write("ERROR", msg + (t == null ? "" : ": " + t));
    }

    private static synchronized void write(String level, String msg) {
        String line = "[PZPlus] " + TS.format(LocalDateTime.now()) + " " + level + " " + msg;
        System.out.println(line);
        if (out == null) return;
        try {
            out.write(line);
            out.newLine();
            out.flush();
        } catch (Exception ignored) {
        }
    }

    static synchronized void close() {
        try {
            if (out != null) out.close();
        } catch (Exception ignored) {
        }
        out = null;
    }
}
