package caldoris.arsenal.panel;

import caldoris.arsenal.Features;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class ChatPanel extends AbstractWidget {
    public static final int SIDE_W = 18;
    public static final int STRIP_H = 15;
    public static final int BODY_W = 151;
    public static final int BODY_H = 141;
    public static final int WIDTH = SIDE_W + BODY_W;
    public static final int HEIGHT = STRIP_H + BODY_H;
    private static final int SIDE_TAB_H = 19;
    private static final int SIDE_TAB_GAP = 2;

    public static boolean open = false;
    public boolean closeOnReselect = false;
    private static int selected = 0;
    public static String pendingText = null;

    private static final class Tab {
        final String icon;
        final String name;
        final Page page;
        Tab(String icon, String name, Page page) {
            this.icon = icon;
            this.name = name;
            this.page = page;
        }
    }

    private final List<Tab> tabs = new ArrayList<>();
    private final Runnable openUnicode;
    private final Runnable refocusInput;
    public Runnable frameHook = () -> {
    };

    public ChatPanel(int x, int y, Consumer<String> inserter, Runnable refocusInput, Runnable openUnicode) {
        this(x, y, inserter, refocusInput, openUnicode, null);
    }

    public ChatPanel(int x, int y, Consumer<String> inserter, Runnable refocusInput, Runnable openUnicode, Page formatPage) {
        super(x, y, WIDTH, HEIGHT, Component.literal("Chat panel"));
        this.openUnicode = openUnicode;
        this.refocusInput = refocusInput;
        if (!Features.isDisabled("symbols")) tabs.add(new Tab("☺", "Symbols", new SymbolsPage(inserter, refocusInput)));
        if (!Features.isDisabled("fonts")) tabs.add(new Tab("Aa", "Fonts", new FontsPage(refocusInput)));
        if (formatPage != null) tabs.add(new Tab("B", "Format", formatPage));
        else if (!Features.isDisabled("chatnotify")) tabs.add(new Tab("♪", "Notify", new NotifyPage(refocusInput)));
        if (!Features.isDisabled("unicodetable")) tabs.add(new Tab("Ω", "Unicode table", null));
        if (selected >= tabs.size() || (selected >= 0 && tabs.get(selected).page == null)) selected = firstPageIndex();
        for (Tab t : tabs) if (t.page != null) t.page.layout(bodyX(), bodyY());
        this.visible = open;
        refreshVisibility();
    }

    public boolean hasTabs() {
        return !tabs.isEmpty();
    }

    private int firstPageIndex() {
        for (int i = 0; i < tabs.size(); i++) if (tabs.get(i).page != null) return i;
        return -1;
    }

    private Page current() {
        return selected >= 0 && selected < tabs.size() ? tabs.get(selected).page : null;
    }

    public int bodyX() {
        return getX() + SIDE_W;
    }

    public int bodyY() {
        return getY() + STRIP_H;
    }

    public List<AbstractWidget> allWidgets() {
        List<AbstractWidget> out = new ArrayList<>();
        for (Tab t : tabs) if (t.page != null) out.addAll(t.page.widgets());
        return out;
    }

    public boolean ownsFocus(Object focused) {
        Page p = current();
        if (p == null) return false;
        for (EditBox b : p.textBoxes()) if (b == focused) return true;
        return false;
    }

    public EditBox pollFocusRequest() {
        Page p = current();
        return p == null ? null : p.pollFocusRequest();
    }

    public void setOpen(boolean value) {
        open = value;
        this.visible = value;
        refreshVisibility();
    }

    public void toggle() {
        setOpen(!open);
    }

    private void refreshVisibility() {
        for (int i = 0; i < tabs.size(); i++) {
            Page p = tabs.get(i).page;
            if (p != null) p.setShown(open && i == selected);
        }
    }

    private void select(int index) {
        selected = index;
        refreshVisibility();
    }

    private int sideTabY(int i) {
        return bodyY() + 4 + i * (SIDE_TAB_H + SIDE_TAB_GAP);
    }

    private int sideTabAt(double mx, double my) {
        for (int i = 0; i < tabs.size(); i++) {
            if (Gfx.in(mx, my, getX(), sideTabY(i), SIDE_W, SIDE_TAB_H)) return i;
        }
        return -1;
    }

    @Override
    public boolean isMouseOver(double mx, double my) {
        if (!visible) return false;
        Page p = current();
        if (p != null) {
            for (AbstractWidget w : p.widgets()) {
                if (w.visible && w.isMouseOver(mx, my)) return false;
            }
        }
        return Gfx.in(mx, my, getX(), getY(), WIDTH, HEIGHT);
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        frameHook.run();
        if (!visible) return;
        Font font = Minecraft.getInstance().font;
        int bx = bodyX();
        int by = bodyY();

        g.fill(bx, by - 1, bx + BODY_W, by + BODY_H + 1, Gfx.BLACK);
        g.fill(bx - 1, by, bx + BODY_W + 1, by + BODY_H, Gfx.BLACK);
        Gfx.bevel(g, bx, by, bx + BODY_W, by + BODY_H, Gfx.BODY, Gfx.BODY_LIGHT, Gfx.BODY_DARK);

        int hover = sideTabAt(mouseX, mouseY);
        for (int i = 0; i < tabs.size(); i++) {
            boolean sel = i == selected && tabs.get(i).page != null;
            int ty = sideTabY(i);
            int tx = sel ? getX() : getX() + 2;
            g.fill(tx + 1, ty, bx, ty + SIDE_TAB_H, Gfx.BLACK);
            g.fill(tx, ty + 1, bx, ty + SIDE_TAB_H - 1, Gfx.BLACK);
            int fill = sel ? Gfx.BODY : (i == hover ? 0xFF4A4A4A : 0xFF333333);
            g.fill(tx + 1, ty + 1, bx, ty + SIDE_TAB_H - 1, fill);
            g.fill(tx + 1, ty + 1, bx, ty + 2, Gfx.BODY_LIGHT);
            g.fill(tx + 1, ty + 1, tx + 2, ty + SIDE_TAB_H - 1, Gfx.BODY_LIGHT);
            if (sel) {
                g.fill(bx - 1, ty + 1, bx + 1, ty + SIDE_TAB_H - 1, Gfx.BODY);
            }
            String icon = tabs.get(i).icon;
            g.text(font, icon, tx + (bx - tx - font.width(icon)) / 2 + (sel ? 0 : 0), ty + 6, Gfx.TEXT, false);
        }

        Page p = current();
        if (p != null) {
            p.renderStrip(g, bx, getY(), mouseX, mouseY);
            p.render(g, bx, by, mouseX, mouseY);
        }

        if (hover >= 0) {
            String n = tabs.get(hover).name;
            int w = font.width(n) + 6;
            int lx = getX() - w - 3;
            int ly = sideTabY(hover) + 5;
            caldoris.arsenal.notes.NoteLook.box(g, lx - 3, ly, lx + w - 9, ly + 8);
            g.text(font, n, lx - 3, ly, 0xFFFFFFFF, true);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (!visible) return false;
        double mx = event.x();
        double my = event.y();
        int tab = sideTabAt(mx, my);
        if (tab >= 0) {
            if (tabs.get(tab).page == null) {
                openUnicode.run();
            } else if (closeOnReselect && tab == selected) {
                setOpen(false);
            } else {
                select(tab);
                refocusInput.run();
            }
            return true;
        }
        Page p = current();
        if (p != null) {
            boolean shift = caldoris.arsenal.util.Input.shiftDown();
            if (p.click(mx, my, event.button(), shift, bodyX(), bodyY())) return true;
        }
        return isMouseOver(mx, my);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return false;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        if (!visible || !isMouseOver(mx, my)) return false;
        Page p = current();
        return p != null && p.scroll(mx, my, vertical, bodyX(), bodyY());
    }

    @Override
    public void updateWidgetNarration(NarrationElementOutput builder) {
        this.defaultButtonNarrationText(builder);
    }
}
