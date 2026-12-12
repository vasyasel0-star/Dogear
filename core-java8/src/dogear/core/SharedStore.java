package dogear.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Серверное хранилище общих групп: файл групп и очередь личных копий после удаления.
 * Один экземпляр на папку мира сервера. Все методы синхронизированы, файлы пишутся атомарно.
 */
public class SharedStore {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static class Index { List<Shared.Rec> groups = new ArrayList<>(); }
    private static class Pending { List<Shared.Detached> items = new ArrayList<>(); }
    private static class Invites { List<Shared.Invite> items = new ArrayList<>(); }

    public static final long INVITE_TTL = 5 * 60 * 1000L;

    /** Результат удаления участника: кому положены личные копии и что осталось у остальных. */
    public static class Removal {
        public boolean ok;
        public Shared.Rec remaining;
        public final List<Shared.Detached> detached = new ArrayList<>();
    }

    private final Path indexFile;
    private final Path pendingFile;
    private final Path invitesFile;
    private Index index = new Index();
    private Pending pending = new Pending();
    private Invites invites = new Invites();

    public SharedStore(Path dir) {
        indexFile = dir.resolve("groups.json");
        pendingFile = dir.resolve("detached.json");
        invitesFile = dir.resolve("invites.json");
        index = load(indexFile, Index.class);
        if (index == null) index = new Index();
        pending = load(pendingFile, Pending.class);
        if (pending == null) pending = new Pending();
        invites = load(invitesFile, Invites.class);
        if (invites == null) invites = new Invites();
        if (index.groups == null) index.groups = new ArrayList<>();
        if (pending.items == null) pending.items = new ArrayList<>();
        if (invites.items == null) invites.items = new ArrayList<>();
        invites.items.removeIf(i -> i == null || i.id == null || i.toUuid == null || i.expires <= System.currentTimeMillis());
        for (Shared.Rec r : index.groups) {
            if (r == null) continue;
            if (r.members == null) r.members = new ArrayList<>();
            if (r.names == null) r.names = new ArrayList<>();
            if (r.notes == null) r.notes = new ArrayList<>();
            for (Note n : r.notes) if (n != null) n.fix();
            r.notes.removeIf(n -> n == null);
        }
        index.groups.removeIf(r -> r == null || r.id == null || r.members.isEmpty());
        pending.items.removeIf(d -> d == null || d.id == null || d.uuid == null);
    }

    private static <T> T load(Path file, Class<T> cls) {
        if (!Files.exists(file)) return null;
        try {
            return GSON.fromJson(new String(Files.readAllBytes(file), StandardCharsets.UTF_8), cls);
        } catch (Exception e) {
            try {
                Files.move(file, file.resolveSibling(file.getFileName() + ".broken-" + System.currentTimeMillis()));
            } catch (IOException ignored) { }
            System.err.println("[Dogear] cannot read " + file + ": " + e);
            return null;
        }
    }

    private void save(Path file, Object data) {
        try {
            if (file.getParent() != null) Files.createDirectories(file.getParent());
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.write(tmp, GSON.toJson(data).getBytes(StandardCharsets.UTF_8));
            if (Files.exists(file)) {
                Files.copy(file, file.resolveSibling(file.getFileName() + ".bak"), StandardCopyOption.REPLACE_EXISTING);
            }
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            System.err.println("[Dogear] cannot save " + file + ": " + e);
        }
    }

    private Shared.Rec find(String id) {
        for (Shared.Rec r : index.groups) if (id.equals(r.id)) return r;
        return null;
    }

    private static int memberIndex(Shared.Rec r, String uuid) {
        for (int i = 0; i < r.members.size(); i++) if (uuid.equals(r.members.get(i))) return i;
        return -1;
    }

    /** Обновить ник участника при входе (игрок мог сменить имя). */
    public synchronized void touchName(String uuid, String name) {
        boolean changed = false;
        for (Shared.Rec r : index.groups) {
            int i = memberIndex(r, uuid);
            if (i >= 0 && i < r.names.size() && !name.equals(r.names.get(i))) { r.names.set(i, name); changed = true; }
        }
        if (changed) save(indexFile, index);
    }

    public synchronized List<Shared.Rec> groupsOf(String uuid) {
        List<Shared.Rec> out = new ArrayList<>();
        for (Shared.Rec r : index.groups) if (memberIndex(r, uuid) >= 0) out.add(Shared.copyRec(r));
        return out;
    }

    public synchronized Shared.Rec get(String id) {
        Shared.Rec r = id == null ? null : find(id);
        return Shared.copyRec(r);
    }

    /** Найти или создать пару. null - у кого-то из двоих уже Shared.MAX_GROUPS групп. */
    public synchronized Shared.Rec findOrCreatePair(String uuidA, String nameA, String uuidB, String nameB) {
        String id = Shared.pairId(uuidA, uuidB);
        Shared.Rec r = find(id);
        if (r != null) {
            touchName(uuidA, nameA);
            touchName(uuidB, nameB);
            return Shared.copyRec(find(id));
        }
        if (groupsOf(uuidA).size() >= Shared.MAX_GROUPS || groupsOf(uuidB).size() >= Shared.MAX_GROUPS) return null;
        r = new Shared.Rec();
        r.id = id;
        r.members.add(uuidA);
        r.names.add(nameA);
        r.members.add(uuidB);
        r.names.add(nameB);
        r.rev = 0;
        index.groups.add(r);
        save(indexFile, index);
        return Shared.copyRec(r);
    }

    /** Принять снимок от участника. null - не участник или снимок не прошёл проверку. */
    public synchronized Shared.Rec applyPush(String id, String uuid, String notesJson) {
        return applyPush(id, uuid, null, notesJson);
    }

    public synchronized Shared.Rec applyPush(String id, String uuid, String senderName, String notesJson) {
        if (id == null || notesJson == null || notesJson.length() > Shared.MAX_PAYLOAD) return null;
        Shared.Rec r = find(id);
        int senderIdx = r == null ? -1 : memberIndex(r, uuid);
        if (r == null || senderIdx < 0) return null;
        String senderCanon = senderIdx < r.names.size() ? r.names.get(senderIdx) : senderName;
        List<Note> notes = Shared.parseNotes(notesJson);
        if (notes.size() > Shared.MAX_NOTES) return null;
        for (Note n : notes) {
            if (n.lines.size() > Shared.MAX_LINES) return null;
            if (n.title == null) n.title = "";
            if (n.title.length() > 200) return null;
            boolean anyText = !n.title.trim().isEmpty();
            for (Line l : n.lines) {
                if (l.text != null && l.text.length() > 500) return null;
                if (l.text != null && !l.text.trim().isEmpty()) anyText = true;
            }
            for (Line l : n.lines) {
                if (l.text == null || l.text.trim().isEmpty()) l.author = null;
                else {
                    String canon = memberName(r, l.author);
                    l.author = canon != null ? canon : senderCanon;
                }
            }
            String creatorCanon = memberName(r, n.creator);
            n.creator = !anyText ? null : creatorCanon != null ? creatorCanon : senderCanon;
            n.group = id;
            n.peer = null;
            n.auto = false;
            n.fix();
        }
        r.notes = notes;
        r.rev++;
        save(indexFile, index);
        return Shared.copyRec(r);
    }

    private static String memberName(Shared.Rec r, String name) {
        if (name == null) return null;
        for (int i = 0; i < r.names.size() && i < r.members.size(); i++) {
            if (name.equalsIgnoreCase(r.names.get(i))) return r.names.get(i);
        }
        return null;
    }

    /**
     * Удалить участника (targetUuid; актор тоже может удалить себя). Свежий серверный снимок
     * уходит удалённому личной копией в очередь detached. Если осталось >= 2 участников -
     * группа живёт дальше с этим же снимком; если остался один - группа растворяется,
     * и оставшийся тоже получает личную копию свежего снимка.
     */
    public synchronized Removal remove(String id, String actorUuid, String actorName, String targetUuid) {
        Removal out = new Removal();
        if (id == null) return out;
        Shared.Rec r = find(id);
        if (r == null || memberIndex(r, actorUuid) < 0) return out;
        int ti = memberIndex(r, targetUuid);
        if (ti < 0) return out;

        List<Note> fresh = Shared.deepCopy(r.notes);
        for (Note n : fresh) { n.group = null; n.peer = null; }

        Shared.Detached gone = new Shared.Detached();
        gone.id = id + "@" + r.rev + "@" + targetUuid;
        gone.uuid = targetUuid;
        gone.group = id;
        gone.by = actorName;
        gone.rev = r.rev;
        gone.notes = Shared.deepCopy(fresh);
        pending.items.add(gone);
        out.detached.add(copyDetached(gone));

        r.members.remove(ti);
        if (ti < r.names.size()) r.names.remove(ti);

        if (r.members.size() >= 2) {
            r.rev++;
            save(indexFile, index);
            out.remaining = Shared.copyRec(r);
        } else {
            if (r.members.size() == 1) {
                Shared.Detached left = new Shared.Detached();
                left.id = id + "@" + gone.rev + "@" + r.members.get(0);
                left.uuid = r.members.get(0);
                left.group = id;
                left.by = actorName;
                left.rev = gone.rev;
                left.notes = Shared.deepCopy(fresh);
                pending.items.add(left);
                out.detached.add(copyDetached(left));
            }
            index.groups.remove(r);
            save(indexFile, index);
        }
        save(pendingFile, pending);
        out.ok = true;
        return out;
    }

    public synchronized List<Shared.Detached> pendingOf(String uuid) {
        List<Shared.Detached> out = new ArrayList<>();
        for (Shared.Detached d : pending.items) if (uuid.equals(d.uuid)) out.add(copyDetached(d));
        return out;
    }

    public synchronized void ackDetached(String detachedId) {
        if (detachedId == null) return;
        boolean changed = false;
        for (Iterator<Shared.Detached> it = pending.items.iterator(); it.hasNext();) {
            if (detachedId.equals(it.next().id)) { it.remove(); changed = true; }
        }
        if (changed) save(pendingFile, pending);
    }

    /** Индекс участника по нику внутри группы (для remove по имени из UI), -1 если нет. */
    public synchronized String uuidByName(String id, String name) {
        Shared.Rec r = id == null ? null : find(id);
        if (r == null || name == null) return null;
        for (int i = 0; i < r.names.size() && i < r.members.size(); i++) {
            if (name.equalsIgnoreCase(r.names.get(i))) return r.members.get(i);
        }
        return null;
    }

    /** Создать заявку (одна активная на получателя). null - заявка этому игроку уже висит. */
    public synchronized Shared.Invite addInvite(String fromUuid, String fromName, String toUuid, String toName) {
        purgeInvites();
        for (Shared.Invite i : invites.items) if (toUuid.equals(i.toUuid)) return null;
        Shared.Invite inv = new Shared.Invite();
        inv.id = fromUuid + "->" + toUuid + "@" + System.currentTimeMillis();
        inv.fromUuid = fromUuid;
        inv.fromName = fromName;
        inv.toUuid = toUuid;
        inv.toName = toName;
        inv.expires = System.currentTimeMillis() + INVITE_TTL;
        invites.items.add(inv);
        save(invitesFile, invites);
        return inv;
    }

    public synchronized Shared.Invite inviteFor(String toUuid) {
        purgeInvites();
        Shared.Invite last = null;
        for (Shared.Invite i : invites.items) if (toUuid.equals(i.toUuid)) last = i;
        return last;
    }

    public synchronized void removeInvite(String inviteId) {
        if (inviteId == null) return;
        boolean changed = invites.items.removeIf(i -> inviteId.equals(i.id));
        if (changed) save(invitesFile, invites);
    }

    private void purgeInvites() {
        boolean changed = invites.items.removeIf(i -> i.expires <= System.currentTimeMillis());
        if (changed) save(invitesFile, invites);
    }

    private static Shared.Detached copyDetached(Shared.Detached d) {
        Shared.Detached c = new Shared.Detached();
        c.id = d.id;
        c.uuid = d.uuid;
        c.group = d.group;
        c.by = d.by;
        c.rev = d.rev;
        c.notes = Shared.deepCopy(d.notes);
        return c;
    }
}
