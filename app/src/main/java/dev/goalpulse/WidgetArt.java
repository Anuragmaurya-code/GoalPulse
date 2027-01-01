package dev.goalpulse;

/** The launcher, in-app previews and desktop checks all use this 300-unit layout. */
final class WidgetArt {
    interface Surface {
        void background(int start, int end, float radius);
        void disc(float x, float y, float r, int color);
        void line(float x, float y, float dx, float dy, float stroke, int color);
        void poly(int color, float... points);
        void portrait(WidgetStyle style, int index, float x, float size);
        float measure(String value, float size, boolean bold);
        void text(String value, float x, float baseline, float size, boolean bold, int color);
    }

    private static final int WHITE = 0xfff6fff9;
    private static final int GREEN = 0xff72ff92;
    static final int HEIGHT = 300;

    static void draw(Surface s, WidgetState state, float w) {
        boolean done = state.remaining == 0;
        int face = state.face;
        boolean urgent = face >= 10 && !done;
        int accent = done ? GREEN : state.style == WidgetStyle.KOHLI ? 0xff95caff :
                state.style == WidgetStyle.KANYE ? 0xffffc168 : GREEN;
        if (urgent) accent = state.style == WidgetStyle.DOOM ? 0xffff945e : 0xffffbc70;
        int shade = state.style == WidgetStyle.KOHLI ? 0xff09182b :
                state.style == WidgetStyle.KANYE ? 0xff1d1710 : 0xff071e14;
        boolean expressive=state.style.hasGallery();
        if (expressive) accent=state.style.companion().colors[state.mood];
        s.background(expressive?state.style.companion().shadows[state.mood]:done ? 0xff0b2518 : shade, 0xff000000, 46);
        float side = Math.min(289, w * .47f);
        boolean terminal = state.style == WidgetStyle.TERMINAL;
        if (terminal) {
            side = Math.min(190, w * .32f);
            grid(s,w,side,accent,state);
        } else if (state.style == WidgetStyle.DOOM) {
            Mask.draw(s,w,side,state.mood);
        } else if (state.style==WidgetStyle.VOLDEMORT) {
            s.portrait(state.style,state.mood,w-side,side);
        } else {
            int column = done && state.total != 0 ? 2 : urgent || (face < 10 && face % 2 == 1) ? 1 : 0;
            s.portrait(state.style,column + (state.style == WidgetStyle.KANYE ? 3 : 0), w - side, side);
        }

        boolean compact=w<495;
        float left = compact?22:37, max = w - side - left + (terminal ? -6 : 15);
        if (expressive) max-=22;
        if (state.checklist!=null) {
            boolean wizard=state.style==WidgetStyle.VOLDEMORT;
            int tint=done?0xffffd17d:wizard?0xff79f2c2:GREEN;
            s.text(state.headline,left,64,fit(s,state.headline,max,50,true),true,wizard?0xfff6d797:tint);
            float length=max-4;
            s.line(left,87,length,0,7,0x44d6f5e3);
            float completed=(state.total-state.remaining)/(float)state.total;
            if (completed>0) s.line(left,87,length*completed,0,7,tint);
            String title=done?"Mission complete":state.canComplete()?state.detail:"Open Today";
            wrapped(s,title,left,143,max,41,state.canComplete()?2:3);
            if (state.canComplete()) {
                float span=Math.min(max,w*.50f-left);
                float font=fit(s,"Complete",span-41,36,true);
                if (wizard) s.line(left+12,236,span-26,0,54,0xe0164638);
                s.disc(left+13,236,14,tint);
                s.line(left+7,236,5,5,3,0xff092116);
                s.line(left+12,241,8,-10,3,0xff092116);
                s.text("Complete",left+37,236+font*.34f,font,true,tint);
            }
            return;
        }
        boolean hasTitle = !state.detail.isEmpty();
        if (!done) {
            String n = String.valueOf(state.remaining);
            float titleWidth=compact && side<187 && !terminal ? w-left*2 : max;
            float numeric = Math.min(91, fit(s,n,titleWidth*.59f,91,true));
            s.text(n,left-2,97,numeric,true,accent);
            float x = left + s.measure(n,numeric,true) + 12;
            float label = fit(s,"LEFT",titleWidth+left-x,39,true);
            String units=expressive && state.day!=null?"OPEN":"LEFT";
            s.text(units,x,95,fit(s,units,titleWidth+left-x,label,true),true,WHITE);
            if (hasTitle) {
                float size=compact?Math.max(22,fit(s,state.detail,max,34,true)):39;
                String name = shorten(s,state.detail,max,size,true);
                s.text(name,left,151,size,true,WHITE);
            }
            wrapped(s,state.message,left,hasTitle ? 196 : 167,max,hasTitle ? 34 : 42,hasTitle ? 2 : 3);
        } else if (expressive && state.day!=null) {
            s.text(state.headline,left,95,fit(s,state.headline,max,68,true),true,accent);
            float size=compact?Math.max(22,fit(s,state.detail,max,34,true)):35;
            s.text(shorten(s,state.detail,max,size,true),left,149,size,true,WHITE);
            wrapped(s,state.message,left,196,max,34,2);
        } else {
            float font = fit(s,state.headline,max,70,true);
            s.text(state.headline,left,126,font,true,accent);
            wrapped(s,state.detail,left,180,max,39,2);
        }

        // Keep partial progress legible even with more goals than fit as individual marks.
        if (state.total > 0) {
            float bar = max - 30;
            int slots = Math.min(10,state.total);
            float segment = (bar - (slots-1)*7) / slots;
            float progress = (state.total - state.remaining) * (float)slots / state.total;
            for(int i=0;i<slots;i++) {
                float x = left + 1 + i*(segment+7);
                s.line(x,263,segment,0,6,0x44d6f5e3);
                if (progress > i) s.line(x,263,segment*Math.min(1,progress-i),0,6,accent);
            }
        }
    }

    private static void grid(Surface s,float width,float side,int accent,WidgetState state) {
        float x = width - side*.55f;
        int count = state.total == 0 ? 0 : Math.round((state.total-state.remaining)*25f / state.total);
        float d = (side-32)/5;
        for (int i=0; i<25; i++) {
            float xx = x+(i%5-2)*d, yy=150+(i/5-2)*d;
            float r=d*.33f;
            int color = i<count ? accent : i==count ? 0xffffffff : 0xff21513a;
            s.poly(color,xx-r,yy-r,xx+r,yy-r,xx+r,yy+r,xx-r,yy+r);
        }
    }

    private static float fit(Surface s,String text,float max,float size,boolean bold) {
        float m = s.measure(text,size,bold);
        return m > max ? max*size/m : size;
    }

    private static String shorten(Surface s,String v,float max,float size,boolean bold) {
        if (s.measure(v,size,bold)<=max) return v;
        int i=v.length();
        do {
            i=v.offsetByCodePoints(i,-1);
            String part=v.substring(0,i).trim()+"…";
            if (s.measure(part,size,bold)<=max) return part;
        } while(i>0);
        return "…";
    }

    private static void wrapped(Surface s,String text,float left,float y,float max,float size,int limit) {
        // Choose the biggest type that fits the complete message. Break at word boundaries.
        String[] words=text.split(" +");
        String[] lines=new String[limit];
        int row;
        while (true) {
            row=0;
            lines[0]="";
            boolean fits=true;
            for(String word:words) {
                String candidate=lines[row].isEmpty()?word:lines[row]+" "+word;
                if (s.measure(candidate,size,false)>max) {
                    if (row+1==limit || s.measure(word,size,false)>max) {fits=false;break;}
                    lines[++row]=word;
                } else lines[row]=candidate;
            }
            if(fits) break;
            if(--size<11) {
                lines[0]=shorten(s,text,max,23,false); size=23; row=0; break;
            }
        }
        float baseline=y;
        if(limit==3 && row==2) baseline=149;
        for(int i=0;i<=row;i++) {
            s.text(lines[i],left,baseline,size,false,0xffd7e4de);
            baseline+=size*1.09f;
        }
    }
}
