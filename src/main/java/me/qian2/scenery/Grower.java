package me.qian2.scenery;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.RegionAccessor;
import org.bukkit.World;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.BlockData;
import org.bukkit.generator.BlockPopulator;
import org.bukkit.generator.LimitedRegion;
import org.bukkit.generator.WorldInfo;
import org.bukkit.loot.LootTable;
import org.bukkit.loot.Lootable;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * 一個世界的生成。伺服器做新區塊時，在背景執行緒問一次「這裡有沒有東西」，有就放自己那一片。
 * 只有新區塊會用到，平常完全不做事。
 */
final class Grower extends BlockPopulator {
    /** 這麼寬以內的，在一個區塊裡就能放完（左右各多 16 格）。 */
    static final int SMALL = 32;

    /** 設定重讀時整份換掉，正在生成的執行緒拿著舊的把手上的做完。 */
    record Setup(List<Theme> themes, Map<String, Theme> byId, Ores ores) {}

    private final SceneryPlugin plugin;
    final World world;
    final Noise noise;
    private final Old old;
    private final File log;
    private volatile Setup setup;
    private final Map<Long, List<Plot>> plots = new HashMap<>();
    private final Set<String> tried = new HashSet<>();
    private boolean complained;

    Grower(SceneryPlugin plugin, World world, Setup setup) {
        this.plugin = plugin;
        this.world = world;
        noise = new Noise(world);
        old = new Old(world);
        log = new File(plugin.getDataFolder(), "grown/" + world.getUID() + ".txt");
        if (noise.broken != null) plugin.getLogger().warning(world.getName() + "：問不到地形高度，大的東西先不長｜cannot ask for terrain height, large things will not grow: " + noise.broken);
        use(setup);
    }

    /** 換設定。長到一半的從存檔接著長。 */
    synchronized void use(Setup s) {
        plots.clear();
        tried.clear();
        setup = s;
        if (!log.exists()) return;
        try {
            for (String l : Files.readAllLines(log.toPath(), StandardCharsets.UTF_8)) {
                Plot p = Plot.read(l, s.byId);
                if (p != null) keep(p);
            }
        } catch (IOException e) {
            plugin.getLogger().warning(log + ": " + e.getMessage());
        }
    }

    private void keep(Plot p) {
        for (int x = p.x0 >> 4; x <= p.x1 >> 4; x++) for (int z = p.z0 >> 4; z <= p.z1 >> 4; z++) plots.computeIfAbsent(Plot.key(x, z), k -> new ArrayList<>(1)).add(p);
    }

    synchronized Set<Plot> all() {
        Set<Plot> s = new HashSet<>();
        plots.values().forEach(s::addAll);
        return s;
    }

    synchronized List<Plot> at(int cx, int cz) { return List.copyOf(plots.getOrDefault(Plot.key(cx, cz), List.of())); }

    // ==================== 決定 ====================

    /** 這一格有沒有、中心在哪。同一個世界每次問都一樣。 */
    record Cell(int x, int z, Random random) {}

    Cell cell(Theme t, int cx, int cz) {
        long s = world.getSeed() * 31 + t.id.hashCode();
        s = s * 341873128712L + cx * 132897987541L + cz * 42317861L;
        Random r = new Random(s ^ s >>> 29);
        r.nextInt();
        boolean yes = r.nextInt(100) < t.chance;
        int room = Math.max(1, t.distance - t.apart), x = cx * t.distance + r.nextInt(room), z = cz * t.distance + r.nextInt(room);
        return yes ? new Cell(x, z, r) : null;
    }

    private Theme.Group choose(Theme t, String biome, Random r) {
        int all = 0;
        for (Theme.Group g : t.groups) if (g.belongs(world) && g.lives(biome)) all += g.weight;
        if (all == 0) return null;
        int n = r.nextInt(all);
        for (Theme.Group g : t.groups) if (g.belongs(world) && g.lives(biome) && (n -= g.weight) < 0) return g;
        return null;
    }

    /** 大的東西：這一格會長什麼。碰到舊區塊、別組、世界上限都不長。 */
    Plot plan(Theme t, int cx, int cz) {
        Cell c = cell(t, cx, cz);
        if (c == null) return null;
        int ground = noise.surface(c.x, c.z);
        if (ground == Composer.NONE) return null;
        String biome = noise.biome(c.x, ground + 1, c.z);
        Theme.Group g = choose(t, biome, c.random);
        if (g == null || g.small) return null;
        List<Composer.Part> l = Composer.make(g, c.x, c.z, noise.land(g.place), c.random, false);
        if (l == null) return null;
        Plot p = new Plot(g, l, c.random.nextLong(), biome);
        if (p.y1 >= world.getMaxHeight() - 2 || p.y0 <= world.getMinHeight()) return null;
        synchronized (this) {
            for (int x = p.x0 >> 4; x <= p.x1 >> 4; x++) for (int z = p.z0 >> 4; z <= p.z1 >> 4; z++) {
                if (old.has(x, z)) return null;
                for (Plot o : plots.getOrDefault(Plot.key(x, z), List.of())) if (o.near(p, 4)) return null;
            }
        }
        return p;
    }

    private synchronized List<Plot> here(Setup s, int cx, int cz) {
        for (Theme t : s.themes) {
            if (t.small) continue;
            int r = t.radius + 1;
            for (int x = Math.floorDiv(cx * 16 - r, t.distance); x <= Math.floorDiv(cx * 16 + 15 + r, t.distance); x++)
                for (int z = Math.floorDiv(cz * 16 - r, t.distance); z <= Math.floorDiv(cz * 16 + 15 + r, t.distance); z++) {
                    if (!tried.add(t.id + "|" + x + "|" + z)) continue;
                    Plot p = plan(t, x, z);
                    if (p == null) continue;
                    // 先寫下來再長。當機之後才接得起來，不會只剩一半
                    try {
                        Files.createDirectories(log.getParentFile().toPath());
                        Files.writeString(log.toPath(), p.line() + "\n", StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
                    } catch (IOException e) {
                        complain(e);
                        continue;
                    }
                    keep(p);
                }
        }
        return at(cx, cz);
    }

    // ==================== 放方塊 ====================

    @Override
    public void populate(WorldInfo info, Random unused, int cx, int cz, LimitedRegion region) {
        Setup s = setup;
        try {
            for (Plot p : here(s, cx, cz)) {
                Plot.Slice l = p.slices(s.ores).get(Plot.key(cx, cz));
                if (l != null) put(region, l, cx, cz, p.group, new Random(p.seed ^ Plot.key(cx, cz)));
            }
            for (Theme t : s.themes) small(s, t, cx, cz, region);
        } catch (RuntimeException e) {
            // 一個主題出錯不能讓區塊生成失敗
            complain(e);
        } finally {
            old.mark(cx, cz);
        }
    }

    private void complain(Exception e) {
        if (complained) return;
        complained = true;
        plugin.getLogger().log(java.util.logging.Level.WARNING, "長東西時出錯，那一個先跳過｜something could not grow and was skipped", e);
    }

    private static void put(LimitedRegion w, Plot.Slice l, int cx, int cz, Theme.Group g, Random r) {
        LootTable loot = loot(g);
        for (int i = 0; i < l.n; i++) {
            int p = l.at[i], x = cx * 16 + (p & 15), z = cz * 16 + (p >> 4 & 15), y = (p >> 8) - 1024;
            set(w, x, y, z, l.what[i], g, loot, r);
        }
        for (int f : l.feet) foot(w, cx * 16 + (l.at[f] & 15), (l.at[f] >> 8) - 1025, cz * 16 + (l.at[f] >> 4 & 15), l.what[f]);
    }

    static LootTable loot(Theme.Group g) { return g.loot == null ? null : Bukkit.getLootTable(NamespacedKey.fromString(g.loot)); }

    private static void set(RegionAccessor w, int x, int y, int z, BlockData b, Theme.Group g, LootTable loot, Random r) {
        // 葉子不蓋掉山壁和別的樹幹
        if (Rules.leaves(b.getMaterial()) && !Rules.soft(w.getBlockData(x, y, z).getMaterial())) return;
        w.setBlockData(x, y, z, b);
        if (loot != null && chest(b.getMaterial())) {
            BlockState s = w.getBlockState(x, y, z);
            if (s instanceof Lootable c) {
                c.setLootTable(loot);
                c.setSeed(r.nextLong());
                s.update(true, false);
            }
        }
    }

    static boolean chest(Material m) { return m == Material.CHEST || m == Material.TRAPPED_CHEST || m == Material.BARREL; }

    /** 地基：往下補到碰到地面，最多 16 格。會掉的方塊不拿來補。 */
    private static void foot(RegionAccessor w, int x, int y, int z, BlockData b) {
        if (!b.getMaterial().isOccluding() || b.getMaterial().hasGravity()) return;
        for (int i = 0; i < 16 && y > w0(w); i++, y--) {
            Material m = w.getBlockData(x, y, z).getMaterial();
            if (!Rules.soft(m) && m != Material.WATER) return;
            w.setBlockData(x, y, z, b);
        }
    }

    private static int w0(RegionAccessor w) { return w instanceof World x ? x.getMinHeight() : -64; }

    // ==================== 小東西 ====================

    record Guess(Theme.Group group, int x, int y, int z) {}

    /** 小東西只能猜：還沒生成、生態域也對的地方。到了那裡，地面不合的話還是可能沒有。 */
    Guess guess(Theme t, Theme.Group only, int cx, int cz) {
        Cell c = cell(t, cx, cz);
        if (c == null) return null;
        int y = noise.surface(c.x, c.z);
        if (y == Composer.NONE || old.has(c.x >> 4, c.z >> 4)) return null;
        Theme.Group g = choose(t, noise.biome(c.x, y + 1, c.z), c.random);
        if (g == null || !g.small || only != null && g != only) return null;
        // 地底的報大概的深度
        return new Guess(g, c.x, g.place == Theme.Place.UNDERGROUND ? y - (g.height.from() + g.height.to()) / 2 - 8 : y, c.z);
    }

    /** 一棵樹、一塊石頭這種：中心在這個區塊的才放，看的是真的地面。 */
    private void small(Setup s, Theme t, int cx, int cz, LimitedRegion w) {
        boolean any = false;
        for (Theme.Group g : t.groups) any |= g.small;
        if (!any) return;
        for (int a = Math.floorDiv(cx * 16, t.distance); a <= Math.floorDiv(cx * 16 + 15, t.distance); a++)
            for (int b = Math.floorDiv(cz * 16, t.distance); b <= Math.floorDiv(cz * 16 + 15, t.distance); b++) {
                Cell c = cell(t, a, b);
                if (c == null || c.x >> 4 != cx || c.z >> 4 != cz) continue;
                int top = w.getHighestBlockYAt(c.x, c.z);
                String biome = w.getBiome(c.x, top, c.z).getKey().getKey();
                Theme.Group g = choose(t, biome, c.random);
                if (g == null || !g.small) continue;
                List<Composer.Part> l = Composer.make(g, c.x, c.z, land(w, g, world.getMinHeight()), c.random, false);
                if (l == null || !free(w, g, l.get(0))) continue;
                Plot p = new Plot(g, l, c.random.nextLong(), biome);
                if (p.y1 >= world.getMaxHeight() - 2 || p.y0 <= world.getMinHeight()) continue;
                p.slices(s.ores).forEach((k, v) -> put(w, v, (int) (k >> 32), (int) (long) k, g, new Random(p.seed ^ k)));
            }
    }

    /** 真的地面：略過草、葉子和樹幹。 */
    static Composer.Land land(RegionAccessor w, Theme.Group g, int bottom) {
        return (x, z) -> {
            if (w instanceof LimitedRegion r && !r.isInRegion(x, 64, z)) return Composer.NONE;
            int y = w.getHighestBlockYAt(x, z);
            Material m = Material.AIR;
            for (int i = 0; i < 64 && y > bottom; i++, y--) {
                m = w.getBlockData(x, y, z).getMaterial();
                if (!Rules.soft(m) && !Rules.trunk(m)) break;
            }
            if (y <= bottom) return Composer.NONE;
            if (g.place == Theme.Place.AIR || g.place == Theme.Place.UNDERGROUND) return y;
            boolean water = m == Material.WATER;
            if (water != (g.place == Theme.Place.WATER) || m == Material.LAVA) return Composer.NONE;
            if (!water && !g.on.isEmpty()) {
                String n = m.getKey().getKey();
                if (g.on.stream().noneMatch(o -> Rules.match(o, n))) return Composer.NONE;
            }
            return y;
        };
    }

    /** 站在地上的，不要插進別的樹或房子裡。 */
    private static boolean free(LimitedRegion w, Theme.Group g, Composer.Part p) {
        if (g.place != Theme.Place.GROUND) return true;
        int hit = 0, seen = 0, from = Math.max(1, g.sink + 1);
        for (int i = 0; i < p.shape().at.length; i += 3) {
            int t = p.shape().turn(p.shape().at[i], p.turn());
            if (Shape.y(t) < from) continue;
            int x = p.x() + Shape.x(t), y = p.y() + Shape.y(t), z = p.z() + Shape.z(t);
            seen++;
            if (w.isInRegion(x, y, z) && !Rules.soft(w.getBlockData(x, y, z).getMaterial())) hit++;
        }
        return hit * 25 <= seen;
    }
}
