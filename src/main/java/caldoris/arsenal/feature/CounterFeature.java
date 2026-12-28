package caldoris.arsenal.feature;

import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import caldoris.arsenal.util.BlockShapeUtil;
import caldoris.arsenal.util.Chat;
import caldoris.arsenal.util.Names;
import caldoris.arsenal.util.ChunkScan;
import caldoris.arsenal.util.RegistryUtil;
import caldoris.arsenal.util.TargetType;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public final class CounterFeature {
    private CounterFeature() {
    }

    private static final int TOP_N = 15;

    public static void count(FabricClientCommandSource source, TargetType type, String kind, String detail) {
        ClientLevel level = source.getLevel();

        if (kind != null && type == TargetType.BLOCK) {
            Chat.error(source, "'" + kind + "' only applies to entities, not blocks.");
            return;
        }

        if (type == TargetType.BLOCK) {
            countBlocks(source, level, detail);
        } else if ("player".equals(kind)) {
            countPlayers(source, level, detail);
        } else if ("item".equals(kind)) {
            countItems(source, level, detail);
        } else {
            countEntities(source, level, detail);
        }
    }

    private static Block blockFromId(Identifier id) {
        return BuiltInRegistries.BLOCK.get(id).map(Holder.Reference::value).orElseThrow();
    }

    private static EntityType<?> entityTypeFromId(Identifier id) {
        return BuiltInRegistries.ENTITY_TYPE.get(id).map(Holder.Reference::value).orElseThrow();
    }

    private static void countBlocks(FabricClientCommandSource source, ClientLevel level, String detail) {
        if (detail == null) {
            Map<Identifier, Long> counts = new LinkedHashMap<>();
            ChunkScan.forEachLoadedBlock(level, source.getPosition(), (pos, state) -> {
                if (state.is(Blocks.AIR) || state.is(Blocks.CAVE_AIR) || state.is(Blocks.VOID_AIR)) return;
                if (BlockShapeUtil.isSecondaryHalf(state)) return;
                Identifier id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
                counts.merge(id, 1L, Long::sum);
            });
            sendBreakdown(source, "blocks", counts);
            return;
        }

        Set<Block> targets = new HashSet<>();
        if (RegistryUtil.isBlockGroup(detail)) {
            for (Identifier id : RegistryUtil.resolveBlockGroup(detail)) targets.add(blockFromId(id));
        } else {
            var resolved = RegistryUtil.resolveBlockId(detail);
            if (resolved.isEmpty()) {
                Chat.error(source, "Unknown block or group: " + detail);
                return;
            }
            targets.add(blockFromId(resolved.get()));
        }

        long[] count = {0};
        ChunkScan.forEachLoadedBlock(level, source.getPosition(), (pos, state) -> {
            if (BlockShapeUtil.isSecondaryHalf(state)) return;
            if (targets.contains(state.getBlock())) count[0]++;
        });
        found(source, count[0], detail);
    }

    private static void countEntities(FabricClientCommandSource source, ClientLevel level, String detail) {
        if (detail == null) {
            Map<Identifier, Long> counts = new LinkedHashMap<>();
            for (Entity e : level.entitiesForRendering()) {
                Identifier id = e instanceof AbstractClientPlayer
                        ? Identifier.fromNamespaceAndPath("arsenal", "player")
                        : BuiltInRegistries.ENTITY_TYPE.getKey(e.getType());
                counts.merge(id, 1L, Long::sum);
            }
            sendBreakdown(source, "entities", counts);
            return;
        }

        Set<EntityType<?>> targets = new HashSet<>();
        List<Identifier> ids = RegistryUtil.resolveEntityTargets(detail);
        if (ids.isEmpty()) {
            Chat.error(source, "Unknown entity or group: " + detail);
            return;
        }
        for (Identifier id : ids) targets.add(entityTypeFromId(id));

        long count = 0;
        for (Entity e : level.entitiesForRendering()) {
            if (targets.contains(e.getType())) count++;
        }
        found(source, count, detail);
    }

    private static void countPlayers(FabricClientCommandSource source, ClientLevel level, String playerName) {
        if (playerName == null) {
            Chat.send(source, Chat.white("Found " + level.players().size() + " Players ").append(Chat.gray("in loaded chunks.")));
            return;
        }
        boolean found = level.players().stream().anyMatch(p -> p.getGameProfile().name().equalsIgnoreCase(playerName));
        Chat.send(source, Chat.white(found
                ? "Player \"" + playerName + "\" is loaded (count: 1)."
                : "Player \"" + playerName + "\" is not loaded (count: 0)."));
    }

    private static void countItems(FabricClientCommandSource source, ClientLevel level, String itemId) {
        Item targetItem = null;
        if (itemId != null) {
            var resolved = RegistryUtil.resolveItemId(itemId);
            if (resolved.isEmpty()) {
                Chat.error(source, "Unknown item: " + itemId);
                return;
            }
            targetItem = BuiltInRegistries.ITEM.get(resolved.get()).map(Holder.Reference::value).orElseThrow();
        }

        long count = 0;
        for (Entity e : level.entitiesForRendering()) {
            if (!(e instanceof ItemEntity itemEntity)) continue;
            if (targetItem != null && itemEntity.getItem().getItem() != targetItem) continue;
            count++;
        }
        found(source, count, itemId != null ? itemId : "item");
    }

    private static void found(FabricClientCommandSource source, long count, String label) {
        Chat.send(source, Chat.white("Found " + count + " " + Names.pretty(label) + " ").append(Chat.gray("in loaded chunks.")));
    }

    private static void sendBreakdown(FabricClientCommandSource source, String noun, Map<Identifier, Long> counts) {
        long total = counts.values().stream().mapToLong(Long::longValue).sum();
        List<Map.Entry<Identifier, Long>> top = counts.entrySet().stream()
                .sorted((a, b) -> Long.compare(b.getValue(), a.getValue()))
                .limit(TOP_N)
                .collect(Collectors.toList());

        List<net.minecraft.network.chat.Component> lines = new java.util.ArrayList<>();
        lines.add(Chat.aqua("Total " + total + " " + noun + " in loaded chunks (top " + TOP_N + ")"));
        for (Map.Entry<Identifier, Long> entry : top) {
            lines.add(Chat.white(Names.pretty(entry.getKey())).append(Chat.gray("  x" + entry.getValue())));
        }
        Chat.sendLines(source, lines);
    }
}
