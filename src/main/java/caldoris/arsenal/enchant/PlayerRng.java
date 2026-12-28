package caldoris.arsenal.enchant;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Collectors;

public final class PlayerRng {
    private PlayerRng() {
    }

    public static final long MULTIPLIER = 0x5deece66dL;
    public static final long ADDEND = 0xbL;
    public static final long MASK = (1L << 48) - 1;

    private static long seed;

    private static int next(int bits) {
        seed = (seed * MULTIPLIER + ADDEND) & MASK;
        return (int) (seed >>> (48 - bits));
    }

    public static int nextInt() {
        return next(32);
    }

    public static void setSeed(long seed) {
        PlayerRng.seed = seed;
    }

    public static long getSeed() {
        return seed;
    }

    public enum CrackState {
        UNCRACKED("uncracked", false),
        CRACKED("cracked", true),
        ENCH_CRACKING_1("waiting for 1st enchant", false),
        HALF_CRACKED("half cracked", false),
        ENCH_CRACKING_2("waiting for 2nd enchant", false);

        public final String label;
        private final boolean knowsSeed;

        CrackState(String label, boolean knowsSeed) {
            this.label = label;
            this.knowsSeed = knowsSeed;
        }

        public boolean knowsSeed() {
            return knowsSeed;
        }
    }

    public static volatile CrackState state = CrackState.UNCRACKED;

    public static volatile boolean enabled = true;

    private static final List<Consumer<RngCallEvent>> LISTENERS = new ArrayList<>();

    public static void addListener(Consumer<RngCallEvent> listener) {
        LISTENERS.add(listener);
    }

    private static void fire(RngCallEvent event) {
        for (Consumer<RngCallEvent> l : new ArrayList<>(LISTENERS)) l.accept(event);
    }

    public static final class RngCallEvent {
        private final RngCallType type;
        boolean isMaintained;
        boolean isMaintainedEvenIfSeedUnknown = false;

        RngCallEvent(RngCallType type, boolean isMaintained) {
            this.type = type;
            this.isMaintained = isMaintained;
        }

        public RngCallType getType() {
            return type;
        }

        public void setMaintained() {
            this.isMaintained = true;
        }

        public void setMaintainedEvenIfSeedUnknown() {
            this.isMaintainedEvenIfSeedUnknown = true;
        }
    }

    public enum RngCallType {
        ANVIL("using an anvil"),
        CONSUME("consuming an item"),
        CROSSBOW("loading a crossbow"),
        DESYNC("the client and server disagreed about the enchantment seed"),
        DRINK("drinking"),
        DROP_ITEM("dropping an item"),
        ENCHANTING("enchanting"),
        ENTER_WATER("entering water"),
        ENTITY_CRAMMING("entity cramming"),
        EQUIP_ITEM("equipping an item"),
        FALL_FLYING("gliding with an elytra"),
        FOOD("eating"),
        GIVE("the /give command"),
        MENDING("mending"),
        PLAYER_HURT("taking damage"),
        POTION("potion effect particles"),
        RECREATED("joining a world / changing dimension"),
        SOUL_SPEED("soul speed"),
        SPRINT("sprinting"),
        SWIM("being underwater"),
        XP("picking up experience"),
        AMETHYST_CHIME("walking on amethyst");

        private final String resetMessage;

        RngCallType(String resetMessage) {
            this.resetMessage = resetMessage;
        }

        public String getResetMessage() {
            return resetMessage;
        }
    }

    public static void resetCracker(RngCallType reason) {
        resetCracker(reason, true);
    }

    private static void resetCracker(RngCallType reason, boolean isResettingUnconditionally) {
        if (!enabled) return;
        if (isResettingUnconditionally) {
            fire(new RngCallEvent(reason, false));
        }
        if (state != CrackState.UNCRACKED) {
            ChatUtil.error("Player RNG reset because of " + reason.getResetMessage() + ".");
            state = CrackState.UNCRACKED;
        }
    }

    private static boolean canMaintainPlayerRng(RngCallType callType) {
        RngCallEvent event = new RngCallEvent(callType, state.knowsSeed());
        fire(event);
        if (event.isMaintained && state.knowsSeed()) {
            state = CrackState.CRACKED;
            return true;
        }
        return event.isMaintainedEvenIfSeedUnknown;
    }

    public static void onDropItem() {
        if (!enabled) return;
        if (canMaintainPlayerRng(RngCallType.DROP_ITEM)) {
            for (int i = 0; i < 4; i++) nextInt();
        } else {
            resetCracker(RngCallType.DROP_ITEM, false);
        }
    }

    public static void onConsume(int particleCount, int itemUseTimeLeft, Consumable consumable) {
        if (!enabled) return;
        RngCallType callType = switch (consumable.animation()) {
            case EAT -> RngCallType.FOOD;
            case DRINK -> RngCallType.DRINK;
            default -> RngCallType.CONSUME;
        };
        if (canMaintainPlayerRng(callType)) {
            if (itemUseTimeLeft < 0 && particleCount != 16) {
                return;
            }
            for (int i = 0; i < 3; i++) nextInt();
            if (consumable.hasConsumeParticles()) {
                for (int i = 0; i < particleCount * 3; i++) nextInt();
            }
        } else {
            resetCracker(callType, false);
        }
    }

    public static void onEquipItem() {
        if (!enabled) return;
        if (canMaintainPlayerRng(RngCallType.EQUIP_ITEM)) {
            nextInt();
            nextInt();
        } else {
            resetCracker(RngCallType.EQUIP_ITEM, false);
        }
    }

    public static void onAnvilUse() {
        if (!enabled) return;
        if (canMaintainPlayerRng(RngCallType.ANVIL)) {
            nextInt();
        } else {
            resetCracker(RngCallType.ANVIL, false);
        }
    }

    public static void onCrossbowUse() {
        if (!enabled) return;
        if (canMaintainPlayerRng(RngCallType.CROSSBOW)) {
            nextInt();
        } else {
            resetCracker(RngCallType.CROSSBOW, false);
        }
    }

    public static void onXpOrb() {
        resetCracker(RngCallType.XP);
    }

    public static void onEnchantedItem() {
        if (!enabled) return;
        if (canMaintainPlayerRng(RngCallType.ENCHANTING)) {
            nextInt();
        } else {
            resetCracker(RngCallType.ENCHANTING, false);
        }
    }

    public enum ThrowResult {
        SUCCESS(true, null),
        NOT_ENOUGH_ITEMS(false, "You don't have enough items to throw. Put lots of items (e.g. cobblestone) in your inventory."),
        THROTTLED(false, "The server is throttling item drops - slow down or lower the throw rate."),
        UNKNOWN_SEED(false, "Your player RNG isn't cracked yet.");

        public final boolean success;
        public final String message;

        ThrowResult(boolean success, String message) {
            this.success = success;
            this.message = message;
        }
    }

    public static ThrowResult throwItem() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        MultiPlayerGameMode interactionManager = mc.gameMode;
        assert player != null && interactionManager != null;

        boolean isInContainer = mc.gui.screen() instanceof AbstractContainerScreen
                && !(mc.gui.screen() instanceof CreativeModeInventoryScreen);
        boolean useCreativeThrow = player.hasInfiniteMaterials() && !isInContainer;
        if (useCreativeThrow) {
            if (!player.canDropItems()) {
                return ThrowResult.THROTTLED;
            }
            ItemStack stackToDrop = new ItemStack(Items.COBBLESTONE);
            player.drop(stackToDrop, true, Prediction.PREDICTED);
            interactionManager.handleCreativeModeItemDrop(stackToDrop);
            return ThrowResult.SUCCESS;
        }

        Slot matchingSlot = getBestItemThrowSlot(player.containerMenu.slots);
        if (matchingSlot == null) {
            return ThrowResult.NOT_ENOUGH_ITEMS;
        }
        interactionManager.handleContainerInput(player.containerMenu.containerId,
                matchingSlot.index, 0, ContainerInput.THROW, player);
        return ThrowResult.SUCCESS;
    }

    public static void unthrowItem() {
        seed = (seed * 0xdba6ed0471f1L + 0x25493d2c3b3cL) & MASK;
    }

    private static Slot getBestItemThrowSlot(List<Slot> allSlots) {
        List<Slot> slots = allSlots.stream().filter(slot -> {
            if (!slot.hasItem()) return false;
            if (EnchantmentHelper.has(slot.getItem(), EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE)) return false;
            return slot.getItem().getItem() != Items.CHORUS_FRUIT;
        }).collect(Collectors.toList());

        Map<Item, Integer> itemCounts = new HashMap<>();
        for (Slot slot : slots) {
            itemCounts.merge(slot.getItem().getItem(), slot.getItem().getCount(), Integer::sum);
        }
        if (itemCounts.isEmpty()) return null;
        Item preferred = itemCounts.keySet().stream()
                .max(Comparator.comparingInt(Item::getDefaultMaxStackSize).thenComparing(itemCounts::get)).get();
        return slots.stream().filter(slot -> slot.getItem().getItem() == preferred).findFirst().get();
    }
}
