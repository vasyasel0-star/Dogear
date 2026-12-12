package dogear.mc;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Пакет канала общих заметок для CustomPacketPayload-систем (1.21.1): одна UTF-8 строка с json. */
public final class SharedPayload implements CustomPacketPayload {
    public final String data;

    public static final Type<SharedPayload> TYPE = new Type<>(Net.CHANNEL);
    public static final StreamCodec<RegistryFriendlyByteBuf, SharedPayload> CODEC = StreamCodec.of(
            (buf, p) -> buf.writeUtf(p.data, 32767),
            buf -> new SharedPayload(buf.readUtf(32767)));

    public SharedPayload(String data) { this.data = data; }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
