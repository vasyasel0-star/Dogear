package dogear.mc;

import net.minecraft.network.FriendlyByteBuf;

/** Пакет канала общих заметок: одна UTF-8 строка с json. */
public final class SharedPacket {
    public final String data;

    public SharedPacket(String data) { this.data = data; }

    public static void encode(SharedPacket p, FriendlyByteBuf buf) { buf.writeUtf8(p.data, 32767); }

    public static SharedPacket decode(FriendlyByteBuf buf) { return new SharedPacket(buf.readUtf8(32767)); }
}
