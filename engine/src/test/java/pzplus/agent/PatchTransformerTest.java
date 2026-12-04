package pzplus.agent;

import static org.junit.jupiter.api.Assertions.*;

import java.io.InputStream;
import java.lang.reflect.Field;
import java.util.List;
import org.junit.jupiter.api.Test;
import pzplus.agent.patches.LuaBridgePatch;
import pzplus.bridge.PZPlusEngine;

class PatchTransformerTest {

    static byte[] bytesOf(Class<?> c) throws Exception {
        String res = c.getName().replace('.', '/') + ".class";
        try (InputStream in = c.getClassLoader().getResourceAsStream(res)) {
            return in.readAllBytes();
        }
    }

    /** Загружает пропатченный класс отдельно от оригинала. */
    static final class OneClassLoader extends ClassLoader {
        OneClassLoader() { super(PatchTransformerTest.class.getClassLoader()); }
        Class<?> define(String name, byte[] b) { return defineClass(name, b, 0, b.length); }
    }

    @SuppressWarnings("unchecked")
    private List<Class<?>> runExposeAll(byte[] patched, boolean earlyExit) throws Exception {
        Class<?> c = new OneClassLoader().define(FakeExposer.class.getName(), patched);
        c.getField("earlyExit").setBoolean(null, earlyExit);
        Object o = c.getDeclaredConstructor().newInstance();
        c.getMethod("exposeAll").invoke(o);
        Field f = c.getField("EXPOSED");
        return (List<Class<?>>) f.get(null);
    }

    @Test
    void bridgeIsExposedOnEveryReturnPath() throws Exception {
        byte[] patched = PatchTransformer.transformBytes(
            "pzplus/agent/FakeExposer", bytesOf(FakeExposer.class), List.of(new LuaBridgePatch()));
        assertNotNull(patched, "class should be patched");
        assertTrue(PatchStatus.get("lua-bridge").startsWith(PatchStatus.APPLIED));

        assertEquals(List.of(String.class, Integer.class, Integer.class, PZPlusEngine.class),
            runExposeAll(patched, false));
        assertEquals(List.of(String.class, PZPlusEngine.class), runExposeAll(patched, true));
    }

    @Test
    void missingTargetLeavesClassUnchanged() throws Exception {
        byte[] result = PatchTransformer.transformBytes(
            "pzplus/agent/NoExposeAll", bytesOf(NoExposeAll.class), List.of(new LuaBridgePatch()));
        assertNull(result);
        assertTrue(PatchStatus.get("lua-bridge").startsWith(PatchStatus.TARGET_NOT_FOUND));
    }

    @Test
    void probeListsMatchingMethods() throws Exception {
        String dump = ProbeTransformer.dumpMethods(bytesOf(FakeExposer.class));
        assertTrue(dump.contains("exposeAll()V"), dump);
        assertTrue(dump.contains("private setExposed(Ljava/lang/Class;)V"), dump);
    }

    @Test
    void cachedirArgumentIsHonoured() {
        String old = System.getProperty("sun.java.command");
        try {
            System.setProperty("sun.java.command", "zombie.gameStates.MainScreenState -cachedir=/data/pz -debug");
            assertEquals(java.nio.file.Paths.get("/data/pz", "Zomboid"), AgentPaths.resolveZomboidDir());
        } finally {
            if (old == null) System.clearProperty("sun.java.command"); else System.setProperty("sun.java.command", old);
        }
    }
}
