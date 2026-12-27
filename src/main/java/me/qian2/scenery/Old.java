package me.qian2.scenery;

import org.bukkit.World;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.util.BitSet;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import java.util.zip.InflaterInputStream;

/**
 * 哪些區塊已經生成過。一組東西只要碰到舊的區塊就不放，才不會在舊地圖的邊邊被切掉一半。
 * 開機時只讀每個區域檔的開頭 4KB；沒做完的區塊用到時才打開來看。
 */
final class Old {
    private final File folder;
    private final Map<Long, BitSet> saved = new HashMap<>(), done = new HashMap<>();

    Old(World w) {
        folder = folder(w);
        File[] l = folder == null ? null : folder.listFiles((d, n) -> n.matches("r\\.-?\\d+\\.-?\\d+\\.mca"));
        if (l == null) return;
        byte[] head = new byte[4096];
        for (File f : l) {
            String[] n = f.getName().split("\\.");
            BitSet b = new BitSet(1024);
            try (RandomAccessFile in = new RandomAccessFile(f, "r")) {
                if (in.length() < 8192) continue;
                in.readFully(head);
                for (int i = 0; i < 1024; i++) if ((head[i * 4] | head[i * 4 + 1] | head[i * 4 + 2]) != 0) b.set(i);
            } catch (IOException e) {
                b.set(0, 1024);
            }
            if (!b.isEmpty()) saved.put(key(Integer.parseInt(n[1]), Integer.parseInt(n[2])), b);
        }
    }

    /** 26 版起各個世界放在 dimensions 裡，之前是 DIM-1 和 DIM1。 */
    private static File folder(World w) {
        File at = w.getWorldFolder();
        String own = "dimensions/" + w.getKey().getNamespace() + "/" + w.getKey().getKey() + "/region";
        String was = switch (w.getEnvironment()) {
            case NETHER -> "DIM-1/region";
            case THE_END -> "DIM1/region";
            default -> "region";
        };
        for (File root : new File[]{at, at.getParentFile() == null ? at : new File(at.getParentFile(), w.getName())}) for (String s : new String[]{own, was, "region"}) {
            File f = new File(root, s);
            if (f.isDirectory()) return f;
        }
        return null;
    }

    private static long key(int x, int z) { return (long) x << 32 | z & 0xffffffffL; }

    private static int spot(int x, int z) { return (x & 31) + (z & 31) * 32; }

    synchronized void mark(int x, int z) { done.computeIfAbsent(key(x >> 5, z >> 5), k -> new BitSet(1024)).set(spot(x, z)); }

    synchronized boolean has(int x, int z) {
        long k = key(x >> 5, z >> 5);
        int i = spot(x, z);
        BitSet b = done.get(k);
        if (b != null && b.get(i)) return true;
        b = saved.get(k);
        if (b == null || !b.get(i)) return false;
        // 存過但還沒長到放東西那一步的，不算舊的
        if (finished(x, z)) {
            mark(x, z);
            return true;
        }
        b.clear(i);
        return false;
    }

    private boolean finished(int x, int z) {
        try (RandomAccessFile in = new RandomAccessFile(new File(folder, "r." + (x >> 5) + "." + (z >> 5) + ".mca"), "r")) {
            in.seek(spot(x, z) * 4L);
            int o = in.readInt() >>> 8;
            if (o == 0) return false;
            in.seek(o * 4096L);
            int n = in.readInt(), how = in.readUnsignedByte();
            if (n <= 1 || n > 1 << 24) return true;
            byte[] raw = new byte[n - 1];
            in.readFully(raw);
            byte[] all;
            try (InputStream s = how == 1 ? new GZIPInputStream(new ByteArrayInputStream(raw)) : how == 2 ? new InflaterInputStream(new ByteArrayInputStream(raw)) : how == 3 ? new ByteArrayInputStream(raw) : null) {
                if (s == null) return true;
                all = s.readAllBytes();
            }
            // 文字標籤：8、名字長度 6、Status、內容長度、內容
            byte[] tag = {8, 0, 6, 'S', 't', 'a', 't', 'u', 's'};
            for (int i = 0; i + tag.length + 2 < all.length; i++) {
                int j = 0;
                while (j < tag.length && all[i + j] == tag[j]) j++;
                if (j < tag.length) continue;
                int at = i + j, len = (all[at] & 255) << 8 | all[at + 1] & 255;
                String s = new String(all, at + 2, Math.min(len, all.length - at - 2), StandardCharsets.UTF_8).replace("minecraft:", "");
                return !s.matches("empty|structure_starts|structure_references|biomes|noise|surface|carvers|liquid_carvers");
            }
            return true;
        } catch (IOException | RuntimeException e) {
            return true;
        }
    }
}
