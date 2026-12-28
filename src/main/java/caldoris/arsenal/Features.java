package caldoris.arsenal;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class Features {
    private Features() {
    }

    public static final List<String> ALL_KEYS = List.of(
            "count", "count.block", "count.entity", "count.player", "count.item",
            "scan", "track", "track.entity", "track.player", "track.item",
            "alias", "stack", "note", "lightlevel", "rotation", "dimension", "enchant", "kit", "ping",
            "chatcopy", "symbols", "fonts", "chatnotify", "unicodetable", "chathistory");

    private static final Set<String> serverDisabled = ConcurrentHashMap.newKeySet();

    public static boolean isDisabled(String key) {
        if (serverDisabled.contains(key)) return true;
        int dot = key.indexOf('.');
        return dot > 0 && serverDisabled.contains(key.substring(0, dot));
    }

    public static void setServerDisabled(List<String> keys) {
        serverDisabled.clear();
        for (String k : keys) serverDisabled.add(k.toLowerCase());
    }

    public static void clearServerDisabled() {
        serverDisabled.clear();
    }

    public static Set<String> serverDisabled() {
        return Collections.unmodifiableSet(serverDisabled);
    }
}
