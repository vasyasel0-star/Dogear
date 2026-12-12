package dogear.mc;

import net.minecraft.network.PacketBuffer;

/** Пакет канала общих заметок: одна UTF-8 строка с json. */
public final class SharedPacket {
    public final String data;

    public SharedPacket(String data) { this.data = data; }

    public static void encode(SharedPacket p, PacketBuffer buf) { buf.writeUtf(p.data); }

    public static SharedPacket decode(PacketBuffer buf) { return new SharedPacket(buf.readUtf()); }
}
