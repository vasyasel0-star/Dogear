package dogear.forge;

import com.mojang.blaze3d.platform.InputConstants;
import dogear.core.Dogear;
import java.nio.file.Path;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.loading.FMLPaths;
import org.lwjgl.glfw.GLFW;

public final class Client {
    private Client() {}

    static final KeyMapping OPEN = key("open", GLFW.GLFW_KEY_N);
    static final KeyMapping HIDE = key("hide", GLFW.GLFW_KEY_H);
    static final KeyMapping MARK = key("mark", GLFW.GLFW_KEY_B);

    private static Dogear dogear;
    private static Button pauseButton;

    private static KeyMapping key(String name, int code) {
        return new KeyMapping("key.dogear." + name, InputConstants.Type.KEYSYM, code, "key.categories.dogear");
    }

    static Dogear dogear() {
        if (dogear == null) dogear = new Dogear(new ForgeHost(), FMLPaths.CONFIGDIR.get().resolve("dogear"));
        return dogear;
    }

    static void init(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> {
            e.register(OPEN);
            e.register(HIDE);
            e.register(MARK);
        });
        modBus.addListener((RegisterGuiOverlaysEvent e) -> e.registerAboveAll("widgets", (gui, graphics, partial, w, h) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.options.hideGui || mc.options.renderDebug || mc.screen instanceof BookScreen) return;
            dogear().renderHud(new ForgeGfx(graphics), w, h);
        }));
        MinecraftForge.EVENT_BUS.addListener(Client::tick);
        MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingIn e) -> dogear().enterWorld(worldFile()));
        MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> dogear().leaveWorld());
        MinecraftForge.EVENT_BUS.addListener(Client::pauseInit);
        MinecraftForge.EVENT_BUS.addListener(Client::pauseRender);
    }

    /** Одиночный мир хранит блокноты в своей папке, серверы — в config по адресу. */
    private static Path worldFile() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getSingleplayerServer() != null) {
            return mc.getSingleplayerServer().getWorldPath(LevelResource.ROOT).resolve("dogear").resolve("notes.json");
        }
        ServerData server = mc.getCurrentServer();
        String id = server == null ? "unknown" : server.ip.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9а-яё._-]", "_");
        return FMLPaths.CONFIGDIR.get().resolve("dogear").resolve("servers").resolve(id + ".json");
    }

    private static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        dogear().tick();
        while (OPEN.consumeClick()) if (mc.screen == null) mc.setScreen(new BookScreen(null));
        while (HIDE.consumeClick()) dogear().widgetsHidden = !dogear().widgetsHidden;
        while (MARK.consumeClick()) {
            if (dogear().markPosition() && mc.player != null) {
                mc.player.displayClientMessage(Component.translatable("dogear.marked"), true);
            }
        }
    }

    private static void pauseInit(ScreenEvent.Init.Post e) {
        if (!(e.getScreen() instanceof PauseScreen pause) || e.getListenersList().size() < 2) return;
        pauseButton = Button.builder(Component.empty(), b -> Minecraft.getInstance().setScreen(new BookScreen(pause)))
                .bounds(pause.width - 28, 8, 20, 20)
                .tooltip(Tooltip.create(Component.literal("Dogear")))
                .build();
        e.addListener(pauseButton);
    }

    private static void pauseRender(ScreenEvent.Render.Post e) {
        if (!(e.getScreen() instanceof PauseScreen) || pauseButton == null || !e.getScreen().children().contains(pauseButton)) return;
        dogear().renderIcon(new ForgeGfx(e.getGuiGraphics()), pauseButton.getX() + 4, pauseButton.getY() + 3);
    }
}
