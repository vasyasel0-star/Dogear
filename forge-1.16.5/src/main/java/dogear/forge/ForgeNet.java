package dogear.forge;

import dogear.mc.Common;
import dogear.mc.Net;
import dogear.mc.ServerShared;
import dogear.mc.SharedPacket;
import java.util.function.Supplier;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.network.NetworkDirection;
import net.minecraftforge.fml.network.NetworkEvent;
import net.minecraftforge.fml.network.NetworkRegistry;
import net.minecraftforge.fml.network.PacketDistributor;
import net.minecraftforge.fml.network.simple.SimpleChannel;

/** Канал общих заметок на Forge 1.16.5. Регистрируется на обеих сторонах; версия протокола всегда принимается. */
final class ForgeNet {
    private ForgeNet() { }

    static SimpleChannel CHANNEL;

    static final ServerShared.Sender SENDER = (player, json) ->
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new SharedPacket(json));

    static void init() {
        CHANNEL = NetworkRegistry.newSimpleChannel(Net.CHANNEL, () -> "1", v -> true, v -> true);
        CHANNEL.registerMessage(0, SharedPacket.class, SharedPacket::encode, SharedPacket::decode, ForgeNet::handle);
    }

    private static void handle(SharedPacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context ctx = supplier.get();
        ctx.enqueueWork(() -> {
            if (ctx.getDirection() == NetworkDirection.PLAY_TO_SERVER) {
                ServerShared.handle(ctx.getSender(), packet.data, SENDER);
            } else if (FMLEnvironment.dist == Dist.CLIENT) {
                Common.onSharedMessage(packet.data);
            }
        });
        ctx.setPacketHandled(true);
    }

    static void sendToServer(String json) {
        if (CHANNEL != null) CHANNEL.sendToServer(new SharedPacket(json));
    }
}
