package caldoris.arsenal.player;

import caldoris.arsenal.util.Chat;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class FakePlayers {
    private FakePlayers() {}

    public static final Logger LOG = LoggerFactory.getLogger("arsenal-player");

    public static final Set<String> NAMES = ConcurrentHashMap.newKeySet();

    public static void say(String text) {
        Minecraft.getInstance().execute(() -> Chat.send(Chat.white(text)));
    }
}
