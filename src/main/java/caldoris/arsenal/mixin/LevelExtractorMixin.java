package caldoris.arsenal.mixin;

import caldoris.arsenal.util.GlowGate;
import net.minecraft.client.renderer.extract.LevelExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelExtractor.class)
public class LevelExtractorMixin {
    @Inject(method = "extract", at = @At("HEAD"), require = 0)
    private void arsenal$in(CallbackInfo ci) { GlowGate.enter(); }

    @Inject(method = "extract", at = @At("RETURN"), require = 0)
    private void arsenal$out(CallbackInfo ci) { GlowGate.exit(); }
}
