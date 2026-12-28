package caldoris.arsenal.notes;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

public final class NoteLook {
    private NoteLook() {
    }

    static final int[] LABELS = {0, 0xFFE05555, 0xFFE0A030, 0xFFE0D84A, 0xFF55C060, 0xFF40B8C8, 0xFF5A78E8, 0xFFA060D8, 0xFFE070B0};
    static final int LEATHER = 0xFF7A4B26;

    private static final Identifier WINDOW = Identifier.withDefaultNamespace("textures/gui/advancements/window.png");
    private static final Identifier STONE = Identifier.withDefaultNamespace("textures/block/stone.png");
    private static final Identifier BUTTON = Identifier.withDefaultNamespace("widget/button");
    private static final Identifier BUTTON_HI = Identifier.withDefaultNamespace("widget/button_highlighted");
    private static final Identifier BUTTON_OFF = Identifier.withDefaultNamespace("widget/button_disabled");
    private static final int FL = 9, FT = 18, FB = 9, SW = 252, SH = 140;

    static int cover(int label) {
        return label > 0 && label < LABELS.length ? LABELS[label] : LEATHER;
    }

    static int shade(int argb, double f) {
        int r = (int) Math.min(255, ((argb >> 16) & 255) * f);
        int g = (int) Math.min(255, ((argb >> 8) & 255) * f);
        int b = (int) Math.min(255, (argb & 255) * f);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    static void button(GuiGraphicsExtractor g, Font font, String label, int x, int y, int w, int h, boolean hover, boolean on, boolean enabled) {
        g.blitSprite(RenderPipelines.GUI_TEXTURED, !enabled ? BUTTON_OFF : hover ? BUTTON_HI : BUTTON, x, y, w, h);
        int col = !enabled ? 0xFF707070 : on ? 0xFFFFD84A : hover ? 0xFFFFFFA0 : 0xFFFFFFFF;
        g.text(font, label, x + (w - font.width(label)) / 2, y + (h - 8) / 2, col, enabled);
    }

    static void stone(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        for (int ty = 0; ty < h; ty += 16) {
            for (int tx = 0; tx < w; tx += 16) {
                g.blit(RenderPipelines.GUI_TEXTURED, STONE, x + tx, y + ty, 0f, 0f, Math.min(16, w - tx), Math.min(16, h - ty), 16, 16);
            }
        }
        g.fill(x, y, x + w, y + h, 0x90000000);
    }

    private static void tile(GuiGraphicsExtractor g, int x, int y, int u, int v, int segW, int segH, int len, boolean horiz) {
        int seg = horiz ? segW : segH;
        for (int o = 0; o < len; o += seg) {
            int l = Math.min(seg, len - o);
            if (horiz) g.blit(RenderPipelines.GUI_TEXTURED, WINDOW, x + o, y, (float) u, (float) v, l, segH, 256, 256);
            else g.blit(RenderPipelines.GUI_TEXTURED, WINDOW, x, y + o, (float) u, (float) v, segW, l, 256, 256);
        }
    }

    static void frame(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        int midW = SW - FL * 2;
        int midH = SH - FT - FB;
        int r = x + w - FL;
        int b = y + h - FB;
        tile(g, x + FL, y, FL, 0, midW, FT, w - FL * 2, true);
        tile(g, x + FL, b, FL, SH - FB, midW, FB, w - FL * 2, true);
        tile(g, x, y + FT, 0, FT, FL, midH, h - FT - FB, false);
        tile(g, r, y + FT, SW - FL, FT, FL, midH, h - FT - FB, false);
        g.blit(RenderPipelines.GUI_TEXTURED, WINDOW, x, y, 0f, 0f, FL, FT, 256, 256);
        g.blit(RenderPipelines.GUI_TEXTURED, WINDOW, r, y, (float) (SW - FL), 0f, FL, FT, 256, 256);
        g.blit(RenderPipelines.GUI_TEXTURED, WINDOW, x, b, 0f, (float) (SH - FB), FL, FB, 256, 256);
        g.blit(RenderPipelines.GUI_TEXTURED, WINDOW, r, b, (float) (SW - FL), (float) (SH - FB), FL, FB, 256, 256);
    }

    static void cover(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
        int dark = shade(color, 0.55), mid = shade(color, 0.8), light = shade(color, 1.15);
        g.fill(x + 2, y + 3, x + w + 2, y + h + 3, 0x60000000);
        g.fill(x + 1, y, x + w - 1, y + h, 0xFF000000);
        g.fill(x, y + 1, x + w, y + h - 1, 0xFF000000);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, dark);
        g.fill(x + 2, y + 2, x + w - 2, y + h - 2, mid);
        g.fill(x + 2, y + 2, x + w - 2, y + 3, light);
        g.fill(x + 2, y + 2, x + 3, y + h - 2, light);
        for (int i = 6; i < w - 6; i += 4) {
            g.fill(x + i, y + 4, x + i + 2, y + 5, dark);
            g.fill(x + i, y + h - 5, x + i + 2, y + h - 4, dark);
        }
        for (int i = 6; i < h - 6; i += 4) {
            g.fill(x + 4, y + i, x + 5, y + i + 2, dark);
            g.fill(x + w - 5, y + i, x + w - 4, y + i + 2, dark);
        }
    }

    static void paper(GuiGraphicsExtractor g, int x, int y, int w, int h, int spine, boolean dark) {
        int base = dark ? 0xFF2E2E2E : 0xFFF4EBD3;
        int edge = dark ? 0xFF1E1E1E : 0xFFD9C9A3;
        int line = dark ? 0xFF3C3C3C : 0xFFE8DCBC;
        g.fill(x, y, x + w, y + h, base);
        int outer = spine == 0 ? 0 : -spine;
        if (spine == 0) {
            g.fill(x, y, x + 1, y + h, edge);
            g.fill(x + w - 1, y, x + w, y + h, edge);
            g.fill(x, y, x + w, y + 1, edge);
            g.fill(x, y + h - 1, x + w, y + h, edge);
        } else {
            int ox = outer < 0 ? x : x + w - 1;
            g.fill(ox, y, ox + 1, y + h, edge);
            int ox2 = outer < 0 ? x + 2 : x + w - 3;
            g.fill(ox2, y + 1, ox2 + 1, y + h - 1, line);
            int ox3 = outer < 0 ? x + 4 : x + w - 5;
            g.fill(ox3, y + 2, ox3 + 1, y + h - 2, line);
            g.fill(x, y, x + w, y + 1, edge);
            g.fill(x, y + h - 1, x + w, y + h, edge);
            for (int k = 0; k < 18; k++) {
                int a = (int) (0x3C * (18 - k) / 18.0);
                int col = a << 24 | (dark ? 0x000000 : 0x5A3C14);
                int sx = spine < 0 ? x + w - 1 - k : x + k;
                g.fill(sx, y + 1, sx + 1, y + h - 1, col);
            }
        }
    }

    private static int lerp(int c0, int c1, int i, int n) {
        int a = (c0 >>> 24), a1 = (c1 >>> 24);
        int out = 0;
        for (int sh = 24; sh >= 0; sh -= 8) {
            int v0 = (c0 >>> sh) & 255, v1 = (c1 >>> sh) & 255;
            out |= (v0 + (v1 - v0) * i / Math.max(1, n)) << sh;
        }
        return out;
    }

    public static void box(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
        int bg = 0xF0100010, top = 0x505000FF, bottom = 0x5028007F;
        g.fill(x0 - 3, y0 - 4, x1 + 3, y0 - 3, bg);
        g.fill(x0 - 3, y1 + 3, x1 + 3, y1 + 4, bg);
        g.fill(x0 - 3, y0 - 3, x1 + 3, y1 + 3, bg);
        g.fill(x0 - 4, y0 - 3, x0 - 3, y1 + 3, bg);
        g.fill(x1 + 3, y0 - 3, x1 + 4, y1 + 3, bg);
        int n = (y1 + 3 - 1) - (y0 - 3 + 1);
        for (int i = 0; i < n; i++) {
            int col = lerp(top, bottom, i, n);
            g.fill(x0 - 3, y0 - 2 + i, x0 - 2, y0 - 1 + i, col);
            g.fill(x1 + 2, y0 - 2 + i, x1 + 3, y0 - 1 + i, col);
        }
        g.fill(x0 - 3, y0 - 3, x1 + 3, y0 - 2, top);
        g.fill(x0 - 3, y1 + 2, x1 + 3, y1 + 3, bottom);
    }

    public static void tooltip(GuiGraphicsExtractor g, Font font, String text, int mx, int my, int screenW, int screenH) {
        String[] lines = text.split("\n");
        int w = 0;
        for (String l : lines) w = Math.max(w, font.width(l));
        int h = lines.length * 10 - 2;
        int x = mx + 12, y = my - 12;
        if (x + w + 8 > screenW) x = Math.max(8, mx - w - 16);
        if (y + h + 8 > screenH) y = screenH - h - 8;
        if (y < 8) y = 8;
        box(g, x, y, x + w, y + h);
        for (int i = 0; i < lines.length; i++) g.text(font, lines[i], x, y + i * 10, i == 0 ? 0xFFFFFFFF : 0xFFAAAAAA, true);
    }

    private static final Identifier BOOK_TEX = Identifier.fromNamespaceAndPath("arsenal", "textures/gui/notes/book.png");
    private static final Identifier TAB_LEFT = Identifier.fromNamespaceAndPath("arsenal", "textures/gui/notes/tab_left.png");

    public static final int TAB_W = 23, TAB_H = 23;

    static void leftTab(GuiGraphicsExtractor g, int bookX, int y, boolean selected) {
        g.blit(RenderPipelines.GUI_TEXTURED, TAB_LEFT, bookX - (selected ? 22 : 20), y, 0f, 0f, TAB_W, TAB_H, 23, 23);
    }

    static void rightTab(GuiGraphicsExtractor g, int bookRight, int y, int slot, boolean selected) {
        g.blit(RenderPipelines.GUI_TEXTURED, BOOK_TEX, bookRight - (selected ? 1 : 3), y, 0f, slot == 0 ? 388f : 413f, TAB_W, TAB_H, 512, 512);
    }

    static void dim(GuiGraphicsExtractor g, int screenW, int screenH) {
        g.fill(0, 0, screenW, screenH, 0xC0000000);
    }
}
