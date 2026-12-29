package dev.goalpulse;

/** A single choice controls Today, the mood gallery and both hourly notification cards. */
enum Companion {
    DOOM("Doctor Doom", Doom.NAMES, Doom.LINES, Doom.COLORS, Doom.SHADOWS, Doom.ALERTS),
    VOLDEMORT("Lord Voldemort", Voldemort.NAMES, Voldemort.LINES, Voldemort.COLORS,
            Voldemort.SHADOWS, Voldemort.ALERTS);

    final String title;
    final String[] names, lines, alerts;
    final int[] colors, shadows;

    Companion(String title, String[] names, String[] lines, int[] colors, int[] shadows, String[] alerts) {
        this.title=title;
        this.names=names;
        this.lines=lines;
        this.colors=colors;
        this.shadows=shadows;
        this.alerts=alerts;
    }

    String today(FocusDay day) {
        return this==VOLDEMORT ? Voldemort.today(day) : lines[day.mood];
    }

    String cue(FocusDay day) {
        return this==VOLDEMORT ? Voldemort.cue(day) : Doom.cue(day);
    }

    int progressMood(FocusDay day) {
        if (this==DOOM) return Doom.progressMood(day);
        if (!day.pending) return day.mood;
        if (day.streak>=3) return day.mood==9 ? 10 : 9;
        if (day.streak>0) return day.mood==7 ? 8 : 7;
        if (day.missed>0) return day.mood==2 ? 3 : 2;
        return day.mood==1 ? 0 : 1;
    }
}
