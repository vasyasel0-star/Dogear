package dogear.fabric;

import dogear.mc.Net;
import dogear.mc.ServerShared;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v1.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;

/** Серверная часть (необязательна на сервере): канал общих заметок, доступен только если мод стоит на сервере. */
public class DogearFabricServer implements ModInitializer {

    private static final ServerShared.Sender SENDER = (player, json) -> {
        FriendlyByteBuf buf = PacketByteBufs.create();
        buf.writeUtf(json, 32767);
        ServerPlayNetworking.send(player, Net.CHANNEL, buf);
    };

    @Override public void onInitialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, dedicated) -> dispatcher.register(
                Commands.literal("dogear")
                        .then(Commands.literal("yes").executes(ctx -> { ServerShared.answerInvite(ctx.getSource().getPlayerOrException(), true, SENDER); return 1; }))
                        .then(Commands.literal("no").executes(ctx -> { ServerShared.answerInvite(ctx.getSource().getPlayerOrException(), false, SENDER); return 1; }))));
        ServerPlayNetworking.registerGlobalReceiver(Net.CHANNEL, (server, player, handler, buf, sender) -> {
            String json = buf.readUtf(32767);
            server.execute(() -> ServerShared.handle(player, json, SENDER));
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> server.execute(() -> {
            for (net.minecraft.server.level.ServerPlayer p : server.getPlayerList().getPlayers()) {
                if (p.connection == handler) { ServerShared.onJoin(p, SENDER); break; }
            }
        }));
    }
}
