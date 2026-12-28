package caldoris.arsenal;

import caldoris.arsenal.command.ArsenalCommand;
import caldoris.arsenal.feature.ChatCopyFeature;
//#full
import caldoris.arsenal.enchant.EnchantEngine;
//#end
import caldoris.arsenal.feature.SymbolsFeature;
import caldoris.arsenal.net.FeatureLockPayload;
import caldoris.arsenal.render.EspRenderer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.screens.Screen;

public class ArsenalClient implements ClientModInitializer {
    public static final String MOD_ID = "arsenal";

    public static volatile Screen pendingScreen = null;

    @Override
    public void onInitializeClient() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                ArsenalCommand.register(dispatcher));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            Screen s = pendingScreen;
            if (s != null) {
                pendingScreen = null;
                ScreenOpener.open(client, s);
            }
        });

        ClientTickEvents.END_CLIENT_TICK.register(caldoris.arsenal.feature.DimensionHop::onTick);
        //#full
        ClientTickEvents.END_CLIENT_TICK.register(caldoris.arsenal.feature.FinderFeature::tickContinuous);
        //#end
        caldoris.arsenal.feature.DimensionHop.register();

        EspRenderer.registerEvents();

        ChatCopyFeature.register();

        SymbolsFeature.register();

        //#full
        EnchantEngine.init();
        ClientTickEvents.END_CLIENT_TICK.register(client -> EnchantEngine.tick());
        ClientEntityEvents.ENTITY_LOAD.register((entity, level) -> EnchantEngine.onItemSpawn(entity));
        //#end

        ClientPlayNetworking.registerGlobalReceiver(FeatureLockPayload.TYPE, (payload, context) ->
                Features.setServerDisabled(payload.disabled()));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            Features.clearServerDisabled();
            //#full
            EnchantEngine.onDisconnect();
            //#end
        });
    }
}
