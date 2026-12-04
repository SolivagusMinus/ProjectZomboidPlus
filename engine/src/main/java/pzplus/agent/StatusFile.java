package pzplus.agent;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/**
 * ~/Zomboid/Lua/pzplus/engine_status.txt — запасной способ для Lua узнать,
 * что движок пропатчен (если мост PZPlusEngine почему-то не подключился).
 * Удаляется при выходе из игры.
 */
public final class StatusFile {
    private StatusFile() {}

    static Path path() { return AgentPaths.luaDir().resolve("engine_status.txt"); }

    public static synchronized void write() {
        if (AgentPaths.zomboidDir() == null) return;
        StringBuilder sb = new StringBuilder();
        sb.append("loaded=true\n");
        sb.append("version=").append(PZPlusAgent.VERSION).append('\n');
        sb.append("started=").append(StartTime.MS).append('\n');
        for (Map.Entry<String, String> e : PatchStatus.snapshot().entrySet()) {
            sb.append("patch.").append(e.getKey()).append('=').append(e.getValue()).append('\n');
        }
        try {
            Files.writeString(path(), sb.toString(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            AgentLog.error("cannot write status file", e);
        }
    }

    static void delete() {
        try {
            Files.deleteIfExists(path());
        } catch (Exception ignored) {
        }
    }

    private static final class StartTime {
        static final long MS = System.currentTimeMillis();
    }
}
