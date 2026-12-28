package caldoris.arsenal.util;

import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import caldoris.arsenal.render.EspRenderer;

public final class ViewpointUtil {
    private ViewpointUtil() {
    }

    public static Vec3 currentViewpoint() {
        Vec3 cached = EspRenderer.lastCameraPos;
        if (cached != null) return cached;

        var player = Minecraft.getInstance().player;
        return player != null ? player.position() : Vec3.ZERO;
    }
}
