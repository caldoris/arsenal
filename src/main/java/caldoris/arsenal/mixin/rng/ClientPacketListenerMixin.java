package caldoris.arsenal.mixin.rng;

import caldoris.arsenal.enchant.PlayerRng;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {
    @Inject(method = "sendCommand", at = @At("HEAD"), require = 0)
    private void arsenal$onSendCommand(String command, CallbackInfo ci) {
        String name = command.trim().split(" ", 2)[0];
        if ("give".equals(name)) {
            PlayerRng.resetCracker(PlayerRng.RngCallType.GIVE);
        }
    }
}
