package caldoris.arsenal.mixin;

import caldoris.arsenal.player.EntityPlayerMPFake;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerFakeMovementMixin {
    @ModifyExpressionValue(method = {"getKnownMovement", "getKnownSpeed"}, at = @At(value = "FIELD",
            target = "Lnet/minecraft/server/level/ServerPlayer;lastKnownClientMovement:Lnet/minecraft/world/phys/Vec3;",
            opcode = Opcodes.GETFIELD), require = 0)
    private Vec3 arsenal$movement(Vec3 original) {
        return ((Object) this) instanceof EntityPlayerMPFake fake ? fake.getDeltaMovement() : original;
    }
}
