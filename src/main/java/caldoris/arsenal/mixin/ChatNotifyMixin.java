package caldoris.arsenal.mixin;

import caldoris.arsenal.notify.ChatNotify;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ChatComponent.class)
public abstract class ChatNotifyMixin {
    @ModifyVariable(method = "addMessage", at = @At("HEAD"), argsOnly = true, require = 0)
    private Component arsenal$notify(Component message) {
        caldoris.arsenal.util.Chat.captured = (ChatComponent) (Object) this;
        return ChatNotify.process(message);
    }
}
