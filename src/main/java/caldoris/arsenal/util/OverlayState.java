package caldoris.arsenal.util;

import net.minecraft.core.BlockPos;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class OverlayState {
    private OverlayState() {
    }

    public static final class Highlight {
        public final HighlightColor color;
        public final boolean entity;
        public final String what;
        public final List<BlockPos> blocks = new ArrayList<>();
        public final List<Integer> entityIds = new ArrayList<>();
        public java.util.function.Predicate<net.minecraft.world.entity.Entity> matcher;

        //#full
        public caldoris.arsenal.feature.LiveScan live;
        //#end

        public Highlight(HighlightColor color, String what, boolean entity) {
            this.color = color;
            this.entity = entity;
            this.what = what;
        }

        public int count() {
            return blocks.size() + entityIds.size();
        }

        public String describe() {
            return count() + " x " + what;
        }
    }

    private static final Map<HighlightColor, Highlight> blockSlots = new EnumMap<>(HighlightColor.class);
    private static final Map<HighlightColor, Highlight> entitySlots = new EnumMap<>(HighlightColor.class);
    private static final ArrayDeque<HighlightColor> blockUsage = new ArrayDeque<>();
    private static final ArrayDeque<HighlightColor> entityUsage = new ArrayDeque<>();
    private static final Map<Integer, Integer> entityRgb = new HashMap<>();

    public static Collection<Highlight> highlights() {
        List<Highlight> all = new ArrayList<>(blockSlots.values());
        all.addAll(entitySlots.values());
        return all;
    }

    public static HighlightColor nextUnused(boolean entity) {
        Map<HighlightColor, Highlight> slots = entity ? entitySlots : blockSlots;
        ArrayDeque<HighlightColor> usage = entity ? entityUsage : blockUsage;
        for (HighlightColor c : HighlightColor.values()) if (!slots.containsKey(c)) return c;
        return usage.isEmpty() ? HighlightColor.values()[0] : usage.peekFirst();
    }

    public static Highlight place(Highlight h) {
        Map<HighlightColor, Highlight> slots = h.entity ? entitySlots : blockSlots;
        ArrayDeque<HighlightColor> usage = h.entity ? entityUsage : blockUsage;
        Highlight old = slots.put(h.color, h);
        usage.remove(h.color);
        usage.addLast(h.color);
        rebuild();
        return old;
    }

    public static void refreshEntities() {
        rebuild();
    }

    private static void rebuild() {
        entityRgb.clear();
        for (Highlight h : entitySlots.values()) for (int id : h.entityIds) entityRgb.put(id, h.color.rgb);
    }

    public static boolean hasEntityGlow() { return !entityRgb.isEmpty(); }

    public static int entityGlow(int entityId) {
        Integer c = entityRgb.get(entityId);
        return c == null ? -1 : c;
    }

    public static void clearHighlights() {
        blockSlots.clear();
        entitySlots.clear();
        blockUsage.clear();
        entityUsage.clear();
        entityRgb.clear();
    }

    private static String keyBase(Highlight h) {
        return (h.entity ? "track" : "scan") + h.what.toLowerCase().replaceAll("[^a-z0-9]", "");
    }

    public static List<String> stopKeys() {
        List<String> out = new ArrayList<>();
        java.util.Map<String, Integer> seen = new java.util.HashMap<>();
        for (Highlight h : highlights()) seen.merge(keyBase(h), 1, Integer::sum);
        for (Highlight h : highlights()) {
            String k = keyBase(h);
            out.add(seen.get(k) > 1 ? k + h.color.id : k);
        }
        return out;
    }

    public static Highlight stopOne(String key) {
        String want = key.toLowerCase();
        List<String> keys = stopKeys();
        List<Highlight> all = new ArrayList<>(highlights());
        for (int i = 0; i < keys.size(); i++) {
            if (!keys.get(i).equals(want)) continue;
            Highlight h = all.get(i);
            (h.entity ? entitySlots : blockSlots).remove(h.color);
            (h.entity ? entityUsage : blockUsage).remove(h.color);
            rebuild();
            return h;
        }
        return null;
    }

    public static net.minecraft.network.chat.Component stoppedMessage(Highlight h) {
        String name = Names.pretty(h.what);
        String text;
        if (h.entity) {
            text = h.matcher != null ? "You are no longer continuously tracking " + name : "Done tracking " + name;
        //#full
        } else if (h.live != null) {
            text = "You are no longer continuously scanning for " + name;
        //#end
        } else if (h.what.startsWith("light ")) {
            text = "Done scanning for " + h.what;
        } else {
            text = "Done scanning for " + name;
        }
        return Chat.white(text).append(Chat.gray(" (" + h.color.id + ")"));
    }

    public static List<Highlight> stopAll() {
        List<Highlight> was = new ArrayList<>(highlights());
        clearHighlights();
        return was;
    }
}
