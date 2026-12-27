package me.qian2.scenery;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.structure.StructureRotation;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * 一塊積木：從投影檔（.litematic）、結構檔（.nbt）或 WorldEdit 的 .schem 讀進來的方塊。
 * 讀好之後不會再變，生成地圖的背景執行緒可以一起用。
 */
final class Shape {
    /** 一塊最大多寬、多高。再大的要自己拆開。 */
    static final int WIDEST = 256, TALLEST = 384;
    /** 舊版的方塊名字。 */
    private static final Map<String, String> RENAMED = Map.of("grass", "short_grass", "chain", "iron_chain", "grass_path", "dirt_path", "sign", "oak_sign", "wall_sign", "oak_wall_sign");

    final String name;
    final int sx, sy, sz;
    /** x | z << 9 | y << 18 */
    final int[] at;
    final short[] what;
    final BlockData[] blocks;
    /** 不能用的方塊名字，載入時講一次。 */
    final List<String> unknown;
    private final BlockData[][] turned = new BlockData[4][];
    private int[] floor;

    private Shape(String name, int sx, int sy, int sz, int[] at, short[] what, BlockData[] blocks, List<String> unknown) {
        this.name = name;
        this.sx = sx;
        this.sy = sy;
        this.sz = sz;
        this.at = at;
        this.what = what;
        this.blocks = blocks;
        this.unknown = unknown;
        turned[0] = blocks;
    }

    static int pack(int x, int y, int z) { return x | z << 9 | y << 18; }
    static int x(int p) { return p & 511; }
    static int z(int p) { return p >> 9 & 511; }
    static int y(int p) { return p >> 18; }

    int width(int turn) { return (turn & 1) == 0 ? sx : sz; }
    int depth(int turn) { return (turn & 1) == 0 ? sz : sx; }

    /** 順時針轉幾個 90 度之後的位置。 */
    int turn(int p, int turn) {
        int x = x(p), z = z(p);
        return switch (turn) {
            case 1 -> pack(sz - 1 - z, y(p), x);
            case 2 -> pack(sx - 1 - x, y(p), sz - 1 - z);
            case 3 -> pack(z, y(p), sx - 1 - x);
            default -> p;
        };
    }

    synchronized BlockData[] blocks(int turn) {
        if (turned[turn] == null) {
            StructureRotation r = turn == 1 ? StructureRotation.CLOCKWISE_90 : turn == 2 ? StructureRotation.CLOCKWISE_180 : StructureRotation.COUNTERCLOCKWISE_90;
            BlockData[] b = new BlockData[blocks.length];
            for (int i = 0; i < b.length; i++) {
                b[i] = blocks[i].clone();
                b[i].rotate(r);
            }
            turned[turn] = b;
        }
        return turned[turn];
    }

    private final Map<Integer, int[]> bases = new HashMap<>();

    /** 碰到地面的那幾格：沒有往下埋就是最底層，有往下埋就是整塊埋進去的範圍。 */
    synchronized int[] base(int sink) {
        return bases.computeIfAbsent(sink, k -> {
            java.util.Set<Integer> hard = new java.util.LinkedHashSet<>(), all = new java.util.LinkedHashSet<>();
            for (int i = 0; i < at.length; i++) {
                if (y(at[i]) >= Math.max(1, sink)) continue;
                all.add(at[i] & 0x3ffff);
                if (!Rules.soft(blocks[what[i]].getMaterial())) hard.add(at[i] & 0x3ffff);
            }
            return (hard.isEmpty() ? all : hard).stream().mapToInt(Integer::intValue).toArray();
        });
    }

    /** 換掉幾種方塊的同一塊積木。左邊是原本的名字，右邊是新的。as 是存檔時認它用的名字。 */
    Shape swap(Map<String, BlockData> to, String as) {
        if (to.isEmpty()) return this;
        BlockData[] b = blocks.clone();
        for (int i = 0; i < b.length; i++) {
            BlockData n = to.get(b[i].getMaterial().getKey().getKey());
            if (n == null) continue;
            // 方向、朝向這類兩邊都有的照留
            String was = b[i].getAsString(), props = was.indexOf('[') < 0 ? "" : was.substring(was.indexOf('['));
            BlockData kept = null;
            if (!props.isEmpty() && n.getAsString(true).indexOf('[') < 0) kept = make(n.getMaterial().getKey() + props);
            b[i] = kept == null ? n : kept;
        }
        return new Shape(as, sx, sy, sz, at, what, b, unknown);
    }

    /** 人站得上去的那一層：有土就看土的高度，沒有就用最高的地方。礦物的深度從這裡算。 */
    synchronized int floor() {
        if (floor == null) {
            boolean[] soil = new boolean[blocks.length];
            for (int i = 0; i < soil.length; i++) soil[i] = Rules.soil(blocks[i].getMaterial());
            Map<Integer, Integer> top = new HashMap<>();
            int high = 0;
            for (int i = 0; i < at.length; i++) {
                high = Math.max(high, y(at[i]));
                if (soil[what[i]]) top.merge(at[i] & 0x3ffff, y(at[i]), Math::max);
            }
            int[] all = top.values().stream().mapToInt(Integer::intValue).sorted().toArray();
            floor = new int[]{all.length == 0 ? high : all[all.length / 2]};
        }
        return floor[0];
    }

    // ==================== 讀檔 ====================

    static boolean readable(String file) {
        String f = file.toLowerCase(Locale.ROOT);
        return f.endsWith(".litematic") || f.endsWith(".nbt") || f.endsWith(".schem");
    }

    /** air 是要不要把檔案裡的空氣也當成方塊，用來挖空。 */
    static Shape load(java.nio.file.Path f, String name, boolean air) throws IOException {
        Map<String, Object> d = Nbt.read(f);
        // 有些工具會在最外面多包一層
        if (d.size() == 1 && d.values().iterator().next() instanceof Map) d = Nbt.map(d.values().iterator().next());
        Build b = new Build(name, air);
        if (d.containsKey("Regions")) litematic(b, d);
        else if (d.containsKey("BlockData") || d.containsKey("Blocks") && d.get("Blocks") instanceof Map) schem(b, d);
        else if (d.containsKey("blocks")) structure(b, d);
        else throw new IOException("not a .litematic, .nbt structure or .schem");
        return b.done();
    }

    private static String state(Object name, Object props) {
        StringBuilder s = new StringBuilder(String.valueOf(name));
        Map<String, Object> p = new TreeMap<>(Nbt.map(props));
        if (!p.isEmpty()) {
            s.append('[');
            p.forEach((k, v) -> s.append(s.charAt(s.length() - 1) == '[' ? "" : ",").append(k).append('=').append(v));
            s.append(']');
        }
        return s.toString();
    }

    /** 26.3 起寫成 id 和 properties，之前是 Name 和 Properties。也可能只有名字。 */
    private static String state(Object o) {
        if (o instanceof String s) return s;
        Map<String, Object> m = Nbt.map(o);
        return m.containsKey("id") ? state(m.get("id"), m.get("properties")) : m.containsKey("Name") ? state(m.get("Name"), m.get("Properties")) : m.containsKey("") ? String.valueOf(m.get("")) : "air";
    }

    private static void litematic(Build b, Map<String, Object> d) throws IOException {
        for (Object o : Nbt.map(d.get("Regions")).values()) {
            Map<String, Object> r = Nbt.map(o), size = Nbt.map(r.get("Size")), pos = Nbt.map(r.get("Position"));
            int x = Nbt.num(size.get("x")), y = Nbt.num(size.get("y")), z = Nbt.num(size.get("z"));
            // 大小可以是負的，表示往另一邊長
            int px = Nbt.num(pos.get("x")) + (x < 0 ? x + 1 : 0), py = Nbt.num(pos.get("y")) + (y < 0 ? y + 1 : 0), pz = Nbt.num(pos.get("z")) + (z < 0 ? z + 1 : 0);
            x = Math.abs(x);
            y = Math.abs(y);
            z = Math.abs(z);
            List<?> pal = Nbt.list(r.get("BlockStatePalette"));
            short[] id = new short[pal.size()];
            for (int i = 0; i < id.length; i++) id[i] = b.id(state(pal.get(i)));
            if (!(r.get("BlockStates") instanceof long[] data)) throw new IOException("no blocks");
            int bits = Math.max(2, 32 - Integer.numberOfLeadingZeros(Math.max(1, id.length - 1)));
            long mask = (1L << bits) - 1, all = (long) x * y * z;
            if (all > 40_000_000L || data.length * 64L < all * bits) throw new IOException("size does not match");
            for (int i = 0; i < all; i++) {
                long bit = (long) i * bits;
                int w = (int) (bit >> 6), off = (int) (bit & 63);
                long v = data[w] >>> off;
                if (off + bits > 64) v |= data[w + 1] << (64 - off);
                int p = (int) (v & mask);
                if (p < id.length && id[p] >= 0) b.add(px + i % x, py + i / (x * z), pz + i / x % z, id[p]);
            }
        }
    }

    private static void structure(Build b, Map<String, Object> d) {
        List<?> pal = d.containsKey("palettes") && !Nbt.list(d.get("palettes")).isEmpty() ? Nbt.list(Nbt.list(d.get("palettes")).get(0)) : Nbt.list(d.get("palette"));
        short[] id = new short[pal.size()];
        for (int i = 0; i < id.length; i++) id[i] = b.id(state(pal.get(i)));
        for (Object o : Nbt.list(d.get("blocks"))) {
            Map<String, Object> m = Nbt.map(o);
            int s = Nbt.num(m.get("state"));
            if (s < 0 || s >= id.length || id[s] < 0) continue;
            Object p = m.get("pos");
            if (p instanceof int[] a) b.add(a[0], a[1], a[2], id[s]);
            else {
                List<?> l = Nbt.list(p);
                b.add(Nbt.num(l.get(0)), Nbt.num(l.get(1)), Nbt.num(l.get(2)), id[s]);
            }
        }
    }

    private static void schem(Build b, Map<String, Object> d) throws IOException {
        Map<String, Object> in = d.get("Blocks") instanceof Map ? Nbt.map(d.get("Blocks")) : d;
        Object data = in.containsKey("Data") ? in.get("Data") : in.get("BlockData");
        int x = Nbt.num(d.get("Width")) & 0xffff, z = Nbt.num(d.get("Length")) & 0xffff;
        if (!(data instanceof byte[] raw) || x == 0 || z == 0) throw new IOException("no blocks");
        Map<Integer, Short> id = new HashMap<>();
        Nbt.map(in.get("Palette")).forEach((k, v) -> id.put(Nbt.num(v), b.id(k)));
        for (int i = 0, n = 0; i < raw.length; n++) {
            int v = 0, s = 0;
            byte c;
            do {
                c = raw[i++];
                v |= (c & 127) << s;
                s += 7;
            } while ((c & 128) != 0 && i < raw.length);
            short w = id.getOrDefault(v, (short) -1);
            if (w >= 0) b.add(n % x, n / (x * z), n / x % z, w);
        }
    }

    static BlockData make(String s) {
        try {
            return Bukkit.createBlockData(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** 邊讀邊收集，最後把四周空的切掉。 */
    private static final class Build {
        final String name;
        final boolean air;
        final List<BlockData> blocks = new ArrayList<>();
        final Map<String, Short> ids = new HashMap<>();
        final TreeSet<String> unknown = new TreeSet<>();
        int[] x = new int[1024], y = new int[1024], z = new int[1024];
        short[] w = new short[1024];
        int n;

        Build(String name, boolean air) {
            this.name = name;
            this.air = air;
        }

        /** 這種方塊的編號，不用放的是 -1。 */
        short id(String s) {
            Short had = ids.get(s);
            if (had != null) return had;
            short id = -1;
            String bare = s.replace("minecraft:", ""), kind = bare.indexOf('[') < 0 ? bare : bare.substring(0, bare.indexOf('['));
            if (kind.equals("structure_void") || kind.equals("jigsaw") || kind.equals("structure_block") || !air && kind.endsWith("air") && (kind.equals("air") || kind.equals("cave_air") || kind.equals("void_air"))) id = -1;
            else {
                BlockData b = make(s);
                if (b == null && RENAMED.containsKey(kind)) b = make(s.replaceFirst(kind, RENAMED.get(kind)));
                // 名字對、狀態不對的，用預設的樣子
                if (b == null) b = make(kind);
                if (b == null) unknown.add(kind);
                else {
                    id = (short) blocks.size();
                    blocks.add(b);
                }
            }
            ids.put(s, id);
            return id;
        }

        void add(int px, int py, int pz, short what) {
            if (n == w.length) {
                x = Arrays.copyOf(x, n * 2);
                y = Arrays.copyOf(y, n * 2);
                z = Arrays.copyOf(z, n * 2);
                w = Arrays.copyOf(w, n * 2);
            }
            x[n] = px;
            y[n] = py;
            z[n] = pz;
            w[n++] = what;
        }

        Shape done() throws IOException {
            int[] lo = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE}, hi = {Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
            for (int i = 0; i < n; i++) {
                // 空氣不算大小
                if (blocks.get(w[i]).getMaterial().isAir()) continue;
                lo[0] = Math.min(lo[0], x[i]); hi[0] = Math.max(hi[0], x[i]);
                lo[1] = Math.min(lo[1], y[i]); hi[1] = Math.max(hi[1], y[i]);
                lo[2] = Math.min(lo[2], z[i]); hi[2] = Math.max(hi[2], z[i]);
            }
            if (hi[0] < lo[0]) throw new IOException("no blocks");
            int sx = hi[0] - lo[0] + 1, sy = hi[1] - lo[1] + 1, sz = hi[2] - lo[2] + 1;
            if (sx > WIDEST || sz > WIDEST || sy > TALLEST) throw new IOException("too big: " + sx + "x" + sy + "x" + sz + ", at most " + WIDEST + "x" + TALLEST + "x" + WIDEST);
            int[] at = new int[n];
            short[] what = new short[n];
            int m = 0;
            for (int i = 0; i < n; i++) {
                int a = x[i] - lo[0], b = y[i] - lo[1], c = z[i] - lo[2];
                if (a < 0 || b < 0 || c < 0 || a >= sx || b >= sy || c >= sz) continue;
                at[m] = pack(a, b, c);
                what[m++] = w[i];
            }
            return new Shape(name, sx, sy, sz, Arrays.copyOf(at, m), Arrays.copyOf(what, m), blocks.toArray(BlockData[]::new), new ArrayList<>(unknown));
        }
    }
}
