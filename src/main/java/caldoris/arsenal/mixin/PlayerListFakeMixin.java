package caldoris.arsenal.mixin;

import caldoris.arsenal.player.EntityPlayerMPFake;
import caldoris.arsenal.player.NetHandlerPlayServerFake;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.authlib.GameProfile;
import net.minecraft.network.Connection;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerList.class)
public abstract class PlayerListFakeMixin {
    @Inject(method = "placeNewPlayer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;level()Lnet/minecraft/server/level/ServerLevel;"), require = 0)
    private void arsenal$fixStartingPos(Connection connection, ServerPlayer player, CommonListenerCookie cookie, CallbackInfo ci) {
        if (player instanceof EntityPlayerMPFake fake) fake.fixStartingPosition.run();
    }

    @WrapOperation(method = "placeNewPlayer", at = @At(value = "NEW",
            target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;"), require = 0)
    private ServerGamePacketListenerImpl arsenal$handler(MinecraftServer server, Connection connection, ServerPlayer player,
            CommonListenerCookie cookie, Operation<ServerGamePacketListenerImpl> original) {
        if (player instanceof EntityPlayerMPFake fake) return new NetHandlerPlayServerFake(server, connection, fake, cookie);
        return original.call(server, connection, player, cookie);
    }

    @WrapOperation(method = "respawn", at = @At(value = "NEW", target = "Lnet/minecraft/server/level/ServerPlayer;"), require = 0)
    private ServerPlayer arsenal$respawn(MinecraftServer server, ServerLevel level, GameProfile profile, ClientInformation info,
            Operation<ServerPlayer> original, @Local(argsOnly = true) ServerPlayer old) {
        if (old instanceof EntityPlayerMPFake) return EntityPlayerMPFake.respawnFake(server, level, profile, info);
        return original.call(server, level, profile, info);
    }
}
