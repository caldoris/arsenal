package caldoris.arsenal.mixin;

import caldoris.arsenal.player.EntityPlayerActionPack;
import caldoris.arsenal.player.ServerPlayerInterface;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerActionPackMixin implements ServerPlayerInterface {
    @Unique
    private EntityPlayerActionPack arsenal$actionPack;

    @Override
    public EntityPlayerActionPack getActionPack() {
        if (arsenal$actionPack == null) arsenal$actionPack = new EntityPlayerActionPack((ServerPlayer) (Object) this);
        return arsenal$actionPack;
    }

    @Inject(method = "tick", at = @At("HEAD"), require = 0)
    private void arsenal$tickActions(CallbackInfo ci) {
        getActionPack().onUpdate();
    }
}
