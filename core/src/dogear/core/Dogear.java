package dogear.core;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Вся логика мода: окно книжки, виджеты, ввод. Ничего не знает о Minecraft. */
public class Dogear {
    private static final int ROW = 11;

    private final Host host;
    private final Shelf global;
    private Shelf world;
    private boolean globalTab;
    private Note selected;
    private final Ui ui = new Ui();

    private final Window win;
    public boolean widgetsHidden;

    // редактирование: строка, заголовок (editLine == null) или ничего (editing == false)
    private boolean editing;
    private Line editLine;
    private Note editNote;
    private int cursor;

    private int scroll, listScroll, maxScroll, maxListScroll;
    private boolean followCursor;
    private final List<int[]> widgetBoxes = new ArrayList<>();
    private final List<Note> widgetNotes = new ArrayList<>();
    private final java.util.Map<Note, Integer> widgetScroll = new java.util.IdentityHashMap<>();

    private Note drag;          // null при dragMode != 0 означает окно книжки
    private int dragMode, grabX, grabY;

    private Note trashNote;  private Shelf trashShelf;
    private Line trashLine;  private Note trashLineOwner;  private int trashIndex;

    private long openedAt, lastChange;
    private int screenW = 427, screenH = 240;
    private boolean closeRequested;

    public Dogear(Host host, Path configDir) {
        this.host = host;
        this.global = new Shelf(configDir.resolve("global.json"));
        this.win = Window.load(configDir.resolve("book.json"));
    }

    // ---------- мир ----------

    public void enterWorld(Path file) {
        leaveWorld();
        world = new Shelf(file);
        globalTab = false;
        selected = null;
    }

    public void leaveWorld() {
        save();
        world = null;
        menu = null;
        stopEdit();
        selected = null;
        trashNote = null;
        trashLine = null;
        drag = null;
        dragMode = 0;
        widgetScroll.clear();
    }

    private Shelf shelf() { return globalTab || world == null ? global : world; }

    private List<Shelf> shelves() {
        List<Shelf> s = new ArrayList<>();
        s.add(global);
        if (world != null) s.add(world);
        return s;
    }

    private Shelf owner(Note n) { return world != null && world.notes.contains(n) ? world : global; }

    private void changed(Note n) {
        owner(n).touch();
        lastChange = System.currentTimeMillis();
    }

    public void save() {
        global.save();
        if (world != null) world.save();
        win.save();
    }

    /** Вызывать каждый тик: автосохранение через секунду после последней правки. */
    public void tick() {
        if (lastChange != 0 && System.currentTimeMillis() - lastChange > 1000) {
            lastChange = 0;
            save();
        }
    }

    // ---------- действия ----------

    public void open() {
        openedAt = System.currentTimeMillis();
        closeRequested = false;
    }

    public void close() {
        menu = null;
        stopEdit();
        drag = null;
        dragMode = 0;
        save();
    }

    public boolean wantsClose() { return closeRequested; }

    public boolean typing() { return editing; }

    private Note newNote() {
        Note n = new Note();
        Shelf s = shelf();
        n.title = host.tr("new_note") + " " + (s.notes.size() + 1);
        n.color = s.notes.size() % Theme.TABS.length;
        n.lines.add(new Line());
        s.notes.add(n);
        select(n);
        edit(n, n.lines.get(0), 0);
        changed(n);
        return n;
    }

    private void select(Note n) {
        stopEdit();
        selected = n;
        scroll = 0;
    }

    private void edit(Note n, Line l, int at) {
        editing = true;
        editNote = n;
        editLine = l;
        cursor = Math.max(0, Math.min(at, value().length()));
        followCursor = true;
    }

    private void stopEdit() {
        editing = false;
        editNote = null;
        editLine = null;
    }

    private String value() { return editLine != null ? editLine.text : editNote.title; }

    private void value(String s) {
        if (editLine != null) editLine.text = s; else editNote.title = s;
        changed(editNote);
    }

    private void addLine(Note n, int index, String text, int indent) {
        Line l = new Line(text);
        l.indent = indent;
        n.lines.add(index, l);
        changed(n);
        edit(n, l, text.length());
    }

    private void removeLine(Note n, Line l) {
        int i = n.lines.indexOf(l);
        if (i < 0) return;
        if (!l.text.isEmpty()) {
            trashLine = l; trashLineOwner = n; trashIndex = i; trashNote = null;
        }
        n.lines.remove(i);
        if (editLine == l) stopEdit();
        changed(n);
    }

    private void removeNote(Note n) {
        Shelf s = owner(n);
        trashNote = n; trashShelf = s; trashLine = null;
        changed(n);
        s.notes.remove(n);
        if (selected == n) select(null);
    }

    private void undo() {
        if (trashNote != null) {
            trashShelf.notes.add(trashNote);
            globalTab = trashShelf == global;
            select(trashNote);
            changed(trashNote);
        } else if (trashLine != null) {
            trashLineOwner.lines.add(Math.min(trashIndex, trashLineOwner.lines.size()), trashLine);
            changed(trashLineOwner);
        }
        trashNote = null;
        trashLine = null;
    }

    /** Клавиша «записать координаты»: в выбранный блокнот или в новый. */
    public boolean markPosition() {
        String p = host.position();
        if (p == null) return false;
        Note n = selected != null && shelf().notes.contains(selected) ? selected : null;
        if (n == null) {
            for (Note c : shelf().notes) if (c.pinned) { n = c; break; }
        }
        if (n == null && !shelf().notes.isEmpty()) n = shelf().notes.get(0);
        if (n == null) { n = newNote(); n.lines.clear(); stopEdit(); }
        n.lines.add(new Line(p));
        changed(n);
        return true;
    }

    private void togglePin(Note n) {
        n.pinned = !n.pinned;
        if (n.pinned) {
            int count = 0;
            for (Shelf s : shelves()) for (Note o : s.notes) if (o.pinned && o != n) count++;
            n.x = 8 + count * 12;
            n.y = 40 + count * 18;
        }
        changed(n);
    }

    // ---------- отрисовка ----------

    public void renderIcon(Gfx g, int x, int y) { Ui.icon(g, x, y); }

    /** HUD во время игры. */
    public void renderHud(Gfx g, int w, int h) {
        screenW = w; screenH = h;
        if (!widgetsHidden) drawWidgets(g, null);
    }

    /** Открытый режим: книжка, редактируемые виджеты и всплывающее меню. */
    public void renderScreen(Gfx g, int w, int h, int mx, int my) {
        screenW = w; screenH = h;
        ui.clear();
        ui.mx = mx; ui.my = my;
        widgetBoxes.clear();
        widgetNotes.clear();
        if (!widgetsHidden) drawWidgets(g, ui);
        drawBook(g);
        ui.reset();
        if (menu != null) drawMenu(g);
        String hint = menu == null ? ui.hint() : null;
        if (hint != null) {
            int tw = g.width(hint) + 8;
            int x = Math.max(0, Math.min(mx + 8, w - tw)), y = Math.min(my + 10, h - 14);
            Ui.round(g, x, y, tw, 14, 4, Theme.LEATHER_DARK);
            g.text(hint, x + 4, y + 3, Theme.CREAM);
        }
    }

    private void button(Gfx g, int x, int y, int w, String label, int color, String hint, Ui.Click c) {
        boolean dark = color == Theme.ACCENT || color == Theme.LEATHER_LIGHT || color == Theme.GOLD;
        boolean hover = ui.over(x, y, w, 13);
        Ui.round(g, x, y + 1, w, 13, 4, 0x40200C00);
        Ui.round(g, x, y, w, 13, 4, color);
        if (hover) Ui.round(g, x, y, w, 13, 4, 0x30FFFFFF);
        int ink = color == Theme.GOLD ? Theme.LEATHER_DARK : dark ? Theme.CREAM : Theme.TEXT;
        g.text(label, x + (w - g.width(label)) / 2, y + 3, ink);
        ui.area(x, y, w, 13, hint == null ? null : host.tr(hint), c);
    }

    private void drawBook(Gfx g) {
        win.fit(screenW, screenH);
        float t = Math.min(1f, (System.currentTimeMillis() - openedAt) / 260f);
        float ease = 1 - (1 - t) * (1 - t) * (1 - t);
        int px = win.x + Math.round((screenW - win.x) * (1 - ease));
        int w = win.w, h = win.h;
        if (selected != null && !shelf().notes.contains(selected)) select(null);
        if (selected == null && !shelf().notes.isEmpty()) selected = ordered().get(0);

        g.push(px, win.y, win.scale);
        ui.transform(px, win.y, win.scale);
        int left = win.hideList ? 0 : Math.min(76, w / 3);
        // тень, кожаная обложка, строчка и стопка страниц
        Ui.round(g, -5, -1, w + 15, h + 12, 12, 0x28000000);
        Ui.round(g, -6, -3, w + 14, h + 12, 11, 0x38000000);
        Ui.round(g, -7, -5, w + 14, h + 12, 10, Theme.LEATHER_DARK);
        Ui.round(g, -6, -5, w + 12, h + 10, 9, Theme.LEATHER);
        Ui.round(g, -5, -4, w + 10, 22, 8, Theme.LEATHER_LIGHT);
        Ui.stitches(g, -4, -3, w + 3, h + 4, 0x90E0B65C);
        if (selected != null) Ui.ribbon(g, w - 38, h - 4, 15, Theme.TABS[selected.color]);
        Ui.round(g, -1, 19, w + 2, h - 17, 6, Theme.PAPER_EDGE);
        if (left > 0) {
            Ui.round(g, 0, 19, left, h - 19, 5, Theme.PAPER);
            Ui.round(g, left + 1, 19, w - left - 1, h - 19, 5, Theme.PAPER);
            for (int i = 0; i < 5; i++) {
                int shade = (0x34 - i * 10) << 24 | 0x5A3818;
                g.fill(left - 1 - i, 20, left - i, h - 1, shade);
                g.fill(left + 1 + i, 20, left + 2 + i, h - 1, shade);
            }
        } else {
            Ui.round(g, 0, 19, w, h - 19, 5, Theme.PAPER);
        }
        ui.area(-7, -5, w + 14, h + 12, null, (a, b, c) -> stopEdit());

        // шапка: за неё таскаем
        ui.area(-7, -5, w + 14, 24, null, (mx, my, b) -> { dragMode = 1; drag = null; grabX = mx - win.x; grabY = my - win.y; });
        button(g, 3, 3, 14, "≡", Theme.BUTTON, "toggle_list", (a, b, c) -> { win.hideList = !win.hideList; win.touch(); });
        button(g, w - 17, 3, 14, "x", Theme.BUTTON, "close", (a, b, c) -> closeRequested = true);
        int right = w - 20;
        if (selected != null) {
            Note n = selected;
            button(g, right - 14, 3, 14, "...", Theme.BUTTON, "menu", (mx, my, c) -> noteMenu(n, mx, my));
            right -= 16;
            String pin = host.tr(n.pinned ? "unpin_short" : "pin_short");
            int pw = g.width(pin) + 8;
            button(g, right - pw, 3, pw, pin, n.pinned ? Theme.GOLD : Theme.BUTTON, "pin", (a, b, c) -> togglePin(n));
            right -= pw + 3;
            boolean titleEdit = editing && editNote == n && editLine == null;
            int max = right - 22, from = 0;
            if (titleEdit) while (from < cursor && g.width(n.title.substring(from, cursor)) > max - 2) from++;
            g.text(Ui.fit(g, n.title.substring(from), max), 22, 6, Theme.CREAM);
            if (titleEdit && blink()) {
                int cx = 22 + g.width(n.title.substring(from, cursor));
                g.fill(cx, 4, cx + 1, 15, Theme.CREAM);
            }
            ui.area(21, 3, max, 13, host.tr("rename"), (a, b, c) -> edit(n, null, n.title.length()));
        } else {
            g.text("Dogear", 22, 6, Theme.GOLD);
        }

        if (left > 0) drawList(g, left, 19, h);
        if (selected != null) drawNote(g, selected, left + 8, 23, w - 6, h);
        else {
            int bw = Math.min(w - left - 12, g.width("+ " + host.tr("new_note")) + 14);
            button(g, left + (w - left - bw) / 2, h / 2, bw, "+ " + host.tr("new_note"), Theme.ACCENT, null, (a, b, c) -> newNote());
        }

        if (trashNote != null || trashLine != null) {
            int bw = g.width(host.tr("undo")) + 10;
            button(g, w - bw - 14, h - 17, bw, host.tr("undo"), Theme.ACCENT, null, (a, b, c) -> undo());
        }
        Ui.grip(g, w, h, Theme.LEATHER);
        ui.area(w - 11, h - 11, 12, 12, host.tr("resize"), (mx, my, b) -> {
            dragMode = 2; drag = null;
            grabX = Math.round(win.w * win.scale) - mx; grabY = Math.round(win.h * win.scale) - my;
        });
        ui.reset();
        g.pop();
    }

    private List<Note> ordered() {
        List<Note> l = new ArrayList<>(shelf().notes);
        l.sort((a, b) -> Boolean.compare(b.bookmark, a.bookmark));
        return l;
    }

    private void drawList(Gfx g, int w, int top, int bottom) {
        int y = top + 4;
        if (world != null) {
            String label = host.tr(globalTab ? "tab_global" : "tab_world");
            button(g, 3, y, w - 6, Ui.fit(g, label, w - 10), Theme.LEATHER_LIGHT, "switch_tab", (a, b, c) -> { globalTab = !globalTab; listScroll = 0; select(null); });
        } else {
            g.text(Ui.fit(g, host.tr("tab_global"), w - 6), 4, y + 3, Theme.FADED);
        }
        y += 16;
        List<Note> notes = ordered();
        int visible = Math.max(1, (bottom - y - 18) / 13);
        maxListScroll = Math.max(0, notes.size() - visible);
        listScroll = Math.max(0, Math.min(listScroll, maxListScroll));
        for (int i = listScroll; i < notes.size() && i < listScroll + visible; i++, y += 13) {
            Note n = notes.get(i);
            if (n == selected) Ui.box(g, 2, y, w - 5, 12, Theme.HOVER);
            else if (ui.over(2, y, w - 4, 12)) Ui.box(g, 2, y, w - 5, 12, Theme.SELECT);
            g.fill(4, y + 2, n.bookmark ? 8 : 6, y + 10, Theme.TABS[n.color]);
            g.text(Ui.fit(g, (n.draft ? "~ " : "") + n.title, w - 13), 10, y + 2, n.draft ? Theme.FADED : Theme.TEXT);
            ui.area(2, y, w - 4, 12, null, (mx, my, b) -> { select(n); if (b == 1) noteMenu(n, mx, my); });
        }
        button(g, 4, bottom - 17, w - 6, "+ " + host.tr("new"), Theme.ACCENT, null, (a, b, c) -> newNote());
    }

    private void drawNote(Gfx g, Note n, int x, int top, int right, int h) {
        int listTop = top + 1, listBottom = h - 19;
        List<int[]> rows = new ArrayList<>();       // {пункт, начало, конец}
        int cursorRow = -1;
        for (int i = 0; i < n.lines.size(); i++) {
            Line l = n.lines.get(i);
            List<int[]> parts = Ui.wrap(g, l.text, textWidth(g, n, i, x, right));
            for (int p = 0; p < parts.size(); p++) {
                int[] s = parts.get(p);
                if (editing && editLine == l && cursor >= s[0] && (cursor < s[1] || p == parts.size() - 1)) cursorRow = rows.size();
                rows.add(new int[]{i, s[0], s[1]});
            }
        }
        int visible = Math.max(1, (listBottom - listTop) / ROW);
        maxScroll = Math.max(0, rows.size() - visible);
        if (followCursor && cursorRow >= 0) {
            if (cursorRow < scroll) scroll = cursorRow;
            if (cursorRow >= scroll + visible) scroll = cursorRow - visible + 1;
            followCursor = false;
        }
        scroll = Math.max(0, Math.min(scroll, maxScroll));

        for (int i = 1; i <= visible; i++) g.fill(x - 2, listTop + i * ROW - 2, right, listTop + i * ROW - 1, Theme.RULE);
        int y = listTop;
        for (int r = scroll; r < rows.size() && r < scroll + visible; r++, y += ROW) {
            int[] row = rows.get(r);
            Line l = n.lines.get(row[0]);
            int ix = x + l.indent * 8;
            int tx = right - 12 - textWidth(g, n, row[0], x, right);
            boolean hover = menu == null && ui.over(x - 2, y - 1, right - x + 2, ROW);
            if (hover || (editing && editLine == l)) g.fill(x - 2, y - 1, right, y + ROW - 2, 0x28C08A30);
            // левая кнопка — править, правая — меню пункта
            ui.area(x - 2, y - 1, right - x + 2, ROW, null, (mx, my, b) -> {
                if (b == 1) lineMenu(n, l, mx, my); else edit(n, l, l.text.length());
            });
            if (l.priority > 0) g.fill(x - 3, y - 1, x - 1, y + ROW - 1, Theme.PRIORITY[l.priority]);
            if (row[1] == 0) {
                Ui.check(g, ix + 1, y, l.done, Theme.TABS[n.color]);
                ui.area(ix, y - 1, 11, ROW, null, (a, b, c) -> { l.done = !l.done; changed(n); });
                if (n.numbered) g.text(n.number(row[0]), ix + 13, y, Theme.FADED);
            }
            String part = l.text.substring(row[1], row[2]);
            if (l.text.isEmpty() && !(editing && editLine == l)) g.text(Ui.fit(g, host.tr("placeholder"), right - 12 - tx), tx, y, Theme.FADED);
            g.text(part, tx, y, l.done ? Theme.FADED : Theme.TEXT);
            if (l.done && !part.isEmpty()) g.fill(tx, y + 4, tx + g.width(part), y + 5, Theme.FADED);
            if (r == cursorRow && blink()) {
                int cx = tx + g.width(l.text.substring(row[1], cursor));
                g.fill(cx, y - 1, cx + 1, y + 9, Theme.ACCENT);
            }
            final int start = row[1], end = row[2], textX = tx;
            final String text = l.text;
            final int[] widths = new int[end - start + 1];
            for (int i = start; i <= end; i++) widths[i - start] = g.width(text.substring(start, i));
            final float sc = win.scale;
            final int originX = win.x;
            ui.area(tx, y - 1, right - 11 - tx, ROW, null, (mx, my, b) -> {
                if (b == 1) { lineMenu(n, l, mx, my); return; }
                int local = Math.round((mx - originX) / sc) - textX, at = start;
                while (at < end && widths[at - start + 1] <= local + 2) at++;
                edit(n, l, at);
            });
            if (row[1] == 0 && hover) {
                g.text("...", right - 10, y - 1, Theme.TEXT);
                ui.area(right - 12, y - 1, 12, ROW, host.tr("line_menu"), (mx, my, c) -> lineMenu(n, l, mx, my));
            }
        }
        int bw = g.width("+ " + host.tr("add_short")) + 10;
        button(g, x, h - 17, bw, "+ " + host.tr("add_short"), Theme.BUTTON, "add_line", (a, b, c) -> addLine(n, n.lines.size(), "", 0));
        int cw = g.width("XYZ") + 8;
        button(g, x + bw + 3, h - 17, cw, "XYZ", Theme.BUTTON, "coords", (a, b, c) -> {
            String p = host.position();
            if (p != null) { addLine(n, n.lines.size(), p, 0); stopEdit(); }
        });
        if (trashNote == null && trashLine == null) {
            String count = n.doneCount() + "/" + n.lines.size();
            if (x + bw + cw + 8 + g.width(count) < right - 10) g.text(count, x + bw + cw + 8, h - 14, Theme.FADED);
        }
        if (maxScroll > 0) {
            int len = listBottom - listTop, bar = Math.max(6, len * visible / rows.size());
            int by = listTop + (len - bar) * scroll / maxScroll;
            g.fill(right + 1, by, right + 3, by + bar, Theme.HOVER);
        }
    }

    private int textWidth(Gfx g, Note n, int i, int x, int right) {
        Line l = n.lines.get(i);
        int used = l.indent * 8 + 13 + (n.numbered ? g.width(n.number(i)) + 3 : 0);
        return Math.max(20, right - 12 - x - used);
    }

    private static boolean blink() { return System.currentTimeMillis() / 500 % 2 == 0; }

    // ---------- меню ----------

    private static class Item {
        final String label; final int color; final boolean stay; final Runnable run;
        Item(String label, int color, boolean stay, Runnable run) { this.label = label; this.color = color; this.stay = stay; this.run = run; }
    }

    private java.util.function.Supplier<List<Item>> menu;
    private int menuX, menuY;

    private void showMenu(int x, int y, java.util.function.Supplier<List<Item>> items) {
        menu = items;
        menuX = x;
        menuY = y;
    }

    private Item item(String key, Runnable r) { return new Item(host.tr(key), 0, false, r); }
    private Item toggle(String key, boolean on, Runnable r) { return new Item((on ? "• " : "  ") + host.tr(key), 0, true, r); }

    private void noteMenu(Note n, int x, int y) {
        stopEdit();
        showMenu(x, y, () -> {
            List<Item> l = new ArrayList<>();
            l.add(item("rename", () -> edit(n, null, n.title.length())));
            l.add(toggle("pin", n.pinned, () -> togglePin(n)));
            l.add(toggle("bookmark", n.bookmark, () -> { n.bookmark = !n.bookmark; changed(n); }));
            l.add(toggle("draft", n.draft, () -> { n.draft = !n.draft; changed(n); }));
            l.add(toggle("numbered", n.numbered, () -> { n.numbered = !n.numbered; changed(n); }));
            l.add(new Item(host.tr("color"), Theme.TABS[n.color], true, () -> { n.color = (n.color + 1) % Theme.TABS.length; changed(n); }));
            l.add(item("sort", () -> { n.sort(); changed(n); }));
            l.add(new Item(host.tr("book_bigger") + "  " + Math.round(win.scale * 100) + "%", 0, true, () -> scaleBook(0.1f)));
            l.add(new Item(host.tr("book_smaller"), 0, true, () -> scaleBook(-0.1f)));
            l.add(new Item(host.tr("delete"), Theme.DANGER, false, () -> removeNote(n)));
            return l;
        });
    }

    private void lineMenu(Note n, Line line, int x, int y) {
        stopEdit();
        showMenu(x, y, () -> {
            List<Item> l = new ArrayList<>();
            String[] names = {"prio0", "prio1", "prio2", "prio3"};
            for (int p = 3; p >= 0; p--) {
                final int v = p;
                l.add(new Item((line.priority == p ? "• " : "  ") + host.tr(names[p]), Theme.PRIORITY[p], false, () -> { line.priority = v; changed(n); }));
            }
            l.add(item("indent_in", () -> { line.indent = Math.min(2, line.indent + 1); changed(n); }));
            l.add(item("indent_out", () -> { line.indent = Math.max(0, line.indent - 1); changed(n); }));
            l.add(new Item(host.tr("move_up"), 0, true, () -> move(n, line, -1)));
            l.add(new Item(host.tr("move_down"), 0, true, () -> move(n, line, 1)));
            l.add(item("copy", () -> host.clipboard(line.text)));
            l.add(new Item(host.tr("delete_line"), Theme.DANGER, false, () -> removeLine(n, line)));
            return l;
        });
    }

    private void widgetMenu(Note n, int x, int y) {
        stopEdit();
        showMenu(x, y, () -> {
            List<Item> l = new ArrayList<>();
            l.add(new Item(host.tr("bigger") + "  " + Math.round(n.scale * 100) + "%", 0, true, () -> scaleNote(n, 0.1f)));
            l.add(new Item(host.tr("smaller"), 0, true, () -> scaleNote(n, -0.1f)));
            l.add(new Item(host.tr("opacity") + "  " + (n.alpha + 1) + "/4", 0, true, () -> { n.alpha = (n.alpha + 1) % 4; changed(n); }));
            l.add(toggle("collapse", n.collapsed, () -> { n.collapsed = !n.collapsed; changed(n); }));
            l.add(item("open_in_book", () -> { globalTab = owner(n) == global; select(n); }));
            l.add(new Item(host.tr("unpin"), Theme.DANGER, false, () -> togglePin(n)));
            return l;
        });
    }

    private void move(Note n, Line l, int d) {
        int i = n.lines.indexOf(l), j = i + d;
        if (i < 0 || j < 0 || j >= n.lines.size()) return;
        java.util.Collections.swap(n.lines, i, j);
        changed(n);
    }

    private void scaleBook(float d) {
        win.scale = Math.max(0.5f, Math.min(1.5f, win.scale + d));
        win.touch();
    }

    private void scaleNote(Note n, float d) {
        n.scale = Math.max(0.5f, Math.min(1.5f, n.scale + d));
        changed(n);
    }

    private void drawMenu(Gfx g) {
        List<Item> items = menu.get();
        int w = 60;
        for (Item i : items) w = Math.max(w, g.width(i.label) + 20);
        int step = Math.max(9, Math.min(13, (screenH - 8) / items.size()));
        int h = items.size() * step + 4;
        int x = Math.max(2, Math.min(menuX, screenW - w - 2)), y = Math.max(2, Math.min(menuY, screenH - h - 2));
        ui.area(0, 0, screenW, screenH, null, (a, b, c) -> menu = null);
        Ui.round(g, x + 1, y + 2, w + 2, h + 2, 7, 0x50000000);
        Ui.round(g, x - 2, y - 2, w + 4, h + 4, 7, Theme.LEATHER);
        Ui.round(g, x, y, w, h, 5, Theme.PAPER);
        ui.area(x, y, w, h, null, (a, b, c) -> { });
        int iy = y + 2;
        for (Item i : items) {
            if (ui.over(x + 2, iy, w - 4, step)) Ui.box(g, x + 2, iy, w - 4, step, Theme.HOVER);
            if (i.color != 0) g.fill(x + w - 9, iy + step / 2 - 2, x + w - 5, iy + step / 2 + 2, i.color);
            g.text(i.label, x + 6, iy + (step - 8) / 2, i.color == Theme.DANGER ? Theme.DANGER : Theme.TEXT);
            ui.area(x + 2, iy, w - 4, step, null, (a, b, c) -> { if (!i.stay) menu = null; i.run.run(); });
            iy += step;
        }
    }

    public boolean closeMenu() {
        if (menu == null) return false;
        menu = null;
        return true;
    }

    // ---------- виджеты ----------

    private void drawWidgets(Gfx g, Ui u) {
        for (Shelf s : shelves()) for (Note n : s.notes) if (n.pinned) drawWidget(g, n, u);
    }

    private void drawWidget(Gfx g, Note n, Ui u) {
        float sc = n.scale;
        int w = n.w, h = n.collapsed ? 13 : n.h;
        int x = Math.max(0, Math.min(n.x, screenW - Math.round(w * sc)));
        int y = Math.max(0, Math.min(n.y, screenH - Math.round(13 * sc)));
        int alpha = new int[]{0x40, 0x80, 0xC0, 0xF4}[n.alpha] << 24;
        g.push(x, y, sc);
        Ui.round(g, 1, 2, w, h, 7, 0x30000000);
        Ui.round(g, -2, -2, w + 4, h + 4, 8, alpha | (Theme.LEATHER & 0xFFFFFF));
        if (!n.collapsed) Ui.round(g, 0, 13, w, h - 13, 5, alpha | (Theme.PAPER & 0xFFFFFF));
        Ui.ribbon(g, w - (u != null ? 44 : 38), h - 2, 6, Theme.TABS[n.color]);
        Ui.round(g, 2, 3, 4, 7, 2, Theme.TABS[n.color]);
        g.text(Ui.fit(g, n.title, w - (u != null ? 40 : 36)), 9, 3, Theme.CREAM);
        if (u == null) {
            String c = n.doneCount() + "/" + n.lines.size();
            g.text(c, w - g.width(c) - 3, 3, Theme.GOLD);
        } else {
            u.transform(x, y, sc);
            widgetBoxes.add(new int[]{x, y, Math.round(w * sc), Math.round(h * sc)});
            widgetNotes.add(n);
            u.area(0, 0, w, h, null, (mx, my, b) -> { stopEdit(); if (b == 1) widgetMenu(n, mx, my); });
            u.area(0, 0, w, 13, host.tr("widget_hint"), (mx, my, b) -> {
                if (b == 1) { widgetMenu(n, mx, my); return; }
                dragMode = 1; drag = n; grabX = mx - x; grabY = my - y;
            });
            button(g, w - 28, -1, 13, "...", Theme.BUTTON, "menu", (mx, my, c) -> widgetMenu(n, mx, my));
            button(g, w - 14, -1, 13, "x", Theme.BUTTON, "unpin", (a, b, c) -> togglePin(n));
        }
        if (!n.collapsed) {
            int offset = Math.max(0, Math.min(widgetScroll.getOrDefault(n, 0), n.lines.size() - 1));
            widgetScroll.put(n, offset);
            int ly = 16;
            for (int i = offset; i < n.lines.size() && ly + 9 <= h; i++) {
                Line l = n.lines.get(i);
                int ix = 4 + l.indent * 7;
                if (l.priority > 0) g.fill(1, ly, 3, ly + 8, Theme.PRIORITY[l.priority]);
                Ui.check(g, ix, ly, l.done, Theme.TABS[n.color]);
                if (u != null) u.area(ix - 1, ly - 1, 11, ROW, null, (a, b, c) -> { l.done = !l.done; changed(n); });
                int tx = ix + 11;
                String text = (n.numbered ? n.number(i) + " " : "") + l.text;
                for (int[] s : Ui.wrap(g, text, w - tx - 3)) {
                    if (ly + 9 > h) break;
                    String part = text.substring(s[0], s[1]);
                    g.text(part, tx, ly, l.done ? Theme.FADED : Theme.TEXT);
                    if (l.done) g.fill(tx, ly + 4, tx + g.width(part), ly + 5, Theme.FADED);
                    ly += ROW;
                }
            }
            if (u != null) {
                Ui.grip(g, w, h, Theme.LEATHER);
                u.area(w - 11, h - 11, 11, 11, host.tr("resize"), (mx, my, c) -> {
                    dragMode = 2; drag = n; grabX = Math.round(n.w * sc) - mx; grabY = Math.round(n.h * sc) - my;
                });
            }
        }
        if (u != null) u.reset();
        g.pop();
    }

    // ---------- ввод ----------

    public boolean click(int mx, int my, int button) { return ui.click(mx, my, button); }

    public void drag(int mx, int my) {
        if (dragMode == 0) return;
        if (drag == null) {
            if (dragMode == 1) { win.x = mx - grabX; win.y = my - grabY; }
            else { win.w = Math.round((mx + grabX) / win.scale); win.h = Math.round((my + grabY) / win.scale); }
            win.fit(screenW, screenH);
            win.touch();
        } else {
            if (dragMode == 1) {
                drag.x = Math.max(0, Math.min(mx - grabX, screenW - Math.round(drag.w * drag.scale)));
                drag.y = Math.max(0, Math.min(my - grabY, screenH - Math.round(13 * drag.scale)));
            } else {
                drag.w = Math.max(60, Math.min(300, Math.round((mx + grabX) / drag.scale)));
                drag.h = Math.max(30, Math.min(300, Math.round((my + grabY) / drag.scale)));
            }
            changed(drag);
        }
    }

    public void release() {
        if (dragMode != 0) { dragMode = 0; drag = null; save(); }
    }

    /** Колесо листает, Ctrl + колесо меняет размер того, что под курсором. */
    public void scroll(int mx, int my, double delta, boolean ctrl) {
        if (menu != null || delta == 0) return;
        int d = delta > 0 ? -1 : 1;
        int bw = Math.round(win.w * win.scale), bh = Math.round(win.h * win.scale);
        if (mx >= win.x && mx < win.x + bw && my >= win.y && my < win.y + bh) {
            if (ctrl) scaleBook(-d * 0.05f);
            else if (!win.hideList && mx < win.x + Math.min(76, win.w / 3) * win.scale) listScroll = Math.max(0, Math.min(maxListScroll, listScroll + d));
            else scroll = Math.max(0, Math.min(maxScroll, scroll + d * 2));
            return;
        }
        for (int i = widgetBoxes.size() - 1; i >= 0; i--) {
            int[] b = widgetBoxes.get(i);
            if (mx >= b[0] && mx < b[0] + b[2] && my >= b[1] && my < b[1] + b[3]) {
                Note n = widgetNotes.get(i);
                if (ctrl) scaleNote(n, -d * 0.05f);
                else widgetScroll.put(n, Math.max(0, widgetScroll.getOrDefault(n, 0) + d));
                return;
            }
        }
    }

    public boolean type(char c) {
        if (!editing || c < 32 || c == 127 || c == '§') return false;
        insert(String.valueOf(c));
        return true;
    }

    private void insert(String s) {
        String v = value();
        int room = (editLine == null ? 48 : 500) - v.length();
        if (room <= 0) return;
        if (s.length() > room) s = s.substring(0, room);
        value(v.substring(0, cursor) + s + v.substring(cursor));
        cursor += s.length();
        followCursor = true;
    }

    public boolean key(Key k, boolean shift) {
        if (!editing) return false;
        String v = value();
        Note n = editNote;
        Line l = editLine;
        int i = l == null ? -1 : n.lines.indexOf(l);
        followCursor = true;
        switch (k) {
            case ESCAPE -> stopEdit();
            case LEFT -> cursor = Math.max(0, cursor - 1);
            case RIGHT -> cursor = Math.min(v.length(), cursor + 1);
            case HOME -> cursor = 0;
            case END -> cursor = v.length();
            case BACKSPACE -> {
                if (cursor > 0) { value(v.substring(0, cursor - 1) + v.substring(cursor)); cursor--; }
                else if (l != null && v.isEmpty() && n.lines.size() > 1) {
                    removeLine(n, l);
                    Line p = n.lines.get(Math.max(0, i - 1));
                    edit(n, p, p.text.length());
                }
            }
            case DELETE -> { if (cursor < v.length()) value(v.substring(0, cursor) + v.substring(cursor + 1)); }
            case ENTER -> {
                if (l == null) {
                    if (n.lines.isEmpty()) addLine(n, 0, "", 0); else edit(n, n.lines.get(0), n.lines.get(0).text.length());
                } else {
                    String rest = v.substring(cursor);
                    value(v.substring(0, cursor));
                    addLine(n, i + 1, rest, l.indent);
                    cursor = 0;
                }
            }
            case TAB -> { if (l != null) { l.indent = Math.max(0, Math.min(2, l.indent + (shift ? -1 : 1))); changed(n); } }
            case UP -> { if (i > 0) edit(n, n.lines.get(i - 1), cursor); else if (i == 0) edit(n, null, cursor); }
            case DOWN -> { if (i + 1 < n.lines.size()) edit(n, n.lines.get(i + 1), cursor); }
            case PASTE -> {
                String[] parts = host.clipboard().replace("\r", "").replace("§", "").replace("\t", " ").split("\n");
                if (parts.length == 0) break;
                insert(parts[0]);
                if (l != null) for (int p = 1; p < Math.min(parts.length, 200); p++) {
                    String s = parts[p].length() > 500 ? parts[p].substring(0, 500) : parts[p];
                    addLine(n, n.lines.indexOf(editLine) + 1, s, l.indent);
                }
            }
            case COPY -> host.clipboard(v);
            default -> { }
        }
        return true;
    }
}
