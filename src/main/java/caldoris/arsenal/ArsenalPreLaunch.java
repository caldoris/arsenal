package caldoris.arsenal;

import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;

import java.util.Locale;

public class ArsenalPreLaunch implements PreLaunchEntrypoint {
    @Override
    public void onPreLaunch() {
        if (System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("mac")) return;
        if ("true".equalsIgnoreCase(System.getProperty("java.awt.headless"))) System.clearProperty("java.awt.headless");
    }
}
