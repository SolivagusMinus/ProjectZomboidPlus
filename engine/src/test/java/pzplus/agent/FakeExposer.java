package pzplus.agent;

import java.util.ArrayList;
import java.util.List;

/** Похож на LuaManager.Exposer: несколько выходов из exposeAll и private setExposed. */
public class FakeExposer {
    public static final List<Class<?>> EXPOSED = new ArrayList<>();
    public static boolean earlyExit;

    public void exposeAll() {
        setExposed(String.class);
        if (earlyExit) {
            return;
        }
        for (int i = 0; i < 2; i++) {
            setExposed(Integer.class);
        }
    }

    private void setExposed(Class<?> c) {
        EXPOSED.add(c);
    }
}
