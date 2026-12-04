package pzplus.agent;

import java.util.Map;
import java.util.TreeMap;

/** Статусы патчей: видны в логе, в status-файле и из Lua через PZPlusEngine. */
public final class PatchStatus {
    public static final String PENDING = "pending";
    public static final String APPLIED = "applied";
    public static final String TARGET_NOT_FOUND = "target-not-found";

    private static final Map<String, String> STATUS = new TreeMap<>();

    private PatchStatus() {}

    public static synchronized void set(String patch, String status) {
        STATUS.put(patch, status);
    }

    public static synchronized String get(String patch) {
        return STATUS.getOrDefault(patch, "unknown");
    }

    public static synchronized Map<String, String> snapshot() {
        return new TreeMap<>(STATUS);
    }
}
