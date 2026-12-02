package org.madast.model;

import org.madast.media.SpriteManager;

import java.awt.*;

/**
 * Gracz: pozycja, hitbox 32x32 oraz 4-kierunkowa animacja chodu ze sprite sheeta.
 */
public class Player {

    private static final double FRAME_DURATION = 0.12;
    private static final int SIZE = 32;

    private double x, y, animTimer;
    private int frameIndex;
    private Direction direction = Direction.DOWN;

    public Player(double startX, double startY) { x = startX; y = startY; }

    public void updateAnimation(double dx, double dy, double dt) {
        if (dx != 0 || dy != 0) {
            direction = Math.abs(dx) >= Math.abs(dy)
                    ? (dx > 0 ? Direction.RIGHT : Direction.LEFT)
                    : (dy > 0 ? Direction.DOWN : Direction.UP);
            animTimer += dt;
            if (animTimer >= FRAME_DURATION) {
                animTimer -= FRAME_DURATION;
                frameIndex = (frameIndex + 1) % SpriteManager.WALK_FRAME_COUNT;
            }
        } else {
            frameIndex = 0;
            animTimer = 0.0;
        }
    }

    public void resetState(double startX, double startY) {
        x = startX; y = startY; animTimer = 0.0;
        direction = Direction.DOWN; frameIndex = 0;
    }

    public void draw(Graphics2D g2d, SpriteManager sprites) {
        int ix = (int) Math.round(x), iy = (int) Math.round(y), drawSize = 40;
        g2d.drawImage(sprites.getPlayerFrame(direction, frameIndex),
                ix + (SIZE - drawSize) / 2, iy + (SIZE - drawSize) / 2 - 2, drawSize, drawSize, null);
    }

    public Rectangle getHitbox() { return new Rectangle((int) Math.round(x), (int) Math.round(y), SIZE, SIZE); }
    public double getCenterX() { return x + SIZE / 2.0; }
    public double getCenterY() { return y + SIZE / 2.0; }
    public double getX() { return x; }
    public void setX(double x) { this.x = x; }
    public double getY() { return y; }
    public void setY(double y) { this.y = y; }
    public int getSize() { return SIZE; }
    public double getSpeed() { return 4.0; }
}
