package dogear.mc;

import dogear.core.Host;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;

final class McHost implements Host {
    @Override public String tr(String key) { return I18n.get("dogear." + key); }

    @Override public String position() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return null;
        BlockPos p = mc.player.blockPosition();
        return "XYZ " + p.getX() + " " + p.getY() + " " + p.getZ() + " (" + mc.level.dimension().location().getPath() + ")";
    }

    @Override public String key(String action) {
        net.minecraft.client.KeyMapping k = switch (action) {
            case "open" -> Common.OPEN;
            case "hide" -> Common.HIDE;
            case "mark" -> Common.MARK;
            case "quick" -> Common.QUICK;
            default -> Common.CHECK;
        };
        return k.getTranslatedKeyMessage().getString();
    }

    @Override public void sound(String name, float volume) {
        SoundEvent e;
        float pitch = 1f;
        switch (name) {
            case "flip" -> e = SoundEvents.BOOK_PAGE_TURN;
            case "open" -> e = SoundEvents.BOOK_PUT;
            case "done" -> { e = SoundEvents.EXPERIENCE_ORB_PICKUP; pitch = 1.6f; volume *= 0.5f; }
            default -> { e = SoundEvents.WOODEN_BUTTON_CLICK_ON; pitch = 1.5f; }
        }
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(e, pitch, volume));
    }

    @Override public void message(String text) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.displayClientMessage(Component.literal(text), true);
    }

    @Override public String clipboard() { return Minecraft.getInstance().keyboardHandler.getClipboard(); }
    @Override public void clipboard(String s) { Minecraft.getInstance().keyboardHandler.setClipboard(s); }
}
