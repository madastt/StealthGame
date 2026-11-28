package org.madast;

import java.awt.*;

/**
 * Pocisk wystrzelony z pistoletu gracza lub strażnika.
 */
public class Bullet {

    private double x;
    private double y;
    private final double vx;
    private final double vy;
    private final boolean fromPlayer;
    private final int damage;
    private boolean active = true;

    private static final double PLAYER_BULLET_SPEED = 560.0; // px/s
    private static final double GUARD_BULLET_SPEED = 360.0;  // px/s (można unikać!)
    private static final int RADIUS = 4;

    public Bullet(double startX, double startY, double targetX, double targetY, boolean fromPlayer, int damage) {
        this.x = startX;
        this.y = startY;
        this.fromPlayer = fromPlayer;
        this.damage = damage;

        double dx = targetX - startX;
        double dy = targetY - startY;
        double dist = Math.hypot(dx, dy);
        double speed = fromPlayer ? PLAYER_BULLET_SPEED : GUARD_BULLET_SPEED;

        if (dist > 0.001) {
            this.vx = (dx / dist) * speed;
            this.vy = (dy / dist) * speed;
        } else {
            this.vx = speed;
            this.vy = 0;
        }
    }

    public void update(double dt, int[][] map, int tileSize) {
        if (!active) {
            return;
        }
        // Dzielimy ruch na małe kroki, żeby szybki pocisk nie przeleciał przez ścianę
        int subSteps = 3;
        double subDt = dt / subSteps;
        for (int i = 0; i < subSteps; i++) {
            x += vx * subDt;
            y += vy * subDt;

            int col = (int) Math.floor(x / tileSize);
            int row = (int) Math.floor(y / tileSize);
            if (row < 0 || row >= map.length || col < 0 || col >= map[0].length || GamePanel.isSolidTile(map[row][col])) {
                active = false;
                return;
            }
        }
    }

    public void draw(Graphics2D g2d) {
        if (!active) {
            return;
        }
        int ix = (int) Math.round(x);
        int iy = (int) Math.round(y);
        double len = Math.hypot(vx, vy);
        int tailX = (int) Math.round(x - (vx / len) * 12);
        int tailY = (int) Math.round(y - (vy / len) * 12);

        Stroke oldStroke = g2d.getStroke();
        g2d.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2d.setColor(fromPlayer ? new Color(255, 240, 120) : new Color(255, 95, 70));
        g2d.drawLine(tailX, tailY, ix, iy);

        g2d.setColor(Color.WHITE);
        g2d.fillOval(ix - RADIUS / 2, iy - RADIUS / 2, RADIUS, RADIUS);
        g2d.setStroke(oldStroke);
    }

    public Rectangle getHitbox() {
        return new Rectangle((int) Math.round(x) - RADIUS, (int) Math.round(y) - RADIUS, RADIUS * 2, RADIUS * 2);
    }

    public boolean isFromPlayer() { return fromPlayer; }
    public int getDamage() { return damage; }
    public boolean isActive() { return active; }
    public void deactivate() { this.active = false; }
}
