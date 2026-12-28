package caldoris.arsenal.font;

import caldoris.arsenal.Features;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class ChatFonts {
    private ChatFonts() {
    }

    public static final class ConvFont {
        public final String id;
        public final String name;
        public final int order;
        public final boolean reverse;
        private final Map<String, String> map;

        ConvFont(String id, String name, int order, boolean reverse, Map<String, String> map) {
            this.id = id;
            this.name = name;
            this.order = order;
            this.reverse = reverse;
            this.map = map;
        }

        public String convert(String text) {
            if (map.isEmpty()) return text;
            StringBuilder sb = new StringBuilder();
            text.codePoints().forEach(cp -> {
                String s = new String(Character.toChars(cp));
                sb.append(map.getOrDefault(s, s));
            });
            return sb.toString();
        }

        public String label() {
            String n = reverse ? new StringBuilder(name).reverse().toString() : name;
            return convert(n);
        }
    }

    public static volatile boolean suppress = false;

    private static final Gson GSON = new Gson();
    private static List<ConvFont> fonts;
    private static ConvFont current;
    private static boolean currentLoaded = false;

    private static final ConvFont NORMAL = new ConvFont("normal", "Normal", Integer.MIN_VALUE, false, Map.of());

    public static synchronized List<ConvFont> all() {
        if (fonts == null) load();
        return fonts;
    }

    private static void load() {
        List<ConvFont> list = new ArrayList<>();
        list.add(NORMAL);
        JsonObject names = readJson("/assets/arsenal/symbol_fonts/names.json");
        if (names != null) {
            for (Map.Entry<String, JsonElement> e : names.entrySet()) {
                JsonObject obj = readJson("/assets/arsenal/symbol_fonts/" + e.getKey() + ".json");
                if (obj == null) continue;
                try {
                    int order = obj.has("order") ? obj.get("order").getAsInt() : Integer.MAX_VALUE;
                    boolean reverse = obj.has("reverse_direction") && obj.get("reverse_direction").getAsBoolean();
                    Map<String, String> map = new HashMap<>();
                    JsonObject mappings = obj.getAsJsonObject("mappings");
                    for (Map.Entry<String, JsonElement> m : mappings.entrySet()) {
                        try {
                            readMapping(m.getKey(), m.getValue(), map);
                        } catch (RuntimeException ex) {
                            System.err.println("[Arsenal] bad font mapping '" + m.getKey() + "' in " + e.getKey() + ": " + ex);
                        }
                    }
                    list.add(new ConvFont(e.getKey(), e.getValue().getAsString(), order, reverse, map));
                } catch (RuntimeException ex) {
                    System.err.println("[Arsenal] could not load font " + e.getKey() + ": " + ex);
                }
            }
        }
        list.sort(Comparator.comparingInt(f -> f.order));
        fonts = list;
    }

    private static JsonObject readJson(String path) {
        try (InputStream in = ChatFonts.class.getResourceAsStream(path)) {
            if (in == null) return null;
            return GSON.fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), JsonObject.class);
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private static Path file() {
        return caldoris.arsenal.ConfigDir.get().resolve("chat-font.txt");
    }

    public static synchronized ConvFont current() {
        if (Features.isDisabled("fonts")) return NORMAL;
        if (!currentLoaded) {
            currentLoaded = true;
            current = NORMAL;
            try {
                if (Files.exists(file())) {
                    String id = Files.readString(file(), StandardCharsets.UTF_8).trim();
                    for (ConvFont f : all()) if (f.id.equals(id)) current = f;
                }
            } catch (IOException ignored) {
            }
        }
        return current;
    }

    public static synchronized void setCurrent(ConvFont font) {
        current = font;
        currentLoaded = true;
        try {
            Files.createDirectories(file().getParent());
            Files.writeString(file(), font.id, StandardCharsets.UTF_8);
        } catch (IOException ignored) {
        }
    }

    private static String cp(int codepoint) {
        return new String(Character.toChars(codepoint));
    }

    private static final class Side {
        final List<String> items;
        final int openStart;
        Side(List<String> items, int openStart) {
            this.items = items;
            this.openStart = openStart;
        }
        boolean open() {
            return openStart >= 0;
        }
        String get(int i) {
            return open() ? cp(openStart + i) : items.get(i);
        }
    }

    private static void readMapping(String key, JsonElement value, Map<String, String> map) {
        if (key.codePointCount(0, key.length()) == 1) {
            map.put(key, stringOrCodepoint(value));
            return;
        }
        Side l = side(key);
        Side r = side(value);
        if (l.open() && r.open()) throw new IllegalArgumentException("both sides open ended");
        int n = l.open() ? r.items.size() : (r.open() ? l.items.size() : Math.min(l.items.size(), r.items.size()));
        for (int i = 0; i < n; i++) map.put(l.get(i), r.get(i));
    }

    private static Side side(String s) {
        if (s.contains("..")) {
            String[] split = s.split("\\.\\.");
            int from = split[0].codePointAt(0);
            if (split.length == 1) return new Side(null, from);
            int to = split[1].codePointAt(0);
            List<String> out = new ArrayList<>();
            for (int c = from; c <= to; c++) out.add(cp(c));
            return new Side(out, -1);
        }
        List<String> out = new ArrayList<>();
        s.codePoints().forEach(c -> out.add(cp(c)));
        return new Side(out, -1);
    }

    private static Side side(JsonElement value) {
        if (value instanceof JsonPrimitive p && p.isString()) return side(p.getAsString());
        if (value instanceof JsonArray arr) {
            List<String> out = new ArrayList<>();
            for (JsonElement el : arr) out.add(stringOrCodepoint(el));
            return new Side(out, -1);
        }
        throw new IllegalArgumentException("expected string or array");
    }

    private static String stringOrCodepoint(JsonElement el) {
        if (el instanceof JsonPrimitive p) {
            if (p.isNumber()) return cp(p.getAsNumber().intValue());
            return p.getAsString();
        }
        throw new IllegalArgumentException("not a string or codepoint");
    }
}
