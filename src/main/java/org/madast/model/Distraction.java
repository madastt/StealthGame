package org.madast.model;

import java.awt.*;

/**
 * Rzucony przez gracza kamyk lecący po łuku i tworzący zanikającą falę dźwiękową dla strażników.
 */
public class Distraction {

    private static final double FLIGHT_DURATION = 0.18, RIPPLE_DURATION = 0.70, MAX_RIPPLE_RADIUS = 100.0;

    private final double startX, startY, targetX, targetY;
    private double currentX, currentY, flightProgress, rippleTime;
    private boolean landed, impactHandled;

    public Distraction(double startX, double startY, double targetX, double targetY) {
        this.startX = currentX = startX; this.startY = currentY = startY;
        this.targetX = targetX; this.targetY = targetY;
    }

    public void update(double dt) {
        if (!landed) {
            flightProgress = Math.min(1.0, flightProgress + dt / FLIGHT_DURATION);
            if (flightProgress >= 1.0) landed = true;
            currentX = startX + (targetX - startX) * flightProgress;
            currentY = startY + (targetY - startY) * flightProgress;
        } else {
            rippleTime += dt;
        }
    }

    public boolean consumeJustLanded() {
        if (!landed || impactHandled) return false;
        impactHandled = true;
        return true;
    }

    public boolean isFinished() { return landed && rippleTime >= RIPPLE_DURATION; }
    public double getTargetX() { return targetX; }
    public double getTargetY() { return targetY; }

    public void draw(Graphics2D g2d) {
        if (!landed) {
            int px = (int) Math.round(currentX), py = (int) Math.round(currentY - Math.sin(flightProgress * Math.PI) * 18.0);
            g2d.setColor(new Color(0, 0, 0, 90)); g2d.fillOval(px - 4, (int) Math.round(currentY) - 2, 8, 4);
            g2d.setColor(new Color(200, 215, 230)); g2d.fillOval(px - 4, py - 4, 8, 8);
            g2d.setColor(Color.DARK_GRAY); g2d.drawOval(px - 4, py - 4, 8, 8);
            return;
        }
        double p = Math.min(1.0, rippleTime / RIPPLE_DURATION);
        Composite oldComp = g2d.getComposite();
        Stroke oldStroke = g2d.getStroke();
        g2d.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Math.max(0.0, 1.0 - p)));
        g2d.setStroke(new BasicStroke(2.5f));
        g2d.setColor(new Color(120, 235, 255));
        int r1 = (int) (8 + p * MAX_RIPPLE_RADIUS);
        g2d.drawOval((int) targetX - r1, (int) targetY - r1, r1 * 2, r1 * 2);
        if (p > 0.2) {
            int r2 = (int) (8 + (p - 0.2) * MAX_RIPPLE_RADIUS);
            g2d.drawOval((int) targetX - r2, (int) targetY - r2, r2 * 2, r2 * 2);
        }
        g2d.setColor(new Color(210, 220, 230)); g2d.fillOval((int) targetX - 3, (int) targetY - 3, 6, 6);
        g2d.setStroke(oldStroke);
        g2d.setComposite(oldComp);
    }
}
