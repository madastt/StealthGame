package org.madast.model;

import java.awt.*;

/**
 * Reprezentuje rzucony przez gracza kamyk (przynętę), który leci do wskazanego
 * myszką punktu, a po uderzeniu tworzy animowaną falę dźwiękową odwracającą uwagę strażników.
 */
public class Distraction {

    private final double startX;
    private final double startY;
    private final double targetX;
    private final double targetY;

    private double currentX;
    private double currentY;

    private double flightProgress = 0.0;
    private static final double FLIGHT_DURATION = 0.18;

    private boolean landed = false;
    private boolean impactHandled = false;

    private double rippleTime = 0.0;
    private static final double RIPPLE_DURATION = 0.70;
    private static final double MAX_RIPPLE_RADIUS = 100.0;

    public Distraction(double startX, double startY, double targetX, double targetY) {
        this.startX = startX;
        this.startY = startY;
        this.targetX = targetX;
        this.targetY = targetY;
        this.currentX = startX;
        this.currentY = startY;
    }

    public void update(double dt) {
        if (!landed) {
            flightProgress += dt / FLIGHT_DURATION;
            if (flightProgress >= 1.0) {
                flightProgress = 1.0;
                landed = true;
            }
            currentX = startX + (targetX - startX) * flightProgress;
            currentY = startY + (targetY - startY) * flightProgress;
        } else {
            rippleTime += dt;
        }
    }

    /**
     * Zwraca true dokładnie raz — w momencie upadku kamyka na ziemię.
     */
    public boolean consumeJustLanded() {
        if (landed && !impactHandled) {
            impactHandled = true;
            return true;
        }
        return false;
    }

    public boolean isFinished() {
        return landed && rippleTime >= RIPPLE_DURATION;
    }

    public double getTargetX() {
        return targetX;
    }

    public double getTargetY() {
        return targetY;
    }

    public void draw(Graphics2D g2d) {
        if (!landed) {
            // Lekki łuk lotu kamyka
            double arcHeight = Math.sin(flightProgress * Math.PI) * 18.0;
            int px = (int) Math.round(currentX);
            int py = (int) Math.round(currentY - arcHeight);

            g2d.setColor(new Color(0, 0, 0, 90));
            g2d.fillOval(px - 4, (int) Math.round(currentY) - 2, 8, 4);

            g2d.setColor(new Color(200, 215, 230));
            g2d.fillOval(px - 4, py - 4, 8, 8);
            g2d.setColor(Color.DARK_GRAY);
            g2d.drawOval(px - 4, py - 4, 8, 8);
        } else {
            double progress = Math.min(1.0, rippleTime / RIPPLE_DURATION);
            float alpha = (float) Math.max(0.0, 1.0 - progress);

            Composite oldComposite = g2d.getComposite();
            Stroke oldStroke = g2d.getStroke();

            g2d.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
            g2d.setStroke(new BasicStroke(2.5f));
            g2d.setColor(new Color(120, 235, 255));

            int r1 = (int) (8 + progress * MAX_RIPPLE_RADIUS);
            g2d.drawOval((int) targetX - r1, (int) targetY - r1, r1 * 2, r1 * 2);

            if (progress > 0.2) {
                int r2 = (int) (8 + (progress - 0.2) * MAX_RIPPLE_RADIUS);
                g2d.drawOval((int) targetX - r2, (int) targetY - r2, r2 * 2, r2 * 2);
            }

            // Sam kamyk na ziemi
            g2d.setColor(new Color(210, 220, 230));
            g2d.fillOval((int) targetX - 3, (int) targetY - 3, 6, 6);

            g2d.setStroke(oldStroke);
            g2d.setComposite(oldComposite);
        }
    }
}
