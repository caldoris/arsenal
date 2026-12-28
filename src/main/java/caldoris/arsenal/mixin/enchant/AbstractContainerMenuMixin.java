package caldoris.arsenal.mixin.enchant;

import caldoris.arsenal.enchant.EnchantEngine;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.EnchantmentMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerMenu.class)
public class AbstractContainerMenuMixin {
    @Inject(method = "setData", at = @At("RETURN"))
    private void arsenal$onSetData(int id, int value, CallbackInfo ci) {
        if (id == 3 && (Object) this instanceof EnchantmentMenu menu && EnchantEngine.isPredictionEnabled()) {
            EnchantEngine.checkXpSeedState(menu);
        }
    }
}
