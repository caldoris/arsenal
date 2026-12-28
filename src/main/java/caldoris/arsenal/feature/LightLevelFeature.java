package caldoris.arsenal.feature;

import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;
import caldoris.arsenal.util.Chat;
import caldoris.arsenal.util.ChunkScan;
import caldoris.arsenal.util.HighlightColor;
import caldoris.arsenal.util.NearestCollector;
import caldoris.arsenal.util.OverlayState;
import caldoris.arsenal.util.ViewpointUtil;

import java.util.List;

public final class LightLevelFeature {
    private LightLevelFeature() {
    }

    public static final int DEFAULT_AMOUNT = 10;

    public static String scan(FabricClientCommandSource source, String levelArg, String colorWord, int amount) {
        boolean lessThan = levelArg.startsWith("<");
        String numberPart = lessThan ? levelArg.substring(1) : levelArg;
        int lightTarget;
        try {
            lightTarget = Integer.parseInt(numberPart.trim());
        } catch (NumberFormatException e) {
            return "Light level must be a number 0-15, optionally prefixed with '<' (e.g. 8 or <8).";
        }
        if (lightTarget < 0 || lightTarget > 15) {
            return "Light level must be between 0 and 15.";
        }

        HighlightColor color;
        if (colorWord == null) {
            color = OverlayState.nextUnused(false);
        } else {
            color = HighlightColor.parse(colorWord);
            if (color == null) return "Unknown color: " + colorWord + ". Colors: " + HighlightColor.list();
        }

        ClientLevel level = source.getLevel();
        Vec3 playerPos = ViewpointUtil.currentViewpoint();

        NearestCollector<BlockPos> collector = new NearestCollector<>(amount);

        ChunkScan.forEachLoadedBlock(level, playerPos, (pos, state) -> {
            if (state.isAir()) return;
            if (!level.getBlockState(pos.above()).isAir()) return;

            int light = level.getBrightness(LightLayer.BLOCK, pos.above());
            boolean matches = lessThan ? light < lightTarget : light == lightTarget;
            if (!matches) return;

            collector.offer(pos.immutable(), new net.minecraft.world.phys.Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5).distanceToSqr(playerPos));
        });

        List<NearestCollector.Entry<BlockPos>> results = collector.resultsSortedNearestFirst();
        if (results.isEmpty()) {
            Chat.send(source, Chat.white("No matching spots found in loaded chunks."));
            return null;
        }

        String what = "light " + (lessThan ? "< " + lightTarget : "= " + lightTarget);
        OverlayState.Highlight h = new OverlayState.Highlight(color, what, false);
        List<Component> lines = new java.util.ArrayList<>();
        lines.add(Chat.aqua("Nearest " + results.size() + " spots with " + what + " (" + color.id + ")"));
        for (NearestCollector.Entry<BlockPos> entry : results) {
            BlockPos pos = entry.value();
            int light = level.getBrightness(LightLayer.BLOCK, pos.above());
            h.blocks.add(pos);
            double dist = Math.sqrt(entry.distanceSq());
            lines.add(Chat.white(String.format("%d, %d, %d", pos.getX(), pos.getY(), pos.getZ()))
                    .append(Chat.gray(String.format("  light %d  (%.1f blocks away)", light, dist))));
        }
        Chat.sendLines(source, lines);
        OverlayState.Highlight old = OverlayState.place(h);
        if (old != null) {
            Chat.send(source, Chat.white("The " + color.id + " scan was already in use, so it stopped showing ")
                    .append(Chat.gray(old.describe() + ".")));
        }
        return null;
    }
}
