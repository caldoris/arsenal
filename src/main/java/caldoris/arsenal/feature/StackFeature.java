package caldoris.arsenal.feature;

import caldoris.arsenal.util.Chat;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;

public final class StackFeature {
    private StackFeature() {}

    private static final int CHEST_STACKS = 27;

    public static int run(FabricClientCommandSource source, long count, int stackSize) {
        long stacks = count / stackSize;
        long rest = count % stackSize;
        String text;
        if (stacks == 0) {
            text = count + (count == 1 ? " block" : " blocks") + " (less than a stack)";
        } else {
            text = stacks + (stacks == 1 ? " stack" : " stacks");
            if (rest > 0) text += " and " + rest + (rest == 1 ? " block" : " blocks");
            if (stacks > CHEST_STACKS) {
                text += String.format(java.util.Locale.ROOT, " (%.2f single chests)", count / ((double) CHEST_STACKS * stackSize));
            }
        }
        Chat.send(source, Chat.white(text));
        return 1;
    }
}
