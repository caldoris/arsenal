package caldoris.arsenal.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

public final class HoverTip {
    private HoverTip() {}

    private static final String TAG = "\u0001arsenal-tip:";
    private static Method styleAt;
    private static boolean looked;

    private static void look() {
        if (looked) return;
        looked = true;
        for (Method m : ChatComponent.class.getDeclaredMethods()) {
            if (m.getReturnType() == Style.class && m.getParameterCount() == 2
                    && m.getParameterTypes()[0] == double.class && m.getParameterTypes()[1] == double.class) {
                try {
                    m.setAccessible(true);
                    styleAt = m;
                    return;
                } catch (Throwable ignored) {
                }
            }
        }
    }

    public static boolean available() {
        look();
        return styleAt != null;
    }

    public static HoverEvent of(String text) {
        if (!available()) return new HoverEvent.ShowText(Chat.gray(text));
        return new HoverEvent.ShowText(Component.empty().withStyle(s -> s.withInsertion(TAG + text)));
    }

    public static void draw(GuiGraphicsExtractor g, int mx, int my) {
        try {
            if (!available()) return;
            ChatComponent chat = Chat.chat();
            if (chat == null) return;
            Object r = styleAt.invoke(chat, (double) mx, (double) my);
            if (!(r instanceof Style st)) return;
            if (!(st.getHoverEvent() instanceof HoverEvent.ShowText show)) return;
            String ins = show.value().getStyle().getInsertion();
            if (ins == null || !ins.startsWith(TAG)) return;
            String text = ins.substring(TAG.length());
            Minecraft mc = Minecraft.getInstance();
            Font font = mc.font;
            int sw = mc.getWindow().getGuiScaledWidth();
            int sh = mc.getWindow().getGuiScaledHeight();
            int maxW = Math.max(120, Math.min(sw / 2, 260));
            List<String> lines = wrap(font, text, maxW);
            int w = 0;
            for (String l : lines) w = Math.max(w, font.width(l));
            int h = lines.size() * 10 - 1;
            int x = mx + 12, y = my - 12;
            if (x + w + 8 > sw) x = Math.max(4, mx - w - 16);
            if (y + h + 6 > sh) y = sh - h - 6;
            if (y < 4) y = 4;
            g.fill(x - 3, y - 3, x + w + 3, y + h + 3, 0xF0100010);
            g.fill(x - 3, y - 3, x + w + 3, y - 2, 0xFF3F3F3F);
            g.fill(x - 3, y + h + 2, x + w + 3, y + h + 3, 0xFF3F3F3F);
            g.fill(x - 3, y - 3, x - 2, y + h + 3, 0xFF3F3F3F);
            g.fill(x + w + 2, y - 3, x + w + 3, y + h + 3, 0xFF3F3F3F);
            int ty = y;
            for (String l : lines) {
                g.text(font, l, x, ty, 0xFFAAAAAA, true);
                ty += 10;
            }
        } catch (Throwable ignored) {
        }
    }

    private static List<String> wrap(Font font, String text, int maxW) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (String word : text.split(" ")) {
            String next = cur.length() == 0 ? word : cur + " " + word;
            if (cur.length() > 0 && font.width(next) > maxW) {
                out.add(cur.toString());
                cur = new StringBuilder(word);
            } else {
                cur = new StringBuilder(next);
            }
        }
        if (cur.length() > 0) out.add(cur.toString());
        return out;
    }
}
