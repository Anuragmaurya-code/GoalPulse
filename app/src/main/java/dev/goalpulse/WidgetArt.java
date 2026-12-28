package dev.goalpulse;

/** All coordinates use a height of 400 units. The mascot, count and goal label share one canvas. */
final class WidgetArt {
    interface Surface {
        void background(int start, int end, float radius);
        void disc(float x, float y, float r, int color);
        void line(float x, float y, float dx, float dy, float stroke, int color);
        void ring(float x, float y, float radius, float sweep, float stroke, int color);
        void star(float x, float y, float r, int color);
        void sprite(int index, float x, float y, float size);
        float measure(String value, float size, boolean bold);
        void text(String value, float x, float baseline, float size, boolean bold, int color);
    }

    // Each row has a distinct sky, foreground and accent colour.
    static final int[][] PALETTES = {
            {0x1258bc, 0x38adff, 0xffee91}, {0x00655e, 0x0bd1a8, 0xddff7f},
            {0x6235aa, 0xc275ef, 0xffda74}, {0x9c270e, 0xff8638, 0xffef82},
            {0x272487, 0x5e8bff, 0x8cf2ff}, {0x9b194b, 0xfd5173, 0xffb4dc},
            {0x08336d, 0x13b8df, 0xbdfbff}, {0x811560, 0xf0458a, 0xffe899},
            {0x12336d, 0x397cbd, 0x85ddff}, {0x7d0c1f, 0xf9541d, 0xffc12e},
            {0x23104d, 0x6853be, 0xffda8a}, {0x6f1c14, 0xff6625, 0xffed91},
            {0x90540d, 0xecab19, 0xffea74}, {0x112455, 0x5954c6, 0x99eaff},
            {0x006556, 0x37c69b, 0xc8ffe9}, {0x096251, 0x19b884, 0xffec6b}
    };
    // Source rectangle per cell in the 1254 x 1254 transparent atlas.
    static final int[][] FRAMES = {
            {0,0,312,313}, {317,1,627,313}, {637,0,934,312}, {940,0,1254,312},
            {8,319,313,624}, {318,318,622,621}, {627,316,937,623}, {940,317,1254,622},
            {0,637,311,935}, {315,626,624,937}, {626,628,932,937}, {938,629,1254,931},
            {5,946,316,1254}, {328,941,631,1254}, {636,943,936,1254}, {943,941,1254,1254}
    };
    private static final int WHITE = 0xffffffff;

    static void draw(Surface s, WidgetState state, float w) {
        int face = state.face;
        int[] palette = PALETTES[face];
        int accent = 0xff000000 | palette[2];
        boolean wide = w >= 625;
        float cx = wide ? (w - 345) / 2 : w / 2;
        float artX = wide ? w - 173 : w / 2;
        float size = wide ? 348 : 265;
        float artY = wide ? 65 : 154;
        s.background(0xff000000 | palette[0], 0xff000000 | palette[1], 54);
        s.disc(artX, 366, size * .70f, 0x10ffffff);
        s.disc(artX, 366, size * .59f, 0x1effffff);
        scene(s, face, w, artX, size, wide, accent);
        s.sprite(face, artX - size / 2, artY, size);
        float maxWidth = wide ? w - 395 : w - 40;
        float head = wide ? 199 : 84;
        float font = fit(s, state.headline, maxWidth - 62, wide ? 81 : 74, true);
        float group = s.measure(state.headline, font, true) + 62;
        float left = cx - group / 2;
        float mid = head - font * .355f;
        s.ring(left + 22, mid, 21, 360, 7, 0x55ffffff);
        if (state.total > 0 && state.remaining < state.total) {
            s.ring(left + 22, mid, 21, 360f * (state.total - state.remaining) / state.total, 7, accent);
        }
        if (state.remaining == 0) {
            s.line(left + 13, mid, 7, 7, 5, WHITE);
            s.line(left + 20, mid + 7, 13, -14, 5, WHITE);
        } else {
            s.line(left + 22, mid - 10, 0, 10, 5, accent);
            s.disc(left + 22, mid + 9, 2.8f, accent);
        }
        s.text(state.headline, left + 62, head, font, true, WHITE);
        float detailSize = Math.max(31, fit(s, state.detail, maxWidth, wide ? 44 : 38, false));
        String detail = shorten(s, state.detail, maxWidth, detailSize);
        float textW = s.measure(detail, detailSize, false);
        s.text(detail, cx - textW / 2, wide ? 262 : 135, detailSize, false, 0xfffbffff);
    }

    private static float fit(Surface s, String value, float max, float size, boolean bold) {
        float width = s.measure(value, size, bold);
        return width > max ? size * max / width : size;
    }

    private static String shorten(Surface s, String value, float max, float size) {
        if (s.measure(value, size, false) <= max) return value;
        int i = value.length();
        while (i > 0) {
            i = value.offsetByCodePoints(i, -1);
            String ellipsis = value.substring(0, i) + "…";
            if (s.measure(ellipsis, size, false) <= max) return ellipsis;
        }
        return "…";
    }

    private static void scene(Surface s, int face, float w, float artX, float size, boolean wide, int accent) {
        int light = 0x9affffff;
        float side = size * .53f;
        float startY = wide ? 55 : 175;
        for (int i = 0; i < 12; i++) {
            float x = artX + ((i % 2 == 0) ? -1 : 1) * (side + (i * 23 % 57) - 15);
            float y = startY + (i * 59 + 13 * face) % (wide ? 315 : 230);
            if (face == 6 || face == 8 || face == 4) {
                s.line(x, y, -8, 18, 5, 0x6bcdffff);
                if (i % 3 == 0) s.disc(x + 14, y - 20, 4, light);
            } else if (face == 3 || face == 7 || face == 11 || face == 1) {
                s.line(x, y, (x - artX) * .16f, (y - 298) * .16f, 7, 0x55ffffff);
            } else if (face == 15 || face == 9 || face == 5) {
                s.line(x, y, 7, i % 3 == 0 ? 10 : -10, 8, i % 3 == 0 ? accent : 0x9cffffff);
            } else {
                s.disc(x, y, (i % 4) + 2.2f, light);
            }
        }
        if (face == 13 || face == 10) {
            s.disc(artX - side + 5, startY + 27, 23, accent);
            s.disc(artX - side + 14, startY + 18, 20, 0xff574cae);
        } else {
            s.star(artX - side, startY + 37, 15, accent);
        }
        s.star(Math.min(w - 25, artX + side), startY + 80, 12, WHITE);
        if (face == 6) for (int i = 0; i < 12; i++)
            s.disc(i * w / 10, 415, 38 + i * 23 % 27, 0xb0e0ffff);
        if (face == 9) for (int i = 0; i < 12; i++)
            s.disc(i * w / 10, 436, 55 + i * 37 % 68, 0x83ffad13);
    }
}
