package dogear.mc;

import dogear.core.Host;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.client.resources.language.I18n;
import java.util.Locale;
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

    private static Item item(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl == null || !BuiltInRegistries.ITEM.containsKey(rl)) return null;
        Item it = BuiltInRegistries.ITEM.get(rl);
        return it == Items.AIR ? null : it;
    }

    @Override public int count(String itemId) {
        Minecraft mc = Minecraft.getInstance();
        Item it = item(itemId);
        if (mc.player == null || it == null) return -1;
        Inventory inv = mc.player.getInventory();
        int n = 0;
        for (ItemStack s : inv.items) if (s.is(it)) n += s.getCount();
        for (ItemStack s : inv.offhand) if (s.is(it)) n += s.getCount();
        return n;
    }

    @Override public String itemName(String itemId) {
        Item it = item(itemId);
        return it == null ? null : new ItemStack(it).getHoverName().getString();
    }

    @Override public String heldItem() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.getMainHandItem().isEmpty()) return null;
        return BuiltInRegistries.ITEM.getKey(mc.player.getMainHandItem().getItem()).toString();
    }

    @Override public String resolveItem(String text) {
        String id = text.toLowerCase(Locale.ROOT);
        if (!id.contains(":")) id = "minecraft:" + id;
        return item(id) == null ? null : id;
    }

    @Override public void message(String text) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.displayClientMessage(Component.literal(text), true);
    }

    @Override public String clipboard() { return Minecraft.getInstance().keyboardHandler.getClipboard(); }
    @Override public void clipboard(String s) { Minecraft.getInstance().keyboardHandler.setClipboard(s); }
}
