package dogear.forge;

import dogear.mc.Common;
import dogear.mc.ServerShared;
import dogear.mc.SharedPayload;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.event.RegisterPayloadHandlersEvent;

@Mod("dogear")
public class DogearMod {
    private static final ServerShared.Sender SENDER = (player, json) ->
            PacketDistributor.sendToPlayer(player, new SharedPayload(json));

    public DogearMod(FMLJavaModLoadingContext context) {
        RegisterPayloadHandlersEvent.BUS.addListener((RegisterPayloadHandlersEvent e) -> {
            var registrar = e.registrar("1");
            registrar.playToServer(SharedPayload.TYPE, SharedPayload.CODEC, (payload, context) ->
                    context.enqueueWork(() -> ServerShared.handle((ServerPlayer) context.player(), payload.data, SENDER))).optional();
            registrar.playToClient(SharedPayload.TYPE, SharedPayload.CODEC, (payload, context) ->
                    context.enqueueWork(() -> Common.onSharedMessage(payload.data))).optional();
        });
        RegisterCommandsEvent.BUS.addListener((RegisterCommandsEvent e) -> e.getDispatcher().register(
                Commands.literal("dogear")
                        .then(Commands.literal("yes").executes(ctx -> { ServerShared.answerInvite(ctx.getSource().getPlayerOrThrow(), true, SENDER); return 1; }))
                        .then(Commands.literal("no").executes(ctx -> { ServerShared.answerInvite(ctx.getSource().getPlayerOrThrow(), false, SENDER); return 1; }))));
        if (FMLEnvironment.dist == Dist.CLIENT) Client.init(context);
    }
}
