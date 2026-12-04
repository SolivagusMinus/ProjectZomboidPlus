package pzplus.agent;

import java.util.List;
import pzplus.agent.patches.LuaBridgePatch;

/** Список всех патчей движка. Новые патчи добавляются сюда. */
public final class Patches {
    private Patches() {}

    public static List<ClassPatch> all() {
        return List.of(
            new LuaBridgePatch()
            // Следующие (после исследования G0):
            // new ChargeAttackPatch()   — задержка ванильного удара до отпускания ЛКМ
            // new PostProcessPatch()    — свой проход постобработки рендера
            // new RagdollImpulsePatch() — толчок ragdoll-тела из Lua
        );
    }
}
