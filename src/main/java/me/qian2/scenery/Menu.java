package me.qian2.scenery;

import me.qian2.shared.Chest;
import me.qian2.shared.Text;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** 測試箱子：主題 → 裡面的每一組。內容都從讀好的主題抓，新加的會自己出現。 */
final class Menu {
    private final SceneryPlugin plugin;
    private final Chest.Owner owner;

    Menu(SceneryPlugin plugin) {
        this.plugin = plugin;
        owner = new Chest.Owner(plugin, "scenery.admin", Text::say);
    }

    void open(Player p) {
        List<Chest.Slot> l = new ArrayList<>();
        for (Theme t : plugin.setup().themes()) {
            if (t.groups.size() == 1) l.add(slot(p, t.groups.get(0), Text.pick(t.name)));
            else l.add(Chest.door(owner, () -> Chest.icon(face(t.groups.get(0)), Text.pick(t.name), Text.say("menu-count", t.groups.size())), x -> theme(x, t)));
        }
        list(p, "", l, null);
    }

    private void theme(Player p, Theme t) {
        List<Chest.Slot> l = new ArrayList<>();
        for (Theme.Group g : t.groups) l.add(slot(p, g, Text.pick(g.name)));
        list(p, Text.pick(t.name), l, this::open);
    }

    void search(Player p, String what) {
        String w = what.toLowerCase(Locale.ROOT);
        List<Chest.Slot> l = new ArrayList<>();
        for (Theme t : plugin.setup().themes()) for (Theme.Group g : t.groups)
            if ((t.id + " " + g.id + " " + Text.pick(t.name) + " " + Text.pick(g.name)).toLowerCase(Locale.ROOT).contains(w)) l.add(slot(p, g, Text.pick(g.name)));
        if (l.isEmpty()) Text.send(p, "menu-none", what);
        else list(p, what, l, this::open);
    }

    private Chest.Slot slot(Player p, Theme.Group g, String name) {
        int n = (int) g.mix.stream().flatMap(m -> m.shapes().stream()).distinct().count();
        return Chest.act(owner, () -> Chest.icon(face(g), name, Text.say("menu-pieces", n)), () -> plugin.place(p, g), x -> plugin.go(x, g.theme, g));
    }

    /** 設定寫了 icon 就用，不然拿積木裡最上面、認得出來的那種方塊。 */
    private static Material face(Theme.Group g) {
        Shape s = g.mix.get(0).shapes().get(0);
        String best = null;
        int high = -1;
        for (int i = 0; i < s.at.length; i += 7) {
            Material m = s.blocks[s.what[i]].getMaterial();
            if (m.isItem() && !m.isAir() && Shape.y(s.at[i]) > high) {
                high = Shape.y(s.at[i]);
                best = m.name();
            }
        }
        return Chest.material(Material.GRASS_BLOCK, g.icon, best);
    }

    private void list(Player p, String name, List<Chest.Slot> l, Consumer<Player> back) {
        Chest.open(owner, p, Text.say("menu-title") + (name.isEmpty() ? "" : " - " + name), l, List.of(Text.say("menu-left"), Text.say("menu-right"), Text.say("menu-search")), back);
    }
}
