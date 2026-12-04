package pzplus.agent;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.tree.ClassNode;

/**
 * Применяет патчи при загрузке классов. Любая ошибка внутри патча
 * логируется, а класс загружается без изменений.
 */
public final class PatchTransformer implements ClassFileTransformer {
    private final Map<String, List<ClassPatch>> byClass = new HashMap<>();

    public PatchTransformer(List<ClassPatch> patches) {
        for (ClassPatch p : patches) {
            byClass.computeIfAbsent(p.targetClass(), k -> new java.util.ArrayList<>()).add(p);
        }
    }

    @Override
    public byte[] transform(ClassLoader loader, String className, Class<?> redefined,
                            ProtectionDomain pd, byte[] bytes) {
        if (className == null) return null;
        List<ClassPatch> patches = byClass.get(className);
        if (patches == null) return null;
        return transformBytes(className, bytes, patches);
    }

    /** Отдельно от transform(), чтобы проверять в тестах без агента. */
    static byte[] transformBytes(String className, byte[] bytes, List<ClassPatch> patches) {
        try {
            ClassNode cn = new ClassNode();
            // Кадры (stack map frames) сохраняем: патчи вставляют код без ветвлений,
            // поэтому пересчитывать кадры не нужно (и не нужно грузить чужие классы).
            new ClassReader(bytes).accept(cn, 0);
            boolean changed = false;
            for (ClassPatch p : patches) {
                String status;
                try {
                    status = p.apply(cn);
                } catch (Throwable t) {
                    status = "failed: " + t;
                    AgentLog.error("patch " + p.name() + " threw", t);
                }
                PatchStatus.set(p.name(), status);
                AgentLog.info("patch " + p.name() + " on " + className + ": " + status);
                if (PatchStatus.APPLIED.equals(status)) changed = true;
            }
            StatusFile.write();
            if (!changed) return null;
            ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            cn.accept(cw);
            return cw.toByteArray();
        } catch (Throwable t) {
            AgentLog.error("transform of " + className + " failed, class left unchanged", t);
            for (ClassPatch p : patches) PatchStatus.set(p.name(), "failed: " + t);
            StatusFile.write();
            return null;
        }
    }
}
