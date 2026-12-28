package caldoris.arsenal.feature;

import caldoris.arsenal.util.BlockShapeUtil;
import caldoris.arsenal.util.Chat;
import caldoris.arsenal.util.ChunkScan;
import caldoris.arsenal.util.HighlightColor;
import caldoris.arsenal.util.Names;
import caldoris.arsenal.util.NearestCollector;
import caldoris.arsenal.util.OverlayState;
import caldoris.arsenal.util.RegistryUtil;
import caldoris.arsenal.util.ViewpointUtil;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class FinderFeature {
    private FinderFeature() {
    }

    private record BlockMatch(BlockPos pos, Identifier id) {
    }

    private static HighlightColor pick(FabricClientCommandSource source, String colorWord, boolean entity) {
        if (colorWord == null) return OverlayState.nextUnused(entity);
        HighlightColor c = HighlightColor.parse(colorWord);
        if (c == null) Chat.error(source, "Unknown color: " + colorWord + ". Colors: " + HighlightColor.list());
        return c;
    }

    private static void place(FabricClientCommandSource source, OverlayState.Highlight h) {
        OverlayState.Highlight old = OverlayState.place(h);
        if (old != null) {
            Chat.send(source, Chat.white("The " + h.color.id + (h.entity ? " track" : " scan") + " was already in use, so it stopped showing ")
                    .append(Chat.gray(old.describe() + ".")));
        }
    }

    public static void scan(FabricClientCommandSource source, String detail, String colorWord, int amount, boolean continuous) {
        if (continuous && detail == null) {
            Chat.error(source, "A continuous scan needs a block or group, e.g. /arsenal scan continuous diamond_ore.");
            return;
        }
        HighlightColor color = pick(source, colorWord, false);
        if (color == null) return;
        ClientLevel level = source.getLevel();
        Vec3 playerPos = ViewpointUtil.currentViewpoint();

        Set<Block> targets = new HashSet<>();
        String label = "block";
        if (detail != null) {
            if (RegistryUtil.isBlockGroup(detail)) {
                for (Identifier id : RegistryUtil.resolveBlockGroup(detail)) targets.add(blockFromId(id));
                label = detail;
            } else {
                var resolved = RegistryUtil.resolveBlockId(detail);
                if (resolved.isEmpty()) {
                    Chat.error(source, "Unknown block or group: " + detail);
                    return;
                }
                targets.add(blockFromId(resolved.get()));
                label = resolved.get().getPath();
            }
        }

        NearestCollector<BlockMatch> collector = new NearestCollector<>(continuous ? LiveScan.MAX_BLOCKS : amount);
        ChunkScan.forEachLoadedBlock(level, playerPos, (pos, state) -> {
            if (state.is(Blocks.AIR) || state.is(Blocks.CAVE_AIR) || state.is(Blocks.VOID_AIR)) return;
            if (BlockShapeUtil.isSecondaryHalf(state)) return;
            if (!targets.isEmpty() && !targets.contains(state.getBlock())) return;
            Identifier actualId = BuiltInRegistries.BLOCK.getKey(state.getBlock());
            collector.offer(new BlockMatch(pos.immutable(), actualId), blockCenter(pos).distanceToSqr(playerPos));
        });

        List<NearestCollector.Entry<BlockMatch>> results = collector.resultsSortedNearestFirst();
        if (results.isEmpty() && !continuous) {
            Chat.send(source, Chat.white("No matching blocks found in loaded chunks."));
            return;
        }
        OverlayState.Highlight h = new OverlayState.Highlight(color, label, false);
        List<Component> lines = new java.util.ArrayList<>();
        lines.add(Chat.aqua("Nearest " + results.size() + " x " + Names.pretty(label) + " (" + color.id + ")"));
        for (NearestCollector.Entry<BlockMatch> entry : results) {
            BlockMatch match = entry.value();
            h.blocks.add(match.pos());
            if (!continuous || lines.size() <= 10) lines.add(line(blockName(match.id()), match.pos(), Math.sqrt(entry.distanceSq())));
        }
        if (continuous) h.live = new LiveScan(source, level, targets);
        Chat.sendLines(source, lines);
        place(source, h);
    }

    public static void track(FabricClientCommandSource source, String kind, String detail, String colorWord, int amount) {
        track(source, kind, detail, colorWord, amount, false);
    }

    private record Matcher(java.util.function.Predicate<Entity> test, String label) {
    }

    private static Matcher matcher(FabricClientCommandSource source, String kind, String detail) {
        Entity self = source.getPlayer();
        if ("player".equals(kind)) {
            String label = detail != null ? detail : "player";
            return new Matcher(e -> e != self && e instanceof AbstractClientPlayer p
                    && (detail == null || p.getGameProfile().name().equalsIgnoreCase(detail)), label);
        }
        if ("item".equals(kind)) {
            Item targetItem = null;
            if (detail != null) {
                var resolved = RegistryUtil.resolveItemId(detail);
                if (resolved.isEmpty()) {
                    Chat.error(source, "Unknown item: " + detail);
                    return null;
                }
                targetItem = BuiltInRegistries.ITEM.get(resolved.get()).map(Holder.Reference::value).orElseThrow();
            }
            Item want = targetItem;
            return new Matcher(e -> e instanceof ItemEntity ie && (want == null || ie.getItem().getItem() == want),
                    detail != null ? detail : "item");
        }
        Set<EntityType<?>> targets = new HashSet<>();
        if (detail != null) {
            List<Identifier> ids = RegistryUtil.resolveEntityTargets(detail);
            if (ids.isEmpty()) {
                Chat.error(source, "Unknown entity or group: " + detail);
                return null;
            }
            for (Identifier id : ids) targets.add(entityTypeFromId(id));
        }
        return new Matcher(e -> e != self && (targets.isEmpty() || targets.contains(e.getType())),
                detail != null ? detail : "entity");
    }

    public static void track(FabricClientCommandSource source, String kind, String detail, String colorWord, int amount, boolean continuous) {
        HighlightColor color = pick(source, colorWord, true);
        if (color == null) return;
        ClientLevel level = source.getLevel();
        Vec3 playerPos = ViewpointUtil.currentViewpoint();
        Matcher m = matcher(source, kind, detail);
        if (m == null) return;
        String label = m.label();

        NearestCollector<Entity> collector = new NearestCollector<>(continuous ? 5000 : amount);
        for (Entity e : level.entitiesForRendering()) {
            if (m.test().test(e)) collector.offer(e, e.distanceToSqr(playerPos));
        }

        List<NearestCollector.Entry<Entity>> results = collector.resultsSortedNearestFirst();
        if (results.isEmpty() && !continuous) {
            Chat.send(source, Chat.white("No matching entities found in loaded chunks."));
            return;
        }
        OverlayState.Highlight h = new OverlayState.Highlight(color, label, true);
        if (continuous) {
            h.matcher = m.test();
            lastSource = source;
        }
        List<Component> lines = new java.util.ArrayList<>();
        if (continuous) {
            lines.add(Chat.aqua("Nearest " + results.size() + " x " + Names.pretty(label) + " (" + color.id + ")"));
        } else {
            lines.add(Chat.aqua("Nearest " + results.size() + " x " + Names.pretty(label) + " (" + color.id + ")"));
        }
        for (NearestCollector.Entry<Entity> entry : results) {
            Entity e = entry.value();
            h.entityIds.add(e.getId());
            if (!continuous || lines.size() <= 11) lines.add(line(entityDisplayName(e), e.blockPosition(), Math.sqrt(entry.distanceSq())));
        }
        Chat.sendLines(source, lines);
        place(source, h);
    }

    private static int tickCounter = 0;
    private static FabricClientCommandSource lastSource;

    public static void tickContinuous(net.minecraft.client.Minecraft client) {
        if (client.level == null) return;
        for (OverlayState.Highlight h : OverlayState.highlights()) {
            if (h.live != null) h.live.tick(client, h);
        }
        if (++tickCounter % 10 != 0) return;
        boolean changed = false;
        for (OverlayState.Highlight h : OverlayState.highlights()) {
            if (!h.entity || h.matcher == null) continue;
            List<Integer> ids = new java.util.ArrayList<>();
            for (Entity e : client.level.entitiesForRendering()) {
                if (h.matcher.test(e)) ids.add(e.getId());
            }
            if (!ids.equals(h.entityIds)) {
                int told = 0;
                for (int id : ids) {
                    if (h.entityIds.contains(id) || told >= 5) continue;
                    Entity e = client.level.getEntity(id);
                    if (e == null) continue;
                    double dist = Math.sqrt(e.distanceToSqr(ViewpointUtil.currentViewpoint()));
                    if (lastSource != null) Chat.send(lastSource, line(entityDisplayName(e), e.blockPosition(), dist));
                    else Chat.send(line(entityDisplayName(e), e.blockPosition(), dist));
                    told++;
                }
                h.entityIds.clear();
                h.entityIds.addAll(ids);
                changed = true;
            }
        }
        if (changed) OverlayState.refreshEntities();
    }

    static Component line(String name, BlockPos pos, double dist) {
        return Chat.white(name).append(Chat.gray(String.format("  %d, %d, %d  (%.1f blocks away)",
                pos.getX(), pos.getY(), pos.getZ(), dist)));
    }

    static String blockName(Identifier id) {
        return Names.pretty(id);
    }

    private static Block blockFromId(Identifier id) {
        return BuiltInRegistries.BLOCK.get(id).map(Holder.Reference::value).orElseThrow();
    }

    private static EntityType<?> entityTypeFromId(Identifier id) {
        return BuiltInRegistries.ENTITY_TYPE.get(id).map(Holder.Reference::value).orElseThrow();
    }

    private static Vec3 blockCenter(BlockPos pos) {
        return new Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
    }

    private static String entityDisplayName(Entity e) {
        if (e instanceof AbstractClientPlayer p) return p.getGameProfile().name();
        String name = e.getName().getString();
        if (!name.isBlank()) return name;
        return Names.pretty(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()));
    }
}
