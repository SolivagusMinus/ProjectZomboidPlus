package pzplus.bridge;

import java.lang.reflect.Method;
import pzplus.agent.AgentLog;
import pzplus.agent.PatchStatus;
import pzplus.agent.StatusFile;

/** Вызывается из пропатченного LuaManager.Exposer.exposeAll(). */
public final class BridgeInstaller {
    private BridgeInstaller() {}

    public static void onExposeAll(Object exposer) {
        try {
            Method setExposed = findMethod(exposer.getClass(), "setExposed", Class.class);
            if (setExposed == null) {
                PatchStatus.set("lua-bridge", "failed: setExposed(Class) not found");
                AgentLog.warn("setExposed(Class) not found on " + exposer.getClass().getName());
                return;
            }
            setExposed.setAccessible(true);
            setExposed.invoke(exposer, PZPlusEngine.class);
            PatchStatus.set("lua-bridge", PatchStatus.APPLIED + ", PZPlusEngine exposed to Lua");
            AgentLog.info("PZPlusEngine exposed to Lua");
        } catch (Throwable t) {
            PatchStatus.set("lua-bridge", "failed: " + t);
            AgentLog.error("cannot expose PZPlusEngine", t);
        } finally {
            StatusFile.write();
        }
    }

    static Method findMethod(Class<?> cls, String name, Class<?>... params) {
        for (Class<?> c = cls; c != null; c = c.getSuperclass()) {
            try {
                return c.getDeclaredMethod(name, params);
            } catch (NoSuchMethodException ignored) {
            }
        }
        return null;
    }
}
