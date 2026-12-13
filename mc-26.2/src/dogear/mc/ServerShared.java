package dogear.mc;

import dogear.core.Shared;
import dogear.core.SharedStore;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Серверная сторона общих заметок (вызывать в главном потоке сервера).
 * Транспорт (Fabric/Forge) регистрирует приёмник и передаёт сюда отправителя и функцию отправки.
 * Хранилище: <мир>/dogear/shared/ - группы и очередь личных копий после удаления.
 */
public final class ServerShared {
    private ServerShared() { }

    public interface Sender {
        void send(ServerPlayer player, String json);
    }

    private static SharedStore store;
    private static Path storeDir;

    private static synchronized SharedStore storeFor(ServerPlayer player) {
        Path dir = serverOf(player).getWorldPath(LevelResource.ROOT).resolve("dogear").resolve("shared");
        if (store == null || !dir.equals(storeDir)) {
            store = new SharedStore(dir);
            storeDir = dir;
        }
        return store;
    }

    /** Игрок вошёл: отдать отложенные личные копии и все его группы свежим снимком. */
    public static void onJoin(ServerPlayer player, Sender send) {
        SharedStore st = storeFor(player);
        String uuid = player.getUUID().toString();
        st.touchName(uuid, player.getGameProfile().name());
        sendPending(player, send, st, uuid);
        sendGroups(player, send, st, uuid);
    }

    public static void handle(ServerPlayer sender, String json, Sender send) {
        Shared.Msg m = Shared.decode(json);
        if (m == null || m.type == null) return;
        SharedStore st = storeFor(sender);
        String uuid = sender.getUUID().toString();
        String name = sender.getGameProfile().name();
        if ("hello".equals(m.type)) {
            onJoin(sender, send);
        } else if ("share".equals(m.type)) {
            share(sender, send, st, uuid, name, m.name);
        } else if ("push".equals(m.type)) {
            if (m.json == null || m.json.length() > Shared.MAX_PAYLOAD) {
                send.send(sender, Shared.info("too_big", null));
                return;
            }
            Shared.Rec updated = st.applyPush(m.group, uuid, name, m.json);
            if (updated == null) {
                send.send(sender, Shared.info("invalid", null));
                return;
            }
            Shared.Msg out = new Shared.Msg();
            out.type = "update";
            out.rec = updated;
            String wire = Shared.encode(out);
            for (String member : updated.members) {
                if (member.equals(uuid)) continue;
                ServerPlayer other = online(sender, member);
                if (other != null) send.send(other, wire);
            }
        } else if ("remove".equals(m.type)) {
            remove(sender, send, st, uuid, name, m);
        } else if ("ack".equals(m.type)) {
            st.ackDetached(m.id);
        }
    }

    private static void share(ServerPlayer sender, Sender send, SharedStore st, String uuid, String name, String targetName) {
        String wanted = Shared.validName(targetName);
        if (wanted == null) {
            send.send(sender, Shared.info("bad_name", null));
            return;
        }
        if (wanted.equalsIgnoreCase(name)) {
            send.send(sender, Shared.info("self", null));
            return;
        }
        ServerPlayer target = onlineByName(sender, wanted);
        if (target == null) {
            send.send(sender, Shared.info("no_player", wanted));
            return;
        }
        String targetUuid = target.getUUID().toString();
        String targetActual = target.getGameProfile().name();
        if (st.get(Shared.pairId(uuid, targetUuid)) != null) {
            send.send(sender, Shared.info("already", targetActual));
            return;
        }
        Shared.Invite inv = st.addInvite(uuid, name, targetUuid, targetActual);
        if (inv == null) {
            send.send(sender, Shared.info("invite_pending", targetActual));
            return;
        }
        chat(target, "[Dogear] Игрок " + name + " хочет добавить вас в общий блокнот. Принять: /dogear yes, отклонить: /dogear no (заявка действует 5 минут)");
    }

    /** Ответ игрока на заявку командой /dogear yes|no (команду регистрирует загрузчик). */
    public static void answerInvite(ServerPlayer player, boolean accept, Sender send) {
        SharedStore st = storeFor(player);
        String uuid = player.getUUID().toString();
        String name = player.getGameProfile().name();
        Shared.Invite inv = st.inviteFor(uuid);
        if (inv == null) {
            chat(player, "[Dogear] Нет активных приглашений в общий блокнот.");
            return;
        }
        st.removeInvite(inv.id);
        ServerPlayer inviter = online(player, inv.fromUuid);
        if (!accept) {
            chat(player, "[Dogear] Приглашение от игрока " + inv.fromName + " отклонено.");
            if (inviter != null) send.send(inviter, Shared.info("invite_declined", name));
            return;
        }
        Shared.Rec rec = st.findOrCreatePair(inv.fromUuid, inv.fromName, uuid, name);
        if (rec == null) {
            chat(player, "[Dogear] Слишком много общих групп.");
            if (inviter != null) send.send(inviter, Shared.info("too_many", null));
            return;
        }
        chat(player, "[Dogear] Общая группа с игроком " + inv.fromName + " создана. Откройте блокнот: вкладка «С сервера».");
        sendGroups(player, send, st, uuid);
        if (inviter != null) {
            sendGroups(inviter, send, st, inv.fromUuid);
            send.send(inviter, Shared.info("invite_accepted", name));
        }
    }

    private static void chat(ServerPlayer player, String text) {
        player.sendSystemMessage(Component.literal(text));
    }

    private static void remove(ServerPlayer sender, Sender send, SharedStore st, String uuid, String name, Shared.Msg m) {
        Shared.Rec rec = st.get(m.group);
        if (rec == null) {
            send.send(sender, Shared.info("not_member", null));
            return;
        }
        boolean self = m.name == null || m.name.trim().isEmpty() || m.name.trim().equalsIgnoreCase(name);
        String targetUuid = self ? uuid : st.uuidByName(m.group, m.name.trim());
        if (targetUuid == null) {
            send.send(sender, Shared.info("no_member", m.name));
            return;
        }
        String targetName = null;
        for (int i = 0; i < rec.members.size() && i < rec.names.size(); i++) {
            if (targetUuid.equals(rec.members.get(i))) targetName = rec.names.get(i);
        }
        SharedStore.Removal rem = st.remove(m.group, uuid, name, targetUuid);
        if (!rem.ok) {
            send.send(sender, Shared.info("not_member", null));
            return;
        }
        // личные копии - свежее содержимое на момент удаления; доставка удалённому и оставшемуся одному
        for (Shared.Detached d : rem.detached) {
            ServerPlayer recipient = online(sender, d.uuid);
            if (recipient != null) {
                Shared.Msg out = new Shared.Msg();
                out.type = "detached";
                java.util.List<Shared.Detached> one = new java.util.ArrayList<>();
                one.add(d);
                out.detached = one;
                send.send(recipient, Shared.encode(out));
            }
        }
        // оставшиеся участники (если группа жива) получают свежий снимок и новый состав
        if (rem.remaining != null) {
            Shared.Msg out = new Shared.Msg();
            out.type = "update";
            out.rec = rem.remaining;
            String wire = Shared.encode(out);
            for (String member : rem.remaining.members) {
                ServerPlayer other = online(sender, member);
                if (other != null) send.send(other, wire);
            }
        }
        send.send(sender, Shared.info(self ? "left" : "removed", self ? null : targetName));
    }

    private static void sendPending(ServerPlayer player, Sender send, SharedStore st, String uuid) {
        List<Shared.Detached> pending = st.pendingOf(uuid);
        if (pending.isEmpty()) return;
        Shared.Msg out = new Shared.Msg();
        out.type = "detached";
        out.detached = pending;
        // записи удалятся после ack клиента, поэтому повторная отправка при входе безопасна
        send.send(player, Shared.encode(out));
    }

    private static void sendGroups(ServerPlayer player, Sender send, SharedStore st, String uuid) {
        Shared.Msg out = new Shared.Msg();
        out.type = "groups";
        out.groups = st.groupsOf(uuid);
        send.send(player, Shared.encode(out));
    }

    private static net.minecraft.server.MinecraftServer serverOf(ServerPlayer p) {
        return ((net.minecraft.server.level.ServerLevel) p.level()).getServer();
    }

    private static ServerPlayer online(ServerPlayer from, String uuid) {
        try {
            return serverOf(from).getPlayerList().getPlayer(UUID.fromString(uuid));
        } catch (Exception e) {
            return null;
        }
    }

    private static ServerPlayer onlineByName(ServerPlayer from, String name) {
        for (ServerPlayer p : serverOf(from).getPlayerList().getPlayers()) {
            if (p.getGameProfile().name().equalsIgnoreCase(name)) return p;
        }
        return null;
    }
}
