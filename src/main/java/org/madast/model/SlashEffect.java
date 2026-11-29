package org.madast.model;

import java.awt.*;
import java.awt.geom.Arc2D;

/**
 * Krótki efekt wizualny cięcia nożem (zanikający łuk w kierunku ataku).
 */
public class SlashEffect {

    private final double x;
    private final double y;
    private final double angleDeg;
    private final double radius;
    private double elapsed = 0.0;
    private static final double DURATION = 0.18;

    public SlashEffect(double x, double y, double angleDeg, double radius) {
        this.x = x;
        this.y = y;
        this.angleDeg = angleDeg;
        this.radius = radius;
    }

    public void update(double dt) {
        elapsed += dt;
    }

    public boolean isFinished() {
        return elapsed >= DURATION;
    }

    public void draw(Graphics2D g2d) {
        float alpha = (float) Math.max(0.0, 1.0 - (elapsed / DURATION));
        Composite oldComposite = g2d.getComposite();
        Stroke oldStroke = g2d.getStroke();

        g2d.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
        g2d.setStroke(new BasicStroke(4.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2d.setColor(new Color(200, 245, 255));

        // Java2D Arc2D ma kąt 0 w prawo i rośnie przeciwnie do wskazówek zegara (odwrotnie niż screen Y)
        double startArc = -angleDeg - 45.0;
        Arc2D.Double arc = new Arc2D.Double(
                x - radius, y - radius,
                radius * 2, radius * 2,
                startArc, 90.0,
                Arc2D.OPEN
        );
        g2d.draw(arc);

        g2d.setStroke(oldStroke);
        g2d.setComposite(oldComposite);
    }
}
