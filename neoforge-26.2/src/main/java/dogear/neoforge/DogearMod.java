package dogear.neoforge;

import dogear.mc.Common;
import dogear.mc.ServerShared;
import dogear.mc.SharedPayload;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@Mod("dogear")
public class DogearMod {
    private static final ServerShared.Sender SENDER = (player, json) ->
            PacketDistributor.sendToPlayer(player, new SharedPayload(json));

    public DogearMod(IEventBus modBus, ModContainer container) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> {
            var registrar = e.registrar("1");
            registrar.playToServer(SharedPayload.TYPE, SharedPayload.CODEC, (payload, context) ->
                    context.enqueueWork(() -> ServerShared.handle((ServerPlayer) context.player(), payload.data, SENDER))).optional();
            registrar.playToClient(SharedPayload.TYPE, SharedPayload.CODEC, (payload, context) ->
                    context.enqueueWork(() -> Common.onSharedMessage(payload.data))).optional();
        });
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> e.getDispatcher().register(
                Commands.literal("dogear")
                        .then(Commands.literal("yes").executes(ctx -> { ServerShared.answerInvite(ctx.getSource().getPlayerOrException(), true, SENDER); return 1; }))
                        .then(Commands.literal("no").executes(ctx -> { ServerShared.answerInvite(ctx.getSource().getPlayerOrException(), false, SENDER); return 1; }))));
        if (FMLEnvironment.getDist() == Dist.CLIENT) Client.init(modBus, container);
    }
}
