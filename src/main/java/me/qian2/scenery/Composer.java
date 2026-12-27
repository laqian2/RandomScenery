package me.qian2.scenery;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** 把積木隨機拼成一組：第一塊放中間，其他的往外找位置，不會疊在一起。也可以種在已經放好的上面。 */
final class Composer {
    /** 一組最遠伸到離中心幾格。 */
    static final int REACH = 110;
    private static final int S = REACH + 18, W = S * 2;
    private static final int FAR = 9999;

    /** 一塊積木放在哪，x y z 是最小的那個角。 */
    record Part(Shape shape, int turn, int x, int y, int z) {}

    /** 問這個位置的地面有多高。看不出來或不能放就回傳 NONE。 */
    interface Land { int top(int x, int z); }

    static final int NONE = Integer.MIN_VALUE;

    private Composer() {}

    /** 中心在 ax、az。放不下就回傳 null。loose 是管理員自己放的，斜一點也可以。 */
    static List<Part> make(Theme.Group g, int ax, int az, Land land, Random r, boolean loose) {
        List<Part> out = new ArrayList<>();
        boolean air = g.place == Theme.Place.AIR;
        int[] dist = null;
        double way = r.nextDouble() * Math.PI * 2;
        int zero = 0;
        Tops tops = null;
        for (Theme.Module m : g.mix) {
            int count = m.count().pick(r);
            if (m.top()) {
                if (tops == null) tops = new Tops(out, ax, az);
                if (m.every() > 0) count = Math.min(200, (int) ((double) tops.free.length / m.every() + r.nextDouble()));
                for (int i = 0; i < count && !out.isEmpty(); i++) {
                    Shape s = m.pick(r);
                    Part p = tops.plant(s, g.turn ? r.nextInt(4) : 0, m, r);
                    if (p != null) out.add(p);
                }
                continue;
            }
            for (int i = 0; i < count; i++) {
                Shape s = m.pick(r);
                int t = g.turn ? r.nextInt(4) : 0, x, z;
                if (out.isEmpty()) {
                    x = ax - s.width(t) / 2;
                    z = az - s.depth(t) / 2;
                } else {
                    if (dist == null) dist = grid(out, ax, az);
                    int[] at = spot(s, t, dist, m.gap().pick(r), way, r);
                    if (at == null) continue;
                    x = ax + at[0];
                    z = az + at[1];
                }
                int y;
                if (air) {
                    if (out.isEmpty()) zero = s.floor();
                    y = zero + (out.isEmpty() ? 0 : m.rise().pick(r)) - s.floor();
                } else {
                    y = stand(g, s, t, x, z, land, r, loose);
                    if (y == NONE) {
                        if (out.isEmpty()) return null;
                        continue;
                    }
                }
                Part p = new Part(s, t, x, y, z);
                out.add(p);
                if (dist != null) mark(dist, p, ax, az);
                tops = null;
            }
        }
        if (out.isEmpty()) return null;
        if (!air) return out;
        // 天上的：整組最低的地方離地面 height 格
        int ground = land.top(ax, az);
        if (ground == NONE) return null;
        int low = Integer.MAX_VALUE;
        for (Part p : out) low = Math.min(low, p.y);
        int up = ground + g.height.pick(r) - low;
        List<Part> moved = new ArrayList<>();
        for (Part p : out) moved.add(new Part(p.shape, p.turn, p.x, p.y + up, p.z));
        return moved;
    }

    /** 站在地上的：四個角和中間都看一下，太斜就不放。 */
    static int stand(Theme.Group g, Shape s, int t, int x, int z, Land land, Random r, boolean loose) {
        int w = s.width(t) - 1, d = s.depth(t) - 1, lo = Integer.MAX_VALUE, hi = NONE;
        int[][] look = w < 3 && d < 3 ? new int[][]{{w / 2, d / 2}} : new int[][]{{w / 2, d / 2}, {w / 8, d / 8}, {w - w / 8, d / 8}, {w / 8, d - d / 8}, {w - w / 8, d - d / 8}};
        int mid = NONE;
        for (int[] c : look) {
            int y = land.top(x + c[0], z + c[1]);
            if (y == NONE) return NONE;
            if (mid == NONE) mid = y;
            lo = Math.min(lo, y);
            hi = Math.max(hi, y);
        }
        if (g.place == Theme.Place.UNDERGROUND) return lo - g.height.pick(r) - s.sy;
        if (hi - lo > g.slope && !loose) return NONE;
        // 有打地基就貼著高的那邊，沒有就貼著低的那邊，才不會浮空
        return (g.foundation ? mid : lo) + 1 - g.sink + g.height.pick(r);
    }

    // ==================== 種在上面 ====================

    /** 已經放好的東西，每一格最上面有多高、是不是土、有沒有被佔走。 */
    private static final class Tops {
        final int[] top = new int[W * W];
        final boolean[] soil = new boolean[W * W], busy = new boolean[W * W];
        final int ax, az;
        int[] free;

        Tops(List<Part> parts, int ax, int az) {
            this.ax = ax;
            this.az = az;
            java.util.Arrays.fill(top, NONE);
            for (Part p : parts) {
                boolean[] soft = new boolean[p.shape.blocks.length], dirt = new boolean[soft.length];
                for (int i = 0; i < soft.length; i++) {
                    soft[i] = Rules.soft(p.shape.blocks[i].getMaterial());
                    dirt[i] = Rules.soil(p.shape.blocks[i].getMaterial());
                }
                for (int i = 0; i < p.shape.at.length; i++) {
                    if (soft[p.shape.what[i]]) continue;
                    int t = p.shape.turn(p.shape.at[i], p.turn), c = cell(p.x + Shape.x(t), p.z + Shape.z(t)), y = p.y + Shape.y(t);
                    if (c < 0 || y <= top[c]) continue;
                    top[c] = y;
                    soil[c] = dirt[p.shape.what[i]];
                }
            }
            list();
        }

        private int cell(int x, int z) {
            int a = x - ax + S, b = z - az + S;
            return a < 0 || b < 0 || a >= W || b >= W ? -1 : a * W + b;
        }

        private void list() {
            int n = 0;
            int[] l = new int[W * W];
            for (int i = 0; i < l.length; i++) if (soil[i] && !busy[i]) l[n++] = i;
            free = java.util.Arrays.copyOf(l, n);
        }

        /** 找一塊夠平的土放上去。找不到就算了。 */
        Part plant(Shape s, int turn, Theme.Module m, Random r) {
            if (free.length == 0) return null;
            int[] base = s.base(m.sink());
            int sum = 0, sumZ = 0;
            for (int b : base) {
                int t = s.turn(b, turn);
                sum += Shape.x(t);
                sumZ += Shape.z(t);
            }
            int mx = Math.round((float) sum / base.length), mz = Math.round((float) sumZ / base.length);
            for (int tries = 0; tries < (m.sink() > 1 ? 400 : 40); tries++) {
                int f = free[r.nextInt(free.length)], x = f / W - S + ax - mx, z = f % W - S + az - mz, lo = Integer.MAX_VALUE, hi = NONE;
                for (int b : base) {
                    int t = s.turn(b, turn), c = cell(x + Shape.x(t), z + Shape.z(t));
                    if (c < 0 || !soil[c] || busy[c]) {
                        lo = NONE;
                        break;
                    }
                    lo = Math.min(lo, top[c]);
                    hi = Math.max(hi, top[c]);
                }
                if (lo == NONE || hi - lo > m.slope()) continue;
                int gap = m.gap().pick(r);
                for (int b : base) {
                    int t = s.turn(b, turn), bx = x + Shape.x(t), bz = z + Shape.z(t);
                    for (int i = -gap; i <= gap; i++) for (int j = -gap; j <= gap; j++) {
                        int c = i * i + j * j > gap * gap ? -1 : cell(bx + i, bz + j);
                        if (c >= 0) busy[c] = true;
                    }
                }
                list();
                return new Part(s, turn, x, lo + 1 - m.sink(), z);
            }
            return null;
        }
    }

    // ==================== 找位置 ====================

    private static int[] grid(List<Part> parts, int ax, int az) {
        int[] d = new int[W * W];
        java.util.Arrays.fill(d, FAR);
        for (Part p : parts) stamp(d, p, ax, az);
        spread(d);
        return d;
    }

    private static void mark(int[] d, Part p, int ax, int az) {
        stamp(d, p, ax, az);
        spread(d);
    }

    private static void stamp(int[] d, Part p, int ax, int az) {
        for (int q : p.shape.at) {
            int t = p.shape.turn(q, p.turn), x = p.x - ax + Shape.x(t) + S, z = p.z - az + Shape.z(t) + S;
            if (x >= 0 && z >= 0 && x < W && z < W) d[x * W + z] = 0;
        }
    }

    /** 每一格離最近的積木多遠（十倍）。來回掃兩次。 */
    private static void spread(int[] d) {
        for (int x = 0; x < W; x++) for (int z = 0; z < W; z++) {
            int i = x * W + z, v = d[i];
            if (z > 0) v = Math.min(v, d[i - 1] + 10);
            if (x > 0) {
                v = Math.min(v, d[i - W] + 10);
                if (z > 0) v = Math.min(v, d[i - W - 1] + 14);
                if (z < W - 1) v = Math.min(v, d[i - W + 1] + 14);
            }
            d[i] = v;
        }
        for (int x = W - 1; x >= 0; x--) for (int z = W - 1; z >= 0; z--) {
            int i = x * W + z, v = d[i];
            if (z < W - 1) v = Math.min(v, d[i + 1] + 10);
            if (x < W - 1) {
                v = Math.min(v, d[i + W] + 10);
                if (z < W - 1) v = Math.min(v, d[i + W + 1] + 14);
                if (z > 0) v = Math.min(v, d[i + W - 1] + 14);
            }
            d[i] = v;
        }
    }

    /** 挑一個方向往外推，推到剛好隔 gap 格。大多往同一邊，看起來像一串，不是圍一圈。 */
    private static int[] spot(Shape s, int t, int[] dist, int gap, double way, Random r) {
        int w = s.width(t), l = s.depth(t);
        java.util.Set<Integer> cols = new java.util.HashSet<>();
        for (int q : s.at) cols.add(s.turn(q, t) & 0x3ffff);
        int[] c = cols.stream().mapToInt(Integer::intValue).toArray();
        for (int tries = 0; tries < 12; tries++) {
            double a = way + r.nextGaussian() * 0.85 + (r.nextInt(7) == 0 ? Math.PI : 0);
            for (int q = 4; q < REACH; q += 2) {
                int x = (int) (q * Math.cos(a)) - w / 2, z = (int) (q * Math.sin(a)) - l / 2;
                if (x < -REACH || z < -REACH || x + w > REACH || z + l > REACH) break;
                if (clear(dist, c, x, z, gap * 10)) return new int[]{x, z};
            }
        }
        return null;
    }

    private static boolean clear(int[] dist, int[] cols, int x, int z, int gap) {
        for (int c : cols) if (dist[(x + (c & 511) + S) * W + z + (c >> 9) + S] < gap) return false;
        return true;
    }
}
