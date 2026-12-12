package dogear.forge;

import dogear.mc.ServerShared;
import net.minecraft.commands.Commands;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.IExtensionPoint;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.network.NetworkConstants;

@Mod("dogear")
public class DogearMod {
    public DogearMod() {
        // канал общих заметок нужен и на сервере; клиентская часть ниже запускается только на клиенте
        ForgeNet.init();
        MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> e.getDispatcher().register(
                Commands.literal("dogear")
                        .then(Commands.literal("yes").executes(ctx -> { ServerShared.answerInvite(ctx.getSource().getPlayerOrException(), true, ForgeNet.SENDER); return 1; }))
                        .then(Commands.literal("no").executes(ctx -> { ServerShared.answerInvite(ctx.getSource().getPlayerOrException(), false, ForgeNet.SENDER); return 1; }))));
        ModLoadingContext.get().registerExtensionPoint(IExtensionPoint.DisplayTest.class,
                () -> new IExtensionPoint.DisplayTest(() -> NetworkConstants.IGNORESERVERONLY, (remote, server) -> true));
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> Client.init(FMLJavaModLoadingContext.get().getModEventBus()));
    }
}
