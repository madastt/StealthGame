package org.madast;

import java.awt.*;
import java.awt.image.BufferedImage;

public class Player {
    private double x;
    private double y;
    private final int size = 32;

    private Direction direction = Direction.DOWN;
    private int frameIndex = 0;
    private double animTimer = 0.0;
    private static final double FRAME_DURATION = 0.12; // sekundy na klatkę animacji chodu

    public Player(double startX, double startY) {
        this.x = startX;
        this.y = startY;
    }

    /**
     * Aktualizuje kierunek patrzenia (4 kierunki) oraz cykliczną zmianę klatek chodu.
     */
    public void updateAnimation(double dx, double dy, double dt) {
        boolean moving = (dx != 0 || dy != 0);

        if (moving) {
            if (Math.abs(dx) >= Math.abs(dy)) {
                direction = (dx > 0) ? Direction.RIGHT : Direction.LEFT;
            } else {
                direction = (dy > 0) ? Direction.DOWN : Direction.UP;
            }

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
        this.x = startX;
        this.y = startY;
        this.direction = Direction.DOWN;
        this.frameIndex = 0;
        this.animTimer = 0.0;
    }

    public void draw(Graphics2D g2d, SpriteManager sprites) {
        int ix = (int) Math.round(x);
        int iy = (int) Math.round(y);
        int drawSize = 40;
        int offsetX = (size - drawSize) / 2;
        int offsetY = (size - drawSize) / 2 - 2;

        BufferedImage frame = sprites.getPlayerFrame(direction, frameIndex);
        g2d.drawImage(frame, ix + offsetX, iy + offsetY, drawSize, drawSize, null);
    }

    public double getX() { return x; }
    public void setX(double x) { this.x = x; }

    public double getY() { return y; }
    public void setY(double y) { this.y = y; }

    public int getSize() { return size; }
    public double getSpeed() { return 4.0; }
    public Direction getDirection() { return direction; }
}
