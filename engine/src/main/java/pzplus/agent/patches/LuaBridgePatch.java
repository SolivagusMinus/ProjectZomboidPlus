package pzplus.agent.patches;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.VarInsnNode;
import pzplus.agent.ClassPatch;
import pzplus.agent.PatchStatus;

/**
 * Делает класс {@code pzplus.bridge.PZPlusEngine} видимым из Lua.
 *
 * Игра регистрирует Java-классы для Lua в LuaManager.Exposer.exposeAll().
 * Перед каждым выходом из этого метода вставляем вызов
 * {@code BridgeInstaller.onExposeAll(this)}, который через рефлексию вызывает
 * setExposed(PZPlusEngine.class). Сама вставка — две инструкции без ветвлений,
 * а вся логика и обработка ошибок — в нашем Java-коде.
 */
public final class LuaBridgePatch implements ClassPatch {
    static final String TARGET = "zombie/Lua/LuaManager$Exposer";
    static final String HOOK_OWNER = "pzplus/bridge/BridgeInstaller";
    static final String HOOK_NAME = "onExposeAll";
    static final String HOOK_DESC = "(Ljava/lang/Object;)V";

    @Override public String name() { return "lua-bridge"; }

    @Override public String targetClass() { return TARGET; }

    @Override
    public String apply(ClassNode cn) {
        for (MethodNode m : cn.methods) {
            if (!m.name.equals("exposeAll") || !m.desc.equals("()V")) continue;
            if ((m.access & Opcodes.ACC_STATIC) != 0) return PatchStatus.TARGET_NOT_FOUND + " (exposeAll is static)";
            int inserted = 0;
            for (AbstractInsnNode insn : m.instructions.toArray()) {
                if (insn.getOpcode() == Opcodes.RETURN) {
                    InsnList call = new InsnList();
                    call.add(new VarInsnNode(Opcodes.ALOAD, 0));
                    call.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK_OWNER, HOOK_NAME, HOOK_DESC, false));
                    m.instructions.insertBefore(insn, call);
                    inserted++;
                }
            }
            if (inserted == 0) return PatchStatus.TARGET_NOT_FOUND + " (no RETURN in exposeAll)";
            return PatchStatus.APPLIED;
        }
        return PatchStatus.TARGET_NOT_FOUND + " (no exposeAll()V)";
    }

}
