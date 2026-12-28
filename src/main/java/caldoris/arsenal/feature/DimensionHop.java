package caldoris.arsenal.feature;

import caldoris.arsenal.util.Chat;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;

public final class DimensionHop {
    private DimensionHop() {
    }

    private static String target;
    private static int tx;
    private static int tz;
    private static int refY;
    private static int ticks;
    private static int loadedTicks;
    private static FabricClientCommandSource source;
    private static int hideTeleports;
    private static long hideUntil;

    public static void register() {
        net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> {
            if (hideTeleports > 0 && System.currentTimeMillis() < hideUntil && message.getString().startsWith("Teleported")) {
                hideTeleports--;
                return false;
            }
            return true;
        });
    }

    static int arrivalY(String id, int y) {
        return id.equals("the_nether") ? Math.max(40, Math.min(110, y)) : 100;
    }

    public static void begin(FabricClientCommandSource src, String id, double x, double y, double z) {
        source = src;
        target = id;
        tx = (int) Math.floor(x);
        tz = (int) Math.floor(z);
        refY = (int) Math.floor(y);
        ticks = 0;
        loadedTicks = 0;
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) return;
        hideTeleports = 1;
        hideUntil = System.currentTimeMillis() + 15000;
        p.connection.sendCommand(String.format(java.util.Locale.ROOT, "execute in minecraft:%s run tp @s %d.5 %d %d.5", id, tx, arrivalY(id, refY), tz));
    }

    public static void onTick(Minecraft client) {
        if (target == null) return;
        LocalPlayer p = client.player;
        ClientLevel level = client.level;
        if (p == null || level == null) {
            target = null;
            return;
        }
        ticks++;
        if (ticks > 240) {
            giveUp(level);
            return;
        }
        if (!level.dimension().toString().contains(target)) return;
        if (level.getChunk(tx >> 4, tz >> 4, ChunkStatus.FULL, false) == null) return;
        if (++loadedTicks < 8) return;

        boolean nether = target.equals("the_nether");
        for (int r = 0; r <= 24; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    int x = tx + dx;
                    int z = tz + dz;
                    if (level.getChunk(x >> 4, z >> 4, ChunkStatus.FULL, false) == null) continue;
                    int y = nether ? safeNether(level, x, z) : safeSurface(level, x, z);
                    if (y != Integer.MIN_VALUE) {
                        finish(true, x, y, z);
                        return;
                    }
                }
            }
        }
        if (loadedTicks > 60) giveUp(level);
    }

    private static void giveUp(ClientLevel level) {
        boolean over = target != null && target.equals("overworld");
        String id = target;
        int top = level.getMinY() + level.getHeight() - 1;
        if (over && level.getChunk(tx >> 4, tz >> 4, ChunkStatus.FULL, false) != null) {
            for (int y = top; y > level.getMinY(); y--) {
                if (!level.getBlockState(new BlockPos(tx, y, tz)).isAir()) {
                    LocalPlayer p = Minecraft.getInstance().player;
                    if (p != null) p.connection.sendCommand(String.format(java.util.Locale.ROOT, "execute in minecraft:%s run tp @s %d.5 %d %d.5", id, tx, y + 1, tz));
                    break;
                }
            }
        }
        finish(false, 0, 0, 0);
    }

    private static void finish(boolean found, int x, int y, int z) {
        FabricClientCommandSource src = source;
        String id = target;
        target = null;
        source = null;
        hideTeleports = 0;
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || src == null) return;
        if (!found) {
            Chat.error(src, "Couldn't find a safe spot nearby - you were put on the surface at the converted coordinates.");
            return;
        }
        p.connection.sendCommand(String.format(java.util.Locale.ROOT, "execute in minecraft:%s run tp @s %d.5 %d %d.5", id, x, y, z));
    }

    private static boolean passable(ClientLevel level, int x, int y, int z) {
        BlockPos pos = new BlockPos(x, y, z);
        BlockState s = level.getBlockState(pos);
        if (!s.getFluidState().isEmpty()) return false;
        if (s.is(Blocks.FIRE) || s.is(Blocks.SOUL_FIRE) || s.is(Blocks.CACTUS) || s.is(Blocks.SWEET_BERRY_BUSH) || s.is(Blocks.WITHER_ROSE)
                || s.is(Blocks.COBWEB) || s.is(Blocks.POWDER_SNOW)) return false;
        return s.getCollisionShape(level, pos).isEmpty();
    }

    private static boolean floor(ClientLevel level, int x, int y, int z) {
        BlockPos pos = new BlockPos(x, y, z);
        BlockState s = level.getBlockState(pos);
        if (!s.getFluidState().isEmpty()) return false;
        if (s.is(Blocks.MAGMA_BLOCK) || s.is(Blocks.CACTUS) || s.is(Blocks.CAMPFIRE) || s.is(Blocks.SOUL_CAMPFIRE) || s.is(Blocks.POWDER_SNOW)) return false;
        return !s.getCollisionShape(level, pos).isEmpty();
    }

    private static boolean standable(ClientLevel level, int x, int y, int z) {
        return floor(level, x, y - 1, z) && passable(level, x, y, z) && passable(level, x, y + 1, z);
    }

    private static int safeSurface(ClientLevel level, int x, int z) {
        int min = level.getMinY() + 1;
        int top = level.getMinY() + level.getHeight() - 3;
        for (int y = top; y >= min; y--) {
            if (floor(level, x, y - 1, z) || !level.getBlockState(new BlockPos(x, y - 1, z)).getFluidState().isEmpty()) {
                return standable(level, x, y, z) ? y : Integer.MIN_VALUE;
            }
        }
        return Integer.MIN_VALUE;
    }

    private static int safeNether(ClientLevel level, int x, int z) {
        for (int d = 0; d <= 120; d++) {
            int up = refY + d;
            int down = refY - d;
            if (up >= 5 && up <= 120 && standable(level, x, up, z)) return up;
            if (d > 0 && down >= 5 && down <= 120 && standable(level, x, down, z)) return down;
        }
        return Integer.MIN_VALUE;
    }
}
