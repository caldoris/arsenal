package caldoris.arsenal.util;

import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.sdl.SDLMouse;
import org.lwjgl.sdl.SDLScancode;

import java.nio.FloatBuffer;

public final class Input {
    private Input() {
    }

    public static boolean shiftDown() {
        return down(SDLScancode.SDL_SCANCODE_LSHIFT) || down(SDLScancode.SDL_SCANCODE_RSHIFT);
    }

    public static boolean ctrlDown() {
        return down(SDLScancode.SDL_SCANCODE_LCTRL) || down(SDLScancode.SDL_SCANCODE_RCTRL);
    }

    public static boolean altDown() {
        return down(SDLScancode.SDL_SCANCODE_LALT) || down(SDLScancode.SDL_SCANCODE_RALT);
    }

    public static boolean superDown() {
        return down(SDLScancode.SDL_SCANCODE_LGUI);
    }

    public static boolean leftMouseDown() {
        return (SDLMouse.SDL_GetMouseState((FloatBuffer) null, (FloatBuffer) null) & SDLMouse.SDL_BUTTON_LMASK) != 0;
    }

    private static boolean down(int scancode) {
        return InputConstants.isKeyDown(scancode);
    }
}
