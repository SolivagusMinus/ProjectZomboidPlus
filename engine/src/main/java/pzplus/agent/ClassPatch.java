package pzplus.agent;

import org.objectweb.asm.tree.ClassNode;

/** Один патч одного класса игры. */
public interface ClassPatch {
    /** Короткое имя для логов и Lua, например "lua-bridge". */
    String name();

    /** Внутреннее имя класса, например "zombie/Lua/LuaManager$Exposer". */
    String targetClass();

    /**
     * Изменить класс. Вернуть {@link PatchStatus#APPLIED}, если изменения внесены,
     * или другой статус (например {@link PatchStatus#TARGET_NOT_FOUND}), если класс
     * в этой версии игры не такой, как ожидалось. Тогда класс не меняется.
     */
    String apply(ClassNode cn);
}
