package dogear.fabric;

import dogear.mc.ServerShared;
import dogear.mc.SharedPayload;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.Commands;

/** Серверная часть (необязательна на сервере): канал общих заметок, доступен только если мод стоит на сервере. */
public class DogearFabricServer implements ModInitializer {

    private static final ServerShared.Sender SENDER = (player, json) ->
            ServerPlayNetworking.send(player, new SharedPayload(json));

    @Override public void onInitialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
                Commands.literal("dogear")
                        .then(Commands.literal("yes").executes(ctx -> { ServerShared.answerInvite(ctx.getSource().getPlayerOrException(), true, SENDER); return 1; }))
                        .then(Commands.literal("no").executes(ctx -> { ServerShared.answerInvite(ctx.getSource().getPlayerOrException(), false, SENDER); return 1; }))));
        ServerPlayNetworking.registerGlobalReceiver(SharedPayload.TYPE, (payload, context) ->
                context.server().execute(() -> ServerShared.handle(context.player(), payload.data, SENDER)));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                server.execute(() -> ServerShared.onJoin(handler.getPlayer(), SENDER)));
    }
}
