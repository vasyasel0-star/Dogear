package dogear.forge;

import dogear.mc.ServerShared;
import net.minecraft.commands.Commands;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;

@Mod("dogear")
public class DogearMod {
    public DogearMod(FMLJavaModLoadingContext context) {
        ForgeNet.init();
        RegisterCommandsEvent.BUS.addListener((RegisterCommandsEvent e) -> e.getDispatcher().register(
                Commands.literal("dogear")
                        .then(Commands.literal("yes").executes(ctx -> { ServerShared.answerInvite(ctx.getSource().getPlayerOrException(), true, ForgeNet.SENDER); return 1; }))
                        .then(Commands.literal("no").executes(ctx -> { ServerShared.answerInvite(ctx.getSource().getPlayerOrException(), false, ForgeNet.SENDER); return 1; }))));
        if (FMLEnvironment.dist == Dist.CLIENT) Client.init(context);
    }
}
