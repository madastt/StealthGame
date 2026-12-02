package org.madast.model;

import java.awt.*;
import java.awt.geom.AffineTransform;

/**
 * Obrotowa kamera monitoringu (AffineTransform + stożek widzenia Vision).
 */
public class SecurityCamera {

    private static final double SWEEP_SPEED = 36.0, END_PAUSE = 0.65, VISION_RANGE = 230.0, VISION_ANGLE = 44.0;

    private final double x, y, minAngle, maxAngle;
    private double currentAngle, pauseTimer;
    private boolean sweepingPositive = true, alarmed;

    public SecurityCamera(double x, double y, double minAngle, double maxAngle) {
        this.x = x; this.y = y; this.minAngle = minAngle; this.maxAngle = maxAngle;
        currentAngle = (minAngle + maxAngle) / 2.0;
    }

    public void update(double dt) {
        if (pauseTimer > 0.0) { pauseTimer = Math.max(0.0, pauseTimer - dt); return; }
        currentAngle += (sweepingPositive ? SWEEP_SPEED : -SWEEP_SPEED) * dt;
        if (sweepingPositive && currentAngle >= maxAngle) { currentAngle = maxAngle; sweepingPositive = false; pauseTimer = END_PAUSE; }
        else if (!sweepingPositive && currentAngle <= minAngle) { currentAngle = minAngle; sweepingPositive = true; pauseTimer = END_PAUSE; }
    }

    public boolean canSeePlayer(Player player, int[][] map, int tileSize) {
        alarmed = Vision.canSee(x, y, currentAngle, VISION_RANGE, VISION_ANGLE, player.getCenterX(), player.getCenterY(), map, tileSize);
        return alarmed;
    }

    public void drawVision(Graphics2D g2d, int[][] map, int tileSize) {
        Vision.drawCone(g2d, x, y, currentAngle, VISION_RANGE, VISION_ANGLE, map, tileSize,
                alarmed ? new Color(255, 45, 45, 95) : new Color(65, 225, 165, 55),
                alarmed ? new Color(255, 90, 60, 190) : new Color(95, 245, 185, 130));
    }

    public void draw(Graphics2D g2d) {
        AffineTransform saved = g2d.getTransform();
        g2d.translate(x, y);
        g2d.rotate(Math.toRadians(currentAngle));
        g2d.setColor(new Color(45, 50, 58)); g2d.fillOval(-9, -9, 18, 18);
        g2d.setColor(Color.BLACK); g2d.drawOval(-9, -9, 18, 18);
        g2d.setColor(new Color(175, 185, 198)); g2d.fillRect(-4, -6, 16, 12);
        g2d.setColor(Color.BLACK); g2d.drawRect(-4, -6, 16, 12);
        g2d.setColor(new Color(30, 35, 42)); g2d.fillRect(10, -4, 4, 8);
        g2d.setColor(alarmed ? new Color(255, 45, 45) : new Color(60, 240, 140)); g2d.fillOval(0, -2, 4, 4);
        g2d.setTransform(saved);
    }
}
