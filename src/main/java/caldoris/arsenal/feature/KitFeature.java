package caldoris.arsenal.feature;

import caldoris.arsenal.util.Chat;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

public final class KitFeature {
    private KitFeature() {
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final int CONTAINER_SIZE = 41;

    private static Path kitDir() {
        return caldoris.arsenal.ConfigDir.get().resolve("kits");
    }

    private static String clean(String name) {
        return name.toLowerCase().replaceAll("[^a-z0-9_-]", "");
    }

    public static List<String> kitNames() {
        installDefaultsOnce();
        List<String> names = new ArrayList<>();
        try (Stream<Path> files = Files.exists(kitDir()) ? Files.list(kitDir()) : Stream.empty()) {
            files.forEach(f -> {
                String n = f.getFileName().toString();
                if (n.endsWith(".json")) names.add(n.substring(0, n.length() - 5));
            });
        } catch (IOException ignored) {
        }
        names.sort(String::compareTo);
        return names;
    }

    private static int menuSlot(int containerIndex) {
        if (containerIndex < 9) return 36 + containerIndex;
        if (containerIndex < 36) return containerIndex;
        if (containerIndex == 40) return 45;
        return 44 - containerIndex;
    }

    private static boolean requireCreative(FabricClientCommandSource source) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !player.isCreative()) {
            Chat.error(source, "Kits only work in creative mode.");
            return false;
        }
        return true;
    }

    public static void list(FabricClientCommandSource source) {
        List<String> names = kitNames();
        if (names.isEmpty()) {
            Chat.send(source, Component.literal("No kits saved. Use /arsenal kit save <name>."));
            return;
        }
        Chat.send(source, Component.literal("Kits: ").withStyle(ChatFormatting.WHITE)
                .append(Component.literal(String.join(", ", names)).withStyle(ChatFormatting.GRAY)));
    }

    public static void save(FabricClientCommandSource source, String rawName) {
        if (!requireCreative(source)) return;
        String name = clean(rawName);
        if (name.isEmpty()) {
            Chat.error(source, "Kit names can use letters, numbers, - and _.");
            return;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, player.level().registryAccess());
        JsonObject slots = new JsonObject();
        int saved = 0;
        for (int i = 0; i < CONTAINER_SIZE; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.isEmpty()) continue;
            var result = ItemStack.OPTIONAL_CODEC.encodeStart(ops, stack).result();
            if (result.isPresent()) {
                slots.add(String.valueOf(i), result.get());
                saved++;
            }
        }
        JsonObject root = new JsonObject();
        root.add("slots", slots);
        try {
            Files.createDirectories(kitDir());
            Files.writeString(kitDir().resolve(name + ".json"), GSON.toJson(root));
        } catch (IOException e) {
            Chat.error(source, "Could not write kit: " + e.getMessage());
            return;
        }
        Chat.send(source, Component.literal("Saved kit '" + name + "' (" + saved + " stacks).").withStyle(ChatFormatting.WHITE));
    }

    public static void load(FabricClientCommandSource source, String rawName) {
        if (!requireCreative(source)) return;
        String name = clean(rawName);
        Path file = kitDir().resolve(name + ".json");
        if (!Files.exists(file)) {
            Chat.error(source, "No kit named '" + name + "'. Try /arsenal kit list.");
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (mc.gameMode == null) return;
        RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, player.level().registryAccess());

        JsonObject slots;
        try {
            slots = GSON.fromJson(Files.readString(file), JsonObject.class).getAsJsonObject("slots");
        } catch (IOException | RuntimeException e) {
            Chat.error(source, "Could not read kit: " + e.getMessage());
            return;
        }

        int placed = 0;
        int skipped = 0;
        for (int i = 0; i < CONTAINER_SIZE; i++) {
            ItemStack stack = ItemStack.EMPTY;
            JsonElement entry = slots.get(String.valueOf(i));
            if (entry != null) {
                stack = ItemStack.OPTIONAL_CODEC.parse(ops, entry).result().orElse(null);
                if (stack == null && entry.isJsonObject()) {
                    JsonObject bare = entry.getAsJsonObject().deepCopy();
                    bare.remove("components");
                    stack = ItemStack.OPTIONAL_CODEC.parse(ops, bare).result().orElse(null);
                }
                if (stack == null) {
                    skipped++;
                    stack = ItemStack.EMPTY;
                } else {
                    placed++;
                }
            }
            mc.gameMode.handleCreativeModeItemAdd(stack, menuSlot(i));
            player.getInventory().setItem(i, stack.copy());
        }
        Chat.send(source, Component.literal("Loaded kit '" + name + "' (" + placed + " stacks"
                + (skipped > 0 ? ", " + skipped + " unreadable" : "") + ").").withStyle(ChatFormatting.WHITE));
    }

    public static void delete(FabricClientCommandSource source, String rawName) {
        String name = clean(rawName);
        try {
            if (Files.deleteIfExists(kitDir().resolve(name + ".json"))) {
                Chat.send(source, Component.literal("Deleted kit '" + name + "'.").withStyle(ChatFormatting.WHITE));
            } else {
                Chat.error(source, "No kit named '" + name + "'.");
            }
        } catch (IOException e) {
            Chat.error(source, "Could not delete kit: " + e.getMessage());
        }
    }

    private static final String[] DEFAULT_KITS = {"axe", "cart", "crystal", "smp", "uhc", "creator", "mace", "spearmace", "sword"};

    private static void installDefaultsOnce() {
        Path marker = kitDir().resolve(".defaults_installed");
        if (Files.exists(marker)) return;
        try {
            Files.createDirectories(kitDir());
            for (String name : DEFAULT_KITS) {
                try (var in = KitFeature.class.getResourceAsStream("/assets/arsenal/kits/" + name + ".json")) {
                    if (in != null) Files.write(kitDir().resolve(name + ".json"), in.readAllBytes());
                }
            }
            Files.writeString(marker, "default kits installed; delete this file to get them back");
        } catch (IOException e) {
            System.err.println("[Arsenal] Could not install default kits: " + e);
        }
    }
}
