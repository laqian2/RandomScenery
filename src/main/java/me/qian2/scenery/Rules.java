package me.qian2.scenery;

import org.bukkit.Material;

import java.util.regex.Pattern;

/** 幾種方塊的分類，和設定檔裡範圍、名單的寫法。 */
final class Rules {
    private static final Pattern SOIL = Pattern.compile("(GRASS_BLOCK|DIRT|COARSE_DIRT|ROOTED_DIRT|PODZOL|MYCELIUM|MOSS_BLOCK|PALE_MOSS_BLOCK|MUD|SAND|RED_SAND|SNOW_BLOCK|DIRT_PATH|FARMLAND)");
    private static final Pattern SOFT = Pattern.compile("(SNOW|VINE|.*_VINES(_PLANT)?|SHORT_GRASS|TALL_GRASS|FERN|LARGE_FERN|.*_(FLOWER|TULIP|SAPLING|ROOTS|PETALS|CARPET)|BUSH|.*_BUSH|LEAF_LITTER|SEAGRASS|TALL_SEAGRASS|KELP(_PLANT)?)");

    private Rules() {}

    static boolean soil(Material m) { return SOIL.matcher(m.name()).matches(); }

    static boolean leaves(Material m) { return m.name().endsWith("_LEAVES"); }

    /** 可以直接蓋過去的：空氣、草、花、積雪、葉子。 */
    static boolean soft(Material m) { return m.isAir() || leaves(m) || !m.isSolid() && m != Material.WATER && m != Material.LAVA || SOFT.matcher(m.name()).matches(); }

    static boolean trunk(Material m) { return m.name().endsWith("_LOG") || m.name().endsWith("_WOOD") || m.name().endsWith("_STEM") || m.name().endsWith("MUSHROOM_BLOCK"); }

    /** 數字範圍：55-80、-15~16、3 都可以。寫壞了就用 or。 */
    record Range(int from, int to) {
        private static final Pattern P = Pattern.compile("\\s*(-?\\d{1,6})\\s*(?:[-~～]|to|到)\\s*(-?\\d{1,6})\\s*");

        static Range of(Object o, Range or) {
            if (o == null) return or;
            if (o instanceof Number n) return new Range(n.intValue(), n.intValue());
            var m = P.matcher(o.toString());
            if (m.matches()) {
                int a = Integer.parseInt(m.group(1)), b = Integer.parseInt(m.group(2));
                return new Range(Math.min(a, b), Math.max(a, b));
            }
            try {
                int a = Integer.parseInt(o.toString().trim());
                return new Range(a, a);
            } catch (NumberFormatException e) {
                return null;
            }
        }

        int pick(java.util.Random r) { return from + r.nextInt(to - from + 1); }
    }

    /** 名單裡的一個寫法有沒有對到。可以用 * 代表任何字，minecraft: 可以省略。 */
    static boolean match(String rule, String key) {
        String a = rule.trim().toLowerCase(java.util.Locale.ROOT).replace("minecraft:", ""), b = key.replace("minecraft:", "");
        if (a.indexOf('*') < 0) return a.equals(b);
        return Pattern.matches(Pattern.quote(a).replace("*", "\\E.*\\Q"), b);
    }
}
