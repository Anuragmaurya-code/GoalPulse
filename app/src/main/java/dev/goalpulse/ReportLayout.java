package dev.goalpulse;

/** Coordinates for the band between the lock clock/weather and the notification stack. */
final class ReportLayout {
    static final int WIDTH=1080, HEIGHT=672;
    private static final int CARD_PADDING=78, PLAN_HEADER=59, DONE_HEADER=53, FOOTER=129;
    final float scale, left, top;
    final int textBudget;

    ReportLayout(int width,int height,boolean hourly) {
        scale=Math.min(width/(float)WIDTH, height*.28f/HEIGHT);
        left=(width-WIDTH*scale)/2;
        top=height*.45f-HEIGHT*scale/2;
        textBudget=HEIGHT-CARD_PADDING-PLAN_HEADER-DONE_HEADER-(hourly?FOOTER:0);
    }

    // Share spare space between sections after measuring the actual text. Short
    // entries stay near the clock, while multi-line goals can use the entire band.
    static final class Rows {
        final int first, cardBottom, plan, done, stats;
        Rows(int extra,int firstHeight,int planHeight,int doneHeight) {
            int gap=Math.min(24,Math.max(0,extra)/5);
            first=55+gap;
            cardBottom=CARD_PADDING+firstHeight+2*gap;
            plan=cardBottom+PLAN_HEADER+gap;
            done=plan+planHeight+DONE_HEADER+gap;
            stats=done+doneHeight+gap;
        }
    }

    Rows arrange(int first,int plan,int done) {
        return new Rows(textBudget-first-plan-done,first,plan,done);
    }
}
