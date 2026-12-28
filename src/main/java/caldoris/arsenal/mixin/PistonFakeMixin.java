package caldoris.arsenal.mixin;

import caldoris.arsenal.player.EntityPlayerMPFake;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(PistonMovingBlockEntity.class)
public abstract class PistonFakeMixin {
    @Redirect(method = "moveCollidedEntities", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;getPistonPushReaction()Lnet/minecraft/world/level/material/PushReaction;"), require = 0)
    private static PushReaction arsenal$slime(Entity entity, Level world, BlockPos pos, float f, PistonMovingBlockEntity piston) {
        if (entity instanceof EntityPlayerMPFake && piston.getMovedState().is(Blocks.SLIME_BLOCK)) {
            Vec3 v = entity.getDeltaMovement();
            double x = v.x, y = v.y, z = v.z;
            Direction d = piston.getMovementDirection();
            switch (d.getAxis()) {
                case X -> x = d.getStepX();
                case Y -> y = d.getStepY();
                case Z -> z = d.getStepZ();
            }
            entity.setDeltaMovement(x, y, z);
        }
        return entity.getPistonPushReaction();
    }
}
