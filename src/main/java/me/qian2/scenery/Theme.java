package me.qian2.scenery;

import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.configuration.MemoryConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.stream.Stream;

/** 一個主題：themes 裡的一個資料夾，帶一份 theme.yml 和一堆積木。讀好之後不會再變。 */
final class Theme {
    enum Place { AIR, GROUND, WATER, UNDERGROUND }

    /** 一種積木怎麼放：從 shapes 裡抽 count 塊，跟已經放好的隔 gap 格，高低差 rise。top 是種在已經放好的上面，往下埋 sink 格，地面最多差 slope 格；有寫 every 就照面積算數量。 */
    record Module(List<Shape> shapes, int[] weights, Rules.Range count, Rules.Range gap, Rules.Range rise, boolean top, int sink, int slope, int every) {
        Shape pick(Random r) {
            int all = 0;
            for (int w : weights) all += w;
            int n = r.nextInt(Math.max(1, all));
            for (int i = 0; i < weights.length; i++) if ((n -= weights[i]) < 0) return shapes.get(i);
            return shapes.get(shapes.size() - 1);
        }
    }

    /** 一組：同一個主題裡，不同地方長不同的樣子。 */
    static final class Group {
        Theme theme;
        String id, name, loot, ores, icon;
        Place place;
        Rules.Range height;
        List<String> biomes, on, worlds;
        int weight, sink, slope;
        /** 最後鋪在表面的：什麼方塊、佔幾成。 */
        final List<Map.Entry<BlockData, Double>> cover = new ArrayList<>();
        boolean turn, foundation;
        List<Module> mix = new ArrayList<>();
        /** 小到可以在一個區塊裡長完，像一棵樹。這種直接看真的地面。 */
        boolean small;
        int radius;

        boolean lives(String biome) {
            if (biomes.isEmpty()) return true;
            boolean in = false, any = false;
            for (String b : biomes) {
                if (b.startsWith("!")) {
                    if (Rules.match(b.substring(1), biome)) return false;
                } else {
                    any = true;
                    in |= Rules.match(b, biome);
                }
            }
            return in || !any;
        }

        boolean belongs(World w) {
            for (String s : worlds) if (s.equalsIgnoreCase(w.getName()) || s.equalsIgnoreCase(w.getEnvironment().name())) return true;
            return worlds.isEmpty();
        }
    }

    final String id;
    String name;
    int distance, apart, chance;
    private String ores;
    final List<Group> groups = new ArrayList<>();
    final Map<String, Shape> shapes = new TreeMap<>();
    /** 換過方塊的積木，名字後面會加 # 和組名。 */
    final Map<String, Shape> all = new HashMap<>();
    int radius;
    boolean small;

    private Theme(String id) { this.id = id; }

    // ==================== 讀設定 ====================

    /** 讀一個資料夾。關掉的、空的回傳 null。寫錯的地方用 say 講出來，其他照常。 */
    static Theme read(File folder, Map<String, me.qian2.shared.Packs.Entry> places, Consumer<String> say) throws IOException {
        File file = new File(folder, "theme.yml");
        YamlConfiguration y = new YamlConfiguration();
        try {
            y.load(file);
        } catch (org.bukkit.configuration.InvalidConfigurationException e) {
            throw new IOException("theme.yml: " + e.getMessage());
        }
        if (!y.getBoolean("enabled", true)) return null;
        Theme t = new Theme(folder.getName());
        t.name = y.getString("name", t.id);
        t.distance = Math.max(8, y.getInt("distance", 256));
        t.apart = Math.max(0, Math.min(t.distance - 1, y.getInt("apart", t.distance / 2)));
        t.chance = y.getInt("chance", 100);
        t.ores = y.getString("ores", "keep").toLowerCase(Locale.ROOT);
        t.load(folder, y, say);
        if (t.shapes.isEmpty()) return null;
        // theme.yml 裡的 groups 和 places 資料夾都可以寫，同名的用 theme.yml 的
        Map<String, ConfigurationSection> kinds = new LinkedHashMap<>();
        places.forEach((k, e) -> kinds.put(k, e.s()));
        ConfigurationSection groups = y.getConfigurationSection("groups");
        if (groups != null) for (String k : groups.getKeys(false)) {
            ConfigurationSection g = groups.getConfigurationSection(k);
            if (g == null) say.accept("groups." + k + "：格式不對，跳過｜not valid, skipped");
            else if (g.getBoolean("enabled", true)) kinds.put(k, g);
            else kinds.remove(k);
        }
        if (kinds.isEmpty()) t.add("", "", new MemoryConfiguration(), y, say);
        else kinds.forEach((k, g) -> t.add(k, places.containsKey(k) && places.get(k).s() == g ? places.get(k).file().replaceFirst("^themes/[^/]+/", "") + " " : "", g, y, say));
        if (t.groups.isEmpty()) return null;
        t.small = true;
        for (Group g : t.groups) {
            t.radius = Math.max(t.radius, g.radius);
            t.small &= g.small;
        }
        return t;
    }

    private void load(File folder, YamlConfiguration y, Consumer<String> say) throws IOException {
        boolean air = y.getBoolean("dig", false);
        List<Path> files;
        try (Stream<Path> s = Files.walk(folder.toPath(), 6)) {
            files = s.filter(p -> Shape.readable(p.getFileName().toString()) && Files.isRegularFile(p)).sorted().toList();
        }
        for (Path p : files) {
            String n = folder.toPath().relativize(p).toString().replace('\\', '/');
            try {
                Shape s = Shape.load(p, n, air);
                if (!s.unknown.isEmpty()) say.accept(n + "：這個版本沒有這些方塊，留空｜unknown blocks left out: " + String.join(", ", s.unknown));
                shapes.put(n, s);
                all.put(n, s);
            } catch (IOException e) {
                say.accept(n + "：讀不了，跳過｜cannot read, skipped: " + e.getMessage());
            }
        }
        if (shapes.isEmpty()) say.accept("資料夾裡沒有投影檔或結構檔｜no .litematic, .nbt or .schem files here");
    }

    /** 組裡沒寫的就看整個主題寫的。 */
    private void add(String id, String file, ConfigurationSection g, ConfigurationSection y, Consumer<String> say) {
        Group o = new Group();
        o.theme = this;
        o.id = id;
        String where = file + (id.isEmpty() ? "" : id + ".");
        java.util.function.Function<String, Object> at = k -> g.contains(k) ? g.get(k) : y.get(k);
        o.name = g.getString("name", id.isEmpty() ? name : id);
        o.icon = String.valueOf(at.apply("icon"));
        try {
            o.place = Place.valueOf(str(at.apply("place"), "ground").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            say.accept(where + "place：只能寫 air、ground、water、underground｜must be air, ground, water or underground");
            return;
        }
        Rules.Range usual = switch (o.place) {
            case AIR -> new Rules.Range(55, 80);
            case UNDERGROUND -> new Rules.Range(10, 40);
            default -> new Rules.Range(0, 0);
        };
        o.height = range(at.apply("height"), usual, where + "height", say);
        o.biomes = words(at.apply("biomes"));
        o.on = words(at.apply("stand-on"));
        o.worlds = words(at.apply("worlds"));
        if (at.apply("worlds") == null) o.worlds = List.of("normal");
        o.weight = Math.max(0, number(at.apply("weight"), 1));
        o.sink = number(at.apply("sink"), 0);
        o.slope = number(at.apply("slope"), 3);
        o.turn = yes(at.apply("turn"), true);
        o.foundation = yes(at.apply("foundation"), false);
        o.ores = str(at.apply("ores"), "keep").toLowerCase(Locale.ROOT);
        o.loot = at.apply("loot") == null ? null : str(at.apply("loot"), null);
        if (o.loot != null && NamespacedKey.fromString(o.loot) == null) {
            say.accept(where + "loot：看不懂 " + o.loot + "｜not a loot table");
            o.loot = null;
        }
        Map<String, BlockData> swap = swaps(at.apply("swap"), where, say);
        if (table(at.apply("cover")) instanceof Map<?, ?> c) c.forEach((k, v) -> {
            BlockData d = Shape.make(String.valueOf(k));
            try {
                if (d == null) say.accept(where + "cover：沒有這種方塊 " + k + "｜no such block");
                else o.cover.add(Map.entry(d, Double.parseDouble(v.toString())));
            } catch (NumberFormatException e) {
                say.accept(where + "cover：" + k + " 後面要寫數字｜needs a number");
            }
        });
        Object mix = g.contains("mix") ? g.get("mix") : g.contains("files") ? null : y.get("mix");
        if (mix instanceof List<?> l && !l.isEmpty()) {
            for (Object m : l) if (m instanceof Map<?, ?> one) module(o, one, swap, where + "mix", say);
        } else {
            Map<String, Object> one = new LinkedHashMap<>();
            Object f = at.apply("files");
            // 沒寫 files：有同名的子資料夾就用那個，不然就是全部
            if (f == null) f = !id.isEmpty() && shapes.keySet().stream().anyMatch(k -> k.startsWith(id + "/")) ? id + "/*" : "*";
            one.put("files", f);
            if (at.apply("weights") != null) one.put("weights", at.apply("weights"));
            module(o, one, swap, where + "files", say);
        }
        if (o.mix.isEmpty()) return;
        boolean one = o.mix.size() == 1 && o.mix.get(0).count.to() <= 1;
        int wide = 0;
        for (Module m : o.mix) for (Shape s : m.shapes) wide = Math.max(wide, Math.max(s.sx, s.sz));
        o.small = one && wide <= Grower.SMALL;
        o.radius = one ? wide / 2 + 1 : Composer.REACH;
        groups.add(o);
    }

    /** 「名字: 值」的對照表，寫在哪一層都讀得到。不是這種寫法就是 null。 */
    private static Map<?, ?> table(Object o) { return o instanceof ConfigurationSection s ? s.getValues(false) : o instanceof Map<?, ?> m ? m : null; }

    private static Map<String, BlockData> swaps(Object o, String where, Consumer<String> say) {
        Map<String, BlockData> out = new HashMap<>();
        if (table(o) instanceof Map<?, ?> m) m.forEach((k, v) -> {
            BlockData b = Shape.make(String.valueOf(v));
            if (b == null) say.accept(where + "swap：沒有這種方塊 " + v + "｜no such block");
            else out.put(String.valueOf(k).replace("minecraft:", ""), b);
        });
        return out;
    }

    private void module(Group o, Map<?, ?> m, Map<String, BlockData> all4, String where, Consumer<String> say) {
        Map<String, BlockData> swap = all4;
        if (m.get("swap") != null) {
            swap = new HashMap<>(all4);
            swap.putAll(swaps(m.get("swap"), where + ".", say));
        }
        String as = "#" + o.id + (m.get("swap") == null ? "" : "." + o.mix.size());
        List<Shape> l = new ArrayList<>();
        List<Integer> w = new ArrayList<>();
        Map<String, Object> weights = new HashMap<>();
        if (table(m.get("weights")) instanceof Map<?, ?> x) x.forEach((k, v) -> weights.put(String.valueOf(k), v));
        for (String rule : words(m.get("files"))) {
            boolean hit = false;
            for (Map.Entry<String, Shape> e : shapes.entrySet()) {
                String bare = e.getKey().substring(0, e.getKey().lastIndexOf('.')).toLowerCase(Locale.ROOT), r = rule.toLowerCase(Locale.ROOT);
                if (!Rules.match(r, bare) && !Rules.match(r, e.getKey().toLowerCase(Locale.ROOT)) && !bare.startsWith(r + "/")) continue;
                hit = true;
                Shape s = e.getValue();
                if (!swap.isEmpty()) {
                    s = s.swap(swap, e.getKey() + as);
                    all.put(s.name, s);
                }
                l.add(s);
                int n = 1;
                for (Map.Entry<String, Object> x : weights.entrySet()) if (Rules.match(x.getKey().toLowerCase(Locale.ROOT), bare)) n = number(x.getValue(), 1);
                w.add(Math.max(0, n));
            }
            if (!hit) say.accept(where + "：找不到 " + rule + "｜no file matches it");
        }
        if (l.isEmpty()) return;
        o.mix.add(new Module(l, w.stream().mapToInt(Integer::intValue).toArray(), range(m.get("count"), new Rules.Range(1, 1), where + ".count", say),
                range(m.get("gap"), new Rules.Range(4, 10), where + ".gap", say), range(m.get("rise"), new Rules.Range(0, 0), where + ".rise", say),
                "top".equalsIgnoreCase(str(m.get("where"), "")), number(m.get("sink"), 0), number(m.get("slope"), 1), number(m.get("every"), 0)));
    }

    /** 存檔裡寫的名字。換過方塊的，後面帶著是哪一組換的。 */
    Shape shape(String name) { return all.get(name); }

    Group group(String id) {
        for (Group g : groups) if (g.id.equals(id)) return g;
        return null;
    }

    /** 設定裡已經沒有這一組了，但是有長到一半的要接著長。 */
    Group gone(String id) {
        Group g = new Group();
        g.theme = this;
        g.id = id;
        g.name = id;
        g.place = Place.AIR;
        g.height = new Rules.Range(0, 0);
        g.ores = ores;
        return g;
    }

    private static Rules.Range range(Object o, Rules.Range or, String where, Consumer<String> say) {
        Rules.Range r = Rules.Range.of(o, or);
        if (r != null) return r;
        say.accept(where + "：看不懂 " + o + "，要寫成 3 或 3-8｜write it like 3 or 3-8");
        return or;
    }

    private static List<String> words(Object o) {
        if (o == null) return List.of();
        if (o instanceof List<?> l) return l.stream().map(String::valueOf).map(String::trim).filter(s -> !s.isEmpty()).toList();
        return Stream.of(o.toString().split("[,，\\s]+")).filter(s -> !s.isEmpty()).toList();
    }

    private static String str(Object o, String or) { return o == null ? or : o.toString().trim(); }

    private static int number(Object o, int or) {
        try {
            return o == null ? or : (int) Double.parseDouble(o.toString());
        } catch (NumberFormatException e) {
            return or;
        }
    }

    private static boolean yes(Object o, boolean or) { return o == null ? or : o.toString().equalsIgnoreCase("true"); }
}
