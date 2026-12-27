package me.qian2.scenery;

import me.qian2.shared.AutoUpdate;
import me.qian2.shared.Chest;
import me.qian2.shared.Packs;
import me.qian2.shared.Text;
import me.qian2.shared.Updates;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.world.WorldInitEvent;
import org.bukkit.event.world.WorldUnloadEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** 世界造景：把投影檔和結構檔丟進資料夾，就會自己長在新生成的區塊裡。 */
public final class SceneryPlugin extends JavaPlugin implements Listener {
    private static final String PAGE = "https://github.com/laqian2/RandomScenery";
    private static final List<String> COMMANDS = List.of("menu", "go", "place", "undo", "list", "reload", "update");

    private final Map<UUID, Grower> growers = new ConcurrentHashMap<>();
    private volatile Grower.Setup setup = new Grower.Setup(List.of(), Map.of(), new Ores(new YamlConfiguration()));
    private Updates updates;
    private AutoUpdate auto;
    private Hand hand;
    private Packs packs;
    private boolean english;
    /** 內建的 .yml，themes/ 開頭。 */
    private List<String> shipped = List.of();
    /** 正在找地方的人，連打不會越找越多。 */
    private final java.util.Set<UUID> looking = ConcurrentHashMap.newKeySet();

    Grower.Setup setup() { return setup; }

    @Override
    public void onEnable() {
        updates = new Updates(this, this::ours, java.util.Set.of(), java.util.Set.of());
        packs = new Packs(this, updates);
        auto = new AutoUpdate(this, getFile(), this::getConfig, "scenery.admin", (to, k, a) -> Text.say(k, a));
        hand = new Hand(this);
        read();
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(new Chest.Guard(), this);
        for (World w : Bukkit.getWorlds()) attach(w);
        Bukkit.getScheduler().runTaskTimer(this, auto::check, 1200, 20L * 60 * 60 * 12);
        Bukkit.getScheduler().runTask(this, this::twice);
    }

    @Override
    public void onDisable() {
        Chest.closeAll();
        for (Grower g : growers.values()) g.world.getPopulators().remove(g);
        growers.clear();
    }

    /** 在第一個區塊生成之前就要接上，所以插件比世界早載入。 */
    @EventHandler
    public void on(WorldInitEvent e) { attach(e.getWorld()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void on(WorldUnloadEvent e) {
        Grower g = growers.remove(e.getWorld().getUID());
        if (g != null) e.getWorld().getPopulators().remove(g);
    }

    private void attach(World w) {
        if (growers.containsKey(w.getUID())) return;
        Grower g = new Grower(this, w, setup);
        growers.put(w.getUID(), g);
        w.getPopulators().add(g);
    }

    /** 之前給的資料包還在的話，兩邊都會長。 */
    private void twice() {
        if (!Bukkit.getWorlds().isEmpty() && new File(Bukkit.getWorlds().get(0).getWorldFolder(), "datapacks/sky_islands.zip").exists() && setup.byId().containsKey("sky_islands")) getLogger().warning(Text.say("twice"));
    }

    // ==================== 設定 ====================

    /** 註解只留使用者看得懂的那一種：#zh 開頭的是中文，#en 開頭的是英文。 */
    private String ours(String text) {
        String drop = english ? "zh" : "en", keep = english ? "en" : "zh";
        return text.replaceAll("(?m)^[ ]*#" + drop + " .*\\R?", "").replaceAll("(?m)^([ ]*)#" + keep + " ", "$1# ");
    }

    private void read() {
        // 其他檔案的註解要用哪種語言，得先看 config.yml
        english = String.valueOf(YamlConfiguration.loadConfiguration(new File(getDataFolder(), "config.yml")).getString("language")).toLowerCase(Locale.ROOT).startsWith("en");
        for (String f : List.of("config.yml", "ores.yml", "messages.yml", "themes/example.yml")) updates.sync(f);
        shipped();
        updates.report();
        reloadConfig();
        Text.load(getConfig().getString("language"), yml("messages.yml").getConfigurationSection("messages"));
        List<String> off = getConfig().getStringList("off");
        List<Theme> l = new ArrayList<>();
        File[] folders = new File(getDataFolder(), "themes").listFiles(File::isDirectory);
        if (folders != null) {
            java.util.Arrays.sort(folders);
            for (File f : folders) {
                if (f.getName().startsWith(".") || off.stream().anyMatch(o -> o.equalsIgnoreCase(f.getName()))) continue;
                try {
                    // 只丟了檔案、還沒有設定的，送一份可以直接改的
                    File own = new File(f, "theme.yml");
                    if (!own.exists()) {
                        String t = Files.readString(new File(getDataFolder(), "themes/example.yml").toPath());
                        Files.writeString(own.toPath(), t.replaceFirst("(?m)^name:.*$", java.util.regex.Matcher.quoteReplacement("name: \"" + f.getName().replaceAll("[\"\\\\]", "") + "\"")));
                    }
                    Theme t = Theme.read(f, packs.read("themes/" + f.getName() + "/places", shipped, null), m -> getLogger().warning("themes/" + f.getName() + "　" + m));
                    if (t != null) l.add(t);
                } catch (IOException | RuntimeException e) {
                    getLogger().warning("themes/" + f.getName() + "：讀不了，跳過｜cannot read, skipped: " + e.getMessage());
                }
            }
        }
        Map<String, Theme> by = new LinkedHashMap<>();
        for (Theme t : l) by.put(t.id, t);
        setup = new Grower.Setup(List.copyOf(l), by, new Ores(yml("ores.yml")));
        for (Grower g : growers.values()) g.use(setup);
    }

    private YamlConfiguration yml(String name) {
        YamlConfiguration y = new YamlConfiguration();
        try {
            y.load(new File(getDataFolder(), name));
        } catch (IOException | InvalidConfigurationException e) {
            getLogger().warning(name + "：讀不了，先用內建的｜cannot read, using the built-in one: " + e.getMessage());
            try (InputStream in = getResource(name)) {
                y.loadFromString(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            } catch (IOException | InvalidConfigurationException x) {
                getLogger().warning(name + ": " + x.getMessage());
            }
        }
        return y;
    }

    /** 內建主題的檔案。使用者換掉的不蓋，刪掉的不會長回來。 */
    private void shipped() {
        File note = new File(getDataFolder(), ".defaults/files.yml");
        YamlConfiguration had = YamlConfiguration.loadConfiguration(note);
        boolean changed = false;
        try (InputStream in = getResource("themes/files.txt")) {
            // 1.1.0 的英文範例，現在合成一份了
            Files.deleteIfExists(new File(getDataFolder(), "themes/example.en.yml").toPath());
            List<String> names = List.of(new String(in.readAllBytes(), StandardCharsets.UTF_8).trim().split("\\s+"));
            shipped = names.stream().filter(n -> n.endsWith(".yml")).map(n -> "themes/" + n).toList();
            // 1.1.0 以前每種地方都寫在 theme.yml，改過的搬到 places
            packs.move("themes/sky_islands/theme.yml", y -> y.getConfigurationSection("groups"), t -> Packs.cut(t, "groups"), shipped.stream().filter(n -> n.contains("/places/")).toList(),
                    "themes/sky_islands/places/custom.yml", (k, a, b) -> false);
            for (String f : names) {
                String name = "themes/" + f, key = f.replace('.', ':');
                File at = new File(getDataFolder(), name);
                if (name.endsWith(".yml")) {
                    if (at.exists() || !new File(getDataFolder(), ".defaults/" + name).exists()) updates.sync(name);
                    continue;
                }
                byte[] b;
                try (InputStream i = getResource(name)) {
                    b = i.readAllBytes();
                }
                String now = AutoUpdate.hash(b), was = had.getString(key);
                if (now.equals(was)) continue;
                if (was == null ? at.exists() : !at.exists() || !AutoUpdate.hash(Files.readAllBytes(at.toPath())).equals(was)) continue;
                at.getParentFile().mkdirs();
                Files.write(at.toPath(), b);
                had.set(key, now);
                changed = true;
            }
            if (changed) had.save(note);
        } catch (IOException e) {
            getLogger().warning("themes: " + e.getMessage());
        }
    }

    // ==================== 事件 ====================

    @EventHandler
    public void on(PlayerJoinEvent e) { auto.greet(e.getPlayer()); }

    // ==================== 指令 ====================

    @Override
    public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        String what = a.length == 0 ? "help" : a[0].toLowerCase(Locale.ROOT);
        if (!s.hasPermission("scenery.admin")) {
            Text.send(s, "no-permission");
            return true;
        }
        Player p = s instanceof Player x ? x : null;
        if (p == null && List.of("menu", "items", "go", "place").contains(what)) {
            Text.send(s, "players-only");
            return true;
        }
        switch (what) {
            case "menu", "items" -> {
                if (a.length > 1) new Menu(this).search(p, String.join(" ", java.util.Arrays.copyOfRange(a, 1, a.length)));
                else new Menu(this).open(p);
            }
            case "go", "place" -> {
                Object found = find(a);
                if (what.equals("go") && a.length < 2) go(p, null, null);
                else if (found == null) Text.send(s, a.length < 2 ? "which" : "no-such", String.join(" ", java.util.Arrays.copyOfRange(a, 1, a.length)));
                else if (what.equals("go")) go(p, found instanceof Theme t ? t : ((Theme.Group) found).theme, found instanceof Theme.Group g ? g : null);
                else place(p, found instanceof Theme t ? suited(t, p) : (Theme.Group) found);
            }
            case "undo" -> {
                int n = hand.undo();
                Text.send(s, n < 0 ? "undo-none" : "undone", n);
            }
            case "list" -> {
                Text.send(s, "list", setup.themes().size());
                for (Theme t : setup.themes()) {
                    long files = t.shapes.size();
                    s.sendMessage("§f" + Text.pick(t.name) + "§8 " + t.id + " §7" + Text.say("list-line", files, t.distance));
                    if (t.groups.size() > 1) s.sendMessage("§7- " + String.join(Text.comma(), t.groups.stream().map(g -> Text.pick(g.name) + "§8 " + g.id + "§7").toList()));
                }
            }
            case "reload" -> {
                Chest.closeAll();
                read();
                Text.send(s, "reloaded", setup.themes().size(), setup.themes().stream().mapToInt(t -> t.shapes.size()).sum());
            }
            case "update" -> auto.all(s, a);
            default -> {
                for (String k : COMMANDS) help(s, k);
                page(s);
            }
        }
        return true;
    }

    /** 沒指定的話，挑這裡的生態域會長的。 */
    private Theme.Group suited(Theme t, Player p) {
        String b = p.getLocation().getBlock().getBiome().getKey().getKey();
        List<Theme.Group> l = t.groups.stream().filter(g -> g.lives(b)).toList();
        if (l.isEmpty()) l = t.groups;
        return l.get(java.util.concurrent.ThreadLocalRandom.current().nextInt(l.size()));
    }

    /** 主題，或主題加上裡面的一種。只寫裡面的名字也認。英文代號和看到的名字都可以。 */
    private Object find(String[] a) {
        if (a.length < 2) return setup.themes().size() == 1 ? setup.themes().get(0) : null;
        for (Theme t : setup.themes()) {
            if (!named(t.id, t.name, a[1])) continue;
            if (a.length < 3) return t;
            for (Theme.Group g : t.groups) if (named(g.id, g.name, a[2])) return g;
            return null;
        }
        if (a.length == 2) for (Theme t : setup.themes()) for (Theme.Group g : t.groups) if (named(g.id, g.name, a[1])) return g;
        return null;
    }

    /** 給人看的名字，一定帶著主題，才不會把「天空群島的冰凍海洋」看成真的海。 */
    static String title(Theme t, Theme.Group g) {
        String n = Text.pick(t.name);
        return g == null || t.groups.size() < 2 ? n : Text.english() ? n + " (" + Text.pick(g.name) + ")" : n + "（" + Text.pick(g.name) + "）";
    }

    private static boolean named(String id, String name, String word) { return id.equalsIgnoreCase(word) || Text.pick(name).replace(" ", "").equalsIgnoreCase(word); }

    void place(Player p, Theme.Group g) {
        // 站在地上的放在面前，天上的放在頭上
        int far = g.place == Theme.Place.AIR ? 0 : g.mix.get(0).shapes().stream().mapToInt(x -> Math.max(x.sx, x.sz)).max().orElse(8) / 2 + 6;
        Location at = p.getLocation();
        double yaw = Math.toRadians(at.getYaw());
        int x = (int) Math.floor(at.getX() - Math.sin(yaw) * far), z = (int) Math.floor(at.getZ() + Math.cos(yaw) * far);
        Plot o = hand.place(p.getWorld(), g, x, z, setup.ores(), () -> { });
        if (o == null) Text.send(p, "no-room", title(g.theme, g));
        else Text.send(p, g.place == Theme.Place.AIR ? "placed-above" : "placed", title(g.theme, g), Math.max(1, o.y0 - at.getBlockY()));
    }

    /** 找到的地方。view 是人站的位置和要看的位置；guess 是還沒生成、到了才知道地面合不合的小東西。 */
    private record Found(int[] view, Theme.Group group, boolean guess, double far) {}

    /** 帶人去最近的一個。t 是 null 就是哪個主題都可以。在背景找，找到才傳送。 */
    void go(Player p, Theme t, Theme.Group only) {
        Grower w = growers.get(p.getWorld().getUID());
        List<Theme> all = t == null ? setup.themes() : List.of(t);
        if (w == null || !looking.add(p.getUniqueId())) return;
        int px = p.getLocation().getBlockX(), pz = p.getLocation().getBlockZ();
        if (t == null) Text.send(p, "looking-any");
        else Text.send(p, "looking", title(t, only));
        Bukkit.getScheduler().runTaskAsynchronously(this, () -> {
            Found hit = null;
            try {
                for (Theme x : all) {
                    Found f = search(w, x, only, px, pz, hit == null ? Double.MAX_VALUE : hit.far);
                    if (f != null) hit = f;
                }
            } finally {
                looking.remove(p.getUniqueId());
                Found f = hit;
                if (isEnabled()) Bukkit.getScheduler().runTask(this, () -> arrive(p, w.world, t == null ? null : title(t, only), f));
            }
        });
    }

    private void arrive(Player p, World w, String wanted, Found f) {
        if (!p.isOnline()) return;
        if (f == null) {
            if (wanted == null) Text.send(p, "none-near-any");
            else Text.send(p, "none-near", wanted);
            return;
        }
        String name = title(f.group.theme, f.group);
        int[] at = f.view;
        if (!p.getAllowFlight()) {
            // 不能飛的人不丟在半空中
            Text.send(p, "found-at", name, at[3], at[4], at[5]);
            return;
        }
        // 停在旁邊、差不多高的地方，才看得到全貌
        Location l = new Location(w, at[0] + 0.5, at[1], at[2] + 0.5);
        if (f.group.place != Theme.Place.AIR) {
            // 地上的可能停在山裡或樹裡，往上移到地面之上。地底的就停在它正上方
            if (f.group.place == Theme.Place.UNDERGROUND) l = new Location(w, at[3] + 0.5, at[4], at[5] + 0.5);
            l.setY(Math.max(l.getY(), w.getHighestBlockYAt(l) + 3));
        }
        l.setDirection(new org.bukkit.util.Vector(at[3] + 0.5 - l.getX(), at[4] - l.getY(), at[5] + 0.5 - l.getZ()));
        p.teleport(l);
        p.setFlying(true);
        if (f.group.place == Theme.Place.UNDERGROUND) Text.send(p, "arrived-below", name, l.getBlockY() - at[4]);
        else Text.send(p, f.guess ? "arrived-guess" : "arrived", name);
    }

    /** 比 near 更近的才算。先看已經長出來的，再往外一圈一圈問還沒生成的地方。 */
    private Found search(Grower w, Theme t, Theme.Group only, int px, int pz, double near) {
        Found best = null;
        for (Plot o : w.all()) {
            if (o.theme != t || only != null && o.group != only) continue;
            double d = Math.hypot((o.x0 + o.x1) / 2.0 - px, (o.z0 + o.z1) / 2.0 - pz);
            // 已經站在旁邊的不算，連打就會去下一個
            if (d > 90 && d < near) best = new Found(view(o.x0, o.y0, o.z0, o.x1, o.y1, o.z1), o.group, false, near = d);
        }
        int cx = Math.floorDiv(px, t.distance), cz = Math.floorDiv(pz, t.distance), asked = 0;
        for (int r = 0; r < 400 && asked < 6000 && (r - 1) * (double) t.distance < near; r++) for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
            if (Math.max(Math.abs(x), Math.abs(z)) != r) continue;
            asked++;
            int[] v;
            Theme.Group g;
            boolean guess = false;
            Plot o = w.plan(t, cx + x, cz + z);
            if (o != null) {
                g = o.group;
                v = only == null || g == only ? view(o.x0, o.y0, o.z0, o.x1, o.y1, o.z1) : null;
            } else {
                Grower.Guess h = w.guess(t, only, cx + x, cz + z);
                g = h == null ? null : h.group();
                v = h == null ? null : view(h.x(), h.y(), h.z(), h.x(), h.y() + 8, h.z());
                guess = true;
            }
            if (v == null) continue;
            double d = Math.hypot(v[3] - px, v[5] - pz);
            if (d > 90 && d < near) best = new Found(v, g, guess, near = d);
        }
        return best;
    }

    static int[] view(int x0, int y0, int z0, int x1, int y1, int z1) {
        int mx = (x0 + x1) / 2, my = (y0 + y1) / 2, mz = (z0 + z1) / 2;
        return new int[]{x0 - 24, y1 + 4, z0 - 24, mx, my, mz};
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String label, String[] a) {
        if (!s.hasPermission("scenery.admin")) return List.of();
        List<String> l = new ArrayList<>();
        if (a.length == 1) l.addAll(COMMANDS);
        else if (a.length == 2 && List.of("go", "place", "menu").contains(a[0].toLowerCase(Locale.ROOT))) for (Theme t : setup.themes()) {
            l.add(Text.english() ? t.id : Text.pick(t.name).replace(" ", ""));
        }
        else if (a.length == 3 && List.of("go", "place").contains(a[0].toLowerCase(Locale.ROOT))) for (Theme t : setup.themes()) {
            if (named(t.id, t.name, a[1]) && t.groups.size() > 1) for (Theme.Group g : t.groups) l.add(Text.english() ? g.id : Text.pick(g.name).replace(" ", ""));
        }
        else if (a.length == 2 && a[0].equalsIgnoreCase("update")) l.add("only");
        String w = a[a.length - 1].toLowerCase(Locale.ROOT);
        return l.stream().distinct().filter(x -> x.toLowerCase(Locale.ROOT).startsWith(w)).toList();
    }

    private static void help(CommandSender s, String k) {
        TextComponent t = new TextComponent(TextComponent.fromLegacyText("§e/scenery " + k + " §7" + Text.say("help-" + k)));
        t.setClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/scenery " + k));
        if (s instanceof Player p) p.spigot().sendMessage(t);
        else s.sendMessage(t.toLegacyText());
    }

    private static void page(CommandSender s) {
        if (!(s instanceof Player p)) {
            s.sendMessage(PAGE);
            return;
        }
        TextComponent t = new TextComponent(TextComponent.fromLegacyText("§b§nGitHub§r §7" + Text.say("help-github")));
        t.setClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, PAGE));
        p.spigot().sendMessage(t);
    }
}
