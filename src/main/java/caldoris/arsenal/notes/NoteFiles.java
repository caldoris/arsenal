package caldoris.arsenal.notes;

import net.minecraft.client.Minecraft;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;

import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

final class NoteFiles {
    private NoteFiles() {}

    private static Class<?> tiny() {
        try {
            return Class.forName("org.lwjgl.util.tinyfd.TinyFileDialogs");
        } catch (Throwable t) {
            return null;
        }
    }

    private static String pick(boolean save, String title, String start, boolean multiple) throws Exception {
        Class<?> c = tiny();
        if (c == null) throw new IllegalStateException("no file dialog available");
        try (MemoryStack st = MemoryStack.stackPush()) {
            PointerBuffer filters = st.mallocPointer(1);
            filters.put(st.UTF8("*.txt"));
            filters.flip();
            if (save) {
                Method m = c.getMethod("tinyfd_saveFileDialog", CharSequence.class, CharSequence.class, PointerBuffer.class, CharSequence.class);
                return (String) m.invoke(null, title, start, filters, "Text files (*.txt)");
            }
            Method m = c.getMethod("tinyfd_openFileDialog", CharSequence.class, CharSequence.class, PointerBuffer.class, CharSequence.class, boolean.class);
            return (String) m.invoke(null, title, start, filters, "Text files (*.txt)", multiple);
        }
    }

    private static String safe(String s) {
        String n = s.replaceAll("[^A-Za-z0-9 _\\-]", "").trim();
        return n.isEmpty() ? "note" : n;
    }

    static void saveText(String name, String content, Consumer<String> say) {
        Thread t = new Thread(() -> {
            String msg;
            try {
                Path start = NoteStore.exportDir();
                Files.createDirectories(start);
                String chosen;
                try {
                    chosen = pick(true, "Export note", start.resolve(safe(name) + ".txt").toString(), false);
                } catch (Throwable noDialog) {
                    Path f = start.resolve(safe(name) + ".txt");
                    Files.writeString(f, content, StandardCharsets.UTF_8);
                    msg = "Saved " + f.getFileName() + " in the notes/exports folder";
                    finish(say, msg);
                    return;
                }
                if (chosen == null) {
                    finish(say, "");
                    return;
                }
                Path f = Path.of(chosen);
                if (!f.getFileName().toString().toLowerCase().endsWith(".txt")) f = f.resolveSibling(f.getFileName() + ".txt");
                Files.writeString(f, content, StandardCharsets.UTF_8);
                msg = "Saved " + f.getFileName();
            } catch (Exception e) {
                msg = "Couldn't export: " + e.getMessage();
            }
            finish(say, msg);
        }, "arsenal-note-export");
        t.setDaemon(true);
        t.start();
    }

    static void openText(Consumer<List<Path>> done, Consumer<String> say) {
        Thread t = new Thread(() -> {
            List<Path> out = new ArrayList<>();
            String msg = "";
            try {
                Files.createDirectories(NoteStore.importDir());
                String chosen;
                try {
                    chosen = pick(false, "Import notes", NoteStore.importDir().toString() + java.io.File.separator, true);
                } catch (Throwable noDialog) {
                    try (var ds = Files.newDirectoryStream(NoteStore.importDir(), "*.txt")) {
                        for (Path p : ds) out.add(p);
                    }
                    chosen = null;
                    if (out.isEmpty()) msg = "No file window here: put .txt files in the notes/import folder";
                }
                if (chosen != null) {
                    for (String s : chosen.split("\\|")) if (!s.isBlank()) out.add(Path.of(s));
                }
            } catch (Exception e) {
                msg = "Couldn't import: " + e.getMessage();
            }
            final String m = msg;
            Minecraft.getInstance().execute(() -> {
                if (!out.isEmpty()) done.accept(out);
                else if (!m.isEmpty()) say.accept(m);
            });
        }, "arsenal-note-import");
        t.setDaemon(true);
        t.start();
    }

    private static void finish(Consumer<String> say, String msg) {
        if (msg.isEmpty()) return;
        Minecraft.getInstance().execute(() -> say.accept(msg));
    }
}
