package me.qian2.scenery;

import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * 原版比例的礦物。照 ores.yml 每一層的百分比，把地表到基岩壓縮進一塊積木裡：越往底部，礦越深層。
 * 每次生成都重抽，所以同一塊積木挖起來不會一樣。
 */
final class Ores {
    private record Ore(String id, BlockData block, int vein, boolean buried, double[] height, double[] percent, List<String> biomes, double extra) {
        double at(double y, String biome) {
            double v = 0;
            if (height.length > 0) {
                int i = 0;
                while (i < height.length && height[i] < y) i++;
                if (i == 0) v = percent[0];
                else if (i == height.length) v = percent[i - 1];
                else v = percent[i - 1] + (percent[i] - percent[i - 1]) * (y - height[i - 1]) / (height[i] - height[i - 1]);
            }
            for (String b : biomes) if (Rules.match(b, biome)) return (v + extra) / 100;
            return v / 100;
        }
    }

    private static final int[][] NEAR = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
    private static final BlockData STONE = Material.STONE.createBlockData();

    private final List<Ore> ores = new ArrayList<>();
    private final double top, step;

    Ores(ConfigurationSection y) {
        double hi = y.getDouble("top", 72), lo = y.getDouble("bottom", -64), deep = Math.max(1, y.getDouble("squeeze", 22));
        top = hi;
        step = (hi - lo) / deep;
        ConfigurationSection all = y.getConfigurationSection("ores");
        if (all == null) return;
        for (String k : all.getKeys(false)) {
            ConfigurationSection o = all.getConfigurationSection(k);
            BlockData b = o == null ? null : Shape.make(o.getString("block", k + "_ore"));
            if (b == null || !o.getBoolean("enabled", true)) continue;
            java.util.TreeMap<Double, Double> t = new java.util.TreeMap<>();
            for (String s : o.getStringList("percent")) {
                String[] p = s.trim().split("\\s+");
                try {
                    t.put(Double.parseDouble(p[0]), Double.parseDouble(p[1]));
                } catch (RuntimeException e) {
                    // 寫壞的那一行不算
                }
            }
            ores.add(new Ore(k, b, Math.max(1, o.getInt("vein", 5)), o.getBoolean("buried"), t.keySet().stream().mapToDouble(d -> d).toArray(), t.values().stream().mapToDouble(d -> d).toArray(),
                    o.getStringList("extra-biomes"), o.getDouble("extra-percent")));
        }
    }

    static boolean host(Material m) { return m == Material.STONE || m == Material.DIORITE || m == Material.ANDESITE || m == Material.GRANITE || m == Material.DEEPSLATE || m == Material.TUFF; }

    /** 換掉哪幾格：積木裡第幾格變成什麼。原本就有的礦先變回石頭。 */
    Map<Integer, BlockData> fill(Shape s, String biome, Random r, boolean normal) {
        Map<Integer, BlockData> out = new HashMap<>();
        boolean[] host = new boolean[s.blocks.length], old = new boolean[s.blocks.length];
        for (int i = 0; i < host.length; i++) {
            Material m = s.blocks[i].getMaterial();
            old[i] = m.name().endsWith("_ORE") && !m.name().startsWith("NETHER");
            host[i] = old[i] || host(m);
        }
        int n = 0;
        int[] hosts = new int[s.at.length];
        for (int i = 0; i < s.at.length; i++) {
            if (old[s.what[i]]) out.put(i, STONE);
            if (host[s.what[i]]) hosts[n++] = i;
        }
        if (!normal || n == 0) return out;
        Map<Integer, Integer> where = new HashMap<>(s.at.length * 2);
        for (int i = 0; i < s.at.length; i++) where.put(s.at[i], i);
        int floor = s.floor();
        double[] sum = new double[n];
        boolean[] used = new boolean[s.at.length];
        for (Ore o : ores) {
            double all = 0;
            for (int i = 0; i < n; i++) sum[i] = all += o.at(top - (floor - Shape.y(s.at[hosts[i]])) * step, biome);
            int veins = (int) (all / o.vein + r.nextDouble());
            for (int v = 0; v < veins; v++) {
                int a = java.util.Arrays.binarySearch(sum, r.nextDouble() * all);
                int first = hosts[Math.min(n - 1, a < 0 ? -a - 1 : a)], size = Math.max(1, (int) Math.round(o.vein * (0.6 + 0.8 * r.nextDouble())));
                List<Integer> blob = new ArrayList<>(List.of(first));
                for (int tries = 0; blob.size() < size && tries < size * 6; tries++) {
                    int p = s.at[blob.get(r.nextInt(blob.size()))];
                    Integer q = next(where, p, NEAR[r.nextInt(6)]);
                    if (q != null && host[s.what[q]] && !blob.contains(q)) blob.add(q);
                }
                for (int i : blob) {
                    if (used[i] || o.buried && open(where, s.at[i])) continue;
                    used[i] = true;
                    out.put(i, o.block);
                }
            }
        }
        return out;
    }

    private static Integer next(Map<Integer, Integer> where, int p, int[] d) {
        int x = Shape.x(p) + d[0], y = Shape.y(p) + d[1], z = Shape.z(p) + d[2];
        return x < 0 || y < 0 || z < 0 || x > 511 || z > 511 ? null : where.get(Shape.pack(x, y, z));
    }

    private static boolean open(Map<Integer, Integer> where, int p) {
        for (int[] d : NEAR) if (next(where, p, d) == null) return true;
        return false;
    }
}
