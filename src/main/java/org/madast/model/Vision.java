package org.madast.model;

import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;

/**
 * Wspólna logika widzenia (raycasting i linia wzroku) dla strażników i kamer monitoringu.
 */
public final class Vision {

    private Vision() {}

    public static boolean canSee(double ox, double oy, double dirDeg, double range, double coneDeg,
                                 double tx, double ty, int[][] map, int tileSize) {
        double dx = tx - ox, dy = ty - oy;
        double dist = Math.hypot(dx, dy);
        if (dist > range) return false;
        if (dist == 0.0) return true;

        double rad = Math.toRadians(dirDeg);
        double dot = (dx * Math.cos(rad) + dy * Math.sin(rad)) / dist;
        return dot >= Math.cos(Math.toRadians(coneDeg / 2.0))
                && hasLineOfSight(ox, oy, tx, ty, map, tileSize);
    }

    public static boolean hasLineOfSight(double x1, double y1, double x2, double y2, int[][] map, int tileSize) {
        int c0 = Math.max(0, (int) Math.floor(Math.min(x1, x2) / tileSize) - 1);
        int c1 = Math.min(map[0].length - 1, (int) Math.floor(Math.max(x1, x2) / tileSize) + 1);
        int r0 = Math.max(0, (int) Math.floor(Math.min(y1, y2) / tileSize) - 1);
        int r1 = Math.min(map.length - 1, (int) Math.floor(Math.max(y1, y2) / tileSize) + 1);

        for (int r = r0; r <= r1; r++) {
            for (int c = c0; c <= c1; c++) {
                if (LevelData.isSolidTile(map[r][c])
                        && new Rectangle(c * tileSize, r * tileSize, tileSize, tileSize).intersectsLine(x1, y1, x2, y2)) {
                    return false;
                }
            }
        }
        return true;
    }

    public static void drawCone(Graphics2D g2d, double ox, double oy, double dirDeg, double range, double coneDeg,
                                int[][] map, int tileSize, Color fill, Color border) {
        Path2D.Double cone = new Path2D.Double();
        cone.moveTo(ox, oy);
        for (double a = dirDeg - coneDeg / 2.0; a <= dirDeg + coneDeg / 2.0 + 0.001; a += 1.0) {
            Point2D.Double ep = castRay(ox, oy, a, range, map, tileSize);
            cone.lineTo(ep.x, ep.y);
        }
        cone.closePath();
        g2d.setColor(fill);
        g2d.fill(cone);
        g2d.setColor(border);
        g2d.draw(cone);
    }

    private static Point2D.Double castRay(double sx, double sy, double angleDeg, double range, int[][] map, int tileSize) {
        double dx = Math.cos(Math.toRadians(angleDeg));
        double dy = Math.sin(Math.toRadians(angleDeg));
        double lx = sx, ly = sy;
        for (double d = 0.0; d <= range; d += 2.0) {
            double rx = sx + dx * d;
            double ry = sy + dy * d;
            int col = (int) Math.floor(rx / tileSize);
            int row = (int) Math.floor(ry / tileSize);
            if (row < 0 || row >= map.length || col < 0 || col >= map[0].length || LevelData.isSolidTile(map[row][col])) {
                return new Point2D.Double(lx, ly);
            }
            lx = rx;
            ly = ry;
        }
        return new Point2D.Double(sx + dx * range, sy + dy * range);
    }
}
