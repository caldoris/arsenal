package caldoris.arsenal.mixin;

import caldoris.arsenal.player.EntityPlayerMPFake;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Player.class)
public abstract class PlayerFakeKnockbackMixin {
    @Redirect(method = "causeExtraKnockback", at = @At(value = "FIELD",
            target = "Lnet/minecraft/world/entity/Entity;syncVelocity:Z", ordinal = 0), require = 0)
    private boolean arsenal$velocity(Entity target) {
        return target.syncVelocity && !(target instanceof EntityPlayerMPFake);
    }
}
