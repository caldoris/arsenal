package caldoris.arsenal.panel;

import org.lwjgl.sdl.SDLMouse;
import caldoris.arsenal.notes.NoteLook;
import caldoris.arsenal.notes.NoteText;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

import java.util.function.Consumer;
import java.util.function.Supplier;

public class FormatPage extends Page {
    private static final int PAD = 6;
    private static final String CODES = "p79abcde" + "08123456";
    private static final int[] RGB = new int[128];
    private static final String[] NAMES = new String[128];

    static {
        String order = "0123456789abcdef";
        int[] rgb = {0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA,
                0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF};
        String[] names = {"Black", "Dark Blue", "Dark Green", "Dark Aqua", "Dark Red", "Dark Purple", "Gold", "Gray",
                "Dark Gray", "Blue", "Green", "Aqua", "Red", "Light Purple", "Yellow", "White"};
        for (int i = 0; i < 16; i++) {
            RGB[order.charAt(i)] = rgb[i];
            NAMES[order.charAt(i)] = names[i];
        }
        RGB['p'] = 0x7B593D;
        NAMES['p'] = "Default (brown)";
    }

    private static final String[][] STYLES = {
            {"b", "§lB", "Bold", "Ctrl+B", "l"}, {"i", "§oI", "Italic", "Ctrl+I", "o"}, {"u", "§nU", "Underline", "Ctrl+U", "n"},
            {"s", "§mS", "Strikethrough", "Ctrl+S", "m"}, {"k", "§kA", "Scrambled", "Ctrl+H", "k"}};

    private final Consumer<String> apply;
    private final Supplier<String> state;
    private final Runnable refocus;

    public FormatPage(Consumer<String> apply, Supplier<String> state, Runnable refocus) {
        this.apply = apply;
        this.state = state;
        this.refocus = refocus;
    }

    @Override
    public String name() {
        return "Format";
    }

    @Override
    public String icon() {
        return "B";
    }

    private int[] styleRect(int bx, int by, int i) {
        return new int[]{bx + PAD + i * 27, by + 18, 25, 16};
    }

    private int[] colorRect(int bx, int by, int i) {
        return new int[]{bx + PAD + (i % 8) * 18, by + 51 + (i / 8) * 17, 17, 16};
    }

    private static char slotCode(int i) {
        return CODES.charAt(i);
    }

    private boolean styleOn(String code) {
        return state.get().contains("§" + code);
    }

    private char colorNow() {
        String s = state.get();
        if (s.length() >= 2 && s.charAt(0) == '§' && "lonmk".indexOf(s.charAt(1)) < 0) return s.charAt(1);
        return 'p';
    }

    private static final Identifier BTN = Identifier.withDefaultNamespace("widget/button");
    private static final Identifier BTN_HI = Identifier.withDefaultNamespace("widget/button_highlighted");
    private static final Identifier BTN_DOWN = Identifier.withDefaultNamespace("widget/button_disabled");

    private static void pad(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean pressed, boolean hover) {
        if (pressed) {
            g.blitSprite(RenderPipelines.GUI_TEXTURED, BTN_DOWN, x, y, w, h);
            g.fill(x, y, x + w, y + 1, 0x70000000);
            g.fill(x, y, x + 1, y + h, 0x70000000);
            if (hover) g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0x28FFFFFF);
        } else {
            g.blitSprite(RenderPipelines.GUI_TEXTURED, hover ? BTN_HI : BTN, x, y, w, h);
        }
    }

    @Override
    public void render(GuiGraphicsExtractor g, int bx, int by, int mx, int my) {
        Font font = Minecraft.getInstance().font;
        g.text(font, "Style", bx + PAD, by + 7, Gfx.TEXT_DIM, false);
        String tip = null;
        for (int i = 0; i < STYLES.length; i++) {
            int[] r = styleRect(bx, by, i);
            boolean hover = Gfx.in(mx, my, r[0], r[1], r[2], r[3]);
            boolean on = styleOn(STYLES[i][4]);
            pad(g, r[0], r[1], r[2], r[3], on, hover);
            int tw = NoteText.width(font, STYLES[i][1]);
            g.text(font, NoteText.seq(STYLES[i][1]), r[0] + (r[2] - tw) / 2, r[1] + 4, 0xFFFFFFFF, true);
            if (hover) tip = STYLES[i][2] + "\n" + STYLES[i][3];
        }
        g.text(font, "Color", bx + PAD, by + 40, Gfx.TEXT_DIM, false);
        char now = colorNow();
        for (int i = 0; i < 16; i++) {
            int[] r = colorRect(bx, by, i);
            boolean hover = Gfx.in(mx, my, r[0], r[1], r[2], r[3]);
            char code = slotCode(i);
            boolean on = now == code;
            pad(g, r[0], r[1], r[2], r[3], on, hover);
            int rgb = RGB[code];
            g.fill(r[0] + 4, r[1] + 3, r[0] + r[2] - 4, r[1] + r[3] - 3, 0xFF000000);
            g.fill(r[0] + 5, r[1] + 4, r[0] + r[2] - 5, r[1] + r[3] - 4, 0xFF000000 | rgb);
            if (hover) tip = NAMES[code] + "\n" + (i < 8 ? "Ctrl+" : "Ctrl+Shift+") + (i % 8 + 1);
        }
        if (tip != null) NoteLook.tooltip(g, font, tip, mx, my, Minecraft.getInstance().getWindow().getGuiScaledWidth(), Minecraft.getInstance().getWindow().getGuiScaledHeight());
    }

    @Override
    public boolean click(double mx, double my, int button, boolean shift, int bx, int by) {
        if (button != SDLMouse.SDL_BUTTON_LEFT) return false;
        for (int i = 0; i < STYLES.length; i++) {
            int[] r = styleRect(bx, by, i);
            if (Gfx.in(mx, my, r[0], r[1], r[2], r[3])) {
                apply.accept(STYLES[i][0]);
                refocus.run();
                return true;
            }
        }
        for (int i = 0; i < 16; i++) {
            int[] r = colorRect(bx, by, i);
            if (Gfx.in(mx, my, r[0], r[1], r[2], r[3])) {
                apply.accept(i == 0 ? "cp" : "c" + Integer.toHexString("0123456789abcdef".indexOf(slotCode(i))));
                refocus.run();
                return true;
            }
        }
        return false;
    }
}
