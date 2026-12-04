package pzplus.bridge;

import java.util.Map;
import pzplus.agent.AgentLog;
import pzplus.agent.PZPlusAgent;
import pzplus.agent.PatchStatus;

/**
 * API движка для Lua. В Lua доступен как глобальный PZPlusEngine:
 *
 *   if PZPlusEngine and PZPlusEngine.isLoaded() then ... end
 *
 * Новые возможности (заряд, постобработка, ragdoll) добавляются сюда статическими методами.
 */
public final class PZPlusEngine {
    private PZPlusEngine() {}

    public static boolean isLoaded() { return true; }

    public static String getVersion() { return PZPlusAgent.VERSION; }

    /** Статус патча по имени: "applied", "target-not-found (...)", "failed: ..." и т.д. */
    public static String getPatchStatus(String patch) { return PatchStatus.get(patch); }

    public static boolean isPatchApplied(String patch) {
        return PatchStatus.get(patch).startsWith(PatchStatus.APPLIED);
    }

    /** Все патчи одной строкой для вывода в консоль. */
    public static String getPatchSummary() {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> e : PatchStatus.snapshot().entrySet()) {
            if (sb.length() > 0) sb.append("; ");
            sb.append(e.getKey()).append('=').append(e.getValue());
        }
        return sb.toString();
    }

    /** Запись в лог агента из Lua. */
    public static void log(String msg) { AgentLog.info("[lua] " + msg); }
}
