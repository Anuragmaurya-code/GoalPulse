package dev.goalpulse;

/** Row-major order of the 4 × 3 portrait sheet. FocusDay supplies the same state as Doom. */
final class Voldemort {
    // Fixed bounds of the bundled sheet. Inset the tiles to keep neighbouring panels out.
    static final int TILE=362, SIZE=356;
    static int left(int mood) { return mood%4*TILE+3; }
    static int top(int mood) { return mood/4*TILE+1; }

    static final String[] NAMES={
        "Wand at the ready", "You. Yes, you.", "Suspicious", "Out of patience",
        "Facepalm", "Fuming", "Falling to pieces", "Plotting",
        "Locked in", "Royally pleased", "Triumphant", "Tea break"
    };
    static final String[] LINES={
        "Wand ready. You?", "I see you.", "A vanishing act?", "Tick. Tock.",
        "Oh, brilliant.", "Time to strike.", "Rebuild. One step.", "A cunning plan.",
        "Stay dangerous.", "Crown secured.", "I knew it.", "Tea. Finally."
    };
    static final int[] COLORS={
        0xff49f4ad,0xff72e1ff,0xffe2aeff,0xffffca63,0xff99caff,0xffff8a59,
        0xffd29aff,0xff6ff2d6,0xffb5f460,0xffffd456,0xffffe583,0xff83e2d5
    };
    static final int[] SHADOWS={
        0xff003626,0xff062f3e,0xff2d183b,0xff382510,0xff102943,0xff40150a,
        0xff301346,0xff05342e,0xff1c3009,0xff372507,0xff05311e,0xff052d32
    };
    static final String[] ALERTS={
        "Voldemort summons your log", "You. Yes, you. Report.",
        "Did that hour turn invisible?", "The sand is getting impatient",
        "That was the plan?", "Let’s steal the next hour back",
        "I fell apart. You can regroup.", "Even I kept a diary",
        "One spell at a time", "A streak fit for a Dark Lord",
        "I almost applauded", "Tea first. Then the log."
    };

    private static final String[] ALTERNATE={
        "Shall we make ambition visible?", "My wand points to the log",
        "Curious. A gap in the record.", "Time has no loyalty",
        "A bold use of sixty minutes", "Give me five minutes of focus",
        "Reassemble. One small step.", "How did the plot advance?",
        "Focus looks good on you", "Defend the crown",
        "A suspicious amount of progress", "The kettle can wait"
    };
    static String opening(FocusDay day) {
        int turn=day.hour+day.date.getDayOfYear();
        return (turn%2==0 ? ALERTS : ALTERNATE)[day.mood];
    }

    // Independent goals have 14 shuffled prompts. Reserve the crown and victory for completion.
    static final String[] GOAL_LINES={
        "Wand ready. You?", "You. Get to it.", "Still plotting?", "Tick. Tock.", "Oh, brilliant.",
        "Ten minutes. Go.", "One small step.", "Less plotting.", "Cast the spell.", "Tea can wait.",
        "Finish the deed.", "No more tricks.", "Time is mortal.", "Seal the deal."
    };
    private static final int[] GOAL_FACES={0,1,2,3,4,5,6,7,8,11,1,2,3,8};
    static int checklistMood(Checklist tasks) {
        return tasks.done==0 ? 0 : tasks.mood();
    }

    static int goalFace(int slot) {
        if (slot==WidgetState.VICTORY) return 10;
        if (slot==WidgetState.CALM) return 11;
        return GOAL_FACES[slot];
    }

    // The first alert uses the day's mood. Each subsequent time window gets a new line.
    private static final int[] RETRY_FACES={1,7,2,8,3,11,0,4,5,6,3};
    private static final String[][] RETRIES={
        {"I pointed. You were to tap.", "You have been summoned. Again."},
        {"Even my diary wrote back", "A blank page. How original."},
        {"An invisibility cloak for logs?", "Has your hour gone into hiding?"},
        {"One tap. Save the theatrics.", "I brought a wand. Bring a thumb."},
        {"The sand refuses to wait", "I can hear the hourglass sigh"},
        {"My tea just went cold", "A sip for me. A log for you."},
        {"Must I summon a quill?", "I cast a spell. You pick a task."},
        {"A masterpiece of blank space", "Still rehearsing the tap?"},
        {"I split my soul. Split the task.", "The clock dares you to act"},
        {"I’m literally falling apart", "Hold it together. One entry."},
        {"Five minutes. Beat the sand.", "Last call for this hour"}
    };
    static int retryFace(FocusDay day,int attempt) {
        int face=RETRY_FACES[attempt-1];
        return attempt==1 && face==day.mood ? 0 : face;
    }
    static String retryTitle(FocusDay day,int attempt) {
        String[] pair=RETRIES[attempt-1];
        return pair[(day.date.getDayOfYear()+day.hour)%pair.length];
    }

    private static final String[] JOB_STEPS={
        "Open one job posting. Send the application.",
        "Solve one DSA problem. Explain the trade-off aloud.",
        "Rewrite one résumé bullet with a result.",
        "Pitch your last project in sixty seconds.",
        "Draw one API and its failure cases.",
        "Send one message asking for a referral.",
        "Explain one Spring Boot concept without notes.",
        "Practise one interview answer out loud."
    };
    private static final String[] STEPS={
        "Pick one small task. Give it five minutes.",
        "Write down the next step. Do the first part.",
        "Choose one distraction to close. Then begin.",
        "Set a ten-minute timer for your goal.",
        "Finish one thing you started.",
        "Make the next step small enough to start now."
    };

    static String nextStep(FocusDay day) {
        if (day.hour>=22) return "Choose one small step for tomorrow.";
        String[] pool=FocusDay.Choice.key(day.goal).equals("job switch") ? JOB_STEPS : STEPS;
        return pool[Math.floorMod(day.date.getDayOfYear()+day.hour,pool.length)];
    }
    static String prompt(FocusDay day,int attempt) {
        String question=attempt==0 ? "What did you do?" : "Pick the main activity. Notes are optional.";
        String intro=day.goal+" · "+FocusDay.range(day.hour)+"\n"+question;
        if (day.missed>0 && attempt%3==2) return intro+" Then fill one earlier gap.";
        // Keep one concrete action for the hour even as the reminder's joke changes.
        return intro+"\nNext move · "+nextStep(day);
    }
    static String cue(FocusDay day) {
        if (day.due==0) return "I rise at 7.";
        if (day.hour==FocusDay.LAST && day.open==0) return "Diary sealed.";
        if (day.streak>=3) return day.streak+(day.mood==10?" straight. Bravo.":" in a row!");
        return LINES[day.mood];
    }
    static String today(FocusDay day) {
        if (day.due==0) return "My tea is steeping. Pick your first move.";
        if (day.hour==FocusDay.LAST && day.open==0) return "Every hour accounted for. I’m almost impressed.";
        if (day.pending && day.missed>0 && day.mood!=5 && day.mood!=6)
            return LINES[day.mood]+" Log this hour first.";
        if (day.streak>=3) return day.streak+" productive hours in a row. I may have to applaud.";
        if (day.streak==2) return "Two in a row. The plot thickens.";
        switch(day.mood) {
            case 4: return "A wasted hour. How mortal. Start with five minutes.";
            case 5: case 6: return "Even I made a comeback. Pick one small task.";
            case 11: return "Personal time counts. Even I take tea.";
            default: return !day.pending && day.missed>0
                    ? "One entry down. Let’s fill another gap." : LINES[day.mood];
        }
    }
}
