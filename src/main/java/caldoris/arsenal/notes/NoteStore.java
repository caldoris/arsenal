package caldoris.arsenal.notes;

import caldoris.arsenal.ConfigDir;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class NoteStore {
    private NoteStore() {}

    public static final int MAX_NOTES = 100;
    public static final int MAX_PAGES = 100;
    public static final int MAX_TAGS = 5;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Gson COMPACT = new GsonBuilder().disableHtmlEscaping().create();

    public static final class Meta {
        public String id = "";
        public String title = "Untitled";
        public List<String> tags = new ArrayList<>();
        public int color = 0;
        public boolean pinned;
        public boolean locked;
        public boolean trashed;
        public long created;
        public long edited;
        public int order;
        public int pages = 1;
        public int lastPage = 0;
        public String search = "";
    }

    public static final class Pg {
        public String title = "";
        public String text = "";
    }

    public static final class Chapter {
        public String name = "";
        public int page;
    }

    public static final class Note {
        public Meta meta;
        public List<Pg> pages = new ArrayList<>();
        public List<Chapter> chapters = new ArrayList<>();
    }

    public static final class Prefs {
        public String sort = "edited";
        public List<String> tags = new ArrayList<>();
        public boolean noTags;
    }

    private static List<Meta> metas;
    public static Prefs prefs = new Prefs();

    public static Path dir() {
        return ConfigDir.get().resolve("notes");
    }

    public static Path exportDir() {
        return dir().resolve("exports");
    }

    public static Path importDir() {
        return dir().resolve("import");
    }

    private static Path indexFile() {
        return dir().resolve("index.json");
    }

    private static Path noteFile(String id) {
        return dir().resolve(id + ".json");
    }

    private static synchronized void ensureLoaded() {
        if (metas != null) return;
        metas = new ArrayList<>();
        try {
            if (Files.exists(indexFile())) {
                JsonObject root = GSON.fromJson(Files.readString(indexFile(), StandardCharsets.UTF_8), JsonObject.class);
                if (root != null) {
                    if (root.has("notes")) {
                        for (JsonElement e : root.getAsJsonArray("notes")) {
                            Meta m = GSON.fromJson(e, Meta.class);
                            if (m != null && m.id != null && !m.id.isEmpty()) {
                                if (m.tags == null) m.tags = new ArrayList<>();
                                while (m.tags.size() > MAX_TAGS) m.tags.remove(m.tags.size() - 1);
                                m.trashed = false;
                                metas.add(m);
                            }
                        }
                    }
                    if (root.has("prefs")) {
                        Prefs p = GSON.fromJson(root.get("prefs"), Prefs.class);
                        if (p != null) {
                            if (p.tags == null) p.tags = new ArrayList<>();
                            prefs = p;
                        }
                    }
                }
            }
        } catch (IOException | RuntimeException e) {
            System.err.println("[Arsenal] couldn't read notes index: " + e);
        }
        List<Meta> seen = new ArrayList<>();
        for (Meta m : metas) {
            String base = m.title == null || m.title.isBlank() ? "Untitled" : m.title;
            String name = base;
            for (int i = 1; true; i++) {
                final String nm = name;
                if (seen.stream().noneMatch(o -> o.title.equalsIgnoreCase(nm))) break;
                name = base + " (" + i + ")";
            }
            m.title = name;
            seen.add(m);
        }
    }

    public static synchronized void saveIndex() {
        ensureLoaded();
        try {
            Files.createDirectories(dir());
            JsonObject root = new JsonObject();
            JsonArray arr = new JsonArray();
            for (Meta m : metas) arr.add(GSON.toJsonTree(m));
            root.add("notes", arr);
            root.add("prefs", GSON.toJsonTree(prefs));
            writeAtomic(indexFile(), GSON.toJson(root));
        } catch (IOException e) {
            System.err.println("[Arsenal] couldn't save notes index: " + e);
        }
    }

    private static void writeAtomic(Path file, String content) throws IOException {
        Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
        Files.writeString(tmp, content, StandardCharsets.UTF_8);
        Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
    }

    public static synchronized List<Meta> all() {
        ensureLoaded();
        return new ArrayList<>(metas);
    }

    public static synchronized int activeCount() {
        ensureLoaded();
        return metas.size();
    }

    public static synchronized Meta meta(String id) {
        ensureLoaded();
        for (Meta m : metas) if (m.id.equals(id)) return m;
        return null;
    }

    public static synchronized List<String> titles() {
        ensureLoaded();
        List<String> out = new ArrayList<>();
        for (Meta m : metas) if (!m.trashed) out.add(m.title);
        return out;
    }

    public static synchronized Meta find(String name) {
        ensureLoaded();
        String q = name.trim().toLowerCase(Locale.ROOT);
        for (Meta m : metas) if (!m.trashed && m.title.toLowerCase(Locale.ROOT).equals(q)) return m;
        Meta only = null;
        int hits = 0;
        for (Meta m : metas) {
            if (!m.trashed && m.title.toLowerCase(Locale.ROOT).startsWith(q)) {
                only = m;
                hits++;
            }
        }
        if (hits == 1) return only;
        hits = 0;
        for (Meta m : metas) {
            if (!m.trashed && m.title.toLowerCase(Locale.ROOT).contains(q)) {
                only = m;
                hits++;
            }
        }
        return hits == 1 ? only : null;
    }

    public static synchronized List<String> allTags() {
        ensureLoaded();
        List<String> out = new ArrayList<>();
        for (Meta m : metas) for (String t : m.tags) if (!out.contains(t)) out.add(t);
        out.sort(String.CASE_INSENSITIVE_ORDER);
        return out;
    }

    public static synchronized String uniqueName(String base, String exceptId) {
        ensureLoaded();
        String b = base == null || base.isBlank() ? "Untitled" : base.strip();
        String name = b;
        for (int i = 1; taken(name, exceptId); i++) name = b + " (" + i + ")";
        return name;
    }

    public static synchronized boolean taken(String name, String exceptId) {
        ensureLoaded();
        for (Meta m : metas) if (!m.id.equals(exceptId) && m.title.equalsIgnoreCase(name.strip())) return true;
        return false;
    }

    public static synchronized Note create(String title) {
        ensureLoaded();
        if (activeCount() >= MAX_NOTES) return null;
        Note n = new Note();
        n.meta = new Meta();
        n.meta.id = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        n.meta.title = uniqueName(title, null);
        n.meta.created = n.meta.edited = System.currentTimeMillis();
        n.meta.order = metas.size();
        n.pages.add(new Pg());
        metas.add(n.meta);
        save(n);
        return n;
    }

    public static synchronized Note load(String id) {
        ensureLoaded();
        Meta m = meta(id);
        if (m == null) return null;
        Note n = new Note();
        n.meta = m;
        try {
            if (Files.exists(noteFile(id))) {
                JsonObject o = GSON.fromJson(Files.readString(noteFile(id), StandardCharsets.UTF_8), JsonObject.class);
                if (o != null && o.has("pages")) {
                    for (JsonElement e : o.getAsJsonArray("pages")) {
                        Pg p = GSON.fromJson(e, Pg.class);
                        if (p != null) n.pages.add(p);
                    }
                }
                if (o != null && o.has("chapters")) {
                    for (JsonElement e : o.getAsJsonArray("chapters")) {
                        Chapter c = GSON.fromJson(e, Chapter.class);
                        if (c != null) n.chapters.add(c);
                    }
                }
            }
        } catch (IOException | RuntimeException e) {
            System.err.println("[Arsenal] couldn't read note " + id + ": " + e);
        }
        if (n.pages.isEmpty()) n.pages.add(new Pg());
        while (n.pages.size() > MAX_PAGES) n.pages.remove(n.pages.size() - 1);
        return n;
    }

    public static synchronized void save(Note n) {
        ensureLoaded();
        try {
            Files.createDirectories(dir());
            JsonObject o = new JsonObject();
            o.add("pages", COMPACT.toJsonTree(n.pages));
            o.add("chapters", COMPACT.toJsonTree(n.chapters));
            writeAtomic(noteFile(n.meta.id), COMPACT.toJson(o));
            n.meta.pages = n.pages.size();
            n.meta.edited = System.currentTimeMillis();
            StringBuilder s = new StringBuilder(n.meta.title).append('\n');
            for (String t : n.meta.tags) s.append(t).append(' ');
            for (Pg p : n.pages) {
                s.append('\n').append(p.title).append('\n').append(NoteText.strip(p.text));
                if (s.length() > 30000) break;
            }
            n.meta.search = s.toString().toLowerCase(Locale.ROOT);
            saveIndex();
        } catch (IOException e) {
            System.err.println("[Arsenal] couldn't save note " + n.meta.id + ": " + e);
        }
    }

    public static synchronized Note duplicate(Note src) {
        Note n = create(src.meta.title + " (copy)");
        if (n == null) return null;
        n.meta.tags = new ArrayList<>(src.meta.tags);
        n.meta.color = src.meta.color;
        n.pages.clear();
        for (Pg p : src.pages) {
            Pg c = new Pg();
            c.title = p.title;
            c.text = p.text;
            n.pages.add(c);
        }
        for (Chapter c : src.chapters) {
            Chapter d = new Chapter();
            d.name = c.name;
            d.page = c.page;
            n.chapters.add(d);
        }
        save(n);
        return n;
    }

    public static synchronized String rename(Meta m, String wanted) {
        m.title = uniqueName(wanted, m.id);
        saveIndex();
        return m.title;
    }

    public static synchronized void deleteForever(String id) {
        ensureLoaded();
        metas.removeIf(m -> m.id.equals(id));
        try {
            Files.deleteIfExists(noteFile(id));
        } catch (IOException ignored) {
        }
        saveIndex();
    }

    private static String safeName(String s) {
        String n = s.replaceAll("[^A-Za-z0-9 _\\-]", "").trim();
        return n.isEmpty() ? "note" : n;
    }

    public static String toText(Note n) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < n.pages.size(); i++) {
            Pg p = n.pages.get(i);
            s.append("=== Page ").append(i + 1);
            if (!p.title.isBlank()) s.append(": ").append(p.title);
            s.append(" ===\n").append(NoteText.strip(p.text)).append("\n\n");
        }
        return s.toString();
    }

    public static int importFiles(List<Path> files) {
        int made = 0;
        for (Path p : files) {
            try {
                String name = p.getFileName().toString();
                if (name.toLowerCase(Locale.ROOT).endsWith(".txt")) name = name.substring(0, name.length() - 4);
                Note n = create(name);
                if (n == null) break;
                fill(n, Files.readString(p, StandardCharsets.UTF_8));
                save(n);
                made++;
            } catch (IOException | RuntimeException e) {
                System.err.println("[Arsenal] couldn't import " + p + ": " + e);
            }
        }
        return made;
    }

    private static void fill(Note n, String raw) {
        n.pages.clear();
        String text = raw.replace("\r\n", "\n").replace('§', ' ');
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?m)^=== Page \\d+(?:: (.*?))? ===$").matcher(text);
        List<int[]> marks = new ArrayList<>();
        List<String> titles = new ArrayList<>();
        while (m.find()) {
            marks.add(new int[]{m.start(), m.end()});
            titles.add(m.group(1) == null ? "" : m.group(1));
        }
        if (marks.isEmpty()) {
            Pg p = new Pg();
            p.text = text.strip();
            n.pages.add(p);
        } else {
            for (int i = 0; i < marks.size() && n.pages.size() < MAX_PAGES; i++) {
                int end = i + 1 < marks.size() ? marks.get(i + 1)[0] : text.length();
                Pg p = new Pg();
                p.title = titles.get(i);
                p.text = text.substring(marks.get(i)[1], end).strip();
                n.pages.add(p);
            }
        }
        NoteText.reflowAll(n);
    }
}
