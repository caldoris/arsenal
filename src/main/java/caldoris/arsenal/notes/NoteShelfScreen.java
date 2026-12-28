package caldoris.arsenal.notes;

import caldoris.arsenal.notes.NoteStore.Meta;
import caldoris.arsenal.notes.NoteStore.Note;
import caldoris.arsenal.panel.Gfx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.sdl.SDLMouse;
import org.lwjgl.sdl.SDLScancode;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class NoteShelfScreen extends Screen {
    private static final int ROW_H = 36;
    private static final int[] COLORS = NoteLook.LABELS;
    private static final int CREAM = 0xFFF4EBD3;

    private EditBox search, prompt;
    private List<Meta> shown = new ArrayList<>();
    private String selected = null;
    private int scroll = 0;
    private String status = "";
    private long statusUntil = 0;
    private boolean draggingBar = false;

    private String confirmId = null;
    private String promptKind = null;
    private String promptError = "";

    private String pressId = null;
    private double pressY;
    private boolean reordering = false;
    private long lastEdgeScroll = 0;

    private int lx, lw, listTop, listBottom;

    private static final class Btn {
        String id, text;
        int x, y, w, h = 20;
    }

    private final List<Btn> btns = new ArrayList<>();

    private static final class Item {
        String id, label;
        boolean colors;
    }

    private final List<Item> menu = new ArrayList<>();
    private boolean menuOpen = false;
    private int menuX, menuY, menuW = 120;
    private String menuFor = "";

    public NoteShelfScreen() {
        super(Component.literal("Notes"));
    }

    private void say(String s) {
        status = s;
        statusUntil = System.currentTimeMillis() + 4000;
    }

    @Override
    protected void init() {
        super.init();
        btns.clear();
        int cw = font.width("100 / 100 notes") + 14;
        lw = Math.max(200, Math.min(330, Math.min(this.width - 16, this.width - 2 * cw)));
        lx = (this.width - lw) / 2;

        String prev = search == null ? "" : search.getValue();
        search = new EditBox(font, lx, 24, lw - 142, 20, Component.literal("Search"));
        search.setHint(Component.literal("Search notes..."));
        search.setValue(prev);
        search.setResponder(t -> {
            scroll = 0;
            refresh();
        });
        addRenderableWidget(search);
        add("sort", "Sort ▾", lx + lw - 138, 24, 68);
        add("tags", "Tags ▾", lx + lw - 68, 24, 68);

        int r1 = this.height - 52, r2 = this.height - 28;
        int half = (lw - 4) / 2;
        add("open", "Open Note", lx, r1, half);
        add("new", "New Note", lx + half + 4, r1, lw - half - 4);
        int q = (lw - 12) / 4;
        add("edit", "Edit Details", lx, r2, q);
        add("delete", "Delete", lx + q + 4, r2, q);
        add("import", "Import...", lx + (q + 4) * 2, r2, q);
        add("done", "Done", lx + (q + 4) * 3, r2, lw - (q + 4) * 3);

        listTop = 52;
        listBottom = this.height - 66;

        prompt = new EditBox(font, this.width / 2 - 100, this.height / 2 - 4, 200, 20, Component.literal("Prompt"));
        prompt.setMaxLength(30);
        prompt.visible = false;
        addRenderableWidget(prompt);
        promptKind = null;
        confirmId = null;

        refresh();
    }

    private Btn add(String id, String text, int x, int y, int w) {
        Btn b = new Btn();
        b.id = id;
        b.text = text;
        b.x = x;
        b.y = y;
        b.w = w;
        btns.add(b);
        return b;
    }

    private void refresh() {
        String q = search == null ? "" : search.getValue().trim().toLowerCase(Locale.ROOT);
        shown = new ArrayList<>();
        for (Meta m : NoteStore.all()) {
            if (filtering() && !matchesTags(m)) continue;
            if (!q.isEmpty()) {
                String hay = (m.title + "\n" + String.join(" ", m.tags) + "\n" + m.search).toLowerCase(Locale.ROOT);
                if (!hay.contains(q)) continue;
            }
            shown.add(m);
        }
        Comparator<Meta> cmp = switch (NoteStore.prefs.sort) {
            case "name" -> Comparator.comparing((Meta m) -> m.title.toLowerCase(Locale.ROOT));
            case "created" -> Comparator.comparingLong((Meta m) -> m.created).reversed();
            case "manual" -> Comparator.comparingInt((Meta m) -> m.order);
            default -> Comparator.comparingLong((Meta m) -> m.edited).reversed();
        };
        shown.sort(Comparator.comparing((Meta m) -> !m.pinned).thenComparing(cmp));
        if (selected != null && shown.stream().noneMatch(m -> m.id.equals(selected))) selected = null;
        clampScroll();
    }

    private boolean filtering() {
        return NoteStore.prefs.noTags || !NoteStore.prefs.tags.isEmpty();
    }

    private boolean matchesTags(Meta m) {
        if (NoteStore.prefs.noTags && m.tags.isEmpty()) return true;
        for (String t : m.tags) if (NoteStore.prefs.tags.contains(t)) return true;
        return false;
    }

    private int visibleRows() {
        return Math.max(1, (listBottom - listTop) / ROW_H);
    }

    private void clampScroll() {
        scroll = Math.max(0, Math.min(Math.max(0, shown.size() - visibleRows()), scroll));
    }

    private Meta sel() {
        return selected == null ? null : NoteStore.meta(selected);
    }

    private boolean dialogOpen() {
        return confirmId != null || promptKind != null;
    }

    private Item item(String id, String label) {
        Item i = new Item();
        i.id = id;
        i.label = label;
        menu.add(i);
        return i;
    }

    private void openMenu(String forWhat, int x, int y) {
        menu.clear();
        menuFor = forWhat;
        switch (forWhat) {
            case "sort" -> {
                item("sort:edited", "Date edited");
                item("sort:created", "Date created");
                item("sort:name", "Name");
                item("sort:manual", "Manual order");
            }
            case "tags" -> {
                item("tagclear", "Show all notes");
                item("tagf:", "No tags");
                for (String t : NoteStore.allTags()) item("tagf:" + t, "#" + t);
            }
            default -> {
                Meta m = sel();
                if (m == null) return;
                item("rename", "Rename...");
                item("dup", "Duplicate");
                item("pin", m.pinned ? "Unpin" : "Pin to top");
                item("export", "Export as .txt...");
                item("addtag", m.tags.size() >= NoteStore.MAX_TAGS ? "Add tag (limit " + NoteStore.MAX_TAGS + ")" : "Add tag...");
                for (String t : m.tags) item("deltag:" + t, "Remove #" + t);
                item("colors", "").colors = true;
                item("delete", "Delete...");
            }
        }
        menuW = 120;
        for (Item i : menu) if (!i.colors) menuW = Math.max(menuW, font.width(i.label) + 16);
        int h = menuHeight();
        menuX = Math.max(2, Math.min(x, this.width - menuW - 2));
        menuY = Math.max(2, Math.min(y, this.height - h - 2));
        menuOpen = true;
    }

    private int menuHeight() {
        int h = 4;
        for (Item i : menu) h += i.colors ? 16 : 13;
        return h;
    }

    private void drawMenu(GuiGraphicsExtractor g, int mx, int my) {
        int h = menuHeight();
        NoteLook.box(g, menuX + 3, menuY + 3, menuX + menuW - 3, menuY + h - 3);
        int y = menuY + 2;
        for (Item i : menu) {
            if (i.colors) {
                Meta m = sel();
                for (int k = 0; k < COLORS.length; k++) {
                    int sx = menuX + 6 + k * 12;
                    boolean cur = m != null && m.color == k;
                    g.fill(sx - 1, y + 1, sx + 10, y + 12, cur ? 0xFFFFD84A : 0xFF3A3A3A);
                    if (k == 0) {
                        g.fill(sx, y + 2, sx + 9, y + 11, 0xFF99452E);
                        g.text(font, "x", sx + 2, y + 2, 0xFFF4EBD3, false);
                    } else g.fill(sx, y + 2, sx + 9, y + 11, COLORS[k]);
                    if (Gfx.in(mx, my, sx - 1, y + 1, 11, 11)) g.fill(sx, y + 2, sx + 9, y + 11, 0x50FFFFFF);
                }
                y += 16;
                continue;
            }
            if (Gfx.in(mx, my, menuX + 2, y, menuW - 4, 13)) g.fill(menuX + 2, y, menuX + menuW - 2, y + 13, 0x50FFFFFF);
            boolean cur = menuFor.equals("sort") && i.id.equals("sort:" + NoteStore.prefs.sort);
            String mark = "";
            if (menuFor.equals("tags") && i.id.startsWith("tagf:")) {
                String t = i.id.substring(5);
                boolean on = t.isEmpty() ? NoteStore.prefs.noTags : NoteStore.prefs.tags.contains(t);
                mark = on ? "[x] " : "[ ] ";
            }
            g.text(font, (cur ? "• " : "") + mark + i.label, menuX + 6, y + 3, 0xFFFFFFFF, true);
            y += 13;
        }
    }

    private boolean menuClick(double mx, double my) {
        if (!Gfx.in(mx, my, menuX, menuY, menuW, menuHeight())) return false;
        int y = menuY + 2;
        for (Item i : menu) {
            if (i.colors) {
                for (int k = 0; k < COLORS.length; k++) {
                    int sx = menuX + 6 + k * 12;
                    if (Gfx.in(mx, my, sx - 1, y + 1, 11, 11)) {
                        Meta m = sel();
                        if (m != null) {
                            m.color = k;
                            NoteStore.saveIndex();
                        }
                        menuOpen = false;
                        return true;
                    }
                }
                y += 16;
                continue;
            }
            if (Gfx.in(mx, my, menuX + 2, y, menuW - 4, 13)) {
                if (!menuFor.equals("tags")) menuOpen = false;
                run(i.id);
                return true;
            }
            y += 13;
        }
        return true;
    }

    private void drawBook(GuiGraphicsExtractor g, int x, int y, int color) {
        int c = NoteLook.cover(color);
        g.fill(x, y + 1, x + 24, y + 29, 0xFF000000);
        g.fill(x + 1, y, x + 23, y + 30, 0xFF000000);
        g.fill(x + 1, y + 1, x + 23, y + 29, NoteLook.shade(c, 0.85));
        g.fill(x + 1, y + 1, x + 6, y + 29, NoteLook.shade(c, 0.6));
        g.fill(x + 6, y + 1, x + 7, y + 29, NoteLook.shade(c, 1.2));
        g.fill(x + 1, y + 1, x + 23, y + 2, NoteLook.shade(c, 1.2));
        g.fill(x + 10, y + 8, x + 20, y + 10, CREAM);
        g.fill(x + 10, y + 12, x + 18, y + 13, NoteLook.shade(c, 1.35));
        g.fill(x + 22, y + 3, x + 24, y + 27, 0xFFD9C9A3);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float a) {
        super.extractBackground(g, mx, my, a);
        boolean free = !menuOpen && !dialogOpen();

        g.fill(lx, listTop, lx + lw, listBottom, 0x90000000);

        if (draggingBar) {
            if (Gfx.leftDown()) scroll = Gfx.scrollFromMouse(my, listTop, listBottom - listTop, visibleRows(), shown.size());
            else draggingBar = false;
        }
        if (pressId != null) trackDrag(my);

        SimpleDateFormat df = new SimpleDateFormat("MMM d, yyyy");
        g.enableScissor(lx, listTop, lx + lw, listBottom);
        for (int r = 0; r <= visibleRows() && scroll + r < shown.size(); r++) {
            Meta m = shown.get(scroll + r);
            int y = listTop + r * ROW_H;
            boolean isSel = m.id.equals(selected);
            boolean hover = free && Gfx.in(mx, my, lx, y, lw - 8, ROW_H) && my >= listTop && my < listBottom;
            if (isSel) {
                g.fill(lx + 1, y + 1, lx + lw - 9, y + ROW_H - 1, 0xFFF4EBD3);
                g.fill(lx + 2, y + 2, lx + lw - 10, y + ROW_H - 2, 0xFF000000);
            } else if (hover) g.fill(lx + 2, y + 2, lx + lw - 10, y + ROW_H - 2, 0x30F4EBD3);
            drawBook(g, lx + 8, y + 3, m.color);
            String title = (m.pinned ? "★ " : "") + m.title;
            g.text(font, font.plainSubstrByWidth(title, lw - 60), lx + 40, y + 4, 0xFFFFFFFF, true);
            String l2 = m.pages + (m.pages == 1 ? " page" : " pages") + " · edited " + df.format(new Date(m.edited)) + (m.locked ? " · locked" : "");
            g.text(font, font.plainSubstrByWidth(l2, lw - 60), lx + 40, y + 15, 0xFFA0A0A0, false);
            StringBuilder l3 = new StringBuilder();
            for (String t : m.tags) l3.append("#").append(t).append(' ');
            if (l3.length() == 0) l3.append("No tags");
            g.text(font, font.plainSubstrByWidth(l3.toString(), lw - 60), lx + 40, y + 25, 0xFF707070, false);
        }
        if (reordering) {
            int ti = dropIndex(my);
            int ly = listTop + (ti - scroll) * ROW_H;
            g.fill(lx + 4, ly - 1, lx + lw - 10, ly + 1, CREAM);
            Meta dm = NoteStore.meta(pressId);
            if (dm != null) {
                int gy = (int) my - ROW_H / 2;
                g.fill(lx + 2, gy, lx + lw - 10, gy + ROW_H - 2, 0x90F4EBD3);
                g.text(font, font.plainSubstrByWidth(dm.title, lw - 60), lx + 40, gy + 12, 0xFF000000, false);
            }
        }
        g.disableScissor();
        if (shown.isEmpty()) {
            String t = search.getValue().isBlank() && !filtering() ? "No notes yet. Press New Note." : "Nothing matches.";
            g.text(font, t, (this.width - font.width(t)) / 2, listTop + 20, 0xFFA0A0A0, true);
        }
        if (shown.size() > visibleRows()) {
            int th = listBottom - listTop;
            int thumbH = Math.max(12, th * visibleRows() / shown.size());
            int thumbY = listTop + (th - thumbH) * scroll / Math.max(1, shown.size() - visibleRows());
            g.fill(lx + lw - 6, thumbY, lx + lw - 1, thumbY + thumbH, 0xFF8B8B8B);
            g.fill(lx + lw - 6, thumbY, lx + lw - 2, thumbY + 1, 0xFFC6C6C6);
            g.fill(lx + lw - 6, thumbY, lx + lw - 5, thumbY + thumbH, 0xFFC6C6C6);
        }

        Meta s = sel();
        for (Btn b : btns) {
            boolean needs = b.id.equals("open") || b.id.equals("edit") || b.id.equals("delete");
            boolean enabled = !needs || s != null;
            boolean on = (b.id.equals("tags") && filtering()) || (menuOpen && menuFor.equals(b.id));
            NoteLook.button(g, font, b.text, b.x, b.y, b.w, b.h, free && enabled && Gfx.in(mx, my, b.x, b.y, b.w, b.h), on, enabled);
        }

        g.text(font, "Select Note", (this.width - font.width("Select Note")) / 2, 10, 0xFFFFFFFF, true);
        String c = NoteStore.activeCount() + " / " + NoteStore.MAX_NOTES + " notes";
        g.text(font, c, 6, this.height - 12, 0xFFA0A0A0, true);
        if (System.currentTimeMillis() < statusUntil) g.text(font, status, (this.width - font.width(status)) / 2, listBottom + 5, 0xFF00AAAA, true);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        super.extractRenderState(g, mx, my, delta);
        if (dialogOpen()) {
            NoteLook.dim(g, this.width, this.height);
            int cx = this.width / 2, cy = this.height / 2;
            Meta s = sel();
            if (confirmId != null && s != null) {
                center(g, "Delete this note?", cx, cy - 36, 0xFFFFFFFF);
                center(g, font.plainSubstrByWidth("'" + s.title + "' will be lost forever.", 260), cx, cy - 22, 0xFFAAAAAA);
                dialogButtons(g, mx, my, "Delete", "Cancel", cy + 4);
            } else if (promptKind != null) {
                center(g, switch (promptKind) {
                    case "new" -> "Name your new note";
                    case "rename" -> "Rename note";
                    default -> "Add a tag (up to " + NoteStore.MAX_TAGS + " per note)";
                }, cx, cy - 40, 0xFFFFFFFF);
                prompt.setX(cx - 100);
                prompt.setY(cy - 26);
                prompt.setWidth(200);
                prompt.extractRenderState(g, mx, my, delta);
                if (!promptError.isEmpty()) center(g, promptError, cx, cy - 2, 0xFF00AAAA);
                dialogButtons(g, mx, my, promptKind.equals("new") ? "Create" : "Done", "Cancel", cy + 10);
            }
            return;
        }
        if (menuOpen) {
            drawMenu(g, mx, my);
            return;
        }
        String tip = null;
        for (Btn b : btns) {
            if (!Gfx.in(mx, my, b.x, b.y, b.w, b.h)) continue;
            tip = switch (b.id) {
                case "sort" -> "Choose how notes are ordered";
                case "tags" -> "Show only notes with certain tags,\nor notes without any";
                case "edit" -> "Rename, tags, colour, pin,\nduplicate and export";
                case "import" -> "Import .txt files as new notes\nOpens a file window";
                default -> null;
            };
        }
        if (tip != null) NoteLook.tooltip(g, font, tip, mx, my, this.width, this.height);
    }

    private void center(GuiGraphicsExtractor g, String t, int cx, int y, int color) {
        g.text(font, t, cx - font.width(t) / 2, y, color, true);
    }

    private int[] dialogBtn(int i, int y) {
        return new int[]{this.width / 2 - 104 + i * 108, y, 100, 20};
    }

    private void dialogButtons(GuiGraphicsExtractor g, int mx, int my, String a, String b, int y) {
        int[] r1 = dialogBtn(0, y), r2 = dialogBtn(1, y);
        NoteLook.button(g, font, a, r1[0], r1[1], r1[2], r1[3], Gfx.in(mx, my, r1[0], r1[1], r1[2], r1[3]), false, true);
        NoteLook.button(g, font, b, r2[0], r2[1], r2[2], r2[3], Gfx.in(mx, my, r2[0], r2[1], r2[2], r2[3]), false, true);
    }

    private boolean manual() {
        return "manual".equals(NoteStore.prefs.sort);
    }

    private int dropIndex(double my) {
        int i = scroll + (int) Math.round((my - listTop) / (double) ROW_H);
        return Math.max(0, Math.min(shown.size(), i));
    }

    private void trackDrag(double my) {
        if (!Gfx.leftDown()) {
            if (reordering) dropAt(dropIndex(my));
            pressId = null;
            reordering = false;
            return;
        }
        if (!reordering && manual() && Math.abs(my - pressY) > 5) reordering = true;
        if (reordering) {
            long now = System.currentTimeMillis();
            if (now - lastEdgeScroll > 110) {
                if (my < listTop + 10) scroll--;
                else if (my > listBottom - 10) scroll++;
                else return;
                lastEdgeScroll = now;
                clampScroll();
            }
        }
    }

    private void dropAt(int index) {
        Meta moving = NoteStore.meta(pressId);
        if (moving == null) return;
        Meta before = index < shown.size() ? shown.get(index) : null;
        if (before == moving) return;
        List<Meta> all = new ArrayList<>(NoteStore.all());
        all.sort(Comparator.comparingInt((Meta m) -> m.order));
        all.remove(moving);
        int at = before == null ? all.size() : Math.max(0, all.indexOf(before));
        all.add(at, moving);
        for (int i = 0; i < all.size(); i++) all.get(i).order = i;
        NoteStore.saveIndex();
        refresh();
    }

    private void run(String id) {
        Meta s = sel();
        if (id.startsWith("sort:")) {
            NoteStore.prefs.sort = id.substring(5);
            NoteStore.saveIndex();
            refresh();
            return;
        }
        if (id.startsWith("tagf:")) {
            String t = id.substring(5);
            if (t.isEmpty()) NoteStore.prefs.noTags = !NoteStore.prefs.noTags;
            else if (!NoteStore.prefs.tags.remove(t)) NoteStore.prefs.tags.add(t);
            NoteStore.saveIndex();
            scroll = 0;
            refresh();
            return;
        }
        if (id.startsWith("deltag:") && s != null) {
            s.tags.remove(id.substring(7));
            NoteStore.saveIndex();
            return;
        }
        switch (id) {
            case "new" -> {
                if (NoteStore.activeCount() >= NoteStore.MAX_NOTES) {
                    say("You already have " + NoteStore.MAX_NOTES + " notes.");
                    return;
                }
                startPrompt("new", null);
            }
            case "import" -> NoteFiles.openText(files -> {
                int k = NoteStore.importFiles(files);
                say(k == 0 ? "Nothing was imported" : "Imported " + k + (k == 1 ? " note" : " notes"));
                refresh();
            }, this::say);
            case "export" -> {
                Note n = s == null ? null : NoteStore.load(s.id);
                if (n != null) NoteFiles.saveText(n.meta.title, NoteStore.toText(n), this::say);
            }
            case "done" -> onClose();
            case "open" -> openNote(s);
            case "edit" -> {
                if (s != null) openMenu("note", menuAnchorX(), menuAnchorY());
            }
            case "rename" -> startPrompt(id, s);
            case "addtag" -> {
                if (s != null && s.tags.size() >= NoteStore.MAX_TAGS) say("A note can have up to " + NoteStore.MAX_TAGS + " tags.");
                else startPrompt(id, s);
            }
            case "dup" -> {
                Note n = s == null ? null : NoteStore.load(s.id);
                Note d = n == null ? null : NoteStore.duplicate(n);
                say(d == null ? "You already have " + NoteStore.MAX_NOTES + " notes." : "Duplicated");
                refresh();
            }
            case "pin" -> {
                if (s != null) s.pinned = !s.pinned;
                NoteStore.saveIndex();
                refresh();
            }
            case "delete" -> {
                if (s != null) confirmId = s.id;
            }
            case "delete!" -> {
                if (s == null || !s.id.equals(confirmId)) return;
                NoteStore.deleteForever(s.id);
                confirmId = null;
                selected = null;
                refresh();
            }
            default -> {
            }
        }
    }

    private int menuAnchorX() {
        for (Btn b : btns) if (b.id.equals("edit")) return b.x;
        return lx;
    }

    private int menuAnchorY() {
        return this.height - 28 - menuHeightGuess();
    }

    private int menuHeightGuess() {
        return 170;
    }

    private void startPrompt(String kind, Meta s) {
        if (s == null && !kind.equals("new")) return;
        promptKind = kind;
        promptError = "";
        prompt.visible = true;
        prompt.setHint(Component.literal(kind.equals("new") ? NoteStore.uniqueName("Untitled", null) : ""));
        prompt.setValue(kind.equals("rename") ? s.title : "");
        setFocused(prompt);
        prompt.setFocused(true);
    }

    private void endPrompt(boolean apply) {
        Meta s = sel();
        if (apply && promptKind != null) {
            String t = prompt.getValue().trim();
            switch (promptKind) {
                case "new" -> {
                    if (!t.isEmpty() && NoteStore.taken(t, null)) {
                        promptError = "There is already a note called '" + t + "'.";
                        return;
                    }
                    Note n = NoteStore.create(t);
                    if (n == null) {
                        say("You already have " + NoteStore.MAX_NOTES + " notes.");
                    } else {
                        closePrompt();
                        Minecraft.getInstance().setScreenAndShow(new NoteEditorScreen(n, new NoteShelfScreen()));
                        return;
                    }
                }
                case "rename" -> {
                    if (s != null && !t.isEmpty() && !t.equals(s.title)) {
                        if (NoteStore.taken(t, s.id)) {
                            promptError = "There is already a note called '" + t + "'.";
                            return;
                        }
                        NoteStore.rename(s, t);
                        Note n = NoteStore.load(s.id);
                        if (n != null) NoteStore.save(n);
                    }
                }
                default -> {
                    t = t.replace("#", "").replace(' ', '_');
                    if (s != null && !t.isEmpty() && !s.tags.contains(t)) {
                        if (s.tags.size() >= NoteStore.MAX_TAGS) {
                            promptError = "A note can have up to " + NoteStore.MAX_TAGS + " tags.";
                            return;
                        }
                        s.tags.add(t);
                    }
                }
            }
            NoteStore.saveIndex();
        }
        closePrompt();
        refresh();
    }

    private void closePrompt() {
        promptKind = null;
        promptError = "";
        prompt.visible = false;
        setFocused(null);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        int btn = event.button();

        if (dialogOpen()) {
            if (btn == SDLMouse.SDL_BUTTON_LEFT) {
                int cy = this.height / 2;
                int by = confirmId != null ? cy + 4 : cy + 10;
                int[] ok = dialogBtn(0, by), no = dialogBtn(1, by);
                if (Gfx.in(mx, my, ok[0], ok[1], ok[2], ok[3])) {
                    if (confirmId != null) run("delete!");
                    else endPrompt(true);
                    return true;
                }
                if (Gfx.in(mx, my, no[0], no[1], no[2], no[3])) {
                    if (confirmId != null) confirmId = null;
                    else endPrompt(false);
                    return true;
                }
            }
            if (promptKind != null && prompt.isMouseOver(mx, my)) return super.mouseClicked(event, doubleClick);
            return true;
        }
        if (menuOpen) {
            if (btn == SDLMouse.SDL_BUTTON_LEFT && menuClick(mx, my)) return true;
            boolean wasTags = menuFor.equals("tags");
            menuOpen = false;
            if (wasTags && btn == SDLMouse.SDL_BUTTON_LEFT) {
                for (Btn b : btns) if (b.id.equals("tags") && Gfx.in(mx, my, b.x, b.y, b.w, b.h)) return true;
            }
            return true;
        }
        if (super.mouseClicked(event, doubleClick)) return true;

        if (btn == SDLMouse.SDL_BUTTON_LEFT) {
            Meta s = sel();
            for (Btn b : btns) {
                if (!Gfx.in(mx, my, b.x, b.y, b.w, b.h)) continue;
                setFocused(null);
                boolean needs = b.id.equals("open") || b.id.equals("edit") || b.id.equals("delete");
                if (needs && s == null) return true;
                if (b.id.equals("sort") || b.id.equals("tags")) openMenu(b.id, b.x, b.y + b.h + 1);
                else run(b.id);
                return true;
            }
            if (Gfx.in(mx, my, lx + lw - 7, listTop, 7, listBottom - listTop)) {
                draggingBar = true;
                scroll = Gfx.scrollFromMouse(my, listTop, listBottom - listTop, visibleRows(), shown.size());
                return true;
            }
        }
        if ((btn == SDLMouse.SDL_BUTTON_LEFT || btn == SDLMouse.SDL_BUTTON_RIGHT) && Gfx.in(mx, my, lx, listTop, lw - 8, listBottom - listTop)) {
            int i = scroll + (int) ((my - listTop) / ROW_H);
            if (i >= 0 && i < shown.size()) {
                Meta m = shown.get(i);
                setFocused(null);
                boolean again = m.id.equals(selected);
                selected = m.id;
                if (btn == SDLMouse.SDL_BUTTON_RIGHT) openMenu("note", (int) mx, (int) my);
                else if (doubleClick && again) openNote(m);
                else if (btn == SDLMouse.SDL_BUTTON_LEFT) {
                    pressId = m.id;
                    pressY = my;
                    reordering = false;
                }
                return true;
            }
        }
        setFocused(null);
        return false;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        if (menuOpen || dialogOpen()) return true;
        if (super.mouseScrolled(mx, my, h, v)) return true;
        scroll -= (int) Math.signum(v);
        clampScroll();
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (key == SDLScancode.SDL_SCANCODE_ESCAPE) {
            if (menuOpen) {
                menuOpen = false;
                return true;
            }
            if (confirmId != null) {
                confirmId = null;
                return true;
            }
            if (promptKind != null) {
                endPrompt(false);
                return true;
            }
            if (getFocused() != null) {
                setFocused(null);
                return true;
            }
        }
        if (promptKind != null) {
            if (key == SDLScancode.SDL_SCANCODE_RETURN || key == SDLScancode.SDL_SCANCODE_KP_ENTER) {
                endPrompt(true);
                return true;
            }
            return super.keyPressed(event);
        }
        if (confirmId != null) return true;
        if (getFocused() == null) {
            if (key == SDLScancode.SDL_SCANCODE_DOWN || key == SDLScancode.SDL_SCANCODE_UP) {
                int i = -1;
                for (int k = 0; k < shown.size(); k++) if (shown.get(k).id.equals(selected)) i = k;
                i = Math.max(0, Math.min(shown.size() - 1, i + (key == SDLScancode.SDL_SCANCODE_DOWN ? 1 : -1)));
                if (!shown.isEmpty()) {
                    selected = shown.get(i).id;
                    if (i < scroll) scroll = i;
                    else if (i >= scroll + visibleRows()) scroll = i - visibleRows() + 1;
                }
                return true;
            }
            if (selected != null) {
                if (key == SDLScancode.SDL_SCANCODE_RETURN || key == SDLScancode.SDL_SCANCODE_KP_ENTER) {
                    openNote(sel());
                    return true;
                }
                if (key == SDLScancode.SDL_SCANCODE_DELETE) {
                    run("delete");
                    return true;
                }
            }
        }
        return super.keyPressed(event);
    }

    private void openNote(Meta m) {
        if (m == null) return;
        Note n = NoteStore.load(m.id);
        if (n == null) {
            say("Couldn't read that note.");
            return;
        }
        Minecraft.getInstance().setScreenAndShow(new NoteEditorScreen(n, new NoteShelfScreen()));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
