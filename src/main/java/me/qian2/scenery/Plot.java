package me.qian2.scenery;

import org.bukkit.block.data.BlockData;

import java.lang.ref.SoftReference;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** 已經決定要長在哪的一組東西。橫跨好幾個區塊，所以先切好，哪個區塊生成就放哪一片。 */
final class Plot {
    /** 一個區塊裡的那一片。at 是 x | z << 4 | (y + 1024) << 8；feet 是最底下那層，打地基用。 */
    static final class Slice {
        int[] at = new int[256], feet = new int[0];
        BlockData[] what = new BlockData[256];
        int n;
        /** 只有切的時候用：哪一格已經有東西了。 */
        private Map<Integer, Integer> taken = new HashMap<>();

        /** 同一格放兩次就用後面的，但是葉子和草不蓋掉實心的。 */
        void add(int p, BlockData b, boolean foot) {
            Integer had = taken.get(p);
            if (had != null) {
                if (!Rules.soft(b.getMaterial()) || Rules.soft(what[had].getMaterial())) what[had] = b;
                return;
            }
            taken.put(p, n);
            if (n == at.length) {
                at = Arrays.copyOf(at, n * 2);
                what = Arrays.copyOf(what, n * 2);
            }
            at[n] = p;
            what[n++] = b;
            if (foot) {
                feet = Arrays.copyOf(feet, feet.length + 1);
                feet[feet.length - 1] = n - 1;
            }
        }

        /** 最後鋪一層：上面空著的土，照百分比放草、花或雪。 */
        private void cover(List<Map.Entry<BlockData, Double>> with, Random r) {
            for (int i = 0, all = n; i < all; i++) {
                if (!Rules.soil(what[i].getMaterial()) || taken.containsKey(at[i] + 256)) continue;
                double roll = r.nextDouble() * 100;
                for (Map.Entry<BlockData, Double> c : with) {
                    if ((roll -= c.getValue()) >= 0) continue;
                    if (c.getKey().getMaterial() == org.bukkit.Material.SNOW && what[i] instanceof org.bukkit.block.data.Snowable s) {
                        s = (org.bukkit.block.data.Snowable) s.clone();
                        s.setSnowy(true);
                        what[i] = s;
                    }
                    add(at[i] + 256, c.getKey(), false);
                    break;
                }
            }
        }
    }

    final Theme theme;
    final Theme.Group group;
    final List<Composer.Part> parts;
    final long seed;
    final String biome;
    final int x0, y0, z0, x1, y1, z1;
    private SoftReference<Map<Long, Slice>> cut = new SoftReference<>(null);

    Plot(Theme.Group g, List<Composer.Part> parts, long seed, String biome) {
        theme = g.theme;
        group = g;
        this.parts = parts;
        this.seed = seed;
        this.biome = biome;
        int[] b = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        for (Composer.Part p : parts) {
            b[0] = Math.min(b[0], p.x());
            b[1] = Math.min(b[1], p.y());
            b[2] = Math.min(b[2], p.z());
            b[3] = Math.max(b[3], p.x() + p.shape().width(p.turn()) - 1);
            b[4] = Math.max(b[4], p.y() + p.shape().sy - 1);
            b[5] = Math.max(b[5], p.z() + p.shape().depth(p.turn()) - 1);
        }
        x0 = b[0]; y0 = b[1]; z0 = b[2]; x1 = b[3]; y1 = b[4]; z1 = b[5];
    }

    static long key(int cx, int cz) { return (long) cx << 32 | cz & 0xffffffffL; }

    boolean near(Plot o, int room) { return x0 - room <= o.x1 && o.x0 - room <= x1 && z0 - room <= o.z1 && o.z0 - room <= z1 && y0 - room <= o.y1 && o.y0 - room <= y1; }

    /** 切好的片。記憶體不夠時會被清掉，下次用同樣的亂數重切，結果一樣。 */
    synchronized Map<Long, Slice> slices(Ores ores) {
        Map<Long, Slice> m = cut.get();
        if (m != null) return m;
        m = new HashMap<>();
        Random r = new Random(seed);
        for (Composer.Part p : parts) {
            Shape s = p.shape();
            BlockData[] b = s.blocks(p.turn());
            Map<Integer, BlockData> other = group.ores.equals("keep") ? Map.of() : ores.fill(s, biome, r, group.ores.equals("normal"));
            for (int i = 0; i < s.at.length; i++) {
                int t = s.turn(s.at[i], p.turn()), x = p.x() + Shape.x(t), y = p.y() + Shape.y(t), z = p.z() + Shape.z(t);
                BlockData d = other.get(i);
                m.computeIfAbsent(key(x >> 4, z >> 4), k -> new Slice()).add(x & 15 | (z & 15) << 4 | y + 1024 << 8, d == null ? b[s.what[i]] : d, group.foundation && Shape.y(t) == 0);
            }
        }
        m.forEach((k, s) -> {
            if (!group.cover.isEmpty()) s.cover(group.cover, new Random(seed ^ k));
            s.taken = null;
        });
        cut = new SoftReference<>(m);
        return m;
    }

    // ==================== 存檔 ====================

    /** 一行一組。設定之後改了，已經長了一半的還是照這裡長完。 */
    String line() {
        StringBuilder s = new StringBuilder(theme.id).append('|').append(group.id).append('|').append(biome).append('|').append(seed);
        for (Composer.Part p : parts) s.append('|').append(p.shape().name).append('*').append(p.turn()).append('*').append(p.x()).append('*').append(p.y()).append('*').append(p.z());
        return s.toString();
    }

    /** 主題或積木已經不在了就回傳 null。 */
    static Plot read(String line, Map<String, Theme> themes) {
        try {
            String[] a = line.split("\\|");
            Theme t = themes.get(a[0]);
            Theme.Group g = t == null ? null : t.group(a[1]);
            if (t == null || a.length < 5) return null;
            if (g == null) g = t.gone(a[1]);
            List<Composer.Part> l = new java.util.ArrayList<>();
            for (int i = 4; i < a.length; i++) {
                String[] p = a[i].split("\\*");
                Shape s = t.shape(p[0]);
                if (s != null) l.add(new Composer.Part(s, Integer.parseInt(p[1]) & 3, Integer.parseInt(p[2]), Integer.parseInt(p[3]), Integer.parseInt(p[4])));
            }
            return l.isEmpty() ? null : new Plot(g, l, Long.parseLong(a[3]), a[2]);
        } catch (RuntimeException e) {
            return null;
        }
    }
}
