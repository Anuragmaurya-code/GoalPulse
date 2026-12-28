package dev.goalpulse;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Exercise the app's layout and atlas boundaries without an Android runtime. */
public final class WidgetPreview implements WidgetArt.Surface {
    final BufferedImage image;
    final BufferedImage atlas;
    final Graphics2D g;
    final int width;

    WidgetPreview(BufferedImage atlas, int width) {
        this.atlas = atlas;
        this.width = width;
        image = new BufferedImage(width, 400, BufferedImage.TYPE_INT_ARGB);
        g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
    }
    void paint(int c, float stroke) {
        g.setColor(new Color(c, true));
        g.setStroke(new BasicStroke(stroke, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    }
    public void background(int a, int b, float r) {
        g.setClip(new RoundRectangle2D.Float(0, 0, width, 400, r*2, r*2));
        g.setPaint(new GradientPaint(0, 0, new Color(a), width*.2f, 400, new Color(b)));
        g.fillRect(0, 0, width, 400);
    }
    public void disc(float x, float y, float r, int c) {
        paint(c,0);
        g.fill(new Ellipse2D.Float(x-r, y-r, 2*r, 2*r));
    }
    public void line(float x, float y, float dx, float dy, float stroke, int c) {
        paint(c,stroke);
        g.draw(new Line2D.Float(x,y,x+dx,y+dy));
    }
    public void ring(float x, float y, float r, float sweep, float stroke, int c) {
        paint(c,stroke);
        g.draw(new Arc2D.Float(x-r,y-r,2*r,2*r,90,-sweep,Arc2D.OPEN));
    }
    public void star(float x, float y, float r, int color) {
        paint(color,0);
        Path2D.Float star = new Path2D.Float();
        star.moveTo(x,y-r);
        star.quadTo(x,y,x+r,y);
        star.quadTo(x,y,x,y+r);
        star.quadTo(x,y,x-r,y);
        star.quadTo(x,y,x,y-r);
        g.fill(star);
    }
    public void sprite(int index, float x, float y, float size) {
        int[] f = WidgetArt.FRAMES[index];
        if (f[0] < 0 || f[1] < 0 || f[2] > atlas.getWidth() || f[3] > atlas.getHeight())
            throw new AssertionError("Mascot outside source image");
        if ((atlas.getRGB((f[0]+f[2])/2,(f[1]+f[3])/2)>>>24) < 200)
            throw new AssertionError("Missing mascot");
        g.drawImage(atlas,Math.round(x),Math.round(y),Math.round(x+size),Math.round(y+size),
                f[0],f[1],f[2],f[3],null);
    }
    public float measure(String text, float size, boolean bold) {
        g.setFont(new Font(Font.SANS_SERIF, bold ? Font.BOLD : Font.PLAIN, 1).deriveFont(size));
        return (float)g.getFont().getStringBounds(text,g.getFontRenderContext()).getWidth();
    }
    public void text(String text, float x, float y, float size, boolean bold, int color) {
        float w = measure(text,size,bold);
        if (x < 0 || x+w > width+.1 || y-size < 0 || y+size*.32f > 400 ||
                (width >= 625 && x+w > width-345))
            throw new AssertionError("Text outside safe area " + text);
        paint(color,0);
        g.drawString(text,x,y);
    }

    static BufferedImage paintWidget(BufferedImage atlas, WidgetState state, int width) {
        WidgetPreview painter = new WidgetPreview(atlas,width);
        WidgetArt.draw(painter, state,width);
        painter.g.dispose();
        return painter.image;
    }

    public static void main(String[] args) throws Exception {
        BufferedImage atlas = ImageIO.read(new File(args[0]));
        if(atlas.getWidth()!=1254 || atlas.getHeight()!=1254) throw new AssertionError("Unexpected atlas");
        BufferedImage samples = new BufferedImage(1100, 1100, BufferedImage.TYPE_INT_RGB);
        Graphics2D grid = samples.createGraphics();
        grid.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        grid.setColor(new Color(0x0c1720)); grid.fillRect(0,0,1100,1100);
        for (int i = 0; i < 16; i++) {
            int n = i >= 14 ? 0 : i <= 3 ? 3 : i < 9 ? 2 : 1;
            String name = n == 0 ? "3 of 3 complete" : (i%2 == 0 ? "Job switch" : "Hourly journal");
            WidgetState state = new WidgetState(n, 3, i, 1, n == 0 ? "All done" : n + " left", name);
            BufferedImage image = paintWidget(atlas,state,400);
            grid.drawImage(image,13+i%4*273,13+i/4*273,255,255,null);
            if (i == 5) ImageIO.write(paintWidget(atlas, new WidgetState(2,3,i,1,"2 left","Job switch"),400),
                    "png",new File(args[1],"widget_preview.png"));
            if (i == 4) ImageIO.write(paintWidget(atlas,state,800), "png",new File(args[1],"wide.png"));
            for (int width : new int[]{364, 400, 624, 625, 650, 730, 900}) {
                paintWidget(atlas,state,width);
                paintWidget(atlas,new WidgetState(123,123,i,1,"123 left",
                        "Finish all the interview questions before the end of the day"),width);
            }
        }
        grid.dispose();
        ImageIO.write(samples, "png",new File(args[1],"samples.png"));
        BufferedImage timeline = new BufferedImage(1160, 375, BufferedImage.TYPE_INT_ARGB);
        Graphics2D strip = timeline.createGraphics();
        strip.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        WidgetState[] examples = {
                new WidgetState(2, 2, 4, 1, "2 left", "Job switch"),
                new WidgetState(1, 2, 9, 2, "1 left", "Hourly journal"),
                new WidgetState(0, 2, 14, 0, "All done", "2 of 2 complete")};
        for (int i=0;i<examples.length;i++)
            strip.drawImage(paintWidget(atlas,examples[i],400),i*395,2,370,370,null);
        strip.dispose();
        ImageIO.write(timeline,"png",new File(args[1],"GoalPulse-widget-preview.png"));
        System.out.println("PASS  16 faces, 7 widths, long titles and triple-digit counts");
    }
}
