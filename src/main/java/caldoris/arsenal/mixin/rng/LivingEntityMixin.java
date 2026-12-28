package caldoris.arsenal.mixin.rng;

import caldoris.arsenal.enchant.PlayerRng;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin extends Entity {
    @Shadow
    public abstract boolean isAlive();

    public LivingEntityMixin(EntityType<?> type, Level level) {
        super(type, level);
    }

    @Inject(method = "drop", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;isClientSide()Z"))
    private void arsenal$onDrop(CallbackInfoReturnable<ItemEntity> ci) {
        if (arsenal$isThePlayer()) {
            PlayerRng.onDropItem();
        }
    }

    @Inject(method = "pushEntities", at = @At("HEAD"), require = 0)
    private void arsenal$onEntityCramming(CallbackInfo ci) {
        if (arsenal$isThePlayer() && level().getEntities(this, getBoundingBox(), Entity::isPushable).size() >= 24) {
            PlayerRng.resetCracker(PlayerRng.RngCallType.ENTITY_CRAMMING);
        }
    }

    @Inject(method = "baseTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;isAlive()Z", ordinal = 0), require = 0)
    private void arsenal$onUnderwater(CallbackInfo ci) {
        if (arsenal$isThePlayer() && isAlive() && isEyeInFluid(FluidTags.WATER)) {
            PlayerRng.resetCracker(PlayerRng.RngCallType.SWIM);
        }
    }

    @Inject(method = "onEquipItem", at = @At("HEAD"), require = 0)
    private void arsenal$onOnEquipItem(EquipmentSlot slot, ItemStack oldItem, ItemStack newItem, CallbackInfo ci) {
        if (arsenal$isThePlayer()) {
            boolean emptyBoth = newItem.isEmpty() && oldItem.isEmpty();
            if (!emptyBoth && !ItemStack.isSameItemSameComponents(oldItem, newItem) && !firstTick) {
                Equippable equippable = newItem.get(DataComponents.EQUIPPABLE);
                if (equippable != null && slot == equippable.slot()) {
                    PlayerRng.onEquipItem();
                }
            }
        }
    }

    @Inject(method = "updateFallFlying", at = @At("HEAD"), require = 0)
    private void arsenal$onUpdateFallFlying(CallbackInfo ci) {
        if (arsenal$isThePlayer()) {
            PlayerRng.resetCracker(PlayerRng.RngCallType.FALL_FLYING);
        }
    }

    @Inject(method = "tickEffects", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;isInvisible()Z"), require = 0)
    private void arsenal$onPotionParticles(CallbackInfo ci) {
        if (arsenal$isThePlayer()) {
            PlayerRng.resetCracker(PlayerRng.RngCallType.POTION);
        }
    }

    @Inject(method = "handleDamageEvent", at = @At("HEAD"), require = 0)
    private void arsenal$onHandleDamageEvent(CallbackInfo ci) {
        if (arsenal$isThePlayer()) {
            PlayerRng.resetCracker(PlayerRng.RngCallType.PLAYER_HURT);
        }
    }

    @org.spongepowered.asm.mixin.Unique
    private boolean arsenal$isThePlayer() {
        return (Object) this instanceof LocalPlayer;
    }
}
