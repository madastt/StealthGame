package org.madast;

import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;

public class Guard {

    private double x;
    private double y;
    private final int size = 32;

    private final double startX;
    private final double startY;
    private final double endX;
    private final double endY;
    private boolean movingToEnd = true;

    // Parametry pola widzenia
    private static final int VISION_RANGE = 220;
    private static final double VISION_ANGLE = 60.0;

    // Parametry patrolowania
    private static final double SPEED = 1.5;
    private static final double ROTATION_SPEED = 3.0;

    private final double forwardAngle;
    private final double backwardAngle;
    private double visionDirection;
    private boolean turning = false;

    // Animacja klatek chodu
    private int frameIndex = 0;
    private double animTimer = 0.0;
    private static final double FRAME_DURATION = 0.16;

    public Guard(int startX, int startY, int endX, int endY) {
        this.startX = startX;
        this.startY = startY;
        this.endX = endX;
        this.endY = endY;
        this.x = startX;
        this.y = startY;

        this.forwardAngle = normalizeAngle(Math.toDegrees(Math.atan2(endY - startY, endX - startX)));
        this.backwardAngle = normalizeAngle(this.forwardAngle + 180.0);
        this.visionDirection = this.forwardAngle;
    }

    private double normalizeAngle(double angle) {
        while (angle > 180.0) angle -= 360.0;
        while (angle <= -180.0) angle += 360.0;
        return angle;
    }

    public void update(double step) {
        if (turning) {
            frameIndex = 0;
            animTimer = 0.0;
            double rotStep = ROTATION_SPEED * step;
            double targetAngle = movingToEnd ? forwardAngle : backwardAngle;
            double difference = normalizeAngle(targetAngle - visionDirection);

            if (Math.abs(difference) <= rotStep) {
                visionDirection = targetAngle;
                turning = false;
            } else {
                visionDirection = normalizeAngle(visionDirection + Math.signum(difference) * rotStep);
            }
            return;
        }

        double dt = step / 60.0;
        animTimer += dt;
        if (animTimer >= FRAME_DURATION) {
            animTimer -= FRAME_DURATION;
            frameIndex = (frameIndex + 1) % SpriteManager.WALK_FRAME_COUNT;
        }

        double moveStep = SPEED * step;
        double targetX = movingToEnd ? endX : startX;
        double targetY = movingToEnd ? endY : startY;
        double dx = targetX - x;
        double dy = targetY - y;
        double dist = Math.hypot(dx, dy);

        if (dist <= moveStep) {
            x = targetX;
            y = targetY;
            movingToEnd = !movingToEnd;
            turning = true;
        } else {
            x += (dx / dist) * moveStep;
            y += (dy / dist) * moveStep;
        }
    }

    private Direction getFacingDirection() {
        if (visionDirection >= -45.0 && visionDirection < 45.0) {
            return Direction.RIGHT;
        } else if (visionDirection >= 45.0 && visionDirection < 135.0) {
            return Direction.DOWN;
        } else if (visionDirection >= -135.0 && visionDirection < -45.0) {
            return Direction.UP;
        } else {
            return Direction.LEFT;
        }
    }

    public boolean canSeePlayer(Player player, int[][] map, int tileSize) {
        double guardX = x + size / 2.0;
        double guardY = y + size / 2.0;

        double playerX = player.getX() + player.getSize() / 2.0;
        double playerY = player.getY() + player.getSize() / 2.0;

        double dx = playerX - guardX;
        double dy = playerY - guardY;
        double distance = Math.hypot(dx, dy);

        if (distance > VISION_RANGE) return false;
        if (distance == 0) return true;

        double radians = Math.toRadians(visionDirection);
        double directionX = Math.cos(radians);
        double directionY = Math.sin(radians);

        double dotProduct = (dx * directionX + dy * directionY) / distance;
        double minDotProduct = Math.cos(Math.toRadians(VISION_ANGLE / 2.0));

        if (dotProduct < minDotProduct) return false;

        return hasLineOfSight(guardX, guardY, playerX, playerY, map, tileSize);
    }

    private boolean hasLineOfSight(double x1, double y1, double x2, double y2, int[][] map, int tileSize) {
        int minCol = Math.max(0, (int) Math.floor(Math.min(x1, x2) / tileSize) - 1);
        int maxCol = Math.min(map[0].length - 1, (int) Math.floor(Math.max(x1, x2) / tileSize) + 1);
        int minRow = Math.max(0, (int) Math.floor(Math.min(y1, y2) / tileSize) - 1);
        int maxRow = Math.min(map.length - 1, (int) Math.floor(Math.max(y1, y2) / tileSize) + 1);

        for (int row = minRow; row <= maxRow; row++) {
            for (int col = minCol; col <= maxCol; col++) {
                if (map[row][col] == 1) {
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
        double centerX = x + size / 2.0;
        double centerY = y + size / 2.0;

        double startAngle = visionDirection - VISION_ANGLE / 2.0;
        double endAngle = visionDirection + VISION_ANGLE / 2.0;

        Path2D.Double visionCone = new Path2D.Double();
        visionCone.moveTo(centerX, centerY);

        for (double angle = startAngle; angle <= endAngle + 0.001; angle += 1.0) {
            Point2D.Double endpoint = castRay(centerX, centerY, angle, map, tileSize);
            visionCone.lineTo(endpoint.x, endpoint.y);
        }
        visionCone.closePath();

        g2d.setColor(new Color(255, 0, 0, 55));
        g2d.fill(visionCone);

        g2d.setColor(new Color(255, 0, 0, 130));
        g2d.draw(visionCone);
    }

    private Point2D.Double castRay(double startX, double startY, double angle, int[][] map, int tileSize) {
        double radians = Math.toRadians(angle);
        double directionX = Math.cos(radians);
        double directionY = Math.sin(radians);

        double lastX = startX;
        double lastY = startY;

        for (double distance = 0; distance <= VISION_RANGE; distance += 2.0) {
            double rayX = startX + directionX * distance;
            double rayY = startY + directionY * distance;

            int col = (int) Math.floor(rayX / tileSize);
            int row = (int) Math.floor(rayY / tileSize);

            if (row < 0 || row >= map.length || col < 0 || col >= map[0].length) {
                return new Point2D.Double(lastX, lastY);
            }
            if (map[row][col] == 1) {
                return new Point2D.Double(lastX, lastY);
            }

            lastX = rayX;
            lastY = rayY;
        }

        return new Point2D.Double(
                startX + directionX * VISION_RANGE,
                startY + directionY * VISION_RANGE
        );
    }

    public void draw(Graphics2D g2d, SpriteManager sprites) {
        int ix = (int) Math.round(x);
        int iy = (int) Math.round(y);
        int drawSize = 40;
        int offsetX = (size - drawSize) / 2;
        int offsetY = (size - drawSize) / 2 - 2;

        BufferedImage frame = sprites.getGuardFrame(getFacingDirection(), frameIndex);
        g2d.drawImage(frame, ix + offsetX, iy + offsetY, drawSize, drawSize, null);
    }

    public boolean checkCollision(Player player) {
        Rectangle guardRect = new Rectangle((int) Math.round(x), (int) Math.round(y), size, size);
        Rectangle playerRect = new Rectangle(
                (int) Math.round(player.getX()),
                (int) Math.round(player.getY()),
                player.getSize(),
                player.getSize()
        );
        return guardRect.intersects(playerRect);
    }
}