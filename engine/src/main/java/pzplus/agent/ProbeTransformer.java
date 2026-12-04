package pzplus.agent;

import java.lang.instrument.ClassFileTransformer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.ProtectionDomain;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * Разведка для этапа G0. Ничего не меняет: только записывает, какие классы и методы
 * есть в этой версии игры, в ~/Zomboid/pzplus/engine-report.txt.
 * Этот отчёт нужен, чтобы писать следующие патчи (заряженный удар, ragdoll, шейдеры)
 * под реальный код игры, а не наугад.
 */
public final class ProbeTransformer implements ClassFileTransformer {

    /** Классы, у которых выписываем методы (по ключевым словам ниже). Имена — догадки, отсутствие тоже попадёт в отчёт. */
    static final Set<String> WATCHED = Set.of(
        "zombie/characters/IsoGameCharacter",
        "zombie/characters/IsoPlayer",
        "zombie/characters/IsoZombie",
        "zombie/inventory/types/HandWeapon",
        "zombie/ai/states/SwipeStatePlayer",
        "zombie/Lua/LuaManager$Exposer",
        "zombie/Lua/LuaEventManager",
        "zombie/input/Mouse",
        "zombie/core/opengl/Shader",
        "zombie/core/opengl/ShaderProgram",
        "zombie/iso/weather/ClimateManager"
    );

    /** Методы с такими словами в имени попадают в отчёт. */
    static final String[] METHOD_KEYWORDS = {
        "attack", "swing", "hit", "charge", "ragdoll", "knock", "stagger", "damage",
        "blood", "wound", "dismember", "mouse", "button", "shader", "postprocess",
        "expose", "physics", "impulse", "force", "reaction", "visual"
    };

    /** Любой класс игры с такими словами в имени попадает в список «интересных». */
    static final String[] CLASS_KEYWORDS = {
        "ragdoll", "physics", "shader", "blood", "gib", "particle", "swipe",
        "hitreaction", "postprocess", "bullet"
    };

    private static final Map<String, String> watchedDump = new TreeMap<>();
    private static final Set<String> interesting = new TreeSet<>();
    private static long lastWrite;

    @Override
    public byte[] transform(ClassLoader loader, String className, Class<?> redefined,
                            ProtectionDomain pd, byte[] bytes) {
        if (className == null || !className.startsWith("zombie/")) return null;
        try {
            String lower = className.toLowerCase(Locale.ROOT);
            boolean changed = false;
            for (String k : CLASS_KEYWORDS) {
                if (lower.contains(k)) {
                    synchronized (ProbeTransformer.class) { changed |= interesting.add(className); }
                    break;
                }
            }
            if (WATCHED.contains(className)) {
                String dump = dumpMethods(bytes);
                synchronized (ProbeTransformer.class) { watchedDump.put(className, dump); }
                changed = true;
            }
            if (changed) maybeWriteReport();
        } catch (Throwable t) {
            AgentLog.error("probe failed on " + className, t);
        }
        return null; // никогда не меняем класс
    }

    static String dumpMethods(byte[] bytes) {
        ClassNode cn = new ClassNode();
        new ClassReader(bytes).accept(cn, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG);
        StringBuilder sb = new StringBuilder();
        sb.append("  extends ").append(cn.superName).append(", ").append(cn.methods.size()).append(" methods total\n");
        for (MethodNode m : cn.methods) {
            String lower = m.name.toLowerCase(Locale.ROOT);
            for (String k : METHOD_KEYWORDS) {
                if (lower.contains(k)) {
                    sb.append("  ")
                      .append((m.access & Opcodes.ACC_STATIC) != 0 ? "static " : "")
                      .append((m.access & Opcodes.ACC_PUBLIC) != 0 ? "public " : "")
                      .append((m.access & Opcodes.ACC_PRIVATE) != 0 ? "private " : "")
                      .append(m.name).append(m.desc).append('\n');
                    break;
                }
            }
        }
        return sb.toString();
    }

    private static void maybeWriteReport() {
        long now = System.currentTimeMillis();
        if (now - lastWrite < 2000) return; // не чаще раза в 2 с; финальная запись при выходе
        lastWrite = now;
        writeReportNow();
    }

    public static synchronized void writeReportNow() {
        if (AgentPaths.zomboidDir() == null) return;
        StringBuilder sb = new StringBuilder();
        sb.append("PZPlus engine report, agent ").append(PZPlusAgent.VERSION)
          .append(", Java ").append(System.getProperty("java.version")).append("\n\n");
        sb.append("== Patches ==\n");
        PatchStatus.snapshot().forEach((k, v) -> sb.append("  ").append(k).append(": ").append(v).append('\n'));
        sb.append("\n== Watched classes ==\n");
        for (String c : new TreeSet<>(WATCHED)) {
            String dump = watchedDump.get(c);
            sb.append(c).append(dump == null ? "  (not loaded yet / not found)\n" : "\n" + dump);
        }
        sb.append("\n== Interesting classes (by name) ==\n");
        for (String c : interesting) sb.append("  ").append(c).append('\n');
        try {
            Files.writeString(AgentPaths.agentDir().resolve("engine-report.txt"), sb.toString(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            AgentLog.error("cannot write report", e);
        }
    }
}
