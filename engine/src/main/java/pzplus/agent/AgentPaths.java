package pzplus.agent;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/** Где лежит папка Zomboid (сейвы, моды, логи) и куда агент пишет свои файлы. */
public final class AgentPaths {
    private static Path zomboidDir;

    private AgentPaths() {}

    public static void init() {
        zomboidDir = resolveZomboidDir();
        try {
            Files.createDirectories(agentDir());
            Files.createDirectories(luaDir());
        } catch (Exception e) {
            System.err.println("[PZPlus] cannot create dirs: " + e);
        }
    }

    static Path resolveZomboidDir() {
        // 1) Явно: -Dpzplus.cachedir=...
        String explicit = System.getProperty("pzplus.cachedir");
        if (explicit != null && !explicit.isBlank()) return Paths.get(explicit, "Zomboid");
        // 2) Игра запущена с -cachedir=... (аргумент игры виден в sun.java.command)
        String cmd = System.getProperty("sun.java.command", "");
        for (String part : cmd.split("\\s+")) {
            if (part.startsWith("-cachedir=")) {
                return Paths.get(part.substring("-cachedir=".length()), "Zomboid");
            }
        }
        // 3) По умолчанию: ~/Zomboid
        return Paths.get(System.getProperty("user.home"), "Zomboid");
    }

    public static Path zomboidDir() { return zomboidDir; }

    /** ~/Zomboid/pzplus — лог и отчёт агента. */
    public static Path agentDir() { return zomboidDir.resolve("pzplus"); }

    /** ~/Zomboid/Lua/pzplus — отсюда Lua читает файлы через getFileReader("pzplus/..."). */
    public static Path luaDir() { return zomboidDir.resolve("Lua").resolve("pzplus"); }
}
