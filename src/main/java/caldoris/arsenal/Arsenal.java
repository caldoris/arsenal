package caldoris.arsenal;

import caldoris.arsenal.net.FeatureLockPayload;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;

import java.util.List;

public class Arsenal implements ModInitializer {
    public static final String MOD_ID = "arsenal";

    private static List<String> serverDisabled = List.of();

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.clientboundPlay().register(FeatureLockPayload.TYPE, FeatureLockPayload.CODEC);

        if (FabricLoader.getInstance().getEnvironmentType() == EnvType.SERVER) {
            serverDisabled = ServerConfig.loadDisabled();
            ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
                if (ServerPlayNetworking.canSend(handler.getPlayer(), FeatureLockPayload.TYPE)) {
                    ServerPlayNetworking.send(handler.getPlayer(), new FeatureLockPayload(serverDisabled));
                }
            });
        }
    }
}
