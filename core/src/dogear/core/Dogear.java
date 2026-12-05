package dogear.core;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Вся логика мода: окно книжки, виджеты, ввод. Ничего не знает о Minecraft. */
public class Dogear {
    private static final int HEAD = 15, LIST = 78, ROW = 10;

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
        this.win = Window.load(configDir.resolve("window.json"));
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

    /** Открытый режим: книжка и редактируемые виджеты. */
    public void renderScreen(Gfx g, int w, int h, int mx, int my) {
        screenW = w; screenH = h;
        ui.clear();
        ui.mx = mx; ui.my = my;
        widgetBoxes.clear();
        widgetNotes.clear();
        if (!widgetsHidden) drawWidgets(g, ui);
        drawBook(g);
        String hint = ui.hint();
        if (hint != null) {
            int tw = g.width(hint) + 6;
            int x = Math.max(0, Math.min(mx + 8, w - tw)), y = Math.min(my + 10, h - 13);
            g.fill(x, y, x + tw, y + 13, 0xF0100808);
            g.text(hint, x + 3, y + 3, Theme.LIGHT);
        }
    }

    private void button(Gfx g, int x, int y, int w, String label, boolean on, String hint, Runnable r) {
        boolean hover = ui.mx >= x && ui.mx < x + w && ui.my >= y && ui.my < y + 12;
        g.fill(x, y, x + w, y + 12, on ? Theme.TABS[3] : hover ? Theme.COVER : Theme.COVER_DARK);
        g.text(label, x + (w - g.width(label)) / 2, y + 2, Theme.LIGHT);
        ui.area(x, y, w, 12, hint == null ? null : host.tr(hint), (a, b, c) -> r.run());
    }

    private void drawBook(Gfx g) {
        win.fit(screenW, screenH);
        float t = Math.min(1f, (System.currentTimeMillis() - openedAt) / 280f);
        float ease = 1 - (1 - t) * (1 - t) * (1 - t);
        int x = win.x + Math.round((screenW - win.x) * (1 - ease)), y = win.y;
        int w = win.w, h = win.collapsed ? HEAD : win.h;

        g.fill(x - 2, y - 2, x + w + 2, y + h + 2, Theme.COVER_DARK);
        g.fill(x, y, x + w, y + h, Theme.COVER);
        ui.area(x - 2, y - 2, w + 4, h + 4, null, (a, b, c) -> stopEdit());
        ui.area(x, y, w, HEAD, null, (mx, my, b) -> { dragMode = 1; drag = null; grabX = mx - win.x; grabY = my - win.y; });
        Ui.icon(g, x + 3, y);
        g.text("Dogear", x + 20, y + 4, Theme.LIGHT);
        button(g, x + w - 28, y + 2, 12, win.collapsed ? "+" : "_", false, "collapse", () -> { win.collapsed = !win.collapsed; stopEdit(); win.touch(); });
        button(g, x + w - 14, y + 2, 12, "x", false, "close", () -> closeRequested = true);
        if (win.collapsed) return;

        int top = y + HEAD;
        int half = (w - 4) / 2;
        if (world != null) {
            button(g, x + 2, top, half - 1, host.tr("tab_world"), !globalTab, null, () -> { globalTab = false; listScroll = 0; select(null); });
            button(g, x + 3 + half, top, w - half - 5, host.tr("tab_global"), globalTab, null, () -> { globalTab = true; listScroll = 0; select(null); });
        } else {
            button(g, x + 2, top, w - 4, host.tr("tab_global"), true, null, () -> {});
        }
        top += 14;
        int bottom = y + h - 3;
        g.fill(x + 3, top, x + w - 3, bottom, Theme.PAPER);
        g.fill(x + 3 + LIST, top, x + 4 + LIST, bottom, Theme.PAPER_SHADE);

        if (selected != null && !shelf().notes.contains(selected)) select(null);
        if (selected == null && !shelf().notes.isEmpty()) selected = ordered().get(0);

        drawList(g, x + 3, top, bottom);
        if (selected != null) drawNote(g, selected, x + 6 + LIST, top, x + w - 5, bottom);
        else g.text(Ui.fit(g, host.tr("empty"), w - LIST - 14), x + LIST + 9, top + 20, Theme.FADED);

        if (trashNote != null || trashLine != null) {
            int bw = g.width(host.tr("undo")) + 8;
            button(g, x + w - bw - 14, y + 2 + h - HEAD - 2, bw, host.tr("undo"), true, null, this::undo);
        }
        for (int i = 0; i < 3; i++) g.fill(x + w - 2 - i * 3, y + h - 8 + i * 3, x + w, y + h - 7 + i * 3, Theme.LIGHT);
        ui.area(x + w - 9, y + h - 9, 11, 11, host.tr("resize"), (mx, my, b) -> { dragMode = 2; drag = null; grabX = win.w - mx; grabY = win.h - my; });
    }

    private List<Note> ordered() {
        List<Note> l = new ArrayList<>(shelf().notes);
        l.sort((a, b) -> Boolean.compare(b.bookmark, a.bookmark));
        return l;
    }

    private void drawList(Gfx g, int x, int top, int bottom) {
        button(g, x + 2, top + 2, LIST - 4, "+ " + host.tr("new"), false, null, this::newNote);
        List<Note> notes = ordered();
        int visible = Math.max(1, (bottom - top - 17) / 13);
        maxListScroll = Math.max(0, notes.size() - visible);
        listScroll = Math.max(0, Math.min(listScroll, maxListScroll));
        int y = top + 17;
        for (int i = listScroll; i < notes.size() && y + 12 <= bottom; i++, y += 13) {
            Note n = notes.get(i);
            if (n == selected) g.fill(x + 1, y, x + LIST - 1, y + 12, Theme.SELECT);
            g.fill(x + 2, y + 1, x + (n.bookmark ? 8 : 5), y + 11, Theme.TABS[n.color]);
            String name = (n.draft ? "~ " : "") + n.title;
            g.text(Ui.fit(g, name, LIST - 15), x + 11, y + 2, n.draft ? Theme.FADED : Theme.INK);
            ui.area(x + 1, y, LIST - 2, 12, null, (a, b, c) -> select(n));
        }
    }

    private void drawNote(Gfx g, Note n, int x, int top, int right, int bottom) {
        boolean titleEdit = editing && editNote == n && editLine == null;
        String title = n.title;
        int from = 0;
        if (titleEdit) while (from < cursor && g.width(title.substring(from, cursor)) > right - x - 4) from++;
        g.text(Ui.fit(g, title.substring(from), right - x), x, top + 3, Theme.INK);
        if (titleEdit && blink()) {
            int cx = x + g.width(title.substring(from, cursor));
            g.fill(cx, top + 2, cx + 1, top + 12, Theme.INK);
        }
        g.fill(x, top + 13, right, top + 14, Theme.TABS[n.color]);
        ui.area(x, top, right - x, 13, host.tr("rename"), (a, b, c) -> edit(n, null, n.title.length()));

        String[][] tools = {{"P", "pin"}, {"*", "bookmark"}, {"~", "draft"}, {"C", "color"},
                {"1.", "numbered"}, {"^", "sort"}, {"XYZ", "coords"}, {"DEL", "delete"}};
        boolean[] on = {n.pinned, n.bookmark, n.draft, false, n.numbered, false, false, false};
        Runnable[] act = {
                () -> togglePin(n),
                () -> { n.bookmark = !n.bookmark; changed(n); },
                () -> { n.draft = !n.draft; changed(n); },
                () -> { n.color = (n.color + 1) % Theme.TABS.length; changed(n); },
                () -> { n.numbered = !n.numbered; changed(n); },
                () -> { stopEdit(); n.sort(); changed(n); },
                () -> { String p = host.position(); if (p != null) addLine(n, n.lines.size(), p, 0); },
                () -> removeNote(n)
        };
        int bx = x, by = top + 16;
        for (int i = 0; i < tools.length; i++) {
            int bw = Math.max(12, g.width(tools[i][0]) + 4);
            if (bx + bw > right) { bx = x; by += 13; }
            button(g, bx, by, bw, tools[i][0], on[i], tools[i][1], act[i]);
            bx += bw + 1;
        }

        int listTop = by + 15, listBottom = bottom - 13;
        // раскладка всех пунктов в виртуальные строки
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

        int y = listTop;
        for (int r = scroll; r < rows.size() && r < scroll + visible; r++, y += ROW) {
            int[] row = rows.get(r);
            Line l = n.lines.get(row[0]);
            int ix = x + l.indent * 8;
            int tx = right - 9 - textWidth(g, n, row[0], x, right);
            if (row[1] == 0) {
                g.fill(ix, y, ix + 3, y + 8, Theme.PRIORITY[l.priority]);
                ui.area(ix - 1, y, 5, ROW, host.tr("priority"), (a, b, c) -> { l.priority = (l.priority + (c == 1 ? 3 : 1)) % 4; changed(n); });
                Ui.check(g, ix + 5, y, l.done);
                ui.area(ix + 5, y, 9, ROW, null, (a, b, c) -> { l.done = !l.done; changed(n); });
                if (n.numbered) g.text(n.number(row[0]), ix + 16, y, Theme.FADED);
            }
            String part = l.text.substring(row[1], row[2]);
            g.text(part, tx, y, l.done ? Theme.FADED : Theme.INK);
            if (l.done && !part.isEmpty()) g.fill(tx, y + 4, tx + g.width(part), y + 5, Theme.FADED);
            if (r == cursorRow && blink()) {
                int cx = tx + g.width(l.text.substring(row[1], cursor));
                g.fill(cx, y - 1, cx + 1, y + 9, Theme.INK);
            }
            final int start = row[1], end = row[2];
            ui.area(tx, y, right - 9 - tx, ROW, null, (mx, my, c) -> {
                int at = start;
                while (at < end && tx + g.width(l.text.substring(start, at + 1)) <= mx + 2) at++;
                edit(n, l, at);
            });
            if (row[1] == 0) {
                g.text("x", right - 6, y, Theme.FADED);
                ui.area(right - 8, y, 9, ROW, host.tr("delete_line"), (a, b, c) -> removeLine(n, l));
            }
        }
        button(g, x, bottom - 12, 12, "+", false, "add_line", () -> {
            addLine(n, n.lines.size(), "", 0);
        });
        String count = n.doneCount() + "/" + n.lines.size() + (maxScroll > 0 ? "  ↕" : "");
        g.text(count, x + 17, bottom - 10, Theme.FADED);
    }

    private int textWidth(Gfx g, Note n, int i, int x, int right) {
        Line l = n.lines.get(i);
        int used = l.indent * 8 + 16 + (n.numbered ? g.width(n.number(i)) + 3 : 0);
        return Math.max(20, right - 9 - x - used);
    }

    private static boolean blink() { return System.currentTimeMillis() / 500 % 2 == 0; }

    private void drawWidgets(Gfx g, Ui u) {
        for (Shelf s : shelves()) for (Note n : s.notes) if (n.pinned) drawWidget(g, n, u);
    }

    private void drawWidget(Gfx g, Note n, Ui u) {
        float sc = n.scale;
        int w = n.w, h = n.collapsed ? 13 : n.h;
        int x = Math.max(0, Math.min(n.x, screenW - Math.round(w * sc)));
        int y = Math.max(0, Math.min(n.y, screenH - Math.round(13 * sc)));
        int a = new int[]{0x50, 0x90, 0xD0, 0xFF}[n.alpha] << 24;
        g.push(x, y, sc);
        g.fill(0, 0, w, h, a | (Theme.PAPER & 0xFFFFFF));
        g.fill(0, 0, w, 13, Theme.COVER);
        g.fill(0, 0, 3, h, Theme.TABS[n.color]);
        int titleW = w - (u != null ? 62 : 36);
        g.text(Ui.fit(g, n.title, titleW), 6, 3, Theme.LIGHT);
        if (u == null) {
            String c = n.doneCount() + "/" + n.lines.size();
            g.text(c, w - g.width(c) - 3, 3, Theme.LIGHT);
        }
        if (u != null) {
            widgetBoxes.add(new int[]{x, y, Math.round(w * sc), Math.round(h * sc)});
            widgetNotes.add(n);
            u.area(x, y, Math.round(w * sc), Math.round(h * sc), null, (p, q, c) -> stopEdit());
            u.area(x, y, Math.round(w * sc), Math.round(13 * sc), null, (mx, my, c) -> { dragMode = 1; drag = n; grabX = mx - x; grabY = my - y; });
            String[] labels = {"-", "+", "o", n.collapsed ? "v" : "_", "x"};
            String[] hints = {"smaller", "bigger", "opacity", "collapse", "unpin"};
            Runnable[] act = {
                    () -> { n.scale = Math.max(0.5f, n.scale - 0.125f); changed(n); },
                    () -> { n.scale = Math.min(1.5f, n.scale + 0.125f); changed(n); },
                    () -> { n.alpha = (n.alpha + 1) % 4; changed(n); },
                    () -> { n.collapsed = !n.collapsed; changed(n); },
                    () -> togglePin(n)
            };
            for (int i = 0; i < labels.length; i++) {
                int bx = w - 55 + i * 11;
                g.fill(bx, 1, bx + 10, 12, Theme.COVER_DARK);
                g.text(labels[i], bx + (10 - g.width(labels[i])) / 2, 3, Theme.LIGHT);
                Runnable r = act[i];
                u.area(x + Math.round(bx * sc), y, Math.round(10 * sc), Math.round(13 * sc), host.tr(hints[i]), (p, q, c) -> r.run());
            }
        }
        if (!n.collapsed) {
            int offset = Math.max(0, Math.min(widgetScroll.getOrDefault(n, 0), n.lines.size() - 1));
            widgetScroll.put(n, offset);
            int ly = 16;
            for (int i = offset; i < n.lines.size() && ly + 9 <= h; i++) {
                Line l = n.lines.get(i);
                int ix = 5 + l.indent * 7;
                g.fill(ix, ly, ix + 2, ly + 8, Theme.PRIORITY[l.priority]);
                Ui.check(g, ix + 4, ly, l.done);
                if (u != null) {
                    u.area(x + Math.round((ix + 4) * sc), y + Math.round(ly * sc), Math.round(9 * sc), Math.round(ROW * sc), null,
                            (p, q, c) -> { l.done = !l.done; changed(n); });
                }
                int tx = ix + 15;
                String text = (n.numbered ? n.number(i) + " " : "") + l.text;
                for (int[] s : Ui.wrap(g, text, w - tx - 3)) {
                    if (ly + 9 > h) break;
                    String part = text.substring(s[0], s[1]);
                    g.text(part, tx, ly, l.done ? Theme.FADED : Theme.INK);
                    if (l.done) g.fill(tx, ly + 4, tx + g.width(part), ly + 5, Theme.FADED);
                    ly += ROW;
                }
            }
            if (u != null) {
                g.fill(w - 6, h - 2, w, h, Theme.COVER);
                g.fill(w - 2, h - 6, w, h, Theme.COVER);
                u.area(x + Math.round((w - 8) * sc), y + Math.round((h - 8) * sc), Math.round(8 * sc) + 1, Math.round(8 * sc) + 1,
                        host.tr("resize"), (mx, my, c) -> { dragMode = 2; drag = n; grabX = Math.round(n.w * sc) - mx; grabY = Math.round(n.h * sc) - my; });
            }
        }
        g.pop();
    }

    // ---------- ввод ----------

    public boolean click(int mx, int my, int button) { return ui.click(mx, my, button); }

    public void drag(int mx, int my) {
        if (dragMode == 0) return;
        if (drag == null) {
            if (dragMode == 1) { win.x = mx - grabX; win.y = my - grabY; }
            else { win.w = mx + grabX; win.h = my + grabY; }
            win.fit(screenW, screenH);
            win.touch();
        } else {
            if (dragMode == 1) {
                drag.x = Math.max(0, Math.min(mx - grabX, screenW - Math.round(drag.w * drag.scale)));
                drag.y = Math.max(0, Math.min(my - grabY, screenH - Math.round(13 * drag.scale)));
            } else {
                drag.w = Math.max(80, Math.min(300, Math.round((mx + grabX) / drag.scale)));
                drag.h = Math.max(40, Math.min(300, Math.round((my + grabY) / drag.scale)));
            }
            changed(drag);
        }
    }

    public void release() {
        if (dragMode != 0) { dragMode = 0; drag = null; save(); }
    }

    public void scroll(int mx, int my, double delta) {
        int d = delta > 0 ? -1 : 1;
        if (!win.collapsed && mx >= win.x && mx < win.x + win.w && my >= win.y && my < win.y + win.h) {
            if (mx < win.x + LIST + 3) listScroll = Math.max(0, Math.min(maxListScroll, listScroll + d));
            else scroll = Math.max(0, Math.min(maxScroll, scroll + d * 2));
            return;
        }
        for (int i = widgetBoxes.size() - 1; i >= 0; i--) {
            int[] b = widgetBoxes.get(i);
            if (mx >= b[0] && mx < b[0] + b[2] && my >= b[1] && my < b[1] + b[3]) {
                Note n = widgetNotes.get(i);
                widgetScroll.put(n, Math.max(0, widgetScroll.getOrDefault(n, 0) + d));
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
