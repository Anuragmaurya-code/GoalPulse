package dev.goalpulse;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Desktop adapter for the same layout, typography constraints and portrait regions. */
public final class WidgetPreview implements WidgetArt.Surface {
    private static BufferedImage wizard;
    final BufferedImage image, atlas;
    final Graphics2D g;
    final int width;
    final StringBuilder rendered = new StringBuilder();

    WidgetPreview(BufferedImage atlas, int width) {
        this.atlas=atlas;
        this.width=width;
        image=new BufferedImage(width,300,BufferedImage.TYPE_INT_ARGB);
        g=image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,RenderingHints.VALUE_FRACTIONALMETRICS_ON);
    }
    void paint(int color,float stroke) {
        g.setColor(new Color(color,true));
        g.setStroke(new BasicStroke(stroke,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
    }
    public void background(int start,int end,float r) {
        g.setClip(new RoundRectangle2D.Float(0,0,width,300,r*2,r*2));
        g.setPaint(new GradientPaint(0,0,new Color(start),width*.53f,0,new Color(end)));
        g.fillRect(0,0,width,300);
    }
    public void disc(float x,float y,float r,int c) {
        paint(c,0);
        g.fill(new Ellipse2D.Float(x-r,y-r,r*2,r*2));
    }
    public void line(float x,float y,float dx,float dy,float stroke,int c) {
        paint(c,stroke);
        g.draw(new Line2D.Float(x,y,x+dx,y+dy));
    }
    public void poly(int color,float... pts) {
        Path2D.Float p=new Path2D.Float();
        p.moveTo(pts[0],pts[1]);
        for (int i=2;i<pts.length;i+=2) p.lineTo(pts[i],pts[i+1]);
        p.closePath();
        paint(color,0);
        g.fill(p);
    }
    public void portrait(WidgetStyle style,int index,float x,float size) {
        int y=Math.round(300-size);
        if (style==WidgetStyle.VOLDEMORT) {
            int sx=Voldemort.left(index), sy=Voldemort.top(index), n=Voldemort.SIZE;
            if(index<0 || index>=12 || sx+n>wizard.getWidth() || sy+n>wizard.getHeight())
                throw new AssertionError("Invalid wizard portrait");
            g.drawImage(wizard,Math.round(x),y,width,300,sx,sy,sx+n,sy+n,null);
        } else {
            int n=atlas.getWidth()/3;
            int sx=index%3*n,sy=index/3*n;
            if(index<0 || index>5) throw new AssertionError("Invalid portrait");
            g.drawImage(atlas,Math.round(x),y,width,300,sx+2,sy+2,sx+n-2,sy+n-2,null);
        }
        g.setPaint(new GradientPaint(x,0,new Color(0xff000000,true),x+size*.19f,0,new Color(0x00000000,true)));
        g.fillRect(Math.round(x)-1,y,Math.round(size*.2f)+2,300);
    }
    public float measure(String text,float size,boolean bold) {
        g.setFont(new Font(Font.SANS_SERIF,bold?Font.BOLD:Font.PLAIN,1).deriveFont(size));
        return (float)g.getFont().getStringBounds(text,g.getFontRenderContext()).getWidth();
    }
    public void text(String text,float x,float y,float size,boolean bold,int color) {
        float w=measure(text,size,bold);
        if (x<0 || x+w>width+.2 || y-size<0 || y+size*.28f>260)
            throw new AssertionError("Text outside safe area " + text + " " + width);
        rendered.append(text);
        paint(color,0);
        g.drawString(text,x,y);
    }

    static BufferedImage paintWidget(BufferedImage atlas, WidgetState state, int width) {
        WidgetPreview painter=new WidgetPreview(atlas,width);
        WidgetArt.draw(painter,state,width);
        painter.g.dispose();
        if (!painter.rendered.toString().replace(" ","").contains(state.message.replace(" ","")))
            throw new AssertionError("Incomplete cue " + width + " " + state.message);
        return painter.image;
    }

    private static WidgetState sample(WidgetStyle style,int slot,String name,int left) {
        boolean done=slot>=14;
        return new WidgetState(done?0:left,done?2:left+1,slot,1,done?"All done":left+" left",
                done?"2 of 2 complete":name).styled(style);
    }

    // Exercise actual check-ins rather than forcing a portrait onto an unrelated state.
    static WidgetState wizardExample(int mood) {
        int[][] sequences={{-1},{5,-1},{-1,-1},{-1,-1,-1},{6},{6,-1},{6,6,-1},
                {1,2},{0},{0,1,2},{0,1,2,3},{5}};
        int[] acts=sequences[mood];
        for (int i=0;i<9;i++) {
            java.time.LocalDateTime now=java.time.LocalDateTime.of(2026,12,1+i,6+acts.length,0);
            java.util.List<FocusDay.Log> marks=new java.util.ArrayList<>();
            for (int k=0;k<acts.length;k++) if (acts[k]>=0)
                marks.add(new FocusDay.Log(now.toLocalDate(),7+k,acts[k],"Job switch",""));
            FocusDay day=new FocusDay(now,"Job switch",marks);
            if (day.mood==mood) return WidgetState.focus(day,true,WidgetStyle.VOLDEMORT);
        }
        throw new AssertionError("Missing reaction "+mood);
    }

    public static void main(String[] args) throws Exception {
        BufferedImage atlas=ImageIO.read(new File(args[0]));
        if (atlas.getWidth()!=1536 || atlas.getHeight()!=1024) throw new AssertionError("Unexpected image size");
        File out=new File(args[1]);
        wizard=ImageIO.read(new File(args[2]));
        if (wizard.getWidth()!=Voldemort.TILE*4 || wizard.getHeight()!=Voldemort.TILE*3)
            throw new AssertionError("Unexpected wizard sheet");
        BufferedImage panels=new BufferedImage(1500,1020,BufferedImage.TYPE_INT_RGB);
        Graphics2D cards=panels.createGraphics();
        cards.setColor(new Color(0x14201b));
        cards.fillRect(0,0,1500,1020);
        cards.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        for(int m=0;m<12;m++) {
            WidgetState sample=sample(WidgetStyle.DOOM,m,"Job switch",1+m%3);
            BufferedImage panel=paintWidget(atlas,sample,600);
            cards.drawImage(panel,18+m%3*494,18+m/3*250,476,238,null);
        }
        cards.dispose();
        ImageIO.write(panels,"png",new File(out,"GoalPulse-Doom.png"));
        cards=panels.createGraphics();
        cards.setColor(new Color(0x111b19));
        cards.fillRect(0,0,1500,1020);
        cards.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        for (int m=0;m<12;m++) {
            WidgetState state=wizardExample(m);
            cards.drawImage(paintWidget(atlas,state,600),18+m%3*494,18+m/3*250,476,238,null);
        }
        cards.dispose();
        ImageIO.write(panels,"png",new File(out,"GoalPulse-Voldemort.png"));
        BufferedImage matrix=new BufferedImage(1250,980,BufferedImage.TYPE_INT_ARGB);
        Graphics2D grid=matrix.createGraphics();
        for(WidgetStyle style:WidgetStyle.values()) {
            int index=style.ordinal();
            WidgetState example=sample(style,new int[]{5,3,11,0,2}[index],
                    index%2==0?"Job switch":"Hourly journal",index%2==0?2:1);
            BufferedImage widget=paintWidget(atlas,example,600);
            if(index==0) ImageIO.write(paintWidget(atlas,sample(style,3,"Job switch",1),600),"png",new File(out,"widget_preview.png"));
            grid.drawImage(widget,10+index%2*630,10+index/2*330,null);
            for (String checks:new String[]{"000","110","111"}) {
                DailyEntry tasks=new DailyEntry(java.time.LocalDate.of(2027,1,1),
                        "Practise Java\nCheck in\nPrepare for tomorrow’s programming interview, review projects and notes","",checks,0,0);
                for (int width:new int[]{285,350,480,600,900,1350})
                    for(boolean names:new boolean[]{true,false})
                        paintWidget(atlas,WidgetState.tasks(tasks,names,style),width);
            }
            for(int slot=0;slot<16;slot++) {
                for(int width:new int[]{285,300,350,400,480,495,540,600,650,750,900,1140,1350}) {
                    paintWidget(atlas,sample(style,slot,"",1),width);
                    paintWidget(atlas,sample(style,slot,"Complete all the interview questions before dinner",123),width);
                }
            }
        }
        grid.dispose();
        for (int hr=0;hr<24;hr++) {
            java.time.LocalDateTime now=java.time.LocalDateTime.of(2026,12,29,hr,5);
            java.util.List<FocusDay.Log> marks=new java.util.ArrayList<>();
            for(int slot=hr;slot>=Math.min(hr,6);slot--) {
                FocusDay day=new FocusDay(now,"My extremely long interview preparation goal",marks);
                for(int width:new int[]{285,300,380,495,600,1140}) {
                    paintWidget(atlas,WidgetState.focus(day,true,WidgetStyle.DOOM),width);
                    paintWidget(atlas,WidgetState.focus(day,true,WidgetStyle.VOLDEMORT),width);
                    paintWidget(atlas,WidgetState.focus(day,false,WidgetStyle.VOLDEMORT),width);
                }
                if(slot>=7) marks.add(new FocusDay.Log(day.date,slot,0,day.goal,""));
            }
        }
        ImageIO.write(matrix,"png",new File(out,"GoalPulse-styles.png"));
        System.out.println("PASS  5 widget styles, 16 states, 13 widths, checklists, hidden and long goal names");
    }
}
