package dev.goalpulse;

/** The numerical order is shared by the vector scenes, gallery and alert portraits. */
final class Doom {
    static final String[] NAMES={"On the throne","Watching","Suspicious","Impatient","Facepalm","Fuming",
            "Thunderstruck","Planning","Determined","Proud","Victorious","Coffee break"};
    static final String[] LINES={"Own this day.","I’m watching.","Lost an hour?","Clock’s ticking.",
            "Seriously?","Enough excuses.","Time to reset.","Make a plan.","Keep going.",
            "Crown earned.","Victory!","Take a breath."};
    static final int[] COLORS={0xff62ff9a,0xff7ffff1,0xffcfadff,0xffffc055,0xff95c8ff,0xffff825a,
            0xffc3a0ff,0xff57e3ff,0xffa2ff76,0xffffce57,0xffffe678,0xff7ee9cb};
    static final int[] SHADOWS={0xff052c1d,0xff092d33,0xff261833,0xff392511,0xff0f2240,0xff440d0d,
            0xff261342,0xff04263c,0xff153119,0xff332509,0xff27220b,0xff07302c};
    static final String[] ALERTS={
        "Rise and log the hour", "Doom requests a report", "An hour went missing", "My watch works. Yours?",
        "That hour had potential", "Revenge on the next hour?", "The comeback starts now",
        "What did you build?", "Keep the momentum", "A streak worthy of Doom",
        "A victory worth recording", "Coffee and a check-in"
    };
    // Eleven follow-ups as the hour slips by.
    // Each row has two lines so consecutive hours have different voices.
    private static final int[] RETRY_FACES={8,1,2,7,3,11,0,4,5,6,3};
    private static final String[][] RETRIES={
        {"One tap to get started", "Ready to log that hour?"},
        {"Doom awaits your report", "I saved your place"},
        {"Has anyone seen this hour?", "Did the clock eat your log?"},
        {"Just pick an activity", "Your notes can wait"},
        {"My watch keeps blinking", "The clock filed a complaint"},
        {"My coffee went cold", "Even my coffee checked in"},
        {"The throne can wait. Can you?", "The council has one question"},
        {"A riveting blank entry", "That’s quite a long pause"},
        {"Even Doom does paperwork", "I’ve conquered smaller delays"},
        {"No time for a monologue", "The clock is winning"},
        {"Five minutes. Plot twist?", "Last call before the bell"}
    };

    static int retryFace(int attempt) { return RETRY_FACES[attempt-1]; }
    static String retryTitle(FocusDay day,int attempt) {
        String[] lines=RETRIES[attempt-1];
        return lines[(day.date.getDayOfYear()+day.hour)%lines.length];
    }
    private static final String[] PROMPTS={
        "What moved you closer?", "What took most of your hour?", "One hour, one honest answer.",
        "Your future self wants an update.", "What did you get done?", "Where did that hour go?",
        "Even a small step counts.", "Give the hour a name.", "What’s worth remembering?",
        "How did you spend it?", "Any wins to record?", "What did you learn?",
        "Progress or a pit stop?", "What took your attention?", "What went well?",
        "A quick check-in before bed.", "One last hour to log."
    };
    static int progressMood(FocusDay d) {
        if (!d.pending) return d.mood;
        if (d.streak>=3) return d.mood==9?10:9;
        if (d.streak>0) return d.mood==8?7:8;
        if (d.missed>0) return d.mood==3?2:3;
        return d.mood==1?0:1;
    }
    static String prompt(FocusDay day) {
        int i=Math.floorMod(day.date.getDayOfYear()+day.hour-FocusDay.FIRST,PROMPTS.length);
        return day.goal+" · "+FocusDay.range(day.hour)+"\n"+PROMPTS[i];
    }
    static String cue(FocusDay d) {
        if (d.due==0) return "Start at 7 AM";
        if (d.mood==10 && d.hour==23 && d.open==0) return "Day complete!";
        if (!d.pending && d.streak>=2) return d.streak+" in a row!";
        if (d.pending && d.streak>=2 && d.missed==0) return "Keep the streak.";
        if (d.missed>0 && d.pending && d.mood!=5 && d.mood!=6) return d.missed+" missed";
        return LINES[d.mood];
    }
}
