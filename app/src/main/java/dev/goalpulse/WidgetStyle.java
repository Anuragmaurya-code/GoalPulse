package dev.goalpulse;

/** Each mode has one local message per rotation slot. See README for the archived post sources. */
enum WidgetStyle {
    DOOM(Companion.DOOM.title, "Doomsday", new String[]{
            "Own this day.","I’m watching.","Lost an hour?","Clock’s ticking.","Seriously?",
            "Enough excuses.","Time to reset.","Make a plan.","Keep going.","Keep your crown.",
            "Win the hour.","Take a breath.","One more move.","Finish strong."
    }),
    VOLDEMORT(Companion.VOLDEMORT.title, "Dark Lord", Voldemort.GOAL_LINES),
    KOHLI("Virat Kohli", "Chase", new String[]{
            "First ball. Focus.", "Find your rhythm.", "Trust the practice.", "Play it straight.", "Stay at the crease.",
            "Keep it moving.", "Run the single.", "Win this over.", "Back yourself.", "Hold your nerve.",
            "Finish the chase.", "One ball at a time.", "Close it out.", "Last over. Focus."
    }),
    KANYE("Kanye West", "Posts", new String[]{
            "distraction is the enemy of vision", "Follow your own vision.", "energy is contagious",
            "You have the best ideas.", "Remove worry", "The world is our office", "Don’t follow crowds.",
            "question everything", "trend is always late", "Do things you love", "get past the past",
            "protect your ability to create", "Just be still", "the blinders are off"
    }),
    TERMINAL("Terminal", "Minimal", new String[]{
            "Start a session.", "Pick one task.", "Set a timer.", "Start small.", "Clear the noise.",
            "Stay on task.", "Make it count.", "Focus for 5 min.", "Keep going.", "Check your list.",
            "Wrap up.", "One last push.", "Close the loop.", "Finish strong."
    });

    final String title, subtitle;
    private final String[] messages;
    WidgetStyle(String title, String subtitle, String[] messages) {
        this.title = title;
        this.subtitle = subtitle;
        this.messages = messages;
    }

    static WidgetStyle from(String pref) {
        for (WidgetStyle style : values()) if (style.name().equals(pref)) return style;
        return DOOM;
    }

    // Portrait-only styles keep the original hourly companion.
    Companion companion() {
        return this==VOLDEMORT ? Companion.VOLDEMORT : Companion.DOOM;
    }

    boolean hasGallery() { return this==DOOM || this==VOLDEMORT; }

    boolean matchesLauncher(boolean enabled) { return enabled && this==VOLDEMORT; }

    // Some launchers frame even an adaptive shortcut. A one-cell widget skips that frame.
    boolean portraitOnly(int widthDp) {
        return this == VOLDEMORT && widthDp > 0 && widthDp < 90;
    }

    String message(int slot) {
        if (slot >= WidgetState.CALM) return "";
        String text = messages[slot];
        return this == KANYE ? "“" + text + "”" : text;
    }
}
