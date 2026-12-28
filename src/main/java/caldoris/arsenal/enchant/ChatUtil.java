package caldoris.arsenal.enchant;

import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class ChatUtil {
    private ChatUtil() {
    }

    private static volatile FabricClientCommandSource source;

    public static void setSource(FabricClientCommandSource s) {
        source = s;
    }

    public static void feedback(Component message) {
        FabricClientCommandSource s = source;
        if (s == null) {
            System.out.println("[Arsenal] " + message.getString());
            return;
        }
        caldoris.arsenal.util.Chat.send(message);
    }

    public static void feedback(String text) {
        feedback(Component.literal(text));
    }

    public static void error(String text) {
        feedback(Component.literal(text).withStyle(ChatFormatting.WHITE));
    }

    public static void help(String text) {
        feedback(Component.literal(text).withStyle(ChatFormatting.GRAY));
    }
}
