package org.madast.model;

import java.awt.*;

/**
 * Pocisk wystrzelony z pistoletu gracza lub strażnika.
 */
public class Bullet {

    private static final double PLAYER_SPEED = 560.0, GUARD_SPEED = 360.0;
    private static final int RADIUS = 4;

    private double x, y;
    private final double vx, vy;
    private final boolean fromPlayer;
    private final int damage;
    private boolean active = true;

    public Bullet(double startX, double startY, double targetX, double targetY, boolean fromPlayer, int damage) {
        x = startX; y = startY; this.fromPlayer = fromPlayer; this.damage = damage;
        double dx = targetX - startX, dy = targetY - startY, dist = Math.hypot(dx, dy);
        double speed = fromPlayer ? PLAYER_SPEED : GUARD_SPEED;
        vx = dist > 0.001 ? (dx / dist) * speed : speed;
        vy = dist > 0.001 ? (dy / dist) * speed : 0;
    }

    public void update(double dt, int[][] map, int tileSize) {
        if (!active) return;
        double subDt = dt / 3.0;
        for (int i = 0; i < 3; i++) {
            x += vx * subDt; y += vy * subDt;
            int col = (int) Math.floor(x / tileSize), row = (int) Math.floor(y / tileSize);
            if (row < 0 || row >= map.length || col < 0 || col >= map[0].length || LevelData.isSolidTile(map[row][col])) {
                active = false;
                return;
            }
        }
    }

    public void draw(Graphics2D g2d) {
        if (!active) return;
        int ix = (int) Math.round(x), iy = (int) Math.round(y);
        double len = Math.hypot(vx, vy);
        Stroke old = g2d.getStroke();
        g2d.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2d.setColor(fromPlayer ? new Color(255, 240, 120) : new Color(255, 95, 70));
        g2d.drawLine((int) Math.round(x - (vx / len) * 12), (int) Math.round(y - (vy / len) * 12), ix, iy);
        g2d.setColor(Color.WHITE); g2d.fillOval(ix - RADIUS / 2, iy - RADIUS / 2, RADIUS, RADIUS);
        g2d.setStroke(old);
    }

    public Rectangle getHitbox() { return new Rectangle((int) Math.round(x) - RADIUS, (int) Math.round(y) - RADIUS, RADIUS * 2, RADIUS * 2); }
    public boolean isFromPlayer() { return fromPlayer; }
    public int getDamage() { return damage; }
    public boolean isActive() { return active; }
    public void deactivate() { active = false; }
}
