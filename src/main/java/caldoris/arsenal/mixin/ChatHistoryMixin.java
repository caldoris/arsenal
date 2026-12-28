package caldoris.arsenal.mixin;

import caldoris.arsenal.Features;
import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(ChatComponent.class)
public class ChatHistoryMixin {
    private static final int HISTORY_LINES = 10000;

    @ModifyConstant(method = "addMessageToDisplayQueue", constant = @Constant(intValue = 100), require = 0)
    private int arsenal$displayLimit(int original) {
        return Features.isDisabled("chathistory") ? original : HISTORY_LINES;
    }

    @ModifyConstant(method = "addMessageToQueue", constant = @Constant(intValue = 100), require = 0)
    private int arsenal$queueLimit(int original) {
        return Features.isDisabled("chathistory") ? original : HISTORY_LINES;
    }
}
