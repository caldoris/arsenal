package caldoris.arsenal.feature;

import caldoris.arsenal.util.BlockShapeUtil;
import caldoris.arsenal.util.Chat;
import caldoris.arsenal.util.NearestCollector;
import caldoris.arsenal.util.OverlayState;
import caldoris.arsenal.util.ViewpointUtil;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class LiveScan {

    public static final int MAX_BLOCKS = 500;
    private static final long BUDGET_NANOS = 2_000_000L;
    private static final int PAUSE_TICKS = 10;
    private static final int MAX_MESSAGES = 5;

    private final FabricClientCommandSource source;
    private final Set<Block> targets;
    private final ArrayDeque<ChunkPos> queue = new ArrayDeque<>();
    private ClientLevel level;
    private Vec3 center;
    private NearestCollector<BlockPos> found;
    private int wait = PAUSE_TICKS;

    LiveScan(FabricClientCommandSource source, ClientLevel level, Set<Block> targets) {
        this.source = source;
        this.level = level;
        this.targets = new HashSet<>(targets);
    }

    void tick(Minecraft client, OverlayState.Highlight h) {
        if (client.player == null) return;
        if (level != client.level) {
            level = client.level;
            queue.clear();
            found = null;
            h.blocks.clear();
        }
        if (found == null) {
            if (wait-- > 0) return;
            startPass(client);
        }
        long until = System.nanoTime() + BUDGET_NANOS;
        while (!queue.isEmpty() && System.nanoTime() < until) scanChunk(queue.poll());
        if (queue.isEmpty()) finishPass(h);
    }

    private void startPass(Minecraft client) {
        center = ViewpointUtil.currentViewpoint();
        found = new NearestCollector<>(MAX_BLOCKS);
        BlockPos pos = BlockPos.containing(center);
        int radius = client.options.renderDistance().get();
        for (int x = (pos.getX() >> 4) - radius; x <= (pos.getX() >> 4) + radius; x++) {
            for (int z = (pos.getZ() >> 4) - radius; z <= (pos.getZ() >> 4) + radius; z++) {
                queue.add(new ChunkPos(x, z));
            }
        }
    }

    private void scanChunk(ChunkPos chunkPos) {
        ChunkAccess chunk = level.getChunk(chunkPos.x(), chunkPos.z(), ChunkStatus.FULL, false);
        if (chunk == null) return;
        LevelChunkSection[] sections = chunk.getSections();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < sections.length; i++) {
            LevelChunkSection section = sections[i];
            if (section.hasOnlyAir() || !section.maybeHas(state -> targets.contains(state.getBlock()))) continue;
            int baseY = level.getMinY() + i * 16;
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    for (int z = 0; z < 16; z++) {
                        BlockState state = section.getBlockState(x, y, z);
                        if (!targets.contains(state.getBlock()) || BlockShapeUtil.isSecondaryHalf(state)) continue;
                        pos.set((chunkPos.x() << 4) + x, baseY + y, (chunkPos.z() << 4) + z);
                        double dx = pos.getX() + 0.5 - center.x;
                        double dy = pos.getY() + 0.5 - center.y;
                        double dz = pos.getZ() + 0.5 - center.z;
                        found.offer(pos.immutable(), dx * dx + dy * dy + dz * dz);
                    }
                }
            }
        }
    }

    private void finishPass(OverlayState.Highlight h) {
        List<NearestCollector.Entry<BlockPos>> results = found.resultsSortedNearestFirst();
        Set<BlockPos> before = new HashSet<>(h.blocks);
        boolean wasFull = before.size() >= MAX_BLOCKS;
        int told = 0;
        h.blocks.clear();
        for (NearestCollector.Entry<BlockPos> entry : results) {
            BlockPos pos = entry.value();
            h.blocks.add(pos);
            if (wasFull || before.contains(pos) || told >= MAX_MESSAGES) continue;
            String name = FinderFeature.blockName(BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()));
            Chat.send(source, FinderFeature.line(name, pos, Math.sqrt(entry.distanceSq())));
            told++;
        }
        found = null;
        wait = PAUSE_TICKS;
    }
}
