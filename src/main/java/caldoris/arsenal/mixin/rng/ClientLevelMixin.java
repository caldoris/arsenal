package caldoris.arsenal.mixin.rng;

import caldoris.arsenal.enchant.PlayerRng;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Arrays;

@Mixin(ClientLevel.class)
public class ClientLevelMixin {
    @Inject(method = "removeEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;onClientRemoval()V"), require = 0)
    private void arsenal$onRemoveEntity(int entityId, Entity.RemovalReason reason, CallbackInfo ci, @Local Entity entity) {
        if (entity instanceof ExperienceOrb) {
            LocalPlayer player = Minecraft.getInstance().player;
            if (player == null) return;
            if (player.getBoundingBox().inflate(1.25, 0.75, 1.25).intersects(entity.getBoundingBox())) {
                PlayerRng.onXpOrb();
                if (Arrays.stream(EquipmentSlot.values()).anyMatch(slot -> arsenal$couldMend(player.getItemBySlot(slot)))) {
                    PlayerRng.resetCracker(PlayerRng.RngCallType.MENDING);
                }
            }
        }
    }

    @Unique
    private boolean arsenal$couldMend(ItemStack stack) {
        return EnchantmentHelper.has(stack, EnchantmentEffectComponents.REPAIR_WITH_XP) && stack.isDamaged();
    }
}
