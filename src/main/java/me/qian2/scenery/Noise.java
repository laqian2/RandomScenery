package me.qian2.scenery;

import org.bukkit.World;

import java.lang.reflect.Method;

/**
 * 還沒生成的地方，地面會有多高。用的是原版放村莊時問的同一個方法，不會載入或生成區塊。
 * 這是唯一碰到伺服器內部的地方，Spigot 和 Paper 一樣；哪天改名了就當作問不到，插件其他部分照常。
 */
final class Noise {
    private final Object generator, state, level, surface, floor;
    private final Method height, biome, key;
    final String broken;

    Noise(World w) {
        Object g = null, s = null, l = null, a = null, b = null;
        Method m = null, n = null, k = null;
        String bad = null;
        try {
            l = w.getClass().getMethod("getHandle").invoke(w);
            Object source = l.getClass().getMethod("getChunkSource").invoke(l);
            g = source.getClass().getMethod("getGenerator").invoke(source);
            s = source.getClass().getMethod("randomState").invoke(source);
            for (Method x : g.getClass().getMethods()) if (x.getName().equals("getBaseHeight") && x.getParameterCount() == 5 && !x.isBridge()) m = x;
            for (Object e : m.getParameterTypes()[2].getEnumConstants()) {
                if (e.toString().equals("WORLD_SURFACE_WG") || ((Enum<?>) e).name().equals("WORLD_SURFACE_WG")) a = e;
                if (((Enum<?>) e).name().equals("OCEAN_FLOOR_WG")) b = e;
            }
            n = l.getClass().getMethod("getUncachedNoiseBiome", int.class, int.class, int.class);
            k = Class.forName("net.minecraft.core.Holder", false, l.getClass().getClassLoader()).getMethod("getRegisteredName");
            m.setAccessible(true);
            m.invoke(g, 0, 0, a, l, s);
        } catch (ReflectiveOperationException | RuntimeException e) {
            bad = String.valueOf(e.getCause() == null ? e : e.getCause());
            m = null;
            n = null;
        }
        generator = g;
        state = s;
        level = l;
        surface = a;
        floor = b;
        height = m;
        biome = n;
        key = k;
        broken = bad;
    }

    private int ask(int x, int z, Object type) {
        if (height == null) return Composer.NONE;
        try {
            return (int) height.invoke(generator, x, z, type, level, state) - 1;
        } catch (ReflectiveOperationException e) {
            return Composer.NONE;
        }
    }

    /** 最上面那格的高度，水也算。 */
    int surface(int x, int z) { return ask(x, z, surface); }

    /** 還沒生成的地方是什麼生態域，像 cherry_grove。問不到就是空的。 */
    String biome(int x, int y, int z) {
        if (biome == null) return "";
        try {
            return String.valueOf(key.invoke(biome.invoke(level, x >> 2, y >> 2, z >> 2))).replace("minecraft:", "");
        } catch (ReflectiveOperationException e) {
            return "";
        }
    }

    /** 照主題要的地面：地上的不要水，水上的只要水。 */
    Composer.Land land(Theme.Place p) {
        if (p != Theme.Place.GROUND && p != Theme.Place.WATER) return this::surface;
        return (x, z) -> {
            int top = surface(x, z);
            if (top == Composer.NONE) return top;
            boolean water = ask(x, z, floor) < top;
            return water == (p == Theme.Place.WATER) ? top : Composer.NONE;
        };
    }
}
