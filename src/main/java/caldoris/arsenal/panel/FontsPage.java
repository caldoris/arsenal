package caldoris.arsenal.panel;

import caldoris.arsenal.font.ChatFonts;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.List;

public class FontsPage extends Page {
    private static final int PAD = 5;
    private static final int ROW = 13;
    private static final int ROWS = 9;
    private static final int LIST_W = ChatPanel.BODY_W - 2 * PAD - 11;

    private final Runnable refocusInput;
    private int scroll = 0;
    private boolean dragging = false;

    public FontsPage(Runnable refocusInput) {
        this.refocusInput = refocusInput;
    }

    @Override
    public String name() {
        return "Fonts";
    }

    @Override
    public String icon() {
        return "Aa";
    }

    private int rowAt(double mx, double my, int bx, int by) {
        int left = bx + PAD;
        int top = by + PAD;
        if (mx < left || mx >= left + LIST_W || my < top || my >= top + ROW * ROWS) return -1;
        int index = scroll + (int) ((my - top) / ROW);
        return index < ChatFonts.all().size() ? index : -1;
    }

    @Override
    public void render(GuiGraphicsExtractor g, int bx, int by, int mx, int my) {
        Font font = Minecraft.getInstance().font;
        List<ChatFonts.ConvFont> all = ChatFonts.all();
        ChatFonts.ConvFont current = ChatFonts.current();
        int left = bx + PAD;
        int top = by + PAD;
        int hover = rowAt(mx, my, bx, by);
        if (dragging) {
            if (Gfx.leftDown()) scroll = Gfx.scrollFromMouse(my, top, ROW * ROWS, ROWS, all.size());
            else dragging = false;
        }

        for (int r = 0; r < ROWS; r++) {
            int index = scroll + r;
            int ry = top + r * ROW;
            Gfx.slot(g, left, ry, left + LIST_W, ry + ROW);
            if (index >= all.size()) continue;
            ChatFonts.ConvFont f = all.get(index);
            boolean sel = f == current;
            if (sel) g.fill(left + 1, ry + 1, left + LIST_W - 1, ry + ROW - 1, 0x60FFD84A);
            else if (index == hover) g.fill(left + 1, ry + 1, left + LIST_W - 1, ry + ROW - 1, 0x40FFFFFF);
            String label = f.label();
            while (label.length() > 1 && font.width(label) > LIST_W - 6) label = label.substring(0, label.length() - 1);
            g.text(font, label, left + 3, ry + 3, sel ? Gfx.GOLD : Gfx.TEXT, false);
        }
        Gfx.scrollbar(g, left + LIST_W + 3, top, 8, ROW * ROWS, scroll, ROWS, all.size());

        int py = top + ROW * ROWS + 5;
        String preview = current.convert("The quick brown fox");
        while (preview.length() > 1 && font.width(preview) > ChatPanel.BODY_W - 2 * PAD) preview = preview.substring(0, preview.length() - 1);
        g.text(font, preview, left, py, Gfx.TEXT, false);
    }

    @Override
    public boolean click(double mx, double my, int button, boolean shift, int bx, int by) {
        int row = rowAt(mx, my, bx, by);
        if (row >= 0) {
            ChatFonts.setCurrent(ChatFonts.all().get(row));
            refocusInput.run();
            return true;
        }
        int sbx = bx + PAD + LIST_W + 3;
        int top = by + PAD;
        if (mx >= sbx && mx < sbx + 8 && my >= top && my < top + ROW * ROWS) {
            scroll = Gfx.scrollFromMouse(my, top, ROW * ROWS, ROWS, ChatFonts.all().size());
            dragging = true;
            return true;
        }
        return false;
    }

    @Override
    public boolean scroll(double mx, double my, double amount, int bx, int by) {
        int max = Math.max(0, ChatFonts.all().size() - ROWS);
        scroll = Math.max(0, Math.min(max, scroll - (int) Math.signum(amount) * 2));
        return true;
    }
}
