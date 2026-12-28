package caldoris.arsenal.panel;

import org.lwjgl.sdl.SDLMouse;
import caldoris.arsenal.symbols.SymbolData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class SymbolsPage extends Page {
    public static final int CELL = 13;
    public static final int COLS = 10;
    private static final int PAD = 5;
    private static final int GRID_W = COLS * CELL;
    private static final int SB_GAP = 3;
    private static final int SB_W = 8;
    private static final int SEARCH_TOP = 4;
    private static final int SEARCH_H = 15;
    private static final int STATUS_H = 12;

    private static int selectedTab = 0;

    private final Consumer<String> inserter;
    private final Runnable refocusInput;
    private final EditBox searchBox;
    private int scrollRows = 0;
    private List<String> shown = new ArrayList<>();
    private boolean isShown = false;
    private boolean dragging = false;

    public SymbolsPage(Consumer<String> inserter, Runnable refocusInput) {
        this.inserter = inserter;
        this.refocusInput = refocusInput;
        this.searchBox = new EditBox(Minecraft.getInstance().font, 0, 0, GRID_W + SB_GAP + SB_W - 6, 9, Component.literal("Search"));
        searchBox.setBordered(false);
        searchBox.setMaxLength(40);
        searchBox.setHint(Component.literal("Search symbols..."));
        searchBox.setResponder(text -> {
            scrollRows = 0;
            refresh();
        });
        refresh();
    }

    @Override
    public String name() {
        return "Symbols";
    }

    @Override
    public String icon() {
        return "☺";
    }

    @Override
    public List<AbstractWidget> widgets() {
        return List.of(searchBox);
    }

    @Override
    public List<EditBox> textBoxes() {
        return List.of(searchBox);
    }

    @Override
    public void layout(int bx, int by) {
        searchBox.setX(bx + PAD + 3);
        searchBox.setY(by + SEARCH_TOP + 3);
    }

    @Override
    public void setShown(boolean shown) {
        this.isShown = shown;
        searchBox.visible = shown && SymbolData.TABS[selectedTab].search();
        if (!shown) searchBox.setFocused(false);
    }

    private boolean cellsAreLines() {
        return SymbolData.TABS[selectedTab].lines();
    }

    private int columns() {
        return cellsAreLines() ? 1 : COLS;
    }

    private int cellW() {
        return cellsAreLines() ? GRID_W : CELL;
    }

    private int gridTop(int by) {
        return by + SEARCH_TOP + (SymbolData.TABS[selectedTab].search() ? SEARCH_H + 3 : 0);
    }

    private int visibleRows(int by) {
        return (by + ChatPanel.BODY_H - STATUS_H - 3 - gridTop(by)) / CELL;
    }

    private int rowsFromBody() {
        return visibleRows(0);
    }

    private void refresh() {
        List<String> all = SymbolData.symbolsFor(selectedTab);
        String query = SymbolData.TABS[selectedTab].search() ? searchBox.getValue().trim().toLowerCase() : "";
        if (query.isEmpty()) {
            shown = all;
        } else {
            List<String> filtered = new ArrayList<>();
            for (String s : all) {
                if (s.equals(query) || SymbolData.nameOf(s).contains(query)) filtered.add(s);
            }
            shown = filtered;
        }
        int maxScroll = Math.max(0, (shown.size() + columns() - 1) / columns() - rowsFromBody());
        scrollRows = Math.max(0, Math.min(scrollRows, maxScroll));
        searchBox.visible = isShown && SymbolData.TABS[selectedTab].search();
    }

    private void selectTab(int index) {
        selectedTab = index;
        scrollRows = 0;
        refresh();
    }

    private int tabStep() {
        return ChatPanel.BODY_W / SymbolData.TABS.length;
    }

    private int tabsLeft(int bx) {
        return bx + (ChatPanel.BODY_W - tabStep() * SymbolData.TABS.length) / 2 + 1;
    }

    private int tabAt(double mx, double my, int bx, int by) {
        int stripY = by - ChatPanel.STRIP_H;
        if (my < stripY + 1 || my >= by) return -1;
        int rel = (int) (mx - tabsLeft(bx));
        if (rel < 0) return -1;
        int i = rel / tabStep();
        if (i >= SymbolData.TABS.length || rel % tabStep() >= tabStep() - 1) return -1;
        return i;
    }

    private int cellAt(double mx, double my, int bx, int by) {
        int left = bx + PAD;
        int top = gridTop(by);
        if (mx < left || mx >= left + GRID_W || my < top) return -1;
        int col = (int) ((mx - left) / cellW());
        int row = (int) ((my - top) / CELL);
        if (col < 0 || col >= columns() || row < 0 || row >= rowsFromBody()) return -1;
        int index = (row + scrollRows) * columns() + col;
        return index >= 0 && index < shown.size() ? index : -1;
    }

    @Override
    public void renderStrip(GuiGraphicsExtractor g, int bx, int stripY, int mx, int my) {
        Font font = Minecraft.getInstance().font;
        int by = stripY + ChatPanel.STRIP_H;
        int hoverTab = tabAt(mx, my, bx, by);
        int step = tabStep();
        int tw = step - 2;
        for (int i = 0; i < SymbolData.TABS.length; i++) {
            int tx = tabsLeft(bx) + i * step;
            boolean sel = i == selectedTab;
            int ty = sel ? stripY : stripY + 2;
            g.fill(tx + 1, ty, tx + tw - 1, by, Gfx.BLACK);
            g.fill(tx, ty + 1, tx + tw, by, Gfx.BLACK);
            int fill = sel ? Gfx.BODY : (i == hoverTab ? 0xFF4A4A4A : 0xFF333333);
            g.fill(tx + 1, ty + 1, tx + tw - 1, by, fill);
            g.fill(tx + 1, ty + 1, tx + tw - 1, ty + 2, Gfx.BODY_LIGHT);
            g.fill(tx + 1, ty + 1, tx + 2, by, Gfx.BODY_LIGHT);
            if (sel) {
                g.fill(tx + 1, by - 1, tx + tw - 1, by + 1, Gfx.BODY);
                g.fill(tx + 1, by, tx + 2, by + 1, Gfx.BODY_LIGHT);
            }
            String icon = SymbolData.TABS[i].icon();
            g.text(font, icon, tx + (tw - font.width(icon)) / 2, ty + 4, Gfx.TEXT, false);
        }
    }

    @Override
    public void render(GuiGraphicsExtractor g, int bx, int by, int mx, int my) {
        Font font = Minecraft.getInstance().font;
        int left = bx + PAD;

        if (SymbolData.TABS[selectedTab].search()) {
            int sy = by + SEARCH_TOP;
            Gfx.field(g, left, sy, left + GRID_W + SB_GAP + SB_W, sy + SEARCH_H);
        }

        int cols = columns();
        int cw = cellW();
        int rows = rowsFromBody();
        int top = gridTop(by);
        if (dragging) {
            if (Gfx.leftDown()) scrollRows = Gfx.scrollFromMouse(my, top, rows * CELL, rows, (shown.size() + cols - 1) / cols);
            else dragging = false;
        }
        int hoverCell = cellAt(mx, my, bx, by);
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                int index = (r + scrollRows) * cols + c;
                int cx = left + c * cw;
                int cy = top + r * CELL;
                Gfx.slot(g, cx, cy, cx + cw, cy + CELL);
                if (index >= shown.size()) continue;
                String sym = shown.get(index);
                if (index == hoverCell) g.fill(cx + 1, cy + 1, cx + cw - 1, cy + CELL - 1, 0x80FFFFFF);
                int color = SymbolData.isFavorite(sym) ? Gfx.GOLD : Gfx.TEXT;
                int textW = font.width(sym);
                int tx = cellsAreLines() ? cx + 3 : cx + (cw - textW) / 2;
                g.text(font, sym, tx, cy + 3, color, false);
            }
        }

        int totalRows = (shown.size() + cols - 1) / cols;
        Gfx.scrollbar(g, left + GRID_W + SB_GAP, top, SB_W, rows * CELL, scrollRows, rows, totalRows);

        int hoverTab = tabAt(mx, my, bx, by);
        String status;
        if (hoverTab >= 0) {
            status = SymbolData.TABS[hoverTab].name();
        } else if (hoverCell >= 0) {
            status = SymbolData.nameOf(shown.get(hoverCell));
        } else if (shown.isEmpty()) {
            status = SymbolData.TABS[selectedTab].favorites() ? "RMB a symbol to save it" : "Nothing found";
        } else {
            status = "LMB: Insert, RMB: Save";
        }
        while (status.length() > 1 && font.width(status) > ChatPanel.BODY_W - 2 * PAD) status = status.substring(0, status.length() - 1);
        g.text(font, status, left, by + ChatPanel.BODY_H - STATUS_H + 2, Gfx.TEXT_DIM, false);
    }

    @Override
    public boolean click(double mx, double my, int button, boolean shift, int bx, int by) {
        int tab = tabAt(mx, my, bx, by);
        if (tab >= 0) {
            selectTab(tab);
            setShown(true);
            refocusInput.run();
            return true;
        }
        int cell = cellAt(mx, my, bx, by);
        if (cell >= 0) {
            String symbol = shown.get(cell);
            if (button == SDLMouse.SDL_BUTTON_RIGHT || shift) {
                SymbolData.toggleFavorite(symbol);
                if (SymbolData.TABS[selectedTab].favorites()) refresh();
            } else {
                inserter.accept(symbol);
            }
            refocusInput.run();
            return true;
        }
        int sbx = bx + PAD + GRID_W + SB_GAP;
        int top = gridTop(by);
        int rows = rowsFromBody();
        if (mx >= sbx && mx < sbx + SB_W && my >= top && my < top + rows * CELL) {
            int totalRows = (shown.size() + columns() - 1) / columns();
            scrollRows = Gfx.scrollFromMouse(my, top, rows * CELL, rows, totalRows);
            dragging = true;
            refocusInput.run();
            return true;
        }
        return false;
    }

    @Override
    public boolean scroll(double mx, double my, double amount, int bx, int by) {
        int maxScroll = Math.max(0, (shown.size() + columns() - 1) / columns() - rowsFromBody());
        scrollRows = Math.max(0, Math.min(maxScroll, scrollRows - (int) Math.signum(amount) * 2));
        return true;
    }
}
