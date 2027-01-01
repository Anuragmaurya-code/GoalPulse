package dev.goalpulse;

/** A 20:9 lock screen has 984 design pixels between the small clock and notifications. */
final class ReportLayout {
    static final int WIDTH=1080, HEIGHT=984, LIMIT=6;
    static final int FIRST=150, HISTORY=264;
    final float scale, left, top;
    final int history, stats;

    ReportLayout(int width,int height,boolean hourly) {
        scale=Math.min(width/(float)WIDTH,height*.41f/HEIGHT);
        left=(width-WIDTH*scale)/2;
        top=height*.18f;
        stats=HEIGHT-(hourly?129:0);
        history=stats-HISTORY;
    }

    int rowHeight(int count) {
        int available=history-FIRST-(count>LIMIT?52:16);
        return available/Math.max(1,Math.min(LIMIT,count));
    }
}
