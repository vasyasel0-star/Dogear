package dogear.core;

import com.google.gson.Gson;
import java.io.IOException;
import java.nio.file.*;

/** Положение и размер книжки, общие для всех миров. */
class Window {
    int x = 10000, y = 20, w = 250, h = 190;
    boolean collapsed;
    private transient Path file;
    private transient boolean dirty;

    static Window load(Path file) {
        Window win = null;
        try {
            if (Files.exists(file)) win = new Gson().fromJson(Files.readString(file), Window.class);
        } catch (Exception ignored) { }
        if (win == null) win = new Window();
        win.file = file;
        return win;
    }

    /** Не даёт окну уехать за экран. */
    void fit(int sw, int sh) {
        w = Math.max(190, Math.min(w, Math.max(190, sw - 8)));
        h = Math.max(120, Math.min(h, Math.max(120, sh - 8)));
        x = Math.max(2, Math.min(x, sw - w - 4));
        y = Math.max(2, Math.min(y, sh - (collapsed ? 15 : h) - 4));
    }

    void touch() { dirty = true; }

    void save() {
        if (!dirty) return;
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, new Gson().toJson(this));
            dirty = false;
        } catch (IOException e) {
            System.err.println("[Dogear] cannot save window: " + e);
        }
    }
}
