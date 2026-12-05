package dogear.core;

import java.util.ArrayList;
import java.util.List;

/** Кликабельные области и общие куски отрисовки. Области пересобираются каждый кадр. */
class Ui {
    interface Click { void run(int mx, int my, int button); }

    private static class Area {
        final int x1, y1, x2, y2; final Click click; final String hint;
        Area(int x1, int y1, int x2, int y2, String hint, Click c) {
            this.x1 = x1; this.y1 = y1; this.x2 = x2; this.y2 = y2; this.hint = hint; this.click = c;
        }
        boolean has(double x, double y) { return x >= x1 && x < x2 && y >= y1 && y < y2; }
    }

    private final List<Area> areas = new ArrayList<>();
    int mx, my;

    void clear() { areas.clear(); }

    void area(int x, int y, int w, int h, String hint, Click c) { areas.add(new Area(x, y, x + w, y + h, hint, c)); }

    boolean click(int x, int y, int button) {
        for (int i = areas.size() - 1; i >= 0; i--) {
            Area a = areas.get(i);
            if (a.has(x, y)) { a.click.run(x, y, button); return true; }
        }
        return false;
    }

    String hint() {
        for (int i = areas.size() - 1; i >= 0; i--) {
            if (areas.get(i).has(mx, my)) return areas.get(i).hint;
        }
        return null;
    }

    static String fit(Gfx g, String s, int max) {
        if (g.width(s) <= max) return s;
        int n = s.length();
        while (n > 0 && g.width(s.substring(0, n) + "..") > max) n--;
        return s.substring(0, n) + "..";
    }

    /** Перенос по словам. Возвращает начала строк, чтобы правильно ставить курсор. */
    static List<int[]> wrap(Gfx g, String s, int max) {
        List<int[]> out = new ArrayList<>();
        int start = 0;
        while (true) {
            int end = start;
            while (end < s.length() && g.width(s.substring(start, end + 1)) <= max) end++;
            if (end >= s.length()) { out.add(new int[]{start, s.length()}); return out; }
            if (end == start) end++;
            int space = s.lastIndexOf(' ', end - 1);
            if (space > start) end = space + 1;
            out.add(new int[]{start, end});
            start = end;
            if (start >= s.length()) return out;
        }
    }

    static void check(Gfx g, int x, int y, boolean done) {
        g.fill(x, y, x + 8, y + 8, Theme.INK);
        g.fill(x + 1, y + 1, x + 7, y + 7, Theme.PAPER);
        if (done) g.fill(x + 2, y + 2, x + 6, y + 6, Theme.PRIORITY[1]);
    }

    /** Значок блокнота с загнутым уголком (для кнопки в меню паузы). */
    static void icon(Gfx g, int x, int y) {
        g.fill(x, y, x + 12, y + 14, Theme.COVER);
        g.fill(x + 2, y + 1, x + 11, y + 13, Theme.PAPER);
        g.fill(x + 8, y + 1, x + 11, y + 4, Theme.TABS[0]);
        for (int i = 0; i < 3; i++) g.fill(x + 4, y + 5 + i * 3, x + 9, y + 6 + i * 3, Theme.FADED);
    }
}
