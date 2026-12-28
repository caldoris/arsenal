package caldoris.arsenal.util;

import net.minecraft.resources.Identifier;

public final class Names {
    private Names() {
    }

    public static String pretty(String id) {
        String path = id.contains(":") ? id.substring(id.indexOf(':') + 1) : id;
        StringBuilder sb = new StringBuilder();
        for (String part : path.split("_")) {
            if (part.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return sb.toString();
    }

    public static String pretty(Identifier id) {
        return pretty(id.getPath());
    }
}
