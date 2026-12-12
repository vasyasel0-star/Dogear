package dogear.mc;

import net.minecraft.util.ResourceLocation;

/** Канал общих заметок. Полезная нагрузка - UTF-8 строка с json (dogear.core.Shared). */
public final class Net {
    private Net() { }

    public static final ResourceLocation CHANNEL = new ResourceLocation("dogear", "shared");
}
