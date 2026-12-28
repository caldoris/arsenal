package caldoris.arsenal.enchant;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.IdMap;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EnchantingTableBlock;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;
import java.util.stream.StreamSupport;

public final class EnchantEngine {
    private EnchantEngine() {
    }

    public enum CrackState {
        UNCRACKED("uncracked"), CRACKED("cracked"), CRACKING("cracking");

        public final String label;

        CrackState(String label) {
            this.label = label;
        }
    }

    public record ManipulateResult(int itemThrows, int bookshelves, int slot, List<EnchantmentInstance> enchantments) {
        public static final int NO_DUMMY = -1;
    }

    public static final int MAX_ITEM_THROWS = 256;

    public static volatile CrackState crackState = CrackState.UNCRACKED;
    static final Set<Integer> possibleXPSeeds = new HashSet<>(1 << 17);
    private static int firstXpSeed;
    public static BlockPos enchantingTablePos = null;
    private static boolean doneEnchantment = false;
    private static int expectedNumBookshelves = -1;

    public static void init() {
        PlayerRng.addListener(EnchantEngine::onRngCall);
    }

    public static void onDisconnect() {
        expectedNumBookshelves = -1;
        enchantingTablePos = null;
        possibleXPSeeds.clear();
        crackState = CrackState.UNCRACKED;
        PlayerRng.state = PlayerRng.CrackState.UNCRACKED;
        task = null;
        crack = null;
    }

    public static boolean isPredictionEnabled() {
        return PlayerRng.enabled;
    }

    public static void setPredictionEnabled(boolean on) {
        PlayerRng.enabled = on;
        if (!on) {
            resetCracker();
            PlayerRng.state = PlayerRng.CrackState.UNCRACKED;
        }
    }

    public static void startCrackRng() {
        stop();
        PlayerRng.enabled = true;
        resetCracker();
        PlayerRng.state = PlayerRng.CrackState.UNCRACKED;
        lastFingerprint = 0;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        crack = new Crack();
        ChatUtil.feedback(Component.literal("Cracking your player RNG by throwing a few items. Keep junk (e.g. cobblestone) in your inventory and stand still.")
                .withStyle(ChatFormatting.WHITE));
    }

    private static int lastFingerprint = 0;

    private static void autoNarrow(Minecraft mc, LocalPlayer player) {
        if (!PlayerRng.enabled || crackState == CrackState.CRACKED || mc.level == null) return;
        if (!(player.containerMenu instanceof EnchantmentMenu menu)) return;
        ItemStack item = menu.getSlot(0).getItem();
        if (item.isEmpty() || !item.isEnchantable() || menu.costs[0] <= 0) return;
        int fp = java.util.Objects.hash(item.getItem(), item.getCount(), menu.costs[0], menu.costs[1], menu.costs[2],
                menu.enchantClue[0], menu.enchantClue[1], menu.enchantClue[2],
                menu.levelClue[0], menu.levelClue[1], menu.levelClue[2], menu.getEnchantmentSeed(),
                enchantingTablePos == null ? 0 : enchantingTablePos.hashCode());
        if (fp == lastFingerprint) return;
        lastFingerprint = fp;
        addEnchantmentSeedInfo(mc.level, menu);
    }

    public static void resetCracker() {
        crackState = CrackState.UNCRACKED;
        possibleXPSeeds.clear();
    }

    public static void extractOverlay(GuiGraphicsExtractor graphics, EnchantmentMenu menu) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;

        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal("Enchantment seed: " + crackState.label));
        lines.add(Component.literal("Player RNG: " + PlayerRng.state.label));
        lines.add(Component.empty());

        if (crackState == CrackState.CRACKED && !possibleXPSeeds.isEmpty()) {
            lines.add(Component.literal("XP seed: " + String.format("%08X", possibleXPSeeds.iterator().next())));
        } else if (crackState == CrackState.CRACKING) {
            lines.add(Component.literal("Possible XP seeds: " + possibleXPSeeds.size()));
        }
        lines.add(Component.empty());

        if (enchantingTablePos != null) {
            int numBookshelves = getEnchantPower(level, enchantingTablePos);
            if (expectedNumBookshelves == -1) {
                lines.add(Component.literal("Bookshelves: " + numBookshelves));
            } else {
                boolean ok = numBookshelves == expectedNumBookshelves || (numBookshelves > 15 && expectedNumBookshelves == 15);
                lines.add(Component.literal("Expected bookshelves: " + expectedNumBookshelves));
                lines.add(Component.literal("Actual bookshelves: " + numBookshelves)
                        .withStyle(ok ? ChatFormatting.WHITE : ChatFormatting.GRAY));
                if (!ok) {
                    lines.add(Component.literal("Wrong bookshelf count!").withStyle(ChatFormatting.WHITE));
                }
            }
            lines.add(Component.empty());
        }

        lines.add(Component.literal(crackState == CrackState.CRACKED ? "Enchantments:" : "Clues:"));
        for (int slot = 0; slot < 3; slot++) {
            lines.add(Component.literal("Slot " + (slot + 1) + ":"));
            List<EnchantmentInstance> enchs = getEnchantmentsInTable(slot, menu);
            if (enchs != null) {
                sortIntoTooltipOrder(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT), enchs);
                for (EnchantmentInstance ench : enchs) {
                    lines.add(Component.literal("   ").append(Enchantment.getFullname(ench.enchantment(), ench.level())));
                }
            }
        }

        Font font = Minecraft.getInstance().font;
        int y = 0;
        for (Component line : lines) {
            graphics.text(font, line, 0, y, 0xFFFFFFFF, false);
            y += font.lineHeight;
        }
    }

    public static void checkXpSeedState(EnchantmentMenu menu) {
        if (crackState == CrackState.UNCRACKED) return;
        int expectedSeedBits = menu.getEnchantmentSeed() & 0xffff;
        boolean any = false;
        for (int s : possibleXPSeeds) {
            if ((s & 0xffff) == expectedSeedBits) {
                any = true;
                break;
            }
        }
        if (!any) {
            boolean wasTrusted = PlayerRng.state.knowsSeed();
            resetCracker();
            if (wasTrusted) PlayerRng.resetCracker(PlayerRng.RngCallType.DESYNC);
        }
    }

    private static void prepareForNextSeedCrack(int serverReportedXpSeed) {
        serverReportedXpSeed &= 0xffff;
        for (int highBits = 0; highBits < 65536; highBits++) {
            possibleXPSeeds.add((highBits << 16) | serverReportedXpSeed);
        }
    }

    public static void addEnchantmentSeedInfo(Level level, EnchantmentMenu menu) {
        if (crackState == CrackState.CRACKED) return;

        ItemStack itemToEnchant = menu.getSlot(0).getItem();
        if (itemToEnchant.isEmpty() || !itemToEnchant.isEnchantable()) return;
        if (enchantingTablePos == null) {
            ChatUtil.error("Right-click the enchanting table to open it (the mod needs to know where it is).");
            return;
        }
        BlockPos tablePos = enchantingTablePos;

        if (crackState == CrackState.UNCRACKED) {
            crackState = CrackState.CRACKING;
            prepareForNextSeedCrack(menu.getEnchantmentSeed());
        }
        int power = getEnchantPower(level, tablePos);

        RandomSource rand = RandomSource.create();
        int[] actualCosts = menu.costs;
        int[] actualEnchantClues = menu.enchantClue;
        int[] actualLevelClues = menu.levelClue;

        Registry<Enchantment> registry = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        IdMap<Holder<Enchantment>> idMap = registry.asHolderIdMap();

        Iterator<Integer> it = possibleXPSeeds.iterator();
        seedLoop:
        while (it.hasNext()) {
            int xpSeed = it.next();
            rand.setSeed(xpSeed);

            for (int slot = 0; slot < 3; slot++) {
                int cost = EnchantmentHelper.getEnchantmentCost(rand, slot, power, itemToEnchant);
                if (cost < slot + 1) cost = 0;
                if (cost != actualCosts[slot]) {
                    it.remove();
                    continue seedLoop;
                }
            }

            for (int slot = 0; slot < 3; slot++) {
                if (actualCosts[slot] > 0) {
                    List<EnchantmentInstance> list = getEnchantmentList(registry, rand, xpSeed, itemToEnchant, slot, actualCosts[slot]);
                    if (list.isEmpty()) {
                        if (actualEnchantClues[slot] != -1 || actualLevelClues[slot] != -1) {
                            it.remove();
                            continue seedLoop;
                        }
                    } else {
                        EnchantmentInstance clue = list.get(rand.nextInt(list.size()));
                        if (idMap.getId(clue.enchantment()) != actualEnchantClues[slot]
                                || clue.level() != actualLevelClues[slot]) {
                            it.remove();
                            continue seedLoop;
                        }
                    }
                }
            }
        }

        if (possibleXPSeeds.isEmpty()) {
            crackState = CrackState.UNCRACKED;
            ChatUtil.error("Invalid enchantment seed information. Wrong bookshelf count, unknown server mods, or a desync?");
        } else if (possibleXPSeeds.size() == 1) {
            crackState = CrackState.CRACKED;
            addPlayerRngInfo(possibleXPSeeds.iterator().next());
        }
    }

    private static void addPlayerRngInfo(int enchantmentSeed) {
        if (PlayerRng.state == PlayerRng.CrackState.ENCH_CRACKING_1) {
            firstXpSeed = enchantmentSeed;
            PlayerRng.state = PlayerRng.CrackState.HALF_CRACKED;
            ChatUtil.feedback(Component.literal("Got the first seed. Enchant something once more, then open the table again.").withStyle(ChatFormatting.WHITE));
        } else if (PlayerRng.state == PlayerRng.CrackState.ENCH_CRACKING_2) {
            long max1 = Integer.toUnsignedLong(firstXpSeed) + 1;
            long min1 = Integer.toUnsignedLong(firstXpSeed);
            long max2 = Integer.toUnsignedLong(enchantmentSeed) + 1;
            long a = (24667315L * max1 + 18218081L * max2) >> 32;
            long b = (-4824621L * min1 + 7847617L * max2) >> 32;

            boolean valid = true;
            long seed = (7847617L * a - 18218081L * b) & PlayerRng.MASK;
            if ((int) (seed >>> 16) != firstXpSeed) valid = false;
            seed = (seed * PlayerRng.MULTIPLIER + PlayerRng.ADDEND) & PlayerRng.MASK;
            if ((int) (seed >>> 16) != enchantmentSeed) valid = false;
            if (valid) {
                PlayerRng.setSeed(seed);
                PlayerRng.state = PlayerRng.CrackState.CRACKED;
                ChatUtil.feedback(Component.literal("Player RNG cracked! You can now use /arsenal enchant get <item> <enchants>.")
                        .withStyle(ChatFormatting.WHITE));
            } else {
                PlayerRng.state = PlayerRng.CrackState.UNCRACKED;
                ChatUtil.error("Invalid player RNG information (server mods, a desync, or /give since the first enchant). Start over.");
            }
        }
    }

    private static void onRngCall(PlayerRng.RngCallEvent event) {
        Manip t = task;

        Crack c = crack;
        if (c != null) {
            if (event.getType() == PlayerRng.RngCallType.DROP_ITEM && c.throwing) {
                event.setMaintainedEvenIfSeedUnknown();
                c.throwing = false;
            } else {
                ChatUtil.error("Cracking cancelled: unexpected player RNG call (" + event.getType().getResetMessage() + "). Run it again.");
                crack = null;
            }
            return;
        }

        if (event.getType() == PlayerRng.RngCallType.DROP_ITEM && t != null && t.throwing) {
            event.setMaintained();
            t.throwing = false;
            return;
        }

        if (event.getType() != PlayerRng.RngCallType.ENCHANTING) {
            if (t != null && t.phase != Phase.COMPUTING) {
                ChatUtil.error("Manipulation cancelled: unexpected player RNG call (" + event.getType().getResetMessage() + ").");
                task = null;
            }
            return;
        }

        if (PlayerRng.state.knowsSeed()) {
            long prevSeed = PlayerRng.getSeed();
            int xpSeed = PlayerRng.nextInt();
            PlayerRng.setSeed(prevSeed);
            possibleXPSeeds.clear();
            possibleXPSeeds.add(xpSeed);
            PlayerRng.state = PlayerRng.CrackState.CRACKED;
            crackState = CrackState.CRACKED;
            event.setMaintained();
        }
        doneEnchantment = true;
        expectedNumBookshelves = -1;
        lastFingerprint = 0;
    }

    private enum Phase {COMPUTING, THROWING, CONFIRMING, DUMMY}

    private static final class Manip {
        Phase phase = Phase.COMPUTING;
        CompletableFuture<ManipulateResult> future;
        ManipulateResult result;
        int sent;
        int confirmed;
        int timeout;
        boolean throwing;
        boolean warnedItems;
        boolean simulateOnly;
    }

    private static Manip task;

    private static final class Crack {
        int sent;
        int confirmed;
        int timeout;
        int target = 12;
        boolean throwing;
        boolean warnedItems;
        final java.util.List<Double> obs = new ArrayList<>();
    }

    private static Crack crack;

    private static final int CRACK_MAX_THROWS = 28;

    private static void tickCrack(Minecraft mc, LocalPlayer player) {
        Crack c = crack;
        if (c == null) return;
        if (c.sent < c.target) {
            if (player.getXRot() != 90.0f) {
                player.snapTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 90);
            }
            player.connection.send(new ServerboundMovePlayerPacket.Rot(player.getYRot(), 90, player.onGround(), player.horizontalCollision));
            c.throwing = true;
            PlayerRng.ThrowResult tr = PlayerRng.throwItem();
            c.throwing = false;
            if (crack != c) return;
            if (!tr.success) {
                if (tr == PlayerRng.ThrowResult.THROTTLED) {
                    return;
                }
                if (tr == PlayerRng.ThrowResult.NOT_ENOUGH_ITEMS) {
                    if (!c.warnedItems) {
                        c.warnedItems = true;
                        ChatUtil.error(tr.message + " (waiting for items)");
                    }
                    return;
                }
                ChatUtil.error(tr.message);
                crack = null;
                return;
            }
            c.warnedItems = false;
            c.sent++;
            c.timeout = 0;
            showProgress(c.sent, c.target);
            return;
        }
        if (c.confirmed >= c.sent) {
            double[] obs = new double[c.obs.size()];
            for (int i = 0; i < obs.length; i++) obs[i] = c.obs.get(i);
            long z = RngCracker.solve(obs, 2, 4, RngCracker.MAX_ERROR);
            if (z >= 0) {
                PlayerRng.setSeed(RngCracker.advance(z, 4L * obs.length - 2));
                PlayerRng.state = PlayerRng.CrackState.CRACKED;
                crack = null;
                ChatUtil.feedback(Component.literal("Player RNG cracked! Use /arsenal enchant get <item> <enchants>.").withStyle(ChatFormatting.WHITE));
            } else if (c.target + 4 <= CRACK_MAX_THROWS) {
                c.target += 4;
                ChatUtil.feedback("Not sure yet, throwing a few more...");
            } else {
                crack = null;
                ChatUtil.error("Couldn't crack the RNG (server lag or an unexpected random call). Run /arsenal enchant crackrng again.");
            }
            return;
        }
        if (++c.timeout > 60) {
            crack = null;
            ChatUtil.error("The server didn't accept all the throws (items were dropped too fast or the server throttled you). Run it again.");
        }
    }

    public static boolean isBusy() {
        return task != null;
    }

    public static void stop() {
        crack = null;
        if (task != null) {
            if (task.future != null) task.future.cancel(true);
            task = null;
        }
    }

    public static void onItemSpawn(Entity entity) {
        if (!(entity instanceof ItemEntity)) return;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;
        if (player.getEyePosition().distanceToSqr(entity.getX(), entity.getY(), entity.getZ()) > 1) return;
        Crack c = crack;
        if (c != null) {
            var v = entity.getDeltaMovement();
            c.obs.add(Math.sqrt(v.x * v.x + v.z * v.z) * 50.0);
            c.confirmed++;
            return;
        }
        Manip t = task;
        if (t == null) return;
        t.confirmed++;
    }

    public static void manipulate(Item item, Predicate<List<EnchantmentInstance>> predicate, boolean simulate) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;
        if (task != null) {
            ChatUtil.error("A manipulation is already running. Use /arsenal enchant stop first.");
            return;
        }
        if (!PlayerRng.enabled) {
            ChatUtil.error("Your player RNG isn't cracked yet. Run /arsenal enchant crackrng first.");
            return;
        }
        boolean seedKnown = crackState == CrackState.CRACKED;
        if (!PlayerRng.state.knowsSeed()) {
            ChatUtil.error("Your player RNG isn't cracked yet. Run /arsenal enchant crackrng first.");
            return;
        }

        final int noDummyXpSeed = seedKnown && !possibleXPSeeds.isEmpty() ? possibleXPSeeds.iterator().next() : 0;
        final long playerSeed = PlayerRng.getSeed();
        final Registry<Enchantment> registry = player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        final ItemStack stack = new ItemStack(item);
        final int first = seedKnown ? ManipulateResult.NO_DUMMY : 0;

        final int count = MAX_ITEM_THROWS;
        final int[] xpSeeds = new int[count];
        long s = playerSeed;
        for (int i = 0; i < count; i++) {
            long n = (s * PlayerRng.MULTIPLIER + PlayerRng.ADDEND) & PlayerRng.MASK;
            xpSeeds[i] = (int) (n >>> 16);
            s = n;
            for (int k = 0; k < 3; k++) {
                s = (s * PlayerRng.MULTIPLIER + PlayerRng.ADDEND) & PlayerRng.MASK;
            }
        }

        Manip m = new Manip();
        m.simulateOnly = simulate;
        task = m;
        ChatUtil.feedback("Searching for a matching enchantment seed...");

        m.future = CompletableFuture.supplyAsync(() -> {
            RandomSource rand = RandomSource.create();
            int[] levels = new int[3];
            for (int times = first; times < count; times++) {
                if (Thread.currentThread().isInterrupted()) return null;
                int xpSeed = times == ManipulateResult.NO_DUMMY ? noDummyXpSeed : xpSeeds[times];
                for (int shelves = 0; shelves <= 15; shelves++) {
                    rand.setSeed(xpSeed);
                    for (int slot = 0; slot < 3; slot++) {
                        int lvl = EnchantmentHelper.getEnchantmentCost(rand, slot, shelves, stack);
                        if (lvl < slot + 1) lvl = 0;
                        levels[slot] = lvl;
                    }
                    for (int slot = 0; slot < 3; slot++) {
                        if (levels[slot] <= 0) continue;
                        List<EnchantmentInstance> list = getEnchantmentList(registry, rand, xpSeed, stack, slot, levels[slot]);
                        if (predicate.test(list)) {
                            return new ManipulateResult(times, shelves, slot, list);
                        }
                    }
                }
            }
            return null;
        });
    }

    public static void tick() {
        Minecraft tmc = Minecraft.getInstance();
        if (tmc.player != null) autoNarrow(tmc, tmc.player);
        if (tmc.player != null && crack != null) tickCrack(tmc, tmc.player);
        Manip t = task;
        if (t == null) return;
        Minecraft mc = tmc;
        LocalPlayer player = mc.player;
        if (player == null || mc.getConnection() == null) {
            task = null;
            return;
        }

        switch (t.phase) {
            case COMPUTING -> {
                if (!t.future.isDone()) return;
                ManipulateResult r;
                try {
                    r = t.future.join();
                } catch (Throwable e) {
                    ChatUtil.error("Enchantment search failed: " + e);
                    task = null;
                    return;
                }
                if (r == null) {
                    ChatUtil.error("No matching enchantments found within " + MAX_ITEM_THROWS
                            + " item throws. Try a different item/enchantments, or fewer wanted enchants.");
                    task = null;
                    return;
                }
                t.result = r;
                if (t.simulateOnly) {
                    String how = r.itemThrows() == ManipulateResult.NO_DUMMY ? "no item throws or dummy enchant needed"
                            : r.itemThrows() + " item throw(s)" + " then a dummy enchant";
                    ChatUtil.feedback("Found: " + how + "; " + r.bookshelves() + " bookshelves, slot " + (r.slot() + 1) + ".");
                    for (EnchantmentInstance e : r.enchantments()) {
                        ChatUtil.feedback(Component.literal("   ").append(Enchantment.getFullname(e.enchantment(), e.level())));
                    }
                }
                if (t.simulateOnly) {
                    task = null;
                    return;
                }
                doneEnchantment = false;
                if (r.itemThrows() != ManipulateResult.NO_DUMMY) {
                    if (r.itemThrows() != 0) {
                        player.snapTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 90);
                        player.connection.send(new ServerboundMovePlayerPacket.Rot(player.getYRot(), 90,
                                player.onGround(), player.horizontalCollision));
                    }
                    t.phase = r.itemThrows() > 0 ? Phase.THROWING : Phase.DUMMY;
                    if (t.phase == Phase.DUMMY) {
                        ChatUtil.feedback(readyMessage(t.result, true));
                    }
                } else {
                    finish(t);
                }
            }
            case THROWING -> {
                int total = t.result.itemThrows();
                if (t.sent < total) {
                    t.throwing = true;
                    PlayerRng.ThrowResult tr = PlayerRng.throwItem();
                    t.throwing = false;
                    if (task != t) return;
                    if (!tr.success) {
                        if (tr == PlayerRng.ThrowResult.THROTTLED) {
                    return;
                }
                if (tr == PlayerRng.ThrowResult.NOT_ENOUGH_ITEMS) {
                            if (!t.warnedItems) {
                                t.warnedItems = true;
                                ChatUtil.error(tr.message + " (waiting for items)");
                            }
                            return;
                        }
                        ChatUtil.error(tr.message);
                        task = null;
                        return;
                    }
                    t.warnedItems = false;
                    t.sent++;
                    t.timeout = 0;
                    showProgress(t.sent, total);
                }
                if (t.sent >= total) {
                    t.phase = Phase.CONFIRMING;
                    t.timeout = 0;
                }
            }
            case CONFIRMING -> {
                if (t.confirmed >= t.sent) {
                    player.playSound(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_PLING.value(), 1.0f, 2.0f);
                    ChatUtil.feedback(readyMessage(t.result, true));
                    t.phase = Phase.DUMMY;
                    return;
                }
                if (++t.timeout > 40) {
                    int missing = t.sent - t.confirmed;
                    ChatUtil.feedback("Server rejected " + missing + " item throws. Rethrowing them.");
                    for (int i = 0; i < missing; i++) PlayerRng.unthrowItem();
                    t.sent = t.confirmed;
                    t.phase = Phase.THROWING;
                }
            }
            case DUMMY -> {
                if (doneEnchantment) {
                    finish(t);
                }
            }
        }
    }

    private static Component readyMessage(ManipulateResult r, boolean dummy) {
        var m = Component.empty();
        if (dummy) {
            m.append(Component.literal("Ready. Enchant ANY item once as a dummy enchant (any slot).").withStyle(ChatFormatting.WHITE));
            m.append(Component.literal("\nThe enchant right after the dummy will give your item:").withStyle(ChatFormatting.GRAY));
        } else {
            m.append(Component.literal("Ready. No dummy enchant needed, your next enchant will give your item:").withStyle(ChatFormatting.WHITE));
        }
        for (EnchantmentInstance e : r.enchantments()) {
            m.append(Component.literal("\n   ").withStyle(ChatFormatting.DARK_AQUA).append(Enchantment.getFullname(e.enchantment(), e.level())));
        }
        m.append(Component.literal("\nUse exactly " + r.bookshelves() + " bookshelves and take slot " + (r.slot() + 1) + ".").withStyle(ChatFormatting.WHITE));
        return m;
    }

    private static void showProgress(int current, int total) {
        int width = 50;
        int color = Mth.hsvToRgb(current / (total * 3.0f), 1.0f, 1.0f);
        int filled = (int) Math.round((double) width * current / total);
        var c = Component.empty();
        c.append(Component.literal("[").withColor(0xAAAAAA));
        c.append(Component.literal("~" + Math.round(100.0 * current / total) + "%").withColor(color));
        c.append(Component.literal("] ").withColor(0xAAAAAA));
        c.append(Component.literal("|".repeat(filled)).withColor(color));
        c.append(Component.literal("|".repeat(width - filled)).withColor(0xAAAAAA));
        Minecraft.getInstance().gui.hud.setOverlayMessage(c, false);
    }

    private static void finish(Manip t) {
        if (crackState == CrackState.CRACKED) {
            if (t.result.itemThrows() == ManipulateResult.NO_DUMMY) ChatUtil.feedback(readyMessage(t.result, false));
            expectedNumBookshelves = t.result.bookshelves();
        }
        task = null;
    }

    public static int getEnchantPower(Level level, BlockPos tablePos) {
        int power = 0;
        for (BlockPos offset : EnchantingTableBlock.BOOKSHELF_OFFSETS) {
            if (EnchantingTableBlock.isValidBookShelf(level, tablePos, offset)) power++;
        }
        return power;
    }

    private static List<EnchantmentInstance> getEnchantmentList(Registry<Enchantment> registry, RandomSource rand,
            int xpSeed, ItemStack stack, int slot, int level) {
        rand.setSeed(xpSeed + slot);
        var tag = registry.getTagOrEmpty(EnchantmentTags.IN_ENCHANTING_TABLE);
        List<EnchantmentInstance> list = EnchantmentHelper.selectEnchantment(rand, stack, level,
                StreamSupport.stream(tag.spliterator(), false));
        if (stack.getItem() == Items.BOOK && list.size() > 1) {
            list.remove(rand.nextInt(list.size()));
        }
        return list;
    }

    public static List<EnchantmentInstance> getEnchantmentsInTable(int slot, EnchantmentMenu menu) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return null;
        Registry<Enchantment> registry = player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);

        if (crackState != CrackState.CRACKED || possibleXPSeeds.isEmpty()) {
            if (menu.enchantClue[slot] == -1) return null;
            Holder<Enchantment> ench = registry.asHolderIdMap().byId(menu.enchantClue[slot]);
            if (ench == null) return null;
            return new ArrayList<>(Collections.singletonList(new EnchantmentInstance(ench, menu.levelClue[slot])));
        }
        RandomSource rand = RandomSource.create();
        int xpSeed = possibleXPSeeds.iterator().next();
        return getEnchantmentList(registry, rand, xpSeed, menu.getSlot(0).getItem(), slot, menu.costs[slot]);
    }

    public static void sortIntoTooltipOrder(Registry<Enchantment> registry, List<EnchantmentInstance> list) {
        List<Holder<Enchantment>> order = new ArrayList<>();
        for (Holder<Enchantment> h : registry.getTagOrEmpty(EnchantmentTags.TOOLTIP_ORDER)) order.add(h);
        list.sort(Comparator.comparingInt(e -> {
            int idx = order.indexOf(e.enchantment());
            return idx < 0 ? Integer.MAX_VALUE : idx;
        }));
    }
}
