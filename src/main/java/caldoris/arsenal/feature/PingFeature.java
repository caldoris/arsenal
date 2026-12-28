package caldoris.arsenal.feature;

import caldoris.arsenal.util.Chat;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;

public final class PingFeature {
    private PingFeature() {
    }

    public static void ping(FabricClientCommandSource source, String name) {
        ClientPacketListener handler = Minecraft.getInstance().getConnection();
        if (handler != null) {
            for (PlayerInfo info : handler.getOnlinePlayers()) {
                if (info.getProfile().name().equalsIgnoreCase(name)) {
                    int ms = info.getLatency();
                    Chat.send(source, Component.literal(info.getProfile().name() + ": ").withStyle(ChatFormatting.WHITE)
                            .append(Component.literal(ms + " ms").withStyle(ChatFormatting.GRAY)));
                    return;
                }
            }
        }
        Chat.error(source, "No online player named " + name + " (singleplayer has no tab-list ping).");
    }
}
