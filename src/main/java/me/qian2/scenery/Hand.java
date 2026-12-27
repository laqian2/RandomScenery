package me.qian2.scenery;

import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.block.data.BlockData;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** 管理員手動放一組來看，可以復原。分很多刻慢慢放，不會卡住伺服器。 */
final class Hand {
    private static final int AT_ONCE = 3000, REMEMBER = 10;

    private record Was(Block at, BlockData before, BlockData after) {}

    private final SceneryPlugin plugin;
    private final Deque<List<Was>> done = new ArrayDeque<>();

    Hand(SceneryPlugin plugin) { this.plugin = plugin; }

    /** 在 x、z 放一組。放不下回傳 null。 */
    Plot place(World w, Theme.Group g, int x, int z, Ores ores, Runnable then) {
        Random r = new Random();
        Composer.Land land = Grower.land(w, g, w.getMinHeight());
        List<Composer.Part> l = Composer.make(g, x, z, land, r, true);
        if (l == null) return null;
        Plot p = new Plot(g, l, r.nextLong(), w.getBiome(x, Math.min(w.getMaxHeight() - 1, Math.max(w.getMinHeight(), l.get(0).y())), z).getKey().getKey());
        if (p.y1 >= w.getMaxHeight() - 2 || p.y0 <= w.getMinHeight()) return null;
        List<Was> undo = new ArrayList<>();
        done.push(undo);
        while (done.size() > REMEMBER) done.removeLast();
        Deque<Map.Entry<Long, Plot.Slice>> todo = new ArrayDeque<>(p.slices(ores).entrySet());
        org.bukkit.loot.LootTable loot = Grower.loot(g);
        new BukkitRunnable() {
            Map.Entry<Long, Plot.Slice> now;
            int i;

            @Override
            public void run() {
                for (int n = 0; n < AT_ONCE; ) {
                    if (now == null || i >= now.getValue().n) {
                        now = todo.poll();
                        i = 0;
                        if (now == null) {
                            cancel();
                            then.run();
                            return;
                        }
                        // 換區塊時休息一刻，沒生成過的地方才不會一次做太多
                        if (n > 0 && !w.isChunkLoaded((int) (now.getKey() >> 32), (int) (long) now.getKey())) return;
                    }
                    int a = now.getValue().at[i];
                    BlockData b = now.getValue().what[i++];
                    n++;
                    Block at = w.getBlockAt((int) (now.getKey() >> 32) * 16 + (a & 15), (a >> 8) - 1024, (int) (long) now.getKey() * 16 + (a >> 4 & 15));
                    // 箱子、告示牌這類不蓋掉
                    if (tile(at) || Rules.leaves(b.getMaterial()) && !Rules.soft(at.getType())) continue;
                    undo.add(new Was(at, at.getBlockData(), b));
                    at.setBlockData(b, false);
                    if (loot != null && Grower.chest(b.getMaterial()) && at.getState() instanceof org.bukkit.loot.Lootable c) {
                        c.setLootTable(loot);
                        ((org.bukkit.block.BlockState) c).update(true, false);
                    }
                }
            }
        }.runTaskTimer(plugin, 1, 1);
        return p;
    }

    /** 大部分是空氣，先擋掉才不用每格都做一份狀態。 */
    private static boolean tile(Block b) { return !b.isEmpty() && b.getState() instanceof TileState; }

    /** 拿掉上一次放的。之後被人改過的那幾格不動。 */
    int undo() {
        List<Was> l = done.poll();
        if (l == null) return -1;
        int n = l.size();
        new BukkitRunnable() {
            int i = n - 1;

            @Override
            public void run() {
                for (int c = 0; c < AT_ONCE && i >= 0; c++, i--) {
                    Was x = l.get(i);
                    if (x.at.getType() == x.after.getMaterial()) x.at.setBlockData(x.before, false);
                }
                if (i < 0) cancel();
            }
        }.runTaskTimer(plugin, 1, 1);
        return n;
    }
}
