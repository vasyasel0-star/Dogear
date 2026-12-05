package dogear.core;

import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;

/** Проверки новых функций без игры и без чтения json (работает и с заглушкой Gson). Запуск: LogicTest <папка для картинок> */
public class LogicTest {
    static class G implements Gfx {
        final Graphics2D g; final Deque<AffineTransform> st = new ArrayDeque<>();
        G(Graphics2D g) { this.g = g; g.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 9)); }
        public void fill(int a, int b, int c, int d, int col) { g.setColor(new Color(col, true)); g.fillRect(a, b, c - a, d - b); }
        public void text(String s, int x, int y, int col) { g.setColor(new Color(col, true)); g.drawString(s, x, y + 8); }
        public int width(String s) { return g.getFontMetrics().stringWidth(s); }
        public void push(int x, int y, float s) { st.push(g.getTransform()); g.translate(x, y); g.scale(s, s); }
        public void pop() { g.setTransform(st.pop()); }
    }
    static void ok(boolean b, String what) { if (!b) throw new AssertionError(what); System.out.println("ok " + what); }
    static final java.util.List<String> msgs = new ArrayList<>(), sounds = new ArrayList<>();

    static void type(Dogear d, String s) { for (char c : s.toCharArray()) d.type(c); }

    public static void main(String[] a) throws Exception {
        Host host = new Host() {
            public String tr(String k) { return k; }
            public String position() { return "XYZ 120 64 -380 (overworld)"; }
            public String clipboard() { return "x"; }
            public void clipboard(String s) { }
            public String key(String act) { return act.toUpperCase().substring(0, 1); }
            public void sound(String n, float v) { sounds.add(n); }
            public void message(String t) { msgs.add(t); }
        };
        Path dir = Files.createTempDirectory("dogear");
        Dogear d = new Dogear(host, dir.resolve("cfg"));
        d.enterWorld(dir.resolve("w/notes.json"));
        java.lang.reflect.Field wf = Dogear.class.getDeclaredField("world"); wf.setAccessible(true);
        Shelf world = (Shelf) wf.get(d);

        // быстрая заметка
        ok(d.markPosition(), "mark creates a note");
        d.openQuick();
        ok(d.typing() && d.isQuick(), "quick takes the keyboard");
        type(d, "Купить железо");
        d.key(Key.ENTER, false);
        ok(d.wantsClose(), "Enter closes quick note");
        Note q = null; for (Note n : world.notes) if (n.quick) q = n;
        ok(q != null && q.lines.size() == 1 && q.lines.get(0).text.equals("Купить железо"), "quick note landed in the quick notebook");
        d.openQuick(); type(d, "Второе"); d.key(Key.ENTER, false);
        ok(q.lines.size() == 2 && world.notes.stream().filter(n -> n.quick).count() == 1, "second quick note reuses the notebook");
        d.openQuick(); d.key(Key.ENTER, false);
        ok(q.lines.size() == 2, "empty quick note is ignored");
        d.openQuick(); type(d, "zzz"); d.key(Key.ESCAPE, false);
        ok(d.wantsClose() && q.lines.size() == 2, "Escape cancels quick note");

        // галочка без книжки
        msgs.clear();
        d.checkNext(false);
        ok(msgs.get(0).startsWith("check_none"), "nothing pinned: hint");
        q.pinned = true;
        d.checkNext(false); d.checkNext(false);
        ok(q.lines.get(0).done && q.lines.get(1).done, "check ticks items in order");
        d.checkNext(false);
        ok(msgs.get(msgs.size() - 1).startsWith("check_none"), "all done: hint");
        d.checkNext(true);
        ok(!q.lines.get(1).done && q.lines.get(0).done, "uncheck takes the last tick back");
        d.checkNext(true); d.checkNext(true);
        ok(msgs.get(msgs.size() - 1).startsWith("undo_none"), "uncheck with empty history");

        // поиск
        d.open();
        d.openSearch();
        ok(d.typing(), "search takes the keyboard");
        type(d, "железо");
        d.key(Key.ENTER, false);
        ok(!d.typing(), "Enter opens the hit and leaves search");
        d.openSearch(); type(d, "XYZ"); d.key(Key.DOWN, false); d.key(Key.UP, false); d.key(Key.BACKSPACE, false);
        d.key(Key.ESCAPE, false);
        ok(!d.typing(), "Escape closes search");
        d.openSearch(); type(d, "нет такого"); d.key(Key.ENTER, false);
        ok(d.typing(), "Enter with no hits stays in search");
        d.key(Key.ESCAPE, false);

        // картинки
        int W = 480, H = 270, Z = 3;
        BufferedImage img = new BufferedImage(W * Z, H * Z, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics(); g.scale(Z, Z);
        G gfx = new G(g);
        Runnable draw = () -> { g.setPaint(new GradientPaint(0, 0, new Color(0x6f9fd8), 0, H, new Color(0x3f6b34))); g.fillRect(0, 0, W, H); d.renderScreen(gfx, W, H, 0, 0); };
        Thread.sleep(400);
        draw.run(); ImageIO.write(img, "png", new File(a[0] + "/book_tour.png"));
        d.click(228, 20, 0); d.click(10, 10, 0);
        d.openSearch(); type(d, "XYZ"); draw.run(); ImageIO.write(img, "png", new File(a[0] + "/search.png")); d.key(Key.ESCAPE, false);
        d.click(400, 30, 0); // мимо: не должно падать
        d.openQuick(); type(d, "Пример быстрой заметки"); draw.run(); ImageIO.write(img, "png", new File(a[0] + "/quick.png"));
        d.open();

        // случайные действия, включая все новые режимы
        Random r = new Random(7);
        for (int i = 0; i < 20000; i++) {
            g.setClip(0, 0, 1, 1); d.renderScreen(gfx, W, H, r.nextInt(W), r.nextInt(H));
            int x = r.nextInt(W), y = r.nextInt(H);
            switch (r.nextInt(9)) {
                case 0, 1 -> d.click(x, y, r.nextInt(2));
                case 2 -> d.key(Key.values()[r.nextInt(Key.values().length)], r.nextBoolean());
                case 3 -> d.type((char) ('a' + r.nextInt(26)));
                case 4 -> { d.drag(x, y); if (r.nextBoolean()) d.release(); }
                case 5 -> d.scroll(x, y, r.nextBoolean() ? 1 : -1, r.nextBoolean());
                case 6 -> { if (r.nextInt(4) == 0) d.openSearch(); }
                case 7 -> { if (r.nextInt(6) == 0) { d.openQuick(); } else if (r.nextInt(6) == 0) d.open(); }
                default -> d.checkNext(r.nextBoolean());
            }
            if (i % 3000 == 2999) { d.leaveWorld(); d.enterWorld(dir.resolve("w/notes.json")); d.open(); }
        }
        d.close();
        ok(true, "fuzz 20000 actions");
        ok(sounds.contains("flip") && sounds.contains("open") && sounds.contains("done"), "sounds fire");
    }
}
