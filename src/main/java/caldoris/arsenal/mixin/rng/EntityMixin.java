package caldoris.arsenal.mixin.rng;

import caldoris.arsenal.enchant.PlayerRng;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public class EntityMixin {
    @Inject(method = "doWaterSplashEffect", at = @At("HEAD"), require = 0)
    private void arsenal$onSplash(CallbackInfo ci) {
        if ((Object) this instanceof LocalPlayer) PlayerRng.resetCracker(PlayerRng.RngCallType.ENTER_WATER);
    }

    @Inject(method = "playAmethystStepSound", at = @At("HEAD"), require = 0)
    private void arsenal$onAmethyst(CallbackInfo ci) {
        if ((Object) this instanceof LocalPlayer) PlayerRng.resetCracker(PlayerRng.RngCallType.AMETHYST_CHIME);
    }

    @Inject(method = "spawnSprintParticle", at = @At("HEAD"), require = 0)
    private void arsenal$onSprint(CallbackInfo ci) {
        if ((Object) this instanceof LocalPlayer) PlayerRng.resetCracker(PlayerRng.RngCallType.SPRINT);
    }
}
