package caldoris.arsenal.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.Vec3;

import java.util.function.BiConsumer;

public final class ChunkScan {
    private ChunkScan() {
    }

    public static void forEachLoadedBlock(ClientLevel level, Vec3 centerPos, BiConsumer<BlockPos, BlockState> consumer) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) return;

        int viewDistance = client.options.renderDistance().get();
        BlockPos centerBlockPos = BlockPos.containing(centerPos);
        ChunkPos center = new ChunkPos(centerBlockPos.getX() >> 4, centerBlockPos.getZ() >> 4);
        BlockPos.MutableBlockPos mutable = new BlockPos.MutableBlockPos();

        int centerX = center.x();
        int centerZ = center.z();

        for (int cx = centerX - viewDistance; cx <= centerX + viewDistance; cx++) {
            for (int cz = centerZ - viewDistance; cz <= centerZ + viewDistance; cz++) {
                ChunkAccess chunk = level.getChunk(cx, cz, ChunkStatus.FULL, false);
                if (chunk == null) continue;

                int baseX = cx << 4;
                int baseZ = cz << 4;
                int minY = level.getMinY();
                int maxY = minY + level.getHeight();
                for (int y = minY; y < maxY; y++) {
                    for (int x = 0; x < 16; x++) {
                        for (int z = 0; z < 16; z++) {
                            mutable.set(baseX + x, y, baseZ + z);
                            BlockState state = chunk.getBlockState(mutable);
                            consumer.accept(mutable, state);
                        }
                    }
                }
            }
        }
    }
}
