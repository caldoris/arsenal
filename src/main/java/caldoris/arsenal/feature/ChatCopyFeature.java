package caldoris.arsenal.feature;

import caldoris.arsenal.Features;
import caldoris.arsenal.util.Input;
import net.minecraft.client.Minecraft;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.sdl.SDLMouse;

public final class ChatCopyFeature {
    private ChatCopyFeature() {
    }

    private static volatile Object hoverLine;
    private static volatile Object hoverParent;
    private static volatile int hoverMode;
    private static volatile long hoverNanos;
    private static boolean copiedThisPress = false;
    private static volatile boolean shotThisPress = false;
    private static long handCursor = 0L;
    private static boolean cursorIsHand = false;

    public static void register() {
        ChatShot.warmUp();
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(ChatCopyFeature::onTick);
    }

    public static void setHover(Object line, Object parent, int mode) {
        hoverLine = line;
        hoverParent = parent;
        hoverMode = mode;
        hoverNanos = System.nanoTime();
        if (mode != 0 && shiftHeld() && line instanceof net.minecraft.client.multiplayer.chat.GuiMessage.Line l
                && Input.leftMouseDown()
                && !shotThisPress) {
            shotThisPress = true;
            ChatShot.request(mode == 2 ? java.util.List.of(l) : ChatShot.messageLines(l));
        }
    }

    private static boolean hoverValid() {
        return hoverLine != null && mode() != 0 && System.nanoTime() - hoverNanos < 150_000_000L;
    }

    public static boolean mouseOverLine(int textTop, FormattedCharSequence text) {
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen)) return false;
        double chatScale = mc.options.chatScale().get();
        double lx = mc.mouseHandler.getScaledXPos(mc.getWindow()) / chatScale;
        double ly = mc.mouseHandler.getScaledYPos(mc.getWindow()) / chatScale;
        int width = mc.font.width(text);
        return lx >= 0 && lx <= width + 8 && ly >= textTop && ly < textTop + 9;
    }

    public static boolean shouldUnderline(Object line, Object parent) {
        if (!enabled() || !hoverValid()) return false;
        return hoverMode == 2 ? line == hoverLine : parent == hoverParent;
    }

    public static boolean claimClick() {
        if (!Input.leftMouseDown()) return false;
        if (copiedThisPress) return false;
        copiedThisPress = true;
        return true;
    }

    public static boolean shiftHeld() {
        return Input.shiftDown();
    }

    private static void onTick(Minecraft client) {
        ChatShot.tick(client);
        if (!Input.leftMouseDown()) {
            copiedThisPress = false;
            shotThisPress = false;
        }
        if (handCursor == 0L) {
            handCursor = SDLMouse.SDL_CreateSystemCursor(SDLMouse.SDL_SYSTEM_CURSOR_POINTER);
        }
        boolean wantHand = enabled() && hoverValid();
        if (wantHand != cursorIsHand) {
            cursorIsHand = wantHand;
            SDLMouse.SDL_SetCursor(wantHand ? handCursor : SDLMouse.SDL_GetDefaultCursor());
        }
    }

    public static boolean enabled() {
        return !Features.isDisabled("chatcopy");
    }

    public static int mode() {
        boolean ctrl = Input.ctrlDown();
        boolean alt = Input.altDown();
        if (alt && !ctrl) return 2;
        if (ctrl) return 1;
        return 0;
    }

    public static String toText(FormattedCharSequence seq) {
        StringBuilder sb = new StringBuilder();
        seq.accept((index, style, codePoint) -> {
            sb.appendCodePoint(codePoint);
            return true;
        });
        return sb.toString();
    }

    public static void copy(String text) {
        Minecraft.getInstance().keyboardHandler.setClipboard(text);
    }
}
