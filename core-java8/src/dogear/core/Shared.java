package dogear.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

/** Протокол общих заметок: сообщения канала и общий снимок блокнотов группы. Только чистый Java/Gson. */
public final class Shared {
    private Shared() { }

    public static final int MAX_PAYLOAD = 30000;
    public static final int MAX_GROUPS = 10;
    public static final int MAX_NOTES = 100;
    public static final int MAX_LINES = 1000;

    private static final Gson GSON = new GsonBuilder().create();
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]{3,16}");

    /** Одно сообщение канала. type: hello/share/push/remove/ack - клиент->сервер, groups/update/detached/info - сервер->клиент. */
    public static class Msg {
        public String type;
        public String group;
        public String name;
        public String code;
        public String id;
        public int rev;
        public String json;
        public List<Rec> groups;
        public Rec rec;
        public List<Detached> detached;
    }

    /** Группа на сервере и её снимок у клиента: участники по UUID и их последние ники. */
    public static class Rec {
        public String id;
        public List<String> members = new ArrayList<>();
        public List<String> names = new ArrayList<>();
        public int rev;
        public List<Note> notes = new ArrayList<>();
    }

    /** Личная копия после удаления из группы: остаётся на сервере до подтверждения (ack) получателя. */
    public static class Detached {
        public String id;
        public String uuid;
        public String group;
        public String by;
        public int rev;
        public List<Note> notes = new ArrayList<>();
    }

    /** Заявка на общий блокнот: группа создаётся только после принятия (answerInvite на сервере). */
    public static class Invite {
        public String id;
        public String fromUuid;
        public String fromName;
        public String toUuid;
        public String toName;
        public long expires;
    }

    private static class Snap { List<Note> notes = new ArrayList<>(); }

    public static String encode(Msg m) { return GSON.toJson(m); }

    public static Msg decode(String s) {
        if (s == null) return null;
        try { return GSON.fromJson(s, Msg.class); } catch (Exception e) { return null; }
    }

    public static String msg(String type) {
        Msg m = new Msg();
        m.type = type;
        return encode(m);
    }

    public static String info(String code, String name) {
        Msg m = new Msg();
        m.type = "info";
        m.code = code;
        m.name = name;
        return encode(m);
    }

    /** Снимок блокнотов как json: {"notes":[...]} - тот же вид, что и у Shelf. */
    public static String toNotesJson(List<Note> notes) {
        Snap s = new Snap();
        if (notes != null) s.notes = notes;
        return GSON.toJson(s);
    }

    public static List<Note> parseNotes(String json) {
        List<Note> out = new ArrayList<>();
        if (json == null) return out;
        try {
            Snap s = GSON.fromJson(json, Snap.class);
            if (s != null && s.notes != null) {
                for (Note n : s.notes) if (n != null) { n.fix(); out.add(n); }
            }
        } catch (Exception e) {
            return new ArrayList<>();
        }
        return out;
    }

    public static List<Note> deepCopy(List<Note> notes) {
        if (notes == null || notes.isEmpty()) return new ArrayList<>();
        return parseNotes(toNotesJson(notes));
    }

    public static Rec copyRec(Rec r) {
        if (r == null) return null;
        Rec c = new Rec();
        c.id = r.id;
        c.members = r.members == null ? new ArrayList<String>() : new ArrayList<>(r.members);
        c.names = r.names == null ? new ArrayList<String>() : new ArrayList<>(r.names);
        c.rev = r.rev;
        c.notes = deepCopy(r.notes);
        return c;
    }

    /** Id пары по двум UUID: сортировка строк, порядок не важен. */
    public static String pairId(String a, String b) {
        return a.compareTo(b) <= 0 ? a + "_" + b : b + "_" + a;
    }

    /** Ник игрока Minecraft или null, если строка не похожа на ник. */
    public static String validName(String s) {
        if (s == null) return null;
        String t = s.trim();
        return NAME.matcher(t).matches() ? t : null;
    }

    public static List<Note> one(Note n) {
        List<Note> l = new ArrayList<>();
        if (n != null) l.add(n);
        return Collections.unmodifiableList(l);
    }
}
