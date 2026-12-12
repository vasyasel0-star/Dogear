package dogear.mc;

import net.minecraft.resources.ResourceLocation;

/** Канал общих заметок. Полезная нагрузка - UTF-8 строка с json (dogear.core.Shared). */
public final class Net {
    private Net() { }

    public static final ResourceLocation CHANNEL = ResourceLocation.fromNamespaceAndPath("dogear", "shared");
}
