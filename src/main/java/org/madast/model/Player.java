package org.madast.model;

import org.madast.media.SpriteManager;

import java.awt.*;

/**
 * Gracz (Naked Snake): ruch, 4-kierunkowa animacja chodu, HP, amunicja i błyski efektów.
 */
public class Player {

    public static final int MAX_HP = 100, MAX_AMMO = 6;
    private static final double FRAME_DURATION = 0.12;
    private static final int SIZE = 32;

    private double x, y, damageFlashTimer, healFlashTimer, meleeDamageCooldown, animTimer;
    private int hp = MAX_HP, ammo = MAX_AMMO, frameIndex;
    private Direction direction = Direction.DOWN;

    public Player(double startX, double startY) { x = startX; y = startY; }

    public void updateAnimation(double dx, double dy, double dt) {
        damageFlashTimer = Math.max(0.0, damageFlashTimer - dt);
        healFlashTimer = Math.max(0.0, healFlashTimer - dt);
        meleeDamageCooldown = Math.max(0.0, meleeDamageCooldown - dt);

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

    public void takeDamage(int amount) { hp = Math.max(0, hp - amount); damageFlashTimer = 0.25; }

    public boolean heal(int amount) {
        if (hp >= MAX_HP) return false;
        hp = Math.min(MAX_HP, hp + amount);
        healFlashTimer = 0.35;
        return true;
    }

    public boolean canTakeContactDamage() { return meleeDamageCooldown <= 0.0; }
    public void triggerContactDamageCooldown() { meleeDamageCooldown = 0.85; }
    public boolean consumeAmmo() { if (ammo <= 0) return false; ammo--; return true; }
    public boolean isAlive() { return hp > 0; }

    public void resetState(double startX, double startY) {
        x = startX; y = startY; hp = MAX_HP; ammo = MAX_AMMO;
        damageFlashTimer = healFlashTimer = meleeDamageCooldown = animTimer = 0.0;
        direction = Direction.DOWN; frameIndex = 0;
    }

    public void draw(Graphics2D g2d, SpriteManager sprites) {
        int ix = (int) Math.round(x), iy = (int) Math.round(y), drawSize = 40;
        g2d.drawImage(sprites.getPlayerFrame(direction, frameIndex),
                ix + (SIZE - drawSize) / 2, iy + (SIZE - drawSize) / 2 - 2, drawSize, drawSize, null);

        if (damageFlashTimer > 0.0 || healFlashTimer > 0.0) {
            g2d.setColor(damageFlashTimer > 0.0 ? new Color(255, 40, 40, 130) : new Color(60, 240, 120, 120));
            g2d.fillOval(ix - 4, iy - 4, SIZE + 8, SIZE + 8);
        }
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
    public int getHp() { return hp; }
    public int getAmmo() { return ammo; }
}
