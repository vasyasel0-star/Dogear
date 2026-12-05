package dogear.core;

public final class Theme {
    private Theme() {}
    public static final int LEATHER = 0xFF7A4A2B, LEATHER_DARK = 0xFF4A2A17, LEATHER_LIGHT = 0xFF8E5A36,
            GOLD = 0xFFE0B65C, CREAM = 0xFFFFF0CF, PAPER = 0xFFF6EBCF, PAPER_EDGE = 0xFFD9C79E,
            RULE = 0x30805A30, BUTTON = 0xFFE8D6AC, HOVER = 0xFFD9BF88, SELECT = 0xFFEAD7A8,
            TEXT = 0xFF3A2818, FADED = 0xFF9A8461, ACCENT = 0xFF9C3B2E, DANGER = 0xFFB3291E;
    /** Цвета обложки: основной, тёмный, светлый. */
    public static final int[][] COVERS = {
            {0xFF7A4A2B, 0xFF4A2A17, 0xFF8E5A36}, {0xFF3F5F8F, 0xFF22364F, 0xFF5075A8},
            {0xFF3F7A4A, 0xFF234A2B, 0xFF55935F}, {0xFF8A3A3A, 0xFF551F1F, 0xFFA84E4E},
            {0xFF5A4A7A, 0xFF352A4D, 0xFF73619A}, {0xFF3A3A3F, 0xFF1E1E22, 0xFF55555C}};
    public static int cover;
    public static int leather() { return COVERS[cover][0]; }
    public static int dark() { return COVERS[cover][1]; }
    public static int light() { return COVERS[cover][2]; }
    public static final int[] TABS = {0xFFB8433A, 0xFF35719E, 0xFF4C8548, 0xFFC08A22, 0xFF78508F};
    public static final int[] PRIORITY = {0x00000000, 0xFF4C9A48, 0xFFE09A18, 0xFFC9362B};
}
