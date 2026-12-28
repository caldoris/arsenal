package caldoris.arsenal.mixin;

import caldoris.arsenal.feature.ChatCopyFeature;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.TextAlignment;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net/minecraft/client/gui/components/ChatComponent$1")
public abstract class ChatCopyMixin {
    @WrapOperation(method = "accept", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;handleMessage(IFLnet/minecraft/util/FormattedCharSequence;)Z"))
    private boolean arsenal$copyText(ChatComponent.ChatGraphicsAccess instance, int textTop, float opacity,
            FormattedCharSequence text, Operation<Boolean> original, GuiMessage.Line line) {
        if (arsenal$tryCopy(instance, textTop, text, line)) {
            return false;
        }
        if (ChatCopyFeature.enabled()) {
            int hoverMode = ChatCopyFeature.mode();
            if (hoverMode != 0 && ChatCopyFeature.mouseOverLine(textTop, text)) {
                ChatCopyFeature.setHover(line, line.parent(), hoverMode);
            }
        }
        FormattedCharSequence drawn = text;
        if (ChatCopyFeature.shouldUnderline(line, line.parent())) {
            FormattedCharSequence plain = text;
            drawn = sink -> plain.accept((index, style, codePoint) -> sink.accept(index, style.withUnderlined(true), codePoint));
        }
        return original.call(instance, textTop, opacity, drawn);
    }

    @Unique
    private static boolean arsenal$tryCopy(ChatComponent.ChatGraphicsAccess instance, int textTop,
            FormattedCharSequence text, GuiMessage.Line line) {
        if (!instance.getClass().getName().endsWith("ClickableTextOnlyGraphicsAccess")) return false;
        Minecraft minecraft = Minecraft.getInstance();
        if (!(minecraft.gui.screen() instanceof ChatScreen)) return false;
        if (!ChatCopyFeature.enabled()) return false;
        int mode = ChatCopyFeature.mode();
        if (mode == 0) return false;
        Object output = arsenal$getField(instance, "output");
        if (!(output instanceof ActiveTextCollector.ClickableStyleFinder finder)) return false;
        Object testX = arsenal$getField(finder, "testX");
        Object testY = arsenal$getField(finder, "testY");
        if (!(testX instanceof Number tx) || !(testY instanceof Number ty)) return false;

        Font font = minecraft.font;
        ActiveTextCollector.Parameters parameters = finder.defaultParameters();
        int leftX = TextAlignment.LEFT.calculateLeft(0, font, text);
        GuiTextRenderState renderState = new GuiTextRenderState(font, text, parameters.pose(), leftX, textTop,
                ARGB.white(parameters.opacity()), 0, true, true, parameters.scissor());
        boolean[] found = {false};
        ActiveTextCollector.findElementUnderCursor(renderState, tx.intValue(), ty.intValue(), _ -> {
            found[0] = true;
        });
        if (!found[0]) return false;
        ChatCopyFeature.setHover(line, line.parent(), mode);
        if (ChatCopyFeature.claimClick()) {
            if (!ChatCopyFeature.shiftHeld()) {
                ChatCopyFeature.copy(mode == 2 ? ChatCopyFeature.toText(text) : line.parent().content().getString());
            }
        }
        return false;
    }

    @Unique
    private static Object arsenal$getField(Object target, String name) {
        for (Class<?> c = target.getClass(); c != null; c = c.getSuperclass()) {
            try {
                java.lang.reflect.Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(target);
            } catch (ReflectiveOperationException | RuntimeException e) {
            }
        }
        return null;
    }
}
