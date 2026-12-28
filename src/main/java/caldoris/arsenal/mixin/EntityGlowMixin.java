package caldoris.arsenal.mixin;

import caldoris.arsenal.util.OverlayState;
import net.minecraft.world.entity.Entity;
import caldoris.arsenal.util.GlowGate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public class EntityGlowMixin {
    @Inject(method = "isCurrentlyGlowing", at = @At("HEAD"), cancellable = true, require = 0)
    private void arsenal$glow(CallbackInfoReturnable<Boolean> cir) {
        if (arsenal$rgb() >= 0) cir.setReturnValue(true);
    }

    @Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true, require = 0)
    private void arsenal$color(CallbackInfoReturnable<Integer> cir) {
        int rgb = arsenal$rgb();
        if (rgb >= 0) cir.setReturnValue(rgb);
    }

    @Unique
    private int arsenal$rgb() {
        if (!OverlayState.hasEntityGlow() || !GlowGate.open()) return -1;
        try {
            return OverlayState.entityGlow(((Entity) (Object) this).getId());
        } catch (IllegalStateException e) {
            return -1;
        }
    }
}
