package dev.goalpulse;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The preview and lock screen share one layout in 1,000-unit portrait coordinates. */
final class Board {
    interface Surface {
        void background(int a, int b);
        void box(float x, float y, float w, float h, float radius, int color);
        void line(float x, float y, float x2, float y2, float width, int color);
        void arc(float x, float y, float radius, float start, float sweep, float width, int color);
        void wave(float y, float bend, float slope, float width, int color);
        float measure(String value, float size, boolean bold);
        void text(String value, float x, float baseline, float size, boolean bold, int color);
    }

    static final String[] THEMES = {"Lagoon", "Iris", "Ember"};
    private static final int[][] COLORS = {
            {0xff0d2431, 0xff071118, 0xff86ebca, 0xff26525c},
            {0xff271e45, 0xff0d1022, 0xffd5beff, 0xff503e7a},
            {0xff391e24, 0xff151019, 0xffffb393, 0xff814536}
    };
    private static final int WHITE = 0xfff2f7fa, MUTED = 0xffa7b7c3, PENDING = 0xffffbf82;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH);

    static final class Row {
        final String title, detail;
        final boolean done;
        Row(String title, String detail, boolean done) {
            this.title = title;
            this.detail = detail;
            this.done = done;
        }
    }
    final List<Row> rows = new ArrayList<>();
    final LocalDateTime now;
    final int theme, position;

    Board(LocalDateTime now, int theme, int position) {
        this.now = now;
        this.theme = theme;
        this.position = position;
    }

    String signature() {
        StringBuilder out = new StringBuilder(now.toLocalDate() + "|" + now.getHour() + "|" + theme + "|" + position);
        for (Row row : rows) out.append('|').append(row.title.length()).append(':').append(row.title)
                .append('|').append(row.done).append('|').append(row.detail);
        return out.toString();
    }

    private static void right(Surface s, String t, float x, float y, float size, boolean bold, int color) {
        s.text(t, x - s.measure(t, size, bold), y, size, bold, color);
    }

    private static void fit(Surface s, String text, float x, float y, float width, float size) {
        float measured = s.measure(text, size, true);
        if (measured > width) size = Math.max(31, size * width / measured);
        String t = text;
        while (t.length() > 0 && s.measure(t + (t.equals(text) ? "" : "…"), size, true) > width) {
            t = t.substring(0, t.offsetByCodePoints(t.length(), -1));
        }
        s.text(t.equals(text) ? text : t + "…", x, y, size, true, WHITE);
    }

    void draw(Surface s, float h) {
        int[] palette = COLORS[theme];
        int accent = palette[2];
        int n = rows.size(), complete = 0;
        for (Row row : rows) if (row.done) complete++;
        s.background(palette[0], palette[1]);
        // A quiet upper area leaves room for the system clock.
        for (int i = 0; i < 16; i++) {
            s.wave(32 + i * 12, 156 + i * 6, -85, 2.1f, 0x1cffffff);
        }
        float phase = (float)Math.sin((now.getHour() - 6) * Math.PI / 12);
        for (int i = 0; i < 29; i++) {
            s.wave(h - 230 + i * 11, -150 + phase * 60 + i * 8, -50 + i * 4,
                    2.4f, (palette[3] & 0x00ffffff) | 0x99000000);
        }
        float step = Math.min(176, (h * .57f - 275) / Math.max(n, 1));
        float total = 255 + step * Math.max(n, 1);
        float center = h * (.54f + position * .083f);
        float top = Math.max(h * .205f, Math.min(center - total / 2, h * .84f - total));
        s.text(now.format(DATE).toUpperCase(Locale.ENGLISH), 78, top + 28, 31, true, accent);
        s.text("Today’s focus", 74, top + 113, 74, true, WHITE);
        if (n != 0) {
            s.arc(865, top + 65, 60, 0, 360, 9, 0x29ffffff);
            if (complete > 0) s.arc(865, top + 65, 60, -90, 360f * complete / n, 9, accent);
            String count = complete + "/" + n;
            s.text(count, 865 - s.measure(count, 35, true) / 2, top + 77, 35, true, WHITE);
        }
        float y = top + 167;
        if (n == 0) {
            s.text("No pinned goals today", 78, y + 76, 46, false, MUTED);
            y += step;
        }
        for (Row row : rows) {
            float height = step - Math.min(18, step * .10f);
            float cy = y + height / 2;
            s.box(68, y, 864, height, Math.min(34, height / 3), row.done ? 0x16c7ffe5 : 0x12ffffff);
            int tint = row.done ? accent : PENDING;
            float r = Math.min(23, height * .24f);
            s.arc(126, cy, r, 0, 360, 5, tint);
            if (row.done) {
                s.line(126 - r * .46f, cy, 124, cy + r * .32f, 5, tint);
                s.line(124, cy + r * .32f, 126 + r * .5f, cy - r * .32f, 5, tint);
            }
            boolean expanded = height >= 125;
            float size = Math.min(52, height * .50f);
            fit(s, row.title, 181, cy + (expanded ? -2 : size * .34f), 518, size);
            if (expanded) s.text(row.detail, 182, cy + 45, 30, false, MUTED);
            right(s, row.done ? "DONE" : "UNDONE", 893, cy + 11, 32, true, tint);
            y += step;
        }
        s.text("Updated " + now.format(Goal.CLOCK), 78, y + 44, 30, false, MUTED);
        for (int i = 0; i < 24; i++) {
            float x = 554 + i * 15.5f;
            float r = now.getHour() == i ? 7 : 4.2f;
            s.box(x - r, y + 33 - r, 2 * r, 2 * r, r, i <= now.getHour() ? accent : 0x42ffffff);
        }
    }
}
