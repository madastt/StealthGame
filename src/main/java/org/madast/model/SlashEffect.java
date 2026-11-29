package org.madast.model;

import java.awt.*;
import java.awt.geom.Arc2D;

/**
 * Krótki efekt wizualny cięcia nożem (zanikający łuk w kierunku ataku).
 */
public class SlashEffect {

    private static final double DURATION = 0.18;
    private final double x, y, angleDeg, radius;
    private double elapsed;

    public SlashEffect(double x, double y, double angleDeg, double radius) {
        this.x = x; this.y = y; this.angleDeg = angleDeg; this.radius = radius;
    }

    public void update(double dt) { elapsed += dt; }
    public boolean isFinished() { return elapsed >= DURATION; }

    public void draw(Graphics2D g2d) {
        Composite oldComp = g2d.getComposite();
        Stroke oldStroke = g2d.getStroke();
        g2d.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Math.max(0.0, 1.0 - elapsed / DURATION)));
        g2d.setStroke(new BasicStroke(4.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2d.setColor(new Color(200, 245, 255));
        g2d.draw(new Arc2D.Double(x - radius, y - radius, radius * 2, radius * 2, -angleDeg - 45.0, 90.0, Arc2D.OPEN));
        g2d.setStroke(oldStroke);
        g2d.setComposite(oldComp);
    }
}
