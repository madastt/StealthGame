package org.madast;

import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;

/**
 * Obrotowa kamera monitoringu w stylu Metal Gear.
 * Skanuje stożek widzenia z przycinaniem o ściany/skrzynie; wykrycie gracza uruchamia ALERT.
 * Kamerę można ominąć kryjąc się za osłonami lub zniszczyć strzałem z pistoletu.
 */
public class SecurityCamera {

    private final double x;
    private final double y;
    private final double minAngle;
    private final double maxAngle;
    private double currentAngle;
    private boolean sweepingPositive = true;
    private double pauseTimer = 0.0;

    private boolean alive = true;
    private boolean alarmed = false;

    private static final double SWEEP_SPEED = 36.0; // stopni na sekundę
    private static final double END_PAUSE = 0.65;   // pauza na krańcach obrotu
    private static final double VISION_RANGE = 230.0;
    private static final double VISION_ANGLE = 44.0;
    private static final int RADIUS = 13;

    public SecurityCamera(double x, double y, double minAngle, double maxAngle) {
        this.x = x;
        this.y = y;
        this.minAngle = minAngle;
        this.maxAngle = maxAngle;
        this.currentAngle = (minAngle + maxAngle) / 2.0;
    }

    public void update(double dt) {
        if (!alive) {
            return;
        }
        if (pauseTimer > 0.0) {
            pauseTimer = Math.max(0.0, pauseTimer - dt);
            return;
        }
        if (sweepingPositive) {
            currentAngle += SWEEP_SPEED * dt;
            if (currentAngle >= maxAngle) {
                currentAngle = maxAngle;
                sweepingPositive = false;
                pauseTimer = END_PAUSE;
            }
        } else {
            currentAngle -= SWEEP_SPEED * dt;
            if (currentAngle <= minAngle) {
                currentAngle = minAngle;
                sweepingPositive = true;
                pauseTimer = END_PAUSE;
            }
        }
    }

    public boolean canSeePlayer(Player player, int[][] map, int tileSize) {
        if (!alive) {
            alarmed = false;
            return false;
        }
        double px = player.getCenterX();
        double py = player.getCenterY();
        double dx = px - x;
        double dy = py - y;
        double dist = Math.hypot(dx, dy);

        if (dist > VISION_RANGE) {
            alarmed = false;
            return false;
        }
        if (dist == 0) {
            alarmed = true;
            return true;
        }

        double rad = Math.toRadians(currentAngle);
        double dot = (dx * Math.cos(rad) + dy * Math.sin(rad)) / dist;
        double minDot = Math.cos(Math.toRadians(VISION_ANGLE / 2.0));
        if (dot < minDot) {
            alarmed = false;
            return false;
        }

        boolean visible = hasLineOfSight(x, y, px, py, map, tileSize);
        alarmed = visible;
        return visible;
    }

    private boolean hasLineOfSight(double x1, double y1, double x2, double y2, int[][] map, int tileSize) {
        int minCol = Math.max(0, (int) Math.floor(Math.min(x1, x2) / tileSize) - 1);
        int maxCol = Math.min(map[0].length - 1, (int) Math.floor(Math.max(x1, x2) / tileSize) + 1);
        int minRow = Math.max(0, (int) Math.floor(Math.min(y1, y2) / tileSize) - 1);
        int maxRow = Math.min(map.length - 1, (int) Math.floor(Math.max(y1, y2) / tileSize) + 1);

        for (int row = minRow; row <= maxRow; row++) {
            for (int col = minCol; col <= maxCol; col++) {
                if (GamePanel.isSolidTile(map[row][col])) {
                    Rectangle wall = new Rectangle(col * tileSize, row * tileSize, tileSize, tileSize);
                    if (wall.intersectsLine(x1, y1, x2, y2)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    public void drawVision(Graphics2D g2d, int[][] map, int tileSize) {
        if (!alive) {
            return;
        }
        double startA = currentAngle - VISION_ANGLE / 2.0;
        double endA = currentAngle + VISION_ANGLE / 2.0;

        Path2D.Double cone = new Path2D.Double();
        cone.moveTo(x, y);
        for (double a = startA; a <= endA + 0.001; a += 1.0) {
            Point2D.Double ep = castRay(a, map, tileSize);
            cone.lineTo(ep.x, ep.y);
        }
        cone.closePath();

        if (alarmed) {
            g2d.setColor(new Color(255, 45, 45, 95));
            g2d.fill(cone);
            g2d.setColor(new Color(255, 90, 60, 190));
            g2d.draw(cone);
        } else {
            g2d.setColor(new Color(65, 225, 165, 55));
            g2d.fill(cone);
            g2d.setColor(new Color(95, 245, 185, 130));
            g2d.draw(cone);
        }
    }

    private Point2D.Double castRay(double angle, int[][] map, int tileSize) {
        double rad = Math.toRadians(angle);
        double dirX = Math.cos(rad);
        double dirY = Math.sin(rad);
        double lastX = x;
        double lastY = y;

        for (double d = 0; d <= VISION_RANGE; d += 2.0) {
            double rx = x + dirX * d;
            double ry = y + dirY * d;
            int col = (int) Math.floor(rx / tileSize);
            int row = (int) Math.floor(ry / tileSize);
            if (row < 0 || row >= map.length || col < 0 || col >= map[0].length
                    || GamePanel.isSolidTile(map[row][col])) {
                return new Point2D.Double(lastX, lastY);
            }
            lastX = rx;
            lastY = ry;
        }
        return new Point2D.Double(x + dirX * VISION_RANGE, y + dirY * VISION_RANGE);
    }

    public void draw(Graphics2D g2d) {
        AffineTransform saved = g2d.getTransform();
        g2d.translate(x, y);
        g2d.rotate(Math.toRadians(currentAngle));

        // Baza montażowa
        g2d.setColor(new Color(45, 50, 58));
        g2d.fillOval(-9, -9, 18, 18);
        g2d.setColor(Color.BLACK);
        g2d.drawOval(-9, -9, 18, 18);

        if (alive) {
            // Obudowa kamery skierowana wzdłuż currentAngle
            g2d.setColor(new Color(175, 185, 198));
            g2d.fillRect(-4, -6, 16, 12);
            g2d.setColor(Color.BLACK);
            g2d.drawRect(-4, -6, 16, 12);

            // Obiektyw + świecąca dioda
            g2d.setColor(new Color(30, 35, 42));
            g2d.fillRect(10, -4, 4, 8);
            g2d.setColor(alarmed ? new Color(255, 45, 45) : new Color(60, 240, 140));
            g2d.fillOval(0, -2, 4, 4);
        } else {
            // Zniszczona kamera (ciemny wrak)
            g2d.setColor(new Color(65, 45, 45));
            g2d.fillRect(-4, -5, 13, 10);
            g2d.setColor(new Color(220, 90, 50));
            g2d.drawLine(-5, -5, 7, 5);
            g2d.drawLine(-5, 5, 7, -5);
        }

        g2d.setTransform(saved);
    }

    public void destroy() {
        this.alive = false;
        this.alarmed = false;
    }

    public boolean isAlive() {
        return alive;
    }

    public Rectangle getHitbox() {
        return new Rectangle((int) Math.round(x) - RADIUS, (int) Math.round(y) - RADIUS, RADIUS * 2, RADIUS * 2);
    }
}
