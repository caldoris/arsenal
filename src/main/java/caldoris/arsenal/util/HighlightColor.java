package caldoris.arsenal.util;

import java.util.Locale;

public enum HighlightColor {
    RED("red", 0xFF5555),
    ORANGE("orange", 0xFFAA00),
    YELLOW("yellow", 0xFFFF55),
    LIME("lime", 0x55FF55),
    GREEN("green", 0x00AA00),
    AQUA("aqua", 0x55FFFF),
    BLUE("blue", 0x5555FF),
    PURPLE("purple", 0xAA00AA),
    PINK("pink", 0xFF55FF),
    WHITE("white", 0xFFFFFF);

    public final String id;
    public final int rgb;

    HighlightColor(String id, int rgb) {
        this.id = id;
        this.rgb = rgb;
    }

    public static HighlightColor parse(String word) {
        if (word == null) return null;
        String w = word.toLowerCase(Locale.ROOT);
        for (HighlightColor c : values()) if (c.id.equals(w)) return c;
        return null;
    }

    public static String list() {
        StringBuilder sb = new StringBuilder();
        for (HighlightColor c : values()) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(c.id);
        }
        return sb.toString();
    }
}
