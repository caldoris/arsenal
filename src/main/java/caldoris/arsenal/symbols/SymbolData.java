package caldoris.arsenal.symbols;

import net.fabricmc.loader.api.FabricLoader;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class SymbolData {
    private SymbolData() {
    }

    public record Tab(String icon, String name, String[] files, boolean lines, boolean search, boolean favorites) {
    }

    public static final Tab[] TABS = {
            new Tab("☰", "All (search)", new String[]{"faces", "hands", "people", "body", "environment", "greenery",
                    "animals", "food", "things", "clothes", "activities", "transport", "symbols", "misc", "shapes",
                    "arrows", "numbers"}, false, true, false),
            new Tab("☺", "Faces & people", new String[]{"faces", "hands", "people", "body"}, false, false, false),
            new Tab("❀", "Nature & food", new String[]{"environment", "greenery", "animals", "food"}, false, false, false),
            new Tab("⚽", "Activities & transport", new String[]{"activities", "transport"}, false, false, false),
            new Tab("✂", "Things", new String[]{"things", "clothes"}, false, false, false),
            new Tab("♠", "Symbols", new String[]{"symbols", "misc"}, false, false, false),
            new Tab("▲", "Shapes & arrows", new String[]{"shapes", "arrows", "numbers"}, false, false, false),
            new Tab("ツ", "Kaomoji", new String[]{"kaomojis"}, true, false, false),
            new Tab("★", "Favorites", new String[]{}, false, false, true),
    };

    private static final List<List<String>> cache = new ArrayList<>();
    private static final List<String> favorites = new ArrayList<>();
    private static boolean favoritesLoaded = false;

    public static synchronized List<String> symbolsFor(int tabIndex) {
        Tab tab = TABS[tabIndex];
        if (tab.favorites()) {
            loadFavorites();
            return favorites;
        }
        while (cache.size() < TABS.length) cache.add(null);
        List<String> list = cache.get(tabIndex);
        if (list == null) {
            Set<String> out = new LinkedHashSet<>();
            for (String file : tab.files()) out.addAll(read(file, tab.lines()));
            list = new ArrayList<>(out);
            cache.set(tabIndex, list);
        }
        return list;
    }

    private static List<String> read(String file, boolean lines) {
        List<String> out = new ArrayList<>();
        try (InputStream in = SymbolData.class.getResourceAsStream("/assets/arsenal/symbols/" + file + ".txt")) {
            if (in == null) return out;
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String line;
            while ((line = reader.readLine()) != null) {
                if (lines) {
                    if (!line.isBlank()) out.add(line);
                } else {
                    line.codePoints().forEach(cp -> {
                        if (!Character.isWhitespace(cp) && !Character.isISOControl(cp)) out.add(new String(Character.toChars(cp)));
                    });
                }
            }
        } catch (IOException ignored) {
        }
        return out;
    }

    private static Path favoritesFile() {
        return caldoris.arsenal.ConfigDir.get().resolve("symbol-favorites.txt");
    }

    private static void loadFavorites() {
        if (favoritesLoaded) return;
        favoritesLoaded = true;
        try {
            Path p = favoritesFile();
            if (Files.exists(p)) {
                for (String line : Files.readAllLines(p, StandardCharsets.UTF_8)) {
                    if (!line.isEmpty() && !favorites.contains(line)) favorites.add(line);
                }
            }
        } catch (IOException ignored) {
        }
    }

    public static synchronized boolean isFavorite(String symbol) {
        loadFavorites();
        return favorites.contains(symbol);
    }

    public static synchronized void toggleFavorite(String symbol) {
        loadFavorites();
        if (!favorites.remove(symbol)) favorites.add(symbol);
        try {
            Path p = favoritesFile();
            Files.createDirectories(p.getParent());
            Files.write(p, favorites, StandardCharsets.UTF_8);
        } catch (IOException ignored) {
        }
    }

    public static String nameOf(String symbol) {
        int cp = symbol.codePointAt(0);
        if (symbol.codePointCount(0, symbol.length()) != 1) return symbol;
        String n = Character.getName(cp);
        return n == null ? "" : n.toLowerCase().replace('_', ' ');
    }
}
