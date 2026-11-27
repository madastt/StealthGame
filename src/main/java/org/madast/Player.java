package org.madast;

import java.awt.*;

public class Player {
    private double x;
    private double y;
    private final int size = 32;

    public Player(double startX, double startY) {
        this.x = startX;
        this.y = startY;
    }

    public void draw(Graphics2D g2d) {
        int ix = (int) Math.round(x);
        int iy = (int) Math.round(y);

        g2d.setColor(Color.GREEN);
        g2d.fillRect(ix, iy, size, size);

        g2d.setColor(Color.DARK_GRAY);
        g2d.drawRect(ix, iy, size, size);
    }

    public double getX() { return x; }
    public void setX(double x) { this.x = x; }

    public double getY() { return y; }
    public void setY(double y) { this.y = y; }

    public int getSize() { return size; }
    public double getSpeed() { return 4.0; }
}