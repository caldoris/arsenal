package caldoris.arsenal.util;

import java.util.Locale;

public enum TargetType {
    BLOCK,
    ENTITY;

    public static TargetType parse(String word) {
        if (word == null) return null;
        try {
            return TargetType.valueOf(word.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
