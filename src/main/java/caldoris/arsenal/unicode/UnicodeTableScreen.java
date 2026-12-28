package caldoris.arsenal.unicode;

import org.lwjgl.sdl.SDLMouse;
import caldoris.arsenal.panel.ChatPanel;
import caldoris.arsenal.panel.Gfx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.Arrays;
import java.util.Locale;

public class UnicodeTableScreen extends Screen {
    private static final int SIDEBAR = 128;
    private static final int CELL = 16;
    private static final int SB_W = 8;
    private static final int FILTER_Y = 36;
    private static final int JUMP_Y = 72;
    private static final int FIELD_H = 15;

    private static int[] all;
    private static String[] names;

    private final Screen parent;
    private int[] shown = new int[0];
    private String query = "";
    private int scrollRows = 0;
    private boolean dragging = false;
    private String lastAction = "";

    private EditBox search;
    private EditBox jump;
    private int cols = 1;
    private int rows = 1;

    public UnicodeTableScreen(Screen parent) {
        super(Component.literal("Unicode table"));
        this.parent = parent;
        if (ChatPanel.pendingText == null) ChatPanel.pendingText = "";
    }

    private static synchronized int[] all() {
        if (all == null) {
            int[] tmp = new int[0x110000];
            int n = 0;
            for (int cp = 0; cp <= 0x10FFFF; cp++) {
                if (!Character.isDefined(cp)) continue;
                int type = Character.getType(cp);
                if (type == Character.CONTROL || type == Character.SURROGATE || type == Character.PRIVATE_USE
                        || type == Character.UNASSIGNED) continue;
                tmp[n++] = cp;
            }
            all = Arrays.copyOf(tmp, n);
        }
        return all;
    }

    private static synchronized String[] names() {
        if (names == null) {
            int[] cps = all();
            String[] out = new String[cps.length];
            for (int i = 0; i < cps.length; i++) {
                String n = Character.getName(cps[i]);
                out[i] = n == null ? "" : n.toLowerCase(Locale.ROOT);
            }
            names = out;
        }
        return names;
    }

    @Override
    protected void init() {
        super.init();
        search = new EditBox(this.font, 4 + 3, FILTER_Y + 3, SIDEBAR - 8 - 6, 9, Component.literal("Search"));
        search.setBordered(false);
        search.setHint(Component.literal("Filter by name..."));
        search.setValue(query);
        search.setResponder(text -> {
            query = text.trim().toLowerCase(Locale.ROOT);
            scrollRows = 0;
            rebuild();
        });
        addRenderableWidget(search);

        jump = new EditBox(this.font, 4 + 3, JUMP_Y + 3, SIDEBAR - 8 - 6, 9, Component.literal("Jump"));
        jump.setBordered(false);
        jump.setHint(Component.literal("e.g. 2764"));
        jump.setMaxLength(6);
        jump.setResponder(text -> {
            try {
                int cp = Integer.parseInt(text.trim(), 16);
                for (int i = 0; i < shown.length; i++) {
                    if (shown[i] >= cp) {
                        scrollRows = Math.min(maxScroll(), i / cols);
                        break;
                    }
                }
            } catch (NumberFormatException ignored) {
            }
        });
        addRenderableWidget(jump);

        cols = Math.max(1, (this.width - SIDEBAR - SB_W - 8) / CELL);
        rows = Math.max(1, (this.height - 18) / CELL);
        rebuild();
    }

    private int maxScroll() {
        return Math.max(0, (shown.length + cols - 1) / cols - rows);
    }

    private void rebuild() {
        int[] base = all();
        if (query.isEmpty()) {
            shown = base;
        } else {
            String[] nm = names();
            int[] tmp = new int[base.length];
            int n = 0;
            for (int i = 0; i < base.length; i++) {
                if (nm[i].contains(query) || Integer.toHexString(base[i]).equals(query)) tmp[n++] = base[i];
            }
            shown = Arrays.copyOf(tmp, n);
        }
        scrollRows = Math.max(0, Math.min(scrollRows, maxScroll()));
    }

    private int cellAt(double mx, double my) {
        int left = SIDEBAR + 4;
        if (mx < left || mx >= left + cols * CELL || my < 4) return -1;
        int col = (int) ((mx - left) / CELL);
        int row = (int) ((my - 4) / CELL);
        if (row >= rows) return -1;
        int index = (row + scrollRows) * cols + col;
        return index >= 0 && index < shown.length ? index : -1;
    }

    private boolean inScrollbar(double mx, double my) {
        int sbx = SIDEBAR + 4 + cols * CELL + 3;
        return Gfx.in(mx, my, sbx, 4, SB_W, rows * CELL);
    }

    private boolean inBack(double mx, double my) {
        return Gfx.in(mx, my, 4, this.height - 24, SIDEBAR - 8, 20);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        int total = (shown.length + cols - 1) / cols;
        if (dragging) {
            if (Gfx.leftDown()) scrollRows = Gfx.scrollFromMouse(mouseY, 4, rows * CELL, rows, total);
            else dragging = false;
        }

        g.fill(0, 0, this.width, this.height, 0xFF262626);
        g.fill(0, 0, SIDEBAR + 1, this.height, Gfx.BLACK);
        Gfx.bevel(g, 0, 0, SIDEBAR, this.height, Gfx.BODY, Gfx.BODY_LIGHT, Gfx.BODY_DARK);

        g.text(font, "Unicode table", 4, 6, Gfx.TEXT, false);
        g.text(font, "Name filter", 4, 25, Gfx.TEXT_DIM, false);
        Gfx.field(g, 4, FILTER_Y, SIDEBAR - 4, FILTER_Y + FIELD_H);
        g.text(font, "Jump to code (hex)", 4, JUMP_Y - 11, Gfx.TEXT_DIM, false);
        Gfx.field(g, 4, JUMP_Y, SIDEBAR - 4, JUMP_Y + FIELD_H);
        g.text(font, shown.length + " symbols", 4, 98, Gfx.TEXT_DIM, false);
        g.text(font, "LMB: add to chat", 4, 120, Gfx.TEXT_DIM, false);
        g.text(font, "RMB: copy", 4, 131, Gfx.TEXT_DIM, false);
        if (!lastAction.isEmpty()) g.text(font, lastAction, 4, 146, 0xFF55FF55, false);
        Gfx.slotButton(g, font, "Back to chat", 4, this.height - 24, SIDEBAR - 8, 20, inBack(mouseX, mouseY), false);

        int left = SIDEBAR + 4;
        int hover = cellAt(mouseX, mouseY);
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                int index = (r + scrollRows) * cols + c;
                int x = left + c * CELL;
                int y = 4 + r * CELL;
                Gfx.slot(g, x, y, x + CELL, y + CELL);
                if (index >= shown.length) continue;
                if (index == hover) g.fill(x + 1, y + 1, x + CELL - 1, y + CELL - 1, 0x80FFFFFF);
                String s = new String(Character.toChars(shown[index]));
                g.text(font, s, x + (CELL - font.width(s)) / 2, y + 4, Gfx.TEXT, false);
            }
        }

        Gfx.scrollbar(g, left + cols * CELL + 3, 4, SB_W, rows * CELL, scrollRows, rows, total);

        if (hover >= 0) {
            int cp = shown[hover];
            String name = Character.getName(cp);
            String line = "U+" + String.format("%04X", cp) + "  " + (name == null ? "" : name.toLowerCase(Locale.ROOT));
            g.text(font, line, left, this.height - 11, Gfx.TEXT, false);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x();
        double my = event.y();
        if (event.button() == SDLMouse.SDL_BUTTON_LEFT) {
            if (inBack(mx, my)) {
                onClose();
                return true;
            }
            if (inScrollbar(mx, my)) {
                int total = (shown.length + cols - 1) / cols;
                scrollRows = Gfx.scrollFromMouse(my, 4, rows * CELL, rows, total);
                dragging = true;
                return true;
            }
        }
        int cell = cellAt(mx, my);
        if (cell >= 0) {
            String s = new String(Character.toChars(shown[cell]));
            if (event.button() == SDLMouse.SDL_BUTTON_RIGHT) {
                Minecraft.getInstance().keyboardHandler.setClipboard(s);
                lastAction = "Copied " + s;
            } else {
                ChatPanel.pendingText = (ChatPanel.pendingText == null ? "" : ChatPanel.pendingText) + s;
                lastAction = "Added " + s + " to chat";
            }
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        if (mx > SIDEBAR) {
            scrollRows = Math.max(0, Math.min(maxScroll(), scrollRows - (int) Math.signum(vertical) * 3));
            return true;
        }
        return super.mouseScrolled(mx, my, horizontal, vertical);
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreenAndShow(parent);
    }
}
