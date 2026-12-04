package pzplus.agent;

import java.lang.instrument.Instrumentation;
import java.util.List;

/**
 * Точка входа Java-агента. Подключается строкой "-javaagent:pzplus-agent.jar"
 * в vmArgs файла ProjectZomboid64.json.
 *
 * Агент ничего не меняет в файлах игры: он правит байткод отдельных методов
 * в памяти при загрузке классов. Если нужный класс или метод в этой версии игры
 * не найден, патч пропускается и это пишется в лог — игра продолжает работать.
 */
public final class PZPlusAgent {
    public static final String VERSION = "0.1.0";

    private static volatile boolean started;

    private PZPlusAgent() {}

    public static void premain(String args, Instrumentation inst) {
        start(args, inst);
    }

    /** На случай подключения к уже запущенной JVM (для разработки). */
    public static void agentmain(String args, Instrumentation inst) {
        start(args, inst);
    }

    private static synchronized void start(String args, Instrumentation inst) {
        if (started) return;
        started = true;
        try {
            AgentPaths.init();
            AgentLog.init(AgentPaths.agentDir().resolve("agent.log"));
            AgentLog.info("PZPlus agent " + VERSION + " starting, Java " + System.getProperty("java.version"));
            AgentLog.info("Zomboid dir: " + AgentPaths.zomboidDir());

            List<ClassPatch> patches = Patches.all();
            for (ClassPatch p : patches) PatchStatus.set(p.name(), PatchStatus.PENDING);

            inst.addTransformer(new PatchTransformer(patches), false);
            inst.addTransformer(new ProbeTransformer(), false);

            StatusFile.write();
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                AgentLog.info("JVM shutdown, removing status file");
                ProbeTransformer.writeReportNow();
                StatusFile.delete();
                AgentLog.close();
            }, "pzplus-shutdown"));

            AgentLog.info("agent loaded, " + patches.size() + " patch(es) registered");
        } catch (Throwable t) {
            // Агент никогда не должен ронять игру.
            System.err.println("[PZPlus] agent failed to start: " + t);
            t.printStackTrace();
        }
    }
}
