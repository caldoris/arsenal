package caldoris.arsenal.mixin.rng;

import caldoris.arsenal.enchant.PlayerRng;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CrossbowItem.class)
public class CrossbowItemMixin {
    @Inject(method = "performShooting", at = @At("HEAD"), require = 0)
    private void arsenal$onPerformShooting(CallbackInfo ci, @Local(argsOnly = true, name = "level") Level level) {
        if (level.isClientSide()) {
            PlayerRng.onCrossbowUse();
        }
    }
}
