package dev.goalpulse;

/** Each mode has one local message per rotation slot. See README for the archived post sources. */
enum WidgetStyle {
    DOOM("Doctor Doom", "Doomsday", new String[]{
            "Set the plan.", "Take control.", "Begin the work.", "One move now.", "The clock runs.",
            "No more delays.", "Keep your word.", "Silence the noise.", "Time to act.", "Make your move.",
            "No loose ends.", "See it through.", "The hour is here.", "Finish the job."
    }),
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

    String message(int slot) {
        if (slot >= WidgetState.CALM) return "";
        String text = messages[slot];
        return this == KANYE ? "“" + text + "”" : text;
    }
}
