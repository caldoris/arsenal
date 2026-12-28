package caldoris.arsenal.mixin.rng;

import caldoris.arsenal.enchant.PlayerRng;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerboundContainerClosePacket.class)
public class ServerboundContainerClosePacketMixin {
    @Inject(method = "<init>(I)V", at = @At("RETURN"), require = 0)
    private void arsenal$onCreate(int syncId, CallbackInfo ci) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;
        AbstractContainerMenu menu = player.containerMenu;
        if (!menu.getCarried().isEmpty()) {
            PlayerRng.onDropItem();
        }
        if (menu instanceof EnchantmentMenu) {
            Inventory inv = player.getInventory();
            int size = inv.getContainerSize();
            ItemStack[] stacks = new ItemStack[size];
            int[] counts = new int[size];
            for (int i = 0; i < size; i++) {
                stacks[i] = inv.getItem(i);
                counts[i] = stacks[i].getCount();
            }
            for (int fromSlot = 0; fromSlot < 2; fromSlot++) {
                ItemStack stack = menu.getSlot(fromSlot).getItem();
                int stackSize = stack.getCount();
                for (int toSlot = 0; toSlot < size && stackSize > 0; toSlot++) {
                    if (counts[toSlot] == 0) {
                        counts[toSlot] = Math.min(stackSize, stack.getMaxStackSize());
                        stacks[toSlot] = stack;
                        stackSize -= stack.getMaxStackSize();
                    } else if (ItemStack.isSameItemSameComponents(stacks[toSlot], stack)) {
                        stackSize -= stack.getMaxStackSize() - counts[toSlot];
                        counts[toSlot] = Math.min(counts[toSlot] + stackSize, stack.getMaxStackSize());
                    }
                }
                if (stackSize > 0) {
                    PlayerRng.onDropItem();
                }
            }
        }
    }
}
