package org.madast.model;

import org.madast.media.SpriteManager;

import java.awt.*;

/**
 * Strażnik patrolujący trasę A <-> B: stożek widzenia (Vision) oraz reakcja na rzucony kamyk ('?').
 */
public class Guard {

    private static final int SIZE = 32, VISION_RANGE = 220;
    private static final double VISION_ANGLE = 60.0, PATROL_SPEED = 1.5, ROTATION_SPEED = 3.0;
    private static final double HEARING_RANGE = 260.0, INVESTIGATE_DURATION = 3.0, FRAME_DURATION = 0.16;

    private final double startX, startY, endX, endY, forwardAngle, backwardAngle;
    private double x, y, visionDirection, investigateAngle, investigateTimer, animTimer;
    private int frameIndex;
    private boolean movingToEnd = true, turning, alerted;

    public Guard(int startX, int startY, int endX, int endY) {
        this.startX = x = startX;
        this.startY = y = startY;
        this.endX = endX;
        this.endY = endY;
        forwardAngle = Vision.normalizeAngle(Math.toDegrees(Math.atan2(endY - startY, endX - startX)));
        backwardAngle = Vision.normalizeAngle(forwardAngle + 180.0);
        visionDirection = forwardAngle;
    }

    public void hearSound(double sx, double sy) {
        if (Math.hypot(sx - getCenterX(), sy - getCenterY()) > HEARING_RANGE) return;
        investigateAngle = Vision.normalizeAngle(Math.toDegrees(Math.atan2(sy - getCenterY(), sx - getCenterX())));
        investigateTimer = INVESTIGATE_DURATION;
    }

    public void setAlerted() { alerted = true; }

    public void update(double step, int[][] map, int tileSize) {
        double dt = step / 60.0;

        // 1. Badanie dźwięku kamyka ('?')
        if (investigateTimer > 0.0) {
            investigateTimer = Math.max(0.0, investigateTimer - dt);
            resetWalkAnim();
            rotateToward(investigateAngle, ROTATION_SPEED * 1.5 * step);
            if (investigateTimer == 0.0) turning = true;
            return;
        }

        // 2. Obrót na końcu trasy patrolu
        if (turning) {
            resetWalkAnim();
            if (rotateToward(movingToEnd ? forwardAngle : backwardAngle, ROTATION_SPEED * step)) turning = false;
            return;
        }

        // 3. Patrol od punktu A do punktu B
        double tx = movingToEnd ? endX : startX, ty = movingToEnd ? endY : startY;
        double dx = tx - x, dy = ty - y, dist = Math.hypot(dx, dy), moveStep = PATROL_SPEED * step;
        if (dist <= moveStep) {
            x = tx; y = ty; movingToEnd = !movingToEnd; turning = true;
            resetWalkAnim();
            return;
        }
        double sx = (dx / dist) * moveStep, sy = (dy / dist) * moveStep;
        if (LevelData.canMoveTo(x + sx, y + sy, SIZE, map, tileSize, false)) {
            x += sx; y += sy;
            animTimer += dt;
            if (animTimer >= FRAME_DURATION) { animTimer -= FRAME_DURATION; frameIndex = (frameIndex + 1) % SpriteManager.WALK_FRAME_COUNT; }
        } else {
            movingToEnd = !movingToEnd; turning = true; resetWalkAnim();
        }
    }

    private void resetWalkAnim() { frameIndex = 0; animTimer = 0.0; }

    private boolean rotateToward(double targetAngle, double maxDelta) {
        double diff = Vision.normalizeAngle(targetAngle - visionDirection);
        if (Math.abs(diff) <= maxDelta) { visionDirection = targetAngle; return true; }
        visionDirection = Vision.normalizeAngle(visionDirection + Math.signum(diff) * maxDelta);
        return false;
    }

    private Direction getFacingDirection() {
        if (visionDirection >= -45.0 && visionDirection < 45.0) return Direction.RIGHT;
        if (visionDirection >= 45.0 && visionDirection < 135.0) return Direction.DOWN;
        return (visionDirection >= -135.0 && visionDirection < -45.0) ? Direction.UP : Direction.LEFT;
    }

    public boolean canSeePlayer(Player player, int[][] map, int tileSize) {
        return Vision.canSee(getCenterX(), getCenterY(), visionDirection, VISION_RANGE, VISION_ANGLE,
                player.getCenterX(), player.getCenterY(), map, tileSize);
    }

    public boolean checkCollision(Player player) { return getHitbox().intersects(player.getHitbox()); }

    public void drawVision(Graphics2D g2d, int[][] map, int tileSize) {
        Vision.drawCone(g2d, getCenterX(), getCenterY(), visionDirection, VISION_RANGE, VISION_ANGLE, map, tileSize,
                alerted ? new Color(255, 45, 30, 95) : new Color(255, 0, 0, 50),
                alerted ? new Color(255, 80, 40, 185) : new Color(255, 0, 0, 120));
    }

    public void draw(Graphics2D g2d, SpriteManager sprites) {
        int ix = (int) Math.round(x), iy = (int) Math.round(y), drawSize = 40;
        g2d.drawImage(sprites.getGuardFrame(getFacingDirection(), frameIndex),
                ix + (SIZE - drawSize) / 2, iy + (SIZE - drawSize) / 2 - 2, drawSize, drawSize, null);

        if (alerted) {
            int cx = (int) Math.round(getCenterX()), topY = iy - 24;
            g2d.setColor(Color.BLACK); g2d.fillRect(cx - 3, topY - 1, 7, 13); g2d.fillRect(cx - 3, topY + 14, 7, 6);
            g2d.setColor(new Color(255, 45, 45)); g2d.fillRect(cx - 2, topY, 5, 11); g2d.fillRect(cx - 2, topY + 15, 5, 4);
        } else if (investigateTimer > 0.0) {
            g2d.setFont(new Font("Arial", Font.BOLD, 18));
            g2d.setColor(Color.BLACK); g2d.drawString("?", ix + SIZE / 2 - 4, iy - 10);
            g2d.setColor(Color.YELLOW); g2d.drawString("?", ix + SIZE / 2 - 5, iy - 11);
        }
    }

    public Rectangle getHitbox() { return new Rectangle((int) Math.round(x), (int) Math.round(y), SIZE, SIZE); }
    public double getCenterX() { return x + SIZE / 2.0; }
    public double getCenterY() { return y + SIZE / 2.0; }
}
