package caldoris.arsenal.notes;

import caldoris.arsenal.Features;
import caldoris.arsenal.font.ChatFonts;
import caldoris.arsenal.notes.NoteStore.Chapter;
import caldoris.arsenal.notes.NoteStore.Note;
import caldoris.arsenal.notes.NoteStore.Pg;
import caldoris.arsenal.notes.NoteText.Ln;
import caldoris.arsenal.panel.ChatPanel;
import caldoris.arsenal.panel.FormatPage;
import caldoris.arsenal.panel.Gfx;
import caldoris.arsenal.unicode.UnicodeTableScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import org.lwjgl.sdl.SDLMouse;
import org.lwjgl.sdl.SDLScancode;
import caldoris.arsenal.util.Input;

import java.util.ArrayList;
import java.util.List;

public class NoteEditorScreen extends Screen {
    private static final Identifier BOOK = Identifier.fromNamespaceAndPath("arsenal", "textures/gui/notes/book.png");
    private static final Identifier PREV = sprite("previous_page"), PREV_H = sprite("previous_page_highlighted");
    private static final Identifier NEXT = sprite("next_page"), NEXT_H = sprite("next_page_highlighted");
    private static final Identifier INS = sprite("insert_empty_page_button"), INS_H = sprite("insert_empty_page_button_highlighted");
    private static final Identifier REM = sprite("remove_page_button"), REM_H = sprite("remove_page_button_highlighted");
    private static final Identifier EXP = sprite("export_book_button"), EXP_H = sprite("export_book_button_highlighted");

    private static Identifier sprite(String n) {
        return Identifier.fromNamespaceAndPath("arsenal", "notes/" + n);
    }

    static final int MAX_CHAPTERS = 5;
    private static final int BW = 295, BH = 180;
    private static final int TXL = 22, TXR = 159, TY = 23, TW = 114, LH = 9;
    private static final int INK = 0xFF7B593D, NUMBERS = 0xFFB59F7E, SELECT = 0xFF664488;

    private final Note note;
    private final Screen returnTo;

    private int cur = 0;
    private int c = 0;
    private int anchor = -1;
    private boolean dragging = false;

    private int leftIdx = 0;
    private String status = "";
    private long statusUntil = 0;
    private boolean dirty = false;
    private long lastSave = System.currentTimeMillis();

    private int bookX, bookY, rowY;

    private boolean titleEdit = false;
    private int tc = 0;

    private ChatPanel panel;
    private boolean panelOpen = false;

    private final List<String> ctxIds = new ArrayList<>();
    private int ctxX, ctxY;
    private boolean ctxOpen = false;

    private static final class Row {
        String id, label;
        int x, y, w, h = 20;
    }

    private final List<Row> row = new ArrayList<>();

    private static final class Snap {
        List<String[]> pages = new ArrayList<>();
        int cur, c;
    }

    private final java.util.ArrayDeque<Snap> undo = new java.util.ArrayDeque<>();
    private final java.util.ArrayDeque<Snap> redo = new java.util.ArrayDeque<>();
    private long lastTypeAt = 0;

    public NoteEditorScreen(Note note, Screen returnTo) {
        super(Component.literal("Note"));
        this.note = note;
        this.returnTo = returnTo;
        NoteText.reflowAll(note);
        while (note.chapters.size() > MAX_CHAPTERS) note.chapters.remove(note.chapters.size() - 1);
        this.cur = Math.max(0, Math.min(note.pages.size() - 1, note.meta.lastPage));
        this.leftIdx = (cur / 2) * 2;
        ChatPanel.pendingText = null;
    }

    private Pg pg() {
        return note.pages.get(cur);
    }

    private void say(String s) {
        status = s;
        statusUntil = System.currentTimeMillis() + 4000;
    }

    private boolean shift() {
        return Input.shiftDown();
    }

    private boolean ctrl() {
        return Input.ctrlDown() || Input.superDown();
    }

    private void markDirty() {
        dirty = true;
        note.meta.lastPage = cur;
    }

    private void save() {
        note.meta.lastPage = cur;
        NoteStore.save(note);
        dirty = false;
        lastSave = System.currentTimeMillis();
    }

    private void pageSound() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1f, 1f));
    }

    private boolean panelAllowed() {
        return !Features.isDisabled("symbols") || !Features.isDisabled("fonts") || !Features.isDisabled("unicodetable");
    }

    static char codeOf(String id) {
        return switch (id) {
            case "b" -> 'l';
            case "i" -> 'o';
            case "u" -> 'n';
            case "s" -> 'm';
            case "k" -> 'k';
            case "clear" -> 'r';
            case "cp" -> 'p';
            default -> id.startsWith("c") ? "0123456789abcdef".charAt(Integer.parseInt(id.substring(1), 16)) : 0;
        };
    }

    @Override
    protected void init() {
        super.init();
        bookX = (this.width - BW) / 2;
        bookY = Math.max(18, (this.height - BH - 40) / 2 + 6);
        rowY = bookY + BH + 8;

        row.clear();
        String[][] items = {{"shelf", "Notes"}, {"lock", note.meta.locked ? "Unlock" : "Lock"}};
        int total = 0;
        int[] w = new int[items.length];
        for (int i = 0; i < items.length; i++) {
            w[i] = Math.max(70, font.width(items[i][1]) + 16);
            total += w[i] + 3;
        }
        int x = (this.width - (total - 3)) / 2;
        for (int i = 0; i < items.length; i++) {
            Row r = new Row();
            r.id = items[i][0];
            r.label = items[i][1];
            r.x = x;
            r.y = rowY;
            r.w = w[i];
            row.add(r);
            x += w[i] + 3;
        }

        titleEdit = false;
        narratorHotkey(false);
        if (panelAllowed()) {
            panel = new ChatPanel(this.width - ChatPanel.WIDTH, this.height - ChatPanel.HEIGHT, s -> typeText(s, false),
                    () -> setFocused(null), () -> {
                save();
                ChatPanel.pendingText = "";
                Minecraft.getInstance().setScreenAndShow(new UnicodeTableScreen(this));
            }, new FormatPage(this::format, () -> NoteText.stateAt(pg().text, anchor >= 0 && anchor != c ? Math.min(anchor, c) : c),
                    () -> setFocused(null)));
            if (panel.hasTabs()) {
                panel.closeOnReselect = true;
                panel.frameHook = () -> {
                    EditBox req = panel.pollFocusRequest();
                    if (req != null) setFocused(req);
                };
                addRenderableWidget(panel);
                for (AbstractWidget wd : panel.allWidgets()) addRenderableWidget(wd);
                panel.setOpen(panelOpen);
            } else {
                panel = null;
            }
        }

        if (ChatPanel.pendingText != null) {
            String t = ChatPanel.pendingText;
            ChatPanel.pendingText = null;
            if (!t.isEmpty()) typeText(t, false);
        }
        ensureVisible();
    }

    private int[] tpos(int i) {
        if (i == leftIdx) return new int[]{bookX + TXL, bookY + TY};
        if (i == leftIdx + 1) return new int[]{bookX + TXR, bookY + TY};
        return null;
    }

    private void ensureVisible() {
        leftIdx = (cur / 2) * 2;
    }

    private void gotoPage(int p) {
        p = Math.max(0, Math.min(note.pages.size() - 1, p));
        if (p != cur) {
            cur = p;
            c = 0;
            anchor = -1;
            titleEdit = false;
            pageSound();
        }
        note.meta.lastPage = cur;
        dirty = true;
        ensureVisible();
    }

    private boolean hasChapterHere() {
        for (Chapter ch : note.chapters) if (ch.page == cur) return true;
        return false;
    }

    private int tabCount() {
        return 1 + note.chapters.size();
    }

    private boolean tabActive(int i) {
        return i > 0 && note.chapters.get(i - 1).page == cur;
    }

    private int tabRectX(int i) {
        return bookX - (tabActive(i) ? 22 : 20);
    }

    private int tabRectY(int i) {
        return bookY + 8 + i * 25;
    }

    private int tabAt(double mx, double my) {
        for (int i = 0; i < tabCount(); i++) {
            if (Gfx.in(mx, my, tabRectX(i), tabRectY(i), NoteLook.TAB_W, NoteLook.TAB_H)) return i;
        }
        return -1;
    }

    private void exportDialog() {
        NoteFiles.saveText(note.meta.title, NoteStore.toText(note), msg -> say(msg));
    }

    private void spr(GuiGraphicsExtractor g, Identifier normal, Identifier hi, int x, int y, int w, int h, int mx, int my) {
        g.blitSprite(RenderPipelines.GUI_TEXTURED, Gfx.in(mx, my, x, y, w, h) ? hi : normal, x, y, w, h);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float a) {
        super.extractBackground(g, mx, my, a);
        long now = System.currentTimeMillis();
        if (dirty && now - lastSave > 4000) save();

        if (dragging) {
            if (Gfx.leftDown()) dragTo(mx, my);
            else {
                dragging = false;
                if (anchor == c) anchor = -1;
            }
        }

        for (int i = 0; i < tabCount(); i++) {
            NoteLook.leftTab(g, bookX, tabRectY(i), tabActive(i));
        }
        panelOpen = panel != null && ChatPanel.open;
        NoteLook.rightTab(g, bookX + BW, bookY + 12, 0, false);
        NoteLook.rightTab(g, bookX + BW, bookY + 37, 1, panelOpen);

        g.blit(RenderPipelines.GUI_TEXTURED, BOOK, bookX, bookY, 0f, 0f, BW, BH, 512, 512);
        g.blit(RenderPipelines.GUI_TEXTURED, BOOK, bookX, bookY, 0f, 180f, BW, BH, 512, 512);

        for (int i = leftIdx; i <= leftIdx + 1 && i < note.pages.size(); i++) {
            int[] p = tpos(i);
            drawText(g, i, p[0], p[1], mx, my);
        }
        drawPageNumber(g, leftIdx, bookX + 71, bookY + 157);
        if (leftIdx + 1 < note.pages.size()) drawPageNumber(g, leftIdx + 1, bookX + 209, bookY + 157);
        if (leftIdx > 0) spr(g, PREV, PREV_H, bookX + 12, bookY + 156, 13, 15, mx, my);
        if (leftIdx + 2 < note.pages.size()) spr(g, NEXT, NEXT_H, bookX + 270, bookY + 156, 13, 15, mx, my);
        if (!note.meta.locked) {
            spr(g, INS, INS_H, bookX + 112, bookY + 154, 13, 13, mx, my);
            spr(g, REM, REM_H, bookX + 126, bookY + 154, 13, 13, mx, my);
            spr(g, INS, INS_H, bookX + 156, bookY + 154, 13, 13, mx, my);
            if (leftIdx + 1 < note.pages.size()) spr(g, REM, REM_H, bookX + 170, bookY + 154, 13, 13, mx, my);
        }

        for (int i = 0; i < tabCount(); i++) {
            int tx = tabRectX(i), ty = tabRectY(i);
            String s = i == 0 ? (hasChapterHere() ? "-" : "+") : String.valueOf(note.chapters.get(i - 1).page + 1);
            boolean disabled = i == 0 && !hasChapterHere() && note.chapters.size() >= MAX_CHAPTERS;
            g.text(font, s, tx + 10 + (tabActive(i) ? 1 : 0) - font.width(s) / 2, ty + 8, disabled ? 0xFF8A6A5A : 0xFFF4EBD3, true);
        }
        spr(g, EXP, EXP_H, EXPX(), bookY + 12 + 3, 18, 18, mx, my);
        if (panel != null) {
            boolean hov = Gfx.in(mx, my, smileX() - 9, smileY() - 9, 18, 18);
            drawSmile(g, smileX(), smileY(), hov ? 0xFFFFFFFF : 0xFFF4EBD3);
        }

        String t = note.meta.title + (note.meta.locked ? "  (locked)" : "");
        g.text(font, t, (this.width - font.width(t)) / 2, Math.max(4, bookY - 14), 0xFFFFFFFF, true);

        for (Row r : row) {
            String label = r.id.equals("lock") ? (note.meta.locked ? "Unlock" : "Lock") : r.label;
            NoteLook.button(g, font, label, r.x, r.y, r.w, r.h, Gfx.in(mx, my, r.x, r.y, r.w, r.h), false, true);
        }
        String counter = (leftIdx + 1) + "-" + Math.min(note.pages.size(), leftIdx + 2) + " / " + note.pages.size();
        g.text(font, counter, 6, this.height - 12, 0xFFC0C0C0, true);
        if (now < statusUntil) g.text(font, status, this.width - 6 - font.width(status), this.height - 12, 0xFF00AAAA, true);
    }

    private static final String[] SMILE = {
            "..#####..",
            ".#.....#.",
            "#..#.#..#",
            "#.......#",
            "#.#...#.#",
            "#..###..#",
            ".#.....#.",
            "..#####.."};

    private void drawSmile(GuiGraphicsExtractor g, int cx, int cy, int color) {
        int x0 = cx - 4, y0 = cy - 4;
        for (int r = 0; r < SMILE.length; r++) {
            for (int k = 0; k < 9; k++) {
                if (SMILE[r].charAt(k) != '#') continue;
                g.fill(x0 + k, y0 + r, x0 + k + 1, y0 + r + 1, 0xFF000000 | (color & 0xFFFFFF));
            }
        }
    }

    private int EXPX() {
        return bookX + BW + 1;
    }

    private int smileX() {
        return bookX + BW + (panelOpen ? 10 : 9);
    }

    private int smileY() {
        return bookY + 37 + 11;
    }

    private void drawPageNumber(GuiGraphicsExtractor g, int i, int x, int y) {
        String s = String.valueOf(i + 1);
        g.text(font, s, x + 8 - font.width(s) / 2, y, i == cur ? 0xFF7B593D : NUMBERS, false);
    }

    private void drawText(GuiGraphicsExtractor g, int i, int tx, int ty, int mx, int my) {
        boolean isCur = i == cur;
        Pg p = note.pages.get(i);

        String tt = "§l" + p.title;
        if (!p.title.isBlank() || (isCur && titleEdit)) {
            int w = NoteText.width(font, tt);
            int x0 = tx + (TW - w) / 2;
            g.text(font, NoteText.seq(tt), x0, ty - 11, INK, false);
            if (isCur && titleEdit && (System.currentTimeMillis() / 500) % 2 == 0) {
                int cx = x0 + NoteText.width(font, "§l" + p.title.substring(0, Math.min(tc, p.title.length())));
                g.fill(cx, ty - 12, cx + 1, ty - 2, INK);
            }
        } else if (Gfx.in(mx, my, tx, ty - 13, TW, 11) && !note.meta.locked) {
            String hint = "Add a page title";
            g.text(font, hint, tx + (TW - font.width(hint)) / 2, ty - 11, NUMBERS, false);
        }

        List<Ln> lines = NoteText.wrap(p.text);
        int lo = -1, hi = -1;
        if (isCur && anchor >= 0 && anchor != c) {
            lo = Math.min(anchor, c);
            hi = Math.max(anchor, c);
        }
        for (int k = 0; k < lines.size() && k < NoteText.LINES; k++) {
            Ln l = lines.get(k);
            int ly = ty + k * LH;
            if (lo >= 0 && hi > l.start && lo < Math.max(l.end, l.start + 1)) {
                int s = Math.max(lo, l.start), e = Math.min(hi, l.end);
                int sx = NoteText.width(font, l.prefix + p.text.substring(l.start, s));
                int ex = e > s ? NoteText.width(font, l.prefix + p.text.substring(l.start, e)) : sx + 3;
                if (hi > l.end && l.hard) ex = Math.max(ex, sx + 3);
                g.fill(tx + sx, ly - 1, tx + ex, ly + 8, SELECT);
            }
            g.text(font, NoteText.seq(NoteText.display(p.text, l)), tx, ly, INK, false);
        }

        if (isCur && !note.meta.locked && !titleEdit && getFocused() == null && (System.currentTimeMillis() / 500) % 2 == 0) {
            int ln = NoteText.lineOf(lines, c);
            if (ln < NoteText.LINES) {
                Ln l = lines.get(ln);
                int cx = NoteText.width(font, l.prefix + p.text.substring(l.start, Math.min(c, l.end)));
                g.fill(tx + cx, ty + ln * LH - 1, tx + cx + 1, ty + ln * LH + 8, INK);
            }
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        super.extractRenderState(g, mx, my, delta);
        if (ctxOpen) drawMenu(g, mx, my);
        else {
            String tip = tipAt(mx, my);
            if (tip != null) NoteLook.tooltip(g, font, tip, mx, my, this.width, this.height);
        }
    }

    private String tipAt(double mx, double my) {
        if (panel != null && ChatPanel.open && Gfx.in(mx, my, panel.getX(), panel.getY(), ChatPanel.WIDTH, ChatPanel.HEIGHT)) return null;
        int t = tabAt(mx, my);
        if (t == 0) {
            if (hasChapterHere()) return "Remove the chapter on Page " + (cur + 1);
            return note.chapters.size() >= MAX_CHAPTERS ? "Chapter limit reached (" + MAX_CHAPTERS + ")" : "Add a chapter at Page " + (cur + 1) + "\nJump back to it any time";
        }
        if (t > 0) {
            Chapter ch = note.chapters.get(t - 1);
            return ch.name + "\nGo to Page " + (ch.page + 1) + "\nRight-click to remove";
        }
        if (Gfx.in(mx, my, EXPX(), bookY + 15, 18, 18)) return "Export as .txt\nChoose where to save it";
        if (panel != null && Gfx.in(mx, my, bookX + BW, bookY + 37, 20, 23)) return "Symbols, fonts and formatting";
        if (leftIdx > 0 && Gfx.in(mx, my, bookX + 12, bookY + 156, 13, 15)) return "Previous pages\nShift: first page";
        if (leftIdx + 2 < note.pages.size() && Gfx.in(mx, my, bookX + 270, bookY + 156, 13, 15)) return "Next pages\nShift: last page";
        if (!note.meta.locked) {
            if (Gfx.in(mx, my, bookX + 112, bookY + 154, 13, 13)) return "Insert a page before Page " + (leftIdx + 1);
            if (Gfx.in(mx, my, bookX + 156, bookY + 154, 13, 13)) return "Insert a page after Page " + Math.min(leftIdx + 2, note.pages.size());
            if (Gfx.in(mx, my, bookX + 126, bookY + 154, 13, 13)) return "Remove Page " + (leftIdx + 1);
            if (leftIdx + 1 < note.pages.size() && Gfx.in(mx, my, bookX + 170, bookY + 154, 13, 13)) return "Remove Page " + (leftIdx + 2);
        }
        for (Row r : row) {
            if (Gfx.in(mx, my, r.x, r.y, r.w, r.h)) {
                return r.id.equals("shelf") ? "Back to your notes" : note.meta.locked ? "Unlock this note so it can be edited" : "Lock this note so it can't be edited";
            }
        }
        for (int i = leftIdx; i <= leftIdx + 1 && i < note.pages.size(); i++) {
            int[] p = tpos(i);
            if (p != null && Gfx.in(mx, my, p[0], p[1] - 13, TW, 11) && note.pages.get(i).title.isBlank() && !note.meta.locked) return null;
        }
        return null;
    }

    private void openMenu(int x, int y) {
        ctxIds.clear();
        boolean sel = anchor >= 0 && anchor != c;
        if (!note.meta.locked && sel) ctxIds.add("cut");
        if (sel) ctxIds.add("copy");
        if (!note.meta.locked) ctxIds.add("paste");
        ctxIds.add("all");
        if (!note.meta.locked) {
            ctxIds.add("xyz");
            ctxIds.add("pagetitle");
        }
        ctxX = Math.min(x, this.width - 112);
        ctxY = Math.min(y, this.height - ctxIds.size() * 12 - 6);
        ctxOpen = true;
    }

    private String ctxLabel(String id) {
        return switch (id) {
            case "cut" -> "Cut";
            case "copy" -> "Copy";
            case "paste" -> "Paste";
            case "all" -> "Select all";
            case "xyz" -> "Insert coordinates";
            default -> "Edit page title";
        };
    }

    private void drawMenu(GuiGraphicsExtractor g, int mx, int my) {
        int w = 108, h = ctxIds.size() * 12 + 4;
        NoteLook.box(g, ctxX + 3, ctxY + 3, ctxX + w - 3, ctxY + h - 3);
        for (int i = 0; i < ctxIds.size(); i++) {
            int ry = ctxY + 2 + i * 12;
            if (Gfx.in(mx, my, ctxX + 2, ry, w - 4, 12)) g.fill(ctxX + 2, ry, ctxX + w - 2, ry + 12, 0x50FFFFFF);
            g.text(font, ctxLabel(ctxIds.get(i)), ctxX + 6, ry + 2, 0xFFFFFFFF, true);
        }
    }

    private void menuAction(String id) {
        ctxOpen = false;
        switch (id) {
            case "cut" -> copySelection(true);
            case "copy" -> copySelection(false);
            case "paste" -> paste(true);
            case "all" -> {
                anchor = 0;
                c = pg().text.length();
            }
            case "xyz" -> insertCoordinates();
            default -> startTitle(cur);
        }
    }

    private void startTitle(int page) {
        if (note.meta.locked) {
            say("This note is locked.");
            return;
        }
        if (page != cur) {
            cur = page;
            c = 0;
        }
        anchor = -1;
        titleEdit = true;
        tc = pg().title.length();
    }

    private void titleKey(int key) {
        String t = pg().title;
        switch (key) {
            case SDLScancode.SDL_SCANCODE_ESCAPE, SDLScancode.SDL_SCANCODE_RETURN, SDLScancode.SDL_SCANCODE_KP_ENTER -> titleEdit = false;
            case SDLScancode.SDL_SCANCODE_LEFT -> tc = Math.max(0, tc - 1);
            case SDLScancode.SDL_SCANCODE_RIGHT -> tc = Math.min(t.length(), tc + 1);
            case SDLScancode.SDL_SCANCODE_HOME -> tc = 0;
            case SDLScancode.SDL_SCANCODE_END -> tc = t.length();
            case SDLScancode.SDL_SCANCODE_BACKSPACE -> {
                if (tc > 0) {
                    pg().title = t.substring(0, tc - 1) + t.substring(tc);
                    tc--;
                    markDirty();
                }
            }
            case SDLScancode.SDL_SCANCODE_DELETE -> {
                if (tc < t.length()) {
                    pg().title = t.substring(0, tc) + t.substring(tc + 1);
                    markDirty();
                }
            }
            default -> {
            }
        }
    }

    private void titleChar(int cp) {
        if (cp < 32 || cp == 127 || cp == 0xA7) return;
        String t = pg().title;
        String s = new String(Character.toChars(cp));
        String next = t.substring(0, tc) + s + t.substring(tc);
        if (next.length() > 30 || NoteText.width(font, "§l" + next) > TW) return;
        pg().title = next;
        tc += s.length();
        markDirty();
    }

    private Snap snap() {
        Snap s = new Snap();
        for (Pg p : note.pages) s.pages.add(new String[]{p.title, p.text});
        s.cur = cur;
        s.c = c;
        return s;
    }

    private void restore(Snap s) {
        while (note.pages.size() > s.pages.size()) note.pages.remove(note.pages.size() - 1);
        while (note.pages.size() < s.pages.size()) note.pages.add(new Pg());
        for (int i = 0; i < s.pages.size(); i++) {
            note.pages.get(i).title = s.pages.get(i)[0];
            note.pages.get(i).text = s.pages.get(i)[1];
        }
        cur = Math.min(s.cur, note.pages.size() - 1);
        c = Math.min(s.c, pg().text.length());
        anchor = -1;
        syncBoxes();
        ensureVisible();
        markDirty();
    }

    private void edit(boolean coalesce, Runnable op) {
        if (note.meta.locked) {
            say("This note is locked.");
            return;
        }
        Snap before = snap();
        op.run();
        if (!reflow()) {
            restore(before);
            say("The note is full (" + NoteStore.MAX_PAGES + " pages).");
            return;
        }
        long now = System.currentTimeMillis();
        if (!(coalesce && now - lastTypeAt < 700 && !undo.isEmpty())) {
            undo.addLast(before);
            while (undo.size() > 60) undo.removeFirst();
        }
        lastTypeAt = now;
        redo.clear();
        markDirty();
        ensureVisible();
    }

    private boolean reflow() {
        for (int p = cur; p < note.pages.size(); p++) {
            Pg pg = note.pages.get(p);
            List<Ln> lines = NoteText.wrap(pg.text);
            if (lines.size() <= NoteText.LINES) break;
            if (p + 1 >= note.pages.size()) {
                if (note.pages.size() >= NoteStore.MAX_PAGES) return false;
                note.pages.add(new Pg());
            }
            int cut = lines.get(NoteText.LINES).start;
            String prefix = NoteText.stateAt(pg.text, cut);
            String rest = prefix + pg.text.substring(cut);
            int keep = cut > 0 && pg.text.charAt(cut - 1) == '\n' ? cut - 1 : cut;
            pg.text = pg.text.substring(0, keep);
            Pg next = note.pages.get(p + 1);
            next.text = next.text.isEmpty() ? rest : rest + (rest.endsWith("\n") ? "" : "\n") + next.text;
            if (p == cur && c >= cut) {
                cur = p + 1;
                c = Math.min(next.text.length(), prefix.length() + (c - cut));
                anchor = -1;
                syncBoxes();
            } else if (p == cur && c > pg.text.length()) {
                c = pg.text.length();
            }
        }
        return true;
    }

    private void deleteSelection() {
        if (anchor < 0 || anchor == c) return;
        int a = Math.min(anchor, c), b = Math.max(anchor, c);
        String t = pg().text;
        pg().text = t.substring(0, a) + t.substring(b);
        c = a;
        anchor = -1;
    }

    private void typeText(String s, boolean convert) {
        if (s.isEmpty() || note.meta.locked) return;
        String clean = s.replace("§", "").replace("\r", "");
        boolean reverse = false;
        if (convert) {
            ChatFonts.ConvFont f = ChatFonts.current();
            String conv = f.convert(clean);
            reverse = f.reverse && conv != null;
            if (conv != null) clean = conv;
        }
        String ins = clean;
        boolean rev = reverse;
        edit(s.length() == 1, () -> {
            deleteSelection();
            int start = c;
            String t = pg().text;
            pg().text = t.substring(0, c) + ins + t.substring(c);
            c += ins.length();
            if (rev) c = start;
        });
    }

    private void backspace() {
        edit(true, () -> {
            if (anchor >= 0 && anchor != c) {
                deleteSelection();
                return;
            }
            if (c == 0) {
                if (cur == 0) return;
                cur--;
                c = pg().text.length();
                anchor = -1;
                syncBoxes();
                if (c == 0) return;
            }
            String t = pg().text;
            int k = c - 1;
            if (k >= 1 && t.charAt(k) != '§' && NoteText.isCode(t.charAt(k)) && t.charAt(k - 1) == '§') k--;
            else if (k >= 1 && Character.isLowSurrogate(t.charAt(k)) && Character.isHighSurrogate(t.charAt(k - 1))) k--;
            pg().text = t.substring(0, k) + t.substring(c);
            c = k;
        });
    }

    private void delete() {
        edit(true, () -> {
            if (anchor >= 0 && anchor != c) {
                deleteSelection();
                return;
            }
            String t = pg().text;
            if (c >= t.length()) {
                if (cur + 1 < note.pages.size()) {
                    Pg n = note.pages.get(cur + 1);
                    if (!n.text.isEmpty()) n.text = n.text.substring(NoteText.step(n.text, 0, n.text.length()));
                }
                return;
            }
            int k = c + NoteText.step(t, c, t.length());
            pg().text = t.substring(0, c) + t.substring(k);
        });
    }

    private void format(String id) {
        if (note.meta.locked) {
            say("This note is locked.");
            return;
        }
        char code = codeOf(id);
        if (code == 0) return;
        edit(false, () -> {
            String t = pg().text;
            boolean sel = anchor >= 0 && anchor != c;
            if (!sel) {
                int a = c;
                String atA = NoteText.stateAt(t, a);
                String open;
                if (code == 'r') open = "§r";
                else if ("lonmk".indexOf(code) >= 0 && atA.indexOf("§" + code) >= 0) open = "§r" + atA.replace("§" + code, "");
                else open = "§" + code;
                pg().text = t.substring(0, a) + open + t.substring(a);
                c = a + open.length();
                return;
            }
            int a = Math.min(anchor, c), b = Math.max(anchor, c);
            String[] res = NoteText.restyle(t, a, b, code);
            pg().text = t.substring(0, a) + res[0] + res[1] + t.substring(b);
            anchor = a;
            c = a + res[0].length();
        });
    }

    private void insertCoordinates() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            say("Join a world to insert this.");
            return;
        }
        typeText(mc.player.getBlockX() + ", " + mc.player.getBlockY() + ", " + mc.player.getBlockZ(), false);
    }

    private void moveCursor(int to, boolean extend) {
        if (extend) {
            if (anchor < 0) anchor = c;
        } else {
            anchor = -1;
        }
        c = Math.max(0, Math.min(pg().text.length(), to));
        if (anchor == c) anchor = -1;
    }

    private void left(boolean extend) {
        if (c == 0) {
            if (!extend && cur > 0) {
                cur--;
                c = pg().text.length();
                anchor = -1;
                syncBoxes();
                ensureVisible();
            }
            return;
        }
        String t = pg().text;
        int k = c - 1;
        if (k >= 1 && NoteText.isCode(t.charAt(k)) && t.charAt(k - 1) == '§') k--;
        else if (k >= 1 && Character.isLowSurrogate(t.charAt(k)) && Character.isHighSurrogate(t.charAt(k - 1))) k--;
        moveCursor(k, extend);
    }

    private void right(boolean extend) {
        String t = pg().text;
        if (c >= t.length()) {
            if (!extend && cur + 1 < note.pages.size()) {
                cur++;
                c = 0;
                anchor = -1;
                syncBoxes();
                ensureVisible();
            }
            return;
        }
        moveCursor(c + NoteText.step(t, c, t.length()), extend);
    }

    private void vertical(int dir, boolean extend) {
        List<Ln> lines = NoteText.wrap(pg().text);
        int ln = NoteText.lineOf(lines, c);
        Ln l = lines.get(ln);
        int x = NoteText.width(font, l.prefix + pg().text.substring(l.start, Math.min(c, l.end)));
        int target = ln + dir;
        if (target < 0 || target >= Math.min(lines.size(), NoteText.LINES)) {
            int np = cur + dir;
            if (np < 0 || np >= note.pages.size() || extend) return;
            cur = np;
            anchor = -1;
            syncBoxes();
            List<Ln> nl = NoteText.wrap(pg().text);
            Ln tl = nl.get(dir > 0 ? 0 : Math.min(nl.size(), NoteText.LINES) - 1);
            c = NoteText.indexAt(font, pg().text, tl, x);
            ensureVisible();
            return;
        }
        Ln tl = lines.get(target);
        moveCursor(NoteText.indexAt(font, pg().text, tl, x), extend);
    }

    private void lineEdge(boolean end, boolean extend) {
        List<Ln> lines = NoteText.wrap(pg().text);
        Ln l = lines.get(NoteText.lineOf(lines, c));
        moveCursor(end ? l.end : l.start, extend);
    }

    private void syncBoxes() {
        titleEdit = false;
    }

    private boolean editingBox() {
        return getFocused() instanceof EditBox;
    }

    @Override
    public void tick() {
        super.tick();
        wantText();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (ctxOpen && key == SDLScancode.SDL_SCANCODE_ESCAPE) {
            ctxOpen = false;
            return true;
        }
        if (titleEdit) {
            titleKey(key);
            return true;
        }
        if (editingBox()) {
            if (key == SDLScancode.SDL_SCANCODE_ESCAPE) {
                setFocused(null);
                return true;
            }
            return super.keyPressed(event);
        }
        boolean ctrl = ctrl();
        boolean shift = shift();
        switch (key) {
            case SDLScancode.SDL_SCANCODE_ESCAPE -> {
                save();
                onClose();
                return true;
            }
            case SDLScancode.SDL_SCANCODE_LEFT -> left(shift);
            case SDLScancode.SDL_SCANCODE_RIGHT -> right(shift);
            case SDLScancode.SDL_SCANCODE_UP -> vertical(-1, shift);
            case SDLScancode.SDL_SCANCODE_DOWN -> vertical(1, shift);
            case SDLScancode.SDL_SCANCODE_HOME -> lineEdge(false, shift);
            case SDLScancode.SDL_SCANCODE_END -> lineEdge(true, shift);
            case SDLScancode.SDL_SCANCODE_PAGEUP -> flip(-1, false);
            case SDLScancode.SDL_SCANCODE_PAGEDOWN -> flip(1, false);
            case SDLScancode.SDL_SCANCODE_BACKSPACE -> backspace();
            case SDLScancode.SDL_SCANCODE_DELETE -> delete();
            case SDLScancode.SDL_SCANCODE_RETURN, SDLScancode.SDL_SCANCODE_KP_ENTER -> typeText("\n", false);
            default -> {
                if (!ctrl) return super.keyPressed(event);
                switch (key) {
                    case SDLScancode.SDL_SCANCODE_A -> {
                        anchor = 0;
                        c = pg().text.length();
                    }
                    case SDLScancode.SDL_SCANCODE_C -> copySelection(false);
                    case SDLScancode.SDL_SCANCODE_X -> copySelection(true);
                    case SDLScancode.SDL_SCANCODE_V -> paste(!shift);
                    case SDLScancode.SDL_SCANCODE_Z -> {
                        if (shift) redoOp();
                        else undoOp();
                    }
                    case SDLScancode.SDL_SCANCODE_Y -> redoOp();
                    case SDLScancode.SDL_SCANCODE_B -> format("b");
                    case SDLScancode.SDL_SCANCODE_I -> format("i");
                    case SDLScancode.SDL_SCANCODE_U -> format("u");
                    case SDLScancode.SDL_SCANCODE_S -> format("s");
                    case SDLScancode.SDL_SCANCODE_H -> format("k");
                    case SDLScancode.SDL_SCANCODE_R -> format("clear");
                    default -> {
                        if (key >= SDLScancode.SDL_SCANCODE_1 && key <= SDLScancode.SDL_SCANCODE_8) {
                            char ch = (shift ? "08123456" : "p79abcde").charAt(key - SDLScancode.SDL_SCANCODE_1);
                            format(ch == 'p' ? "cp" : "c" + ch);
                        }
                        else return super.keyPressed(event);
                    }
                }
            }
        }
        ensureVisible();
        return true;
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (titleEdit) {
            titleChar(event.codepoint());
            return true;
        }
        if (editingBox()) return super.charTyped(event);
        if (ctrl()) return false;
        int cp = event.codepoint();
        if (cp < 32 || cp == 127) return false;
        typeText(new String(Character.toChars(cp)), true);
        return true;
    }

    private static String richClip = "", richPlain = "";

    private void copySelection(boolean cut) {
        if (anchor < 0 || anchor == c) return;
        int a = Math.min(anchor, c), b = Math.max(anchor, c);
        String t = pg().text;
        String plain = NoteText.strip(t.substring(a, b));
        richPlain = plain;
        richClip = "§r" + NoteText.stateAt(t, a) + t.substring(a, b);
        Minecraft.getInstance().keyboardHandler.setClipboard(plain);
        if (cut) edit(false, this::deleteSelection);
    }

    private void paste(boolean keepFormatting) {
        String clip = Minecraft.getInstance().keyboardHandler.getClipboard();
        if (clip == null || clip.isEmpty()) return;
        if (keepFormatting && !richClip.isEmpty() && clip.replace("\r", "").equals(richPlain)) {
            if (note.meta.locked) {
                say("This note is locked.");
                return;
            }
            String ins = richClip;
            edit(false, () -> {
                deleteSelection();
                String t = pg().text;
                String restore = "§r" + NoteText.stateAt(t, c);
                pg().text = t.substring(0, c) + ins + restore + t.substring(c);
                c += ins.length() + restore.length();
            });
        } else {
            typeText(clip, false);
        }
    }

    private void undoOp() {
        if (undo.isEmpty()) return;
        redo.addLast(snap());
        restore(undo.removeLast());
    }

    private void redoOp() {
        if (redo.isEmpty()) return;
        undo.addLast(snap());
        restore(redo.removeLast());
    }

    private void flip(int dir, boolean ends) {
        if (ends) gotoPage(dir < 0 ? 0 : note.pages.size() - 1);
        else gotoPage((cur / 2) * 2 + dir * 2);
    }

    private void insertAfter(int p) {
        if (note.meta.locked) {
            say("This note is locked.");
            return;
        }
        if (note.pages.size() >= NoteStore.MAX_PAGES) {
            say("The note is full (" + NoteStore.MAX_PAGES + " pages).");
            return;
        }
        note.pages.add(p + 1, new Pg());
        for (Chapter ch : note.chapters) if (ch.page > p) ch.page++;
        cur = p + 1;
        c = 0;
        anchor = -1;
        titleEdit = false;
        markDirty();
        pageSound();
        ensureVisible();
    }

    private void removePage(int p) {
        if (note.meta.locked) {
            say("This note is locked.");
            return;
        }
        if (note.pages.size() <= 1) {
            note.pages.get(0).text = "";
            note.pages.get(0).title = "";
            c = 0;
            anchor = -1;
            markDirty();
            return;
        }
        note.pages.remove(p);
        note.chapters.removeIf(ch -> ch.page == p);
        for (Chapter ch : note.chapters) if (ch.page > p) ch.page--;
        cur = Math.min(p, note.pages.size() - 1);
        c = 0;
        anchor = -1;
        titleEdit = false;
        markDirty();
        pageSound();
        ensureVisible();
    }

    private void toggleChapter() {
        if (hasChapterHere()) {
            note.chapters.removeIf(ch -> ch.page == cur);
        } else {
            if (note.chapters.size() >= MAX_CHAPTERS) {
                say("Up to " + MAX_CHAPTERS + " chapters per note.");
                return;
            }
            Chapter ch = new Chapter();
            ch.name = pg().title.isBlank() ? "Page " + (cur + 1) : pg().title;
            ch.page = cur;
            note.chapters.add(ch);
            note.chapters.sort(java.util.Comparator.comparingInt(x -> x.page));
        }
        markDirty();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        int btn = event.button();

        if (ctxOpen) {
            ctxOpen = false;
            if (btn == SDLMouse.SDL_BUTTON_LEFT) {
                for (int i = 0; i < ctxIds.size(); i++) {
                    if (Gfx.in(mx, my, ctxX + 2, ctxY + 2 + i * 12, 104, 12)) {
                        menuAction(ctxIds.get(i));
                        return true;
                    }
                }
            }
            return true;
        }
        if (titleEdit) {
            int[] p = tpos(cur);
            if (p == null || !Gfx.in(mx, my, p[0], p[1] - 13, TW, 11)) titleEdit = false;
        }
        if (super.mouseClicked(event, doubleClick)) return true;

        int tab = tabAt(mx, my);
        if (tab >= 0) {
            if (btn == SDLMouse.SDL_BUTTON_RIGHT && tab > 0) {
                note.chapters.remove(tab - 1);
                markDirty();
            } else if (btn == SDLMouse.SDL_BUTTON_LEFT) {
                if (tab == 0) toggleChapter();
                else gotoPage(note.chapters.get(tab - 1).page);
            }
            return true;
        }

        if (btn == SDLMouse.SDL_BUTTON_RIGHT) {
            if (inText(mx, my)) {
                if (anchor < 0 || anchor == c) moveToMouse(mx, my);
                openMenu((int) mx, (int) my);
                return true;
            }
            return false;
        }
        if (btn != SDLMouse.SDL_BUTTON_LEFT) return false;
        boolean shiftHeld = shift();

        for (Row r : row) {
            if (Gfx.in(mx, my, r.x, r.y, r.w, r.h)) {
                rowAction(r.id);
                return true;
            }
        }

        if (Gfx.in(mx, my, EXPX(), bookY + 15, 18, 18)) {
            save();
            exportDialog();
            return true;
        }
        if (panel != null && Gfx.in(mx, my, bookX + BW, bookY + 37, 20, 23)) {
            panel.toggle();
            panelOpen = ChatPanel.open;
            return true;
        }

        if (leftIdx > 0 && Gfx.in(mx, my, bookX + 12, bookY + 156, 13, 15)) {
            flip(-1, shiftHeld);
            return true;
        }
        if (leftIdx + 2 < note.pages.size() && Gfx.in(mx, my, bookX + 270, bookY + 156, 13, 15)) {
            flip(1, shiftHeld);
            return true;
        }
        if (!note.meta.locked) {
            if (Gfx.in(mx, my, bookX + 112, bookY + 154, 13, 13)) { insertAfter(leftIdx - 1); return true; }
            if (Gfx.in(mx, my, bookX + 126, bookY + 154, 13, 13)) { removePage(leftIdx); return true; }
            if (Gfx.in(mx, my, bookX + 156, bookY + 154, 13, 13)) { insertAfter(Math.min(leftIdx + 1, note.pages.size() - 1)); return true; }
            if (leftIdx + 1 < note.pages.size() && Gfx.in(mx, my, bookX + 170, bookY + 154, 13, 13)) { removePage(leftIdx + 1); return true; }
        }

        for (int i = leftIdx; i <= leftIdx + 1 && i < note.pages.size(); i++) {
            int[] p = tpos(i);
            if (p != null && Gfx.in(mx, my, p[0], p[1] - 13, TW, 11)) {
                startTitle(i);
                return true;
            }
        }

        if (inText(mx, my)) {
            for (int i = leftIdx; i <= leftIdx + 1 && i < note.pages.size(); i++) {
                int[] p = tpos(i);
                if (p == null || !Gfx.in(mx, my, p[0], p[1], TW, 128)) continue;
                setFocused(null);
                if (i != cur) {
                    cur = i;
                    c = 0;
                    anchor = -1;
                }
                int pos = posAt(i, mx, my);
                if (doubleClick) {
                    selectWord(pos);
                } else if (shiftHeld) {
                    if (anchor < 0) anchor = c;
                    c = pos;
                } else {
                    c = pos;
                    anchor = pos;
                    dragging = true;
                }
                note.meta.lastPage = cur;
                return true;
            }
        }
        return false;
    }

    private boolean inText(double mx, double my) {
        for (int i = leftIdx; i <= leftIdx + 1 && i < note.pages.size(); i++) {
            int[] p = tpos(i);
            if (p != null && Gfx.in(mx, my, p[0], p[1], TW, 128)) return true;
        }
        return false;
    }

    private void moveToMouse(double mx, double my) {
        for (int i = leftIdx; i <= leftIdx + 1 && i < note.pages.size(); i++) {
            int[] p = tpos(i);
            if (p != null && Gfx.in(mx, my, p[0], p[1], TW, 128)) {
                if (i != cur) cur = i;
                c = posAt(i, mx, my);
                anchor = -1;
                return;
            }
        }
    }

    private void rowAction(String id) {
        if (id.equals("shelf")) {
            save();
            Minecraft.getInstance().setScreenAndShow(new NoteShelfScreen());
        } else {
            note.meta.locked = !note.meta.locked;
            markDirty();
            rebuildWidgets();
        }
    }

    private int posAt(int page, double mx, double my) {
        int[] p = tpos(page);
        Pg pgx = note.pages.get(page);
        List<Ln> lines = NoteText.wrap(pgx.text);
        int rowIdx = (int) Math.floor((my - p[1]) / LH);
        rowIdx = Math.max(0, Math.min(Math.min(lines.size(), NoteText.LINES) - 1, rowIdx));
        return NoteText.indexAt(font, pgx.text, lines.get(rowIdx), mx - p[0]);
    }

    private void dragTo(int mx, int my) {
        if (tpos(cur) == null) return;
        c = posAt(cur, mx, my);
    }

    private void selectWord(int pos) {
        String t = pg().text;
        int a = pos, b = pos;
        while (a > 0 && Character.isLetterOrDigit(t.charAt(a - 1))) a--;
        while (b < t.length() && Character.isLetterOrDigit(t.charAt(b))) b++;
        anchor = a;
        c = b;
        if (a == b) anchor = -1;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        if (super.mouseScrolled(mx, my, horizontal, vertical)) return true;
        if (vertical < 0) gotoPage(Math.min(note.pages.size() - 1, leftIdx + 2));
        else if (vertical > 0) gotoPage(Math.max(0, leftIdx - 2));
        else return false;
        return true;
    }

    @Override
    public void onClose() {
        save();
        super.onClose();
    }

    private static Boolean narratorWas = null;

    private static void narratorHotkey(boolean on) {
        try {
            Object opts = Minecraft.getInstance().options;
            Object opt = opts.getClass().getMethod("narratorHotkey").invoke(opts);
            if (narratorWas == null && !on) narratorWas = (Boolean) opt.getClass().getMethod("get").invoke(opt);
            if (on && narratorWas == null) return;
            Object value = on ? narratorWas : Boolean.FALSE;
            opt.getClass().getMethod("set", Object.class).invoke(opt, value);
            if (on) narratorWas = null;
        } catch (Throwable ignored) {
        }
    }

    private void wantText() {
        if (!editingBox()) this.minecraft.onTextInputFocusChange(this, true);
    }

    @Override
    public void removed() {
        this.minecraft.onTextInputFocusChange(this, false);
        narratorHotkey(true);
        super.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
