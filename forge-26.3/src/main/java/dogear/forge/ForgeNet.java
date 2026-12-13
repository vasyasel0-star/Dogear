package dogear.forge;

import dogear.mc.Common;
import dogear.mc.Net;
import dogear.mc.ServerShared;
import dogear.mc.SharedPacket;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.network.CustomPayloadEvent;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.SimpleChannel;

/** Канал общих заметок на Forge 26.x (SimpleChannel). Необязателен ни на клиенте, ни на сервере. */
final class ForgeNet {
    private ForgeNet() { }

    static SimpleChannel CHANNEL;

    static final ServerShared.Sender SENDER = (player, json) ->
            CHANNEL.send(new SharedPacket(json), PacketDistributor.PLAYER.with(player));

    private static final StreamCodec<RegistryFriendlyByteBuf, SharedPacket> CODEC =
            StreamCodec.ofMember(SharedPacket::encode, SharedPacket::decode);

    static void init() {
        CHANNEL = ChannelBuilder.named(Net.CHANNEL)
                .networkProtocolVersion(1)
                .optional()
                .simpleChannel()
                    .play()
                        .bidirectional()
                            .addMain(SharedPacket.class, CODEC, ForgeNet::handle)
                .build();
    }

    private static void handle(SharedPacket packet, CustomPayloadEvent.Context ctx) {
        if (ctx.isServerSide()) {
            if (ctx.getSender() != null) ServerShared.handle(ctx.getSender(), packet.data, SENDER);
        } else if (FMLEnvironment.dist == Dist.CLIENT) {
            Common.onSharedMessage(packet.data);
        }
    }

    static boolean remotePresent(net.minecraft.network.Connection connection) {
        return CHANNEL != null && connection != null && CHANNEL.isRemotePresent(connection);
    }

    static void sendToServer(String json) {
        if (CHANNEL != null) CHANNEL.send(new SharedPacket(json), PacketDistributor.SERVER.noArg());
    }
}
