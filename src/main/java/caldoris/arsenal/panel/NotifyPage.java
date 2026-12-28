package caldoris.arsenal.panel;

import org.lwjgl.sdl.SDLMouse;
import caldoris.arsenal.notify.ChatNotify;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

import java.util.List;

public class NotifyPage extends Page {
    private static final int PAD = 5;
    private static final int ROW = 14;
    private static final int ROWS = 8;
    private static final int LIST_W = ChatPanel.BODY_W - 2 * PAD - 11;
    private static final int FULL_W = ChatPanel.BODY_W - 2 * PAD;

    private static final int[] COLORS = {
            0xFFFFFF, 0xFFFF55, 0xFFAA00, 0xFF8800, 0xFF5555, 0xAA0000, 0xFFAAAA, 0xFF55FF,
            0xAA00AA, 0x5555FF, 0x0000AA, 0x55FFFF, 0x00AAAA, 0x55FF55, 0x00AA00, 0xAAAAAA};
    private static final int[] VOLUMES = {25, 50, 75, 100, 125, 150, 175, 200};
    private static final int[] PITCHES = {50, 75, 100, 150, 200};

    private final Runnable refocusInput;
    private final EditBox keywordBox;
    private int scroll = 0;
    private ChatNotify.Rule editing = null;
    private boolean isShown = false;
    private boolean dragging = false;
    private EditBox focusRequest = null;

    public NotifyPage(Runnable refocusInput) {
        this.refocusInput = refocusInput;
        keywordBox = new EditBox(Minecraft.getInstance().font, 0, 0, FULL_W - 6, 9, Component.literal("Keyword"));
        keywordBox.setBordered(false);
        keywordBox.setMaxLength(64);
        keywordBox.setHint(Component.literal("Keyword (e.g. your name)"));
        keywordBox.setResponder(text -> {
            if (editing != null) editing.keyword = text;
        });
        keywordBox.visible = false;
    }

    @Override
    public String name() {
        return "Notify";
    }

    @Override
    public String icon() {
        return "♪";
    }

    @Override
    public List<AbstractWidget> widgets() {
        return List.of(keywordBox);
    }

    @Override
    public List<EditBox> textBoxes() {
        return List.of(keywordBox);
    }

    @Override
    public EditBox pollFocusRequest() {
        EditBox r = focusRequest;
        focusRequest = null;
        return r;
    }

    @Override
    public void layout(int bx, int by) {
        keywordBox.setX(bx + PAD + 3);
        keywordBox.setY(by + 4 + 3);
    }

    @Override
    public void setShown(boolean shown) {
        isShown = shown;
        if (!shown && editing != null) finishEditing(false);
        keywordBox.visible = shown && editing != null;
        if (!shown || editing == null) keywordBox.setFocused(false);
    }

    private void startEditing(ChatNotify.Rule rule) {
        editing = rule;
        keywordBox.setValue(rule.keyword);
        keywordBox.visible = isShown;
        keywordBox.setFocused(false);
    }

    private void finishEditing(boolean delete) {
        if (editing != null) {
            if (delete || editing.keyword.isBlank()) ChatNotify.rules().remove(editing);
            ChatNotify.save();
        }
        editing = null;
        keywordBox.visible = false;
        keywordBox.setFocused(false);
        keywordBox.setValue("");
        int max = Math.max(0, ChatNotify.rules().size() - ROWS);
        scroll = Math.min(scroll, max);
    }

    private static final int SW_ROW1 = 23;
    private static final int SW_ROW2 = 36;
    private static final int MODE_Y = 52;
    private static final int SOUND_Y = 68;
    private static final int VOL_Y = 84;
    private static final int PREVIEW_Y = 103;
    private static final int END_Y = 118;
    private static final int BTN_H = 13;

    private int swatchAt(double mx, double my, int bx, int by) {
        for (int i = 0; i < COLORS.length; i++) {
            int row = i / 8;
            int col = i % 8;
            int x = bx + PAD + col * 18;
            int y = by + (row == 0 ? SW_ROW1 : SW_ROW2);
            if (Gfx.in(mx, my, x, y, 15, 11)) return i;
        }
        return -1;
    }

    private void drawButton(GuiGraphicsExtractor g, Font font, String label, int x, int y, int w, int mx, int my) {
        Gfx.slotButton(g, font, label, x, y, w, BTN_H, Gfx.in(mx, my, x, y, w, BTN_H), false);
    }

    @Override
    public void render(GuiGraphicsExtractor g, int bx, int by, int mx, int my) {
        Font font = Minecraft.getInstance().font;
        int left = bx + PAD;
        if (editing == null) {
            renderList(g, font, bx, by, mx, my);
            return;
        }
        ChatNotify.Rule r = editing;

        Gfx.field(g, left, by + 4, left + FULL_W, by + 19);

        for (int i = 0; i < COLORS.length; i++) {
            int row = i / 8;
            int col = i % 8;
            int x = left + col * 18;
            int y = by + (row == 0 ? SW_ROW1 : SW_ROW2);
            boolean sel = COLORS[i] == r.color;
            g.fill(x - 1, y - 1, x + 16, y + 12, sel ? Gfx.TEXT : Gfx.BLACK);
            g.fill(x, y, x + 15, y + 11, 0xFF000000 | COLORS[i]);
        }

        drawButton(g, font, "Highlight: " + (r.wholeMessage ? "whole message" : "keyword only"), left, by + MODE_Y, FULL_W, mx, my);
        drawButton(g, font, "Sound: " + ChatNotify.soundLabel(r.sound), left, by + SOUND_Y, FULL_W, mx, my);
        int half = (FULL_W - 3) / 2;
        drawButton(g, font, "Volume: " + r.volume + "%", left, by + VOL_Y, half, mx, my);
        drawButton(g, font, "Pitch: " + (r.pitch / 100) + "." + String.format("%02d", r.pitch % 100), left + half + 3, by + VOL_Y, half, mx, my);

        String sample = "<Steve> hello " + (r.keyword.isBlank() ? "keyword" : r.keyword);
        while (sample.length() > 1 && font.width(sample) > FULL_W) sample = sample.substring(0, sample.length() - 1);
        g.text(font, sample, left, by + PREVIEW_Y, r.wholeMessage ? 0xFF000000 | r.color : Gfx.TEXT, false);
        if (!r.wholeMessage && !r.keyword.isBlank()) {
            String head = "<Steve> hello ";
            int hw = font.width(head);
            if (hw < FULL_W) {
                String k = r.keyword;
                while (k.length() > 1 && hw + font.width(k) > FULL_W) k = k.substring(0, k.length() - 1);
                g.text(font, k, left + hw, by + PREVIEW_Y, 0xFF000000 | r.color, false);
            }
        }

        drawButton(g, font, "Done", left, by + END_Y, half, mx, my);
        drawButton(g, font, "Delete", left + half + 3, by + END_Y, half, mx, my);
    }

    private int rowAt(double mx, double my, int bx, int by) {
        int left = bx + PAD;
        int top = by + PAD;
        if (mx < left || mx >= left + LIST_W || my < top || my >= top + ROW * ROWS) return -1;
        int index = scroll + (int) ((my - top) / ROW);
        return index < ChatNotify.rules().size() ? index : -1;
    }

    private void renderList(GuiGraphicsExtractor g, Font font, int bx, int by, int mx, int my) {
        List<ChatNotify.Rule> rules = ChatNotify.rules();
        int left = bx + PAD;
        int top = by + PAD;
        int hover = rowAt(mx, my, bx, by);
        if (dragging) {
            if (Gfx.leftDown()) scroll = Gfx.scrollFromMouse(my, top, ROW * ROWS, ROWS, rules.size());
            else dragging = false;
        }
        for (int r = 0; r < ROWS; r++) {
            int index = scroll + r;
            int ry = top + r * ROW;
            Gfx.slot(g, left, ry, left + LIST_W, ry + ROW);
            if (index >= rules.size()) continue;
            ChatNotify.Rule rule = rules.get(index);
            if (index == hover) g.fill(left + 1, ry + 1, left + LIST_W - 1, ry + ROW - 1, 0x40FFFFFF);
            g.fill(left + 3, ry + 3, left + 12, ry + 12, Gfx.BLACK);
            g.fill(left + 4, ry + 4, left + 11, ry + 11, 0xFF202020);
            if (rule.enabled) g.text(font, "✔", left + 4, ry + 3, 0xFF55FF55, false);
            g.fill(left + 15, ry + 3, left + 24, ry + 12, Gfx.BLACK);
            g.fill(left + 16, ry + 4, left + 23, ry + 11, 0xFF000000 | rule.color);
            String label = rule.keyword;
            int maxW = LIST_W - 30 - (rule.sound.isEmpty() ? 0 : 10);
            while (label.length() > 1 && font.width(label) > maxW) label = label.substring(0, label.length() - 1);
            g.text(font, label, left + 28, ry + 3, rule.enabled ? Gfx.TEXT : Gfx.TEXT_DIM, false);
            if (!rule.sound.isEmpty()) g.text(font, "♪", left + LIST_W - 10, ry + 3, Gfx.TEXT_DIM, false);
        }
        Gfx.scrollbar(g, left + LIST_W + 3, top, 8, ROW * ROWS, scroll, ROWS, rules.size());

        int addY = top + ROW * ROWS + 4;
        Gfx.slotButton(g, font, rules.isEmpty() ? "+ Add a keyword" : "+ Add keyword", left, addY, FULL_W, BTN_H + 2,
                Gfx.in(mx, my, left, addY, FULL_W, BTN_H + 2), false);
    }

    @Override
    public boolean click(double mx, double my, int button, boolean shift, int bx, int by) {
        int left = bx + PAD;
        if (editing == null) {
            int row = rowAt(mx, my, bx, by);
            if (row >= 0) {
                ChatNotify.Rule rule = ChatNotify.rules().get(row);
                if (Gfx.in(mx, my, left + 3, by + PAD + (row - scroll) * ROW + 3, 9, 9)) {
                    rule.enabled = !rule.enabled;
                    ChatNotify.save();
                } else {
                    startEditing(rule);
                }
                refocusInput.run();
                return true;
            }
            int top = by + PAD;
            int sbx = left + LIST_W + 3;
            if (mx >= sbx && mx < sbx + 8 && my >= top && my < top + ROW * ROWS) {
                scroll = Gfx.scrollFromMouse(my, top, ROW * ROWS, ROWS, ChatNotify.rules().size());
                dragging = true;
                return true;
            }
            int addY = top + ROW * ROWS + 4;
            if (Gfx.in(mx, my, left, addY, FULL_W, BTN_H + 2)) {
                ChatNotify.Rule fresh = new ChatNotify.Rule();
                ChatNotify.rules().add(fresh);
                scroll = Math.max(0, ChatNotify.rules().size() - ROWS);
                startEditing(fresh);
                focusRequest = keywordBox;
                return true;
            }
            return false;
        }

        ChatNotify.Rule r = editing;
        int sw = swatchAt(mx, my, bx, by);
        if (sw >= 0) {
            r.color = COLORS[sw];
            ChatNotify.save();
            refocusKeep();
            return true;
        }
        int half = (FULL_W - 3) / 2;
        if (Gfx.in(mx, my, left, by + MODE_Y, FULL_W, BTN_H)) {
            r.wholeMessage = !r.wholeMessage;
            ChatNotify.save();
            refocusKeep();
            return true;
        }
        if (Gfx.in(mx, my, left, by + SOUND_Y, FULL_W, BTN_H)) {
            int idx = 0;
            for (int i = 0; i < ChatNotify.SOUNDS.length; i++) if (ChatNotify.SOUNDS[i].id().equals(r.sound)) idx = i;
            int n = ChatNotify.SOUNDS.length;
            idx = (idx + (button == SDLMouse.SDL_BUTTON_RIGHT ? n - 1 : 1)) % n;
            r.sound = ChatNotify.SOUNDS[idx].id();
            ChatNotify.save();
            ChatNotify.play(r);
            refocusKeep();
            return true;
        }
        if (Gfx.in(mx, my, left, by + VOL_Y, half, BTN_H)) {
            r.volume = next(VOLUMES, r.volume, button == SDLMouse.SDL_BUTTON_RIGHT);
            ChatNotify.save();
            ChatNotify.play(r);
            refocusKeep();
            return true;
        }
        if (Gfx.in(mx, my, left + half + 3, by + VOL_Y, half, BTN_H)) {
            r.pitch = next(PITCHES, r.pitch, button == SDLMouse.SDL_BUTTON_RIGHT);
            ChatNotify.save();
            ChatNotify.play(r);
            refocusKeep();
            return true;
        }
        if (Gfx.in(mx, my, left, by + END_Y, half, BTN_H)) {
            finishEditing(false);
            refocusInput.run();
            return true;
        }
        if (Gfx.in(mx, my, left + half + 3, by + END_Y, half, BTN_H)) {
            finishEditing(true);
            refocusInput.run();
            return true;
        }
        return false;
    }

    private void refocusKeep() {
    }

    private static int next(int[] values, int current, boolean backwards) {
        int idx = 0;
        for (int i = 0; i < values.length; i++) if (values[i] == current) idx = i;
        int n = values.length;
        return values[(idx + (backwards ? n - 1 : 1)) % n];
    }

    @Override
    public boolean scroll(double mx, double my, double amount, int bx, int by) {
        if (editing != null) return true;
        int max = Math.max(0, ChatNotify.rules().size() - ROWS);
        scroll = Math.max(0, Math.min(max, scroll - (int) Math.signum(amount) * 2));
        return true;
    }
}
