package dev.goalpulse;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.awt.geom.CubicCurve2D;
import java.awt.geom.Line2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.time.LocalDateTime;
import javax.imageio.ImageIO;

/** Desktop adapter for the same drawing operations used by Android. */
public final class BoardPreview implements Board.Surface {
    final BufferedImage image;
    final Graphics2D g;
    final float height;

    BoardPreview(float height) {
        this.height = height;
        image = new BufferedImage(540, Math.round(height * .54f), BufferedImage.TYPE_INT_RGB);
        g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.scale(.54, .54);
    }
    void paint(int c, float width) {
        g.setColor(new Color(c, true));
        g.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    }
    public void background(int top, int bottom) {
        g.setPaint(new GradientPaint(0,0,new Color(top),800,height,new Color(bottom)));
        g.fillRect(0,0,1000,(int)height+1);
    }
    public void box(float x, float y, float w, float h, float r, int c) {
        paint(c, 0);
        g.fill(new RoundRectangle2D.Float(x,y,w,h,r*2,r*2));
    }
    public void line(float x, float y, float x2, float y2, float width, int c) {
        paint(c, width);
        g.draw(new Line2D.Float(x,y,x2,y2));
    }
    public void arc(float x, float y, float r, float start, float sweep, float width, int c) {
        paint(c, width);
        g.draw(new Arc2D.Float(x-r,y-r,2*r,2*r,-start,-sweep,Arc2D.OPEN));
    }
    public void wave(float y, float bend, float slope, float width, int c) {
        paint(c, width);
        g.draw(new CubicCurve2D.Float(-20,y,405,y+bend,555,y-bend,1020,y+slope));
    }
    public float measure(String text, float size, boolean bold) {
        g.setFont(new Font(Font.SANS_SERIF, bold ? Font.BOLD : Font.PLAIN, 1).deriveFont(size));
        return (float)g.getFont().getStringBounds(text,g.getFontRenderContext()).getWidth();
    }
    public void text(String t, float x, float y, float size, boolean bold, int c) {
        float w = measure(t,size,bold);
        if (x < 0 || x+w > 1001 || y-size < 0 || y+size*.3f > height)
            throw new AssertionError("Clipped text " + t);
        paint(c,0);
        g.drawString(t,x,y);
    }
    public static void main(String[] args) throws Exception {
        String[] titles = {"Job switch", "Hourly journal", "Read one chapter", "Run for 20 minutes",
                "Review tomorrow’s schedule and plan the next steps", "Drink water", "Call home", "Sketch"};
        for (int i = 0; i < 3; i++) {
            Board b = new Board(LocalDateTime.of(2026,12,28,9+i,0), i, 0);
            float h = i == 2 ? 1600 : 2222;
            for (int row = 0; row < (i == 2 ? 8 : 2); row++) {
                b.rows.add(new Board.Row(titles[row],row == 1 ? Goal.time(540 + i*60) + " check-in" : "Daily goal",
                        i == 1 ? row == 0 : i == 0 ? row == 1 : row % 3 == 0));
            }
            BoardPreview p = new BoardPreview(h);
            b.draw(p,h);
            p.g.dispose();
            ImageIO.write(p.image, "png", new File(args[0], Board.THEMES[i] + ".png"));
        }
        System.out.println("PASS  3 sample wallpapers rendered");
    }
}
