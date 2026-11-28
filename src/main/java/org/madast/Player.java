package org.madast;

import java.awt.*;
import java.awt.image.BufferedImage;

public class Player {
    public static final int MAX_HP = 100;
    public static final int MAX_AMMO = 6;

    private double x;
    private double y;
    private final int size = 32;

    private int hp = MAX_HP;
    private int ammo = MAX_AMMO;
    private double damageFlashTimer = 0.0;
    private double healFlashTimer = 0.0;
    private double meleeDamageCooldown = 0.0;

    private Direction direction = Direction.DOWN;
    private int frameIndex = 0;
    private double animTimer = 0.0;
    private static final double FRAME_DURATION = 0.12;

    public Player(double startX, double startY) {
        this.x = startX;
        this.y = startY;
    }

    /**
     * Aktualizuje kierunek patrzenia (4 kierunki), klatki chodu oraz timery obrażeń.
     */
    public void updateAnimation(double dx, double dy, double dt) {
        if (damageFlashTimer > 0.0) {
            damageFlashTimer = Math.max(0.0, damageFlashTimer - dt);
        }
        if (healFlashTimer > 0.0) {
            healFlashTimer = Math.max(0.0, healFlashTimer - dt);
        }
        if (meleeDamageCooldown > 0.0) {
            meleeDamageCooldown = Math.max(0.0, meleeDamageCooldown - dt);
        }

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

    public void takeDamage(int amount) {
        hp = Math.max(0, hp - amount);
        damageFlashTimer = 0.25;
    }

    public boolean heal(int amount) {
        if (hp >= MAX_HP) {
            return false;
        }
        hp = Math.min(MAX_HP, hp + amount);
        healFlashTimer = 0.35;
        return true;
    }

    public boolean canTakeContactDamage() {
        return meleeDamageCooldown <= 0.0;
    }

    public void triggerContactDamageCooldown() {
        meleeDamageCooldown = 0.85;
    }

    public boolean consumeAmmo() {
        if (ammo > 0) {
            ammo--;
            return true;
        }
        return false;
    }

    public boolean isAlive() {
        return hp > 0;
    }

    public void resetState(double startX, double startY) {
        this.x = startX;
        this.y = startY;
        this.hp = MAX_HP;
        this.ammo = MAX_AMMO;
        this.damageFlashTimer = 0.0;
        this.healFlashTimer = 0.0;
        this.meleeDamageCooldown = 0.0;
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

        // Czerwona poświata przy obrażeniach lub zielona przy leczeniu (RATION)
        if (damageFlashTimer > 0.0) {
            g2d.setColor(new Color(255, 40, 40, 130));
            g2d.fillOval(ix - 4, iy - 4, size + 8, size + 8);
        } else if (healFlashTimer > 0.0) {
            g2d.setColor(new Color(60, 240, 120, 120));
            g2d.fillOval(ix - 4, iy - 4, size + 8, size + 8);
        }
    }

    public Rectangle getHitbox() {
        return new Rectangle((int) Math.round(x), (int) Math.round(y), size, size);
    }

    public double getCenterX() { return x + size / 2.0; }
    public double getCenterY() { return y + size / 2.0; }

    public double getX() { return x; }
    public void setX(double x) { this.x = x; }

    public double getY() { return y; }
    public void setY(double y) { this.y = y; }

    public int getSize() { return size; }
    public double getSpeed() { return 4.0; }
    public Direction getDirection() { return direction; }
    public int getHp() { return hp; }
    public int getAmmo() { return ammo; }
}
