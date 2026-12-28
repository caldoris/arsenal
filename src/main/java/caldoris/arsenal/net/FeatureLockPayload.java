package caldoris.arsenal.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.List;

public record FeatureLockPayload(List<String> disabled) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<FeatureLockPayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("arsenal", "feature_lock"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FeatureLockPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), FeatureLockPayload::disabled,
            FeatureLockPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
