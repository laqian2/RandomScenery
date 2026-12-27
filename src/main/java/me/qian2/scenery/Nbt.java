package me.qian2.scenery;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/** 讀 NBT。只讀不寫，讀成普通的 Map、List、數字、文字和陣列。 */
final class Nbt {
    private Nbt() {}

    static Map<String, Object> read(java.nio.file.Path f) throws IOException {
        try (InputStream raw = new BufferedInputStream(Files.newInputStream(f))) {
            raw.mark(2);
            boolean zipped = raw.read() == 0x1f && raw.read() == 0x8b;
            raw.reset();
            try (DataInputStream in = new DataInputStream(new BufferedInputStream(zipped ? new GZIPInputStream(raw) : raw))) {
                if (in.readByte() != 10) throw new IOException("not an NBT file");
                in.readUTF();
                return compound(in, 0);
            }
        } catch (RuntimeException | OutOfMemoryError e) {
            throw new IOException("broken NBT: " + e, e);
        }
    }

    private static Map<String, Object> compound(DataInputStream in, int deep) throws IOException {
        if (deep > 64) throw new IOException("too deep");
        Map<String, Object> m = new LinkedHashMap<>();
        for (byte t; (t = in.readByte()) != 0; ) {
            String k = in.readUTF();
            m.put(k, value(in, t, deep));
        }
        return m;
    }

    private static Object value(DataInputStream in, byte t, int deep) throws IOException {
        switch (t) {
            case 1: return (int) in.readByte();
            case 2: return (int) in.readShort();
            case 3: return in.readInt();
            case 4: return in.readLong();
            case 5: return (double) in.readFloat();
            case 6: return in.readDouble();
            case 7: {
                int n = in.readInt();
                byte[] b = in.readNBytes(n);
                if (n < 0 || b.length != n) throw new IOException("cut off");
                return b;
            }
            case 8: return in.readUTF();
            case 9: {
                byte of = in.readByte();
                int n = in.readInt();
                List<Object> l = new ArrayList<>(Math.max(0, Math.min(n, 4096)));
                for (int i = 0; i < n; i++) l.add(value(in, of, deep + 1));
                return l;
            }
            case 10: return compound(in, deep + 1);
            case 11: {
                int[] a = new int[in.readInt()];
                for (int i = 0; i < a.length; i++) a[i] = in.readInt();
                return a;
            }
            case 12: {
                long[] a = new long[in.readInt()];
                for (int i = 0; i < a.length; i++) a[i] = in.readLong();
                return a;
            }
            default: throw new IOException("unknown tag " + t);
        }
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> map(Object o) { return o instanceof Map ? (Map<String, Object>) o : Map.of(); }

    static List<?> list(Object o) { return o instanceof List<?> l ? l : List.of(); }

    static int num(Object o) { return o instanceof Number n ? n.intValue() : 0; }
}
