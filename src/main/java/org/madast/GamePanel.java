package org.madast;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

public class GamePanel extends JComponent implements ActionListener, KeyListener {
    private final SpriteManager sprites = new SpriteManager();
    private final Player player = new Player(64, 64);
    private final List<Guard> guards = new ArrayList<>();

    private long lastFrameTime = System.nanoTime();
    private double worldAnimTime = 0.0;
    private int bgAnimFrame = 0;

    private boolean upPressed, downPressed, leftPressed, rightPressed;
    private boolean gameOver = false;
    private boolean gameWon = false;
    private boolean hasItem = false;

    private final int TILE_SIZE = 64;

    // Lokalizacja przedmiotu do zdobycia (prawy górny pokój: roomY=0, roomX=1)
    private static final int ITEM_ROOM_X = 1;
    private static final int ITEM_ROOM_Y = 0;
    private final Rectangle itemRect = new Rectangle(11 * TILE_SIZE + 16, 5 * TILE_SIZE + 16, 32, 32);

    // Lokalizacja wyjścia z mapy (prawy dolny pokój: roomY=1, roomX=1)
    private static final int EXIT_ROOM_X = 1;
    private static final int EXIT_ROOM_Y = 1;
    private final Rectangle exitRect = new Rectangle(11 * TILE_SIZE, 5 * TILE_SIZE, TILE_SIZE, TILE_SIZE);

    private final int[][][][] worldMaps = {
            // Wiersz 0 (górne pokoje)
            {
                    {
                            {1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1},
                            {1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0},
                            {1, 0, 0, 0, 0, 1, 0, 0, 1, 1, 1, 0, 0},
                            {1, 0, 1, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0},
                            {1, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0},
                            {1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1},
                            {1, 1, 1, 1, 1, 1, 0, 0, 1, 1, 1, 1, 1}
                    },
                    {
                            {1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1},
                            {0, 0, 0, 0, 0, 0, 0, 1, 1, 1, 1, 1, 1},
                            {0, 0, 1, 1, 1, 1, 0, 1, 0, 0, 0, 0, 1},
                            {0, 0, 0, 0, 0, 1, 0, 1, 0, 1, 1, 0, 1},
                            {0, 0, 1, 1, 0, 1, 0, 0, 0, 1, 0, 0, 1},
                            {1, 0, 0, 1, 0, 0, 0, 1, 1, 1, 0, 0, 1},
                            {1, 1, 1, 1, 1, 1, 0, 0, 1, 1, 1, 1, 1}
                    }
            },
            // Wiersz 1 (dolne pokoje)
            {
                    {
                            {1, 1, 1, 1, 1, 1, 0, 0, 1, 1, 1, 1, 1},
                            {1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
                            {1, 0, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 0},
                            {1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
                            {1, 1, 1, 1, 1, 1, 0, 1, 1, 1, 1, 1, 1},
                            {1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1},
                            {1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1}
                    },
                    {
                            {1, 1, 1, 1, 1, 1, 0, 0, 1, 1, 1, 1, 1},
                            {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1},
                            {0, 0, 1, 1, 1, 1, 1, 1, 1, 1, 1, 0, 1},
                            {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1},
                            {1, 1, 1, 1, 1, 1, 0, 1, 1, 1, 1, 1, 1},
                            {1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1},
                            {1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1}
                    }
            }
    };

    private int roomX = 0;
    private int roomY = 0;
    private int[][] currentMap = worldMaps[roomY][roomX];

    public GamePanel() {
        this.setPreferredSize(new Dimension(currentMap[0].length * TILE_SIZE, currentMap.length * TILE_SIZE));
        this.setFocusable(true);
        this.addKeyListener(this);

        spawnGuards();

        Timer timer = new Timer(16, this);
        timer.start();
    }

    private void spawnGuards() {
        guards.clear();
        if (roomX == 0 && roomY == 0) {
            guards.add(new Guard(256, 192, 448, 192)); // patrol poziomy
        } else if (roomX == 1 && roomY == 0) {
            guards.add(new Guard(384, 64, 384, 320));  // patrol pionowy przy wejściu do skarbca
        } else if (roomX == 0 && roomY == 1) {
            guards.add(new Guard(128, 192, 640, 192)); // patrol poziomy przez korytarz
        } else if (roomX == 1 && roomY == 1) {
            guards.add(new Guard(192, 64, 640, 64));   // górny korytarz
            guards.add(new Guard(640, 192, 192, 192)); // środkowy korytarz w przeciwną stronę
        }
    }

    private boolean canMoveTo(double x, double y) {
        int ix = (int) Math.floor(x);
        int iy = (int) Math.floor(y);
        int leftCol = ix / TILE_SIZE;
        int rightCol = (ix + player.getSize() - 1) / TILE_SIZE;
        int topRow = iy / TILE_SIZE;
        int bottomRow = (iy + player.getSize() - 1) / TILE_SIZE;
        if (topRow < 0 || bottomRow >= currentMap.length || leftCol < 0 || rightCol >= currentMap[0].length) {
            return true;
        }
        return currentMap[topRow][leftCol] != 1 &&
                currentMap[topRow][rightCol] != 1 &&
                currentMap[bottomRow][leftCol] != 1 &&
                currentMap[bottomRow][rightCol] != 1;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2d = (Graphics2D) g;

        // Ręczne wypełnienie tła (wymagane dla JComponent)
        g2d.setColor(Color.BLACK);
        g2d.fillRect(0, 0, getWidth(), getHeight());

        g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);

        int mapWidth = currentMap[0].length * TILE_SIZE;
        int mapHeight = currentMap.length * TILE_SIZE;

        double scale = Math.min((double) getWidth() / mapWidth, (double) getHeight() / mapHeight);
        int offsetX = (int) ((getWidth() - (mapWidth * scale)) / 2);
        int offsetY = (int) ((getHeight() - (mapHeight * scale)) / 2);

        g2d.translate(offsetX, offsetY);
        g2d.scale(scale, scale);

        // Podłoga i animowane kafelki tła (kratki z mrugającą diodą)
        for (int row = 0; row < currentMap.length; row++) {
            for (int col = 0; col < currentMap[0].length; col++) {
                if (currentMap[row][col] == 0) {
                    boolean isVentTile = ((row + col) % 5 == 0);
                    BufferedImage tileImg = isVentTile
                            ? sprites.getFloorVentFrame(bgAnimFrame)
                            : sprites.getFloorTile();
                    g2d.drawImage(tileImg, col * TILE_SIZE, row * TILE_SIZE, TILE_SIZE, TILE_SIZE, null);
                }
            }
        }

        // Wyjście z mapy (animowane po odblokowaniu, w pokoju [1, 1])
        if (roomX == EXIT_ROOM_X && roomY == EXIT_ROOM_Y) {
            BufferedImage exitImg = hasItem
                    ? sprites.getExitOpenFrame(bgAnimFrame)
                    : sprites.getExitLockedTile();
            g2d.drawImage(exitImg, exitRect.x, exitRect.y, exitRect.width, exitRect.height, null);
        }

        // Pola widzenia strażników
        for (Guard guard : guards) {
            guard.drawVision(g2d, currentMap, TILE_SIZE);
        }

        // Ściany z tilesetu na wierzchu stożków widzenia
        for (int row = 0; row < currentMap.length; row++) {
            for (int col = 0; col < currentMap[0].length; col++) {
                if (currentMap[row][col] == 1) {
                    g2d.drawImage(sprites.getWallTile(), col * TILE_SIZE, row * TILE_SIZE, TILE_SIZE, TILE_SIZE, null);
                }
            }
        }

        // Przedmiot do zdobycia (animacja skali i orientacji przez AffineTransform, w pokoju [1, 0])
        if (!hasItem && roomX == ITEM_ROOM_X && roomY == ITEM_ROOM_Y) {
            drawAnimatedItem(g2d);
        }

        // Strażnicy i gracz (sprite sheety 4 kierunki + klatki chodu)
        for (Guard guard : guards) {
            guard.draw(g2d, sprites);
        }
        player.draw(g2d, sprites);

        // HUD u góry planszy
        drawHud(g2d, mapWidth);

        // Ekran przegranej lub wygranej
        if (gameOver) {
            drawEndScreen(g2d, mapWidth, mapHeight, "PRZEGRANA", Color.RED);
        } else if (gameWon) {
            drawEndScreen(g2d, mapWidth, mapHeight, "WYGRANA!", Color.GREEN);
        }
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        long now = System.nanoTime();
        double dt = (now - lastFrameTime) / 1_000_000_000.0;
        lastFrameTime = now;
        if (dt > 0.05) dt = 0.05; // zabezpieczenie przed skokiem po przeciąganiu okna
        double step = dt * 60.0;

        if (gameOver || gameWon) {
            return;
        }

        // Aktualizacja czasu animacji tła, wyjścia i przedmiotu
        worldAnimTime += dt;
        bgAnimFrame = (int) (worldAnimTime / 0.55) % 2;

        // Ruch gracza (ze znormalizowaną prędkością po skosie)
        double dx = 0;
        double dy = 0;
        if (upPressed) dy -= 1;
        if (downPressed) dy += 1;
        if (leftPressed) dx -= 1;
        if (rightPressed) dx += 1;

        if (dx != 0 || dy != 0) {
            double len = Math.hypot(dx, dy);
            dx = (dx / len) * player.getSpeed() * step;
            dy = (dy / len) * player.getSpeed() * step;
        }

        double nextY = player.getY() + dy;
        if (canMoveTo(player.getX(), nextY)) {
            player.setY(nextY);
        }

        double nextX = player.getX() + dx;
        if (canMoveTo(nextX, player.getY())) {
            player.setX(nextX);
        }

        player.updateAnimation(dx, dy, dt);

        int mapPixelWidth = currentMap[0].length * TILE_SIZE;
        int mapPixelHeight = currentMap.length * TILE_SIZE;

        // Zmiana pokojów (Prawo / Lewo)
        if (player.getX() > mapPixelWidth - player.getSize()) {
            if (roomX < worldMaps[0].length - 1) {
                roomX++;
                currentMap = worldMaps[roomY][roomX];
                player.setX(0);
                spawnGuards();
            } else {
                player.setX(mapPixelWidth - player.getSize());
            }
        } else if (player.getX() < 0) {
            if (roomX > 0) {
                roomX--;
                currentMap = worldMaps[roomY][roomX];
                player.setX(mapPixelWidth - player.getSize());
                spawnGuards();
            } else {
                player.setX(0);
            }
        }

        // Zmiana pokojów (Dół / Góra)
        if (player.getY() > mapPixelHeight - player.getSize()) {
            if (roomY < worldMaps.length - 1) {
                roomY++;
                currentMap = worldMaps[roomY][roomX];
                player.setY(0);
                spawnGuards();
            } else {
                player.setY(mapPixelHeight - player.getSize());
            }
        } else if (player.getY() < 0) {
            if (roomY > 0) {
                roomY--;
                currentMap = worldMaps[roomY][roomX];
                player.setY(mapPixelHeight - player.getSize());
                spawnGuards();
            } else {
                player.setY(0);
            }
        }

        // Sprawdzenie zdobycia przedmiotu i dotarcia do wyjścia
        Rectangle playerRect = new Rectangle(
                (int) Math.round(player.getX()),
                (int) Math.round(player.getY()),
                player.getSize(),
                player.getSize()
        );

        if (!hasItem && roomX == ITEM_ROOM_X && roomY == ITEM_ROOM_Y && playerRect.intersects(itemRect)) {
            hasItem = true;
        }

        if (hasItem && roomX == EXIT_ROOM_X && roomY == EXIT_ROOM_Y && playerRect.intersects(exitRect)) {
            gameWon = true;
            repaint();
            return;
        }

        // Aktualizacja strażników i wykrywanie gracza
        for (Guard guard : guards) {
            guard.update(step);
            if (guard.checkCollision(player) || guard.canSeePlayer(player, currentMap, TILE_SIZE)) {
                gameOver = true;
                break;
            }
        }

        repaint();
    }

    @Override
    public void keyPressed(KeyEvent e) {
        int code = e.getKeyCode();
        if (code == KeyEvent.VK_W || code == KeyEvent.VK_UP) upPressed = true;
        if (code == KeyEvent.VK_S || code == KeyEvent.VK_DOWN) downPressed = true;
        if (code == KeyEvent.VK_A || code == KeyEvent.VK_LEFT) leftPressed = true;
        if (code == KeyEvent.VK_D || code == KeyEvent.VK_RIGHT) rightPressed = true;
        if (code == KeyEvent.VK_R && (gameOver || gameWon)) {
            resetGame();
        }
    }

    @Override
    public void keyReleased(KeyEvent e) {
        int code = e.getKeyCode();
        if (code == KeyEvent.VK_W || code == KeyEvent.VK_UP) upPressed = false;
        if (code == KeyEvent.VK_S || code == KeyEvent.VK_DOWN) downPressed = false;
        if (code == KeyEvent.VK_A || code == KeyEvent.VK_LEFT) leftPressed = false;
        if (code == KeyEvent.VK_D || code == KeyEvent.VK_RIGHT) rightPressed = false;
    }

    @Override
    public void keyTyped(KeyEvent e) {}

    private void resetGame() {
        gameOver = false;
        gameWon = false;
        hasItem = false;
        upPressed = false;
        downPressed = false;
        leftPressed = false;
        rightPressed = false;

        player.resetState(64, 64);
        roomX = 0;
        roomY = 0;
        currentMap = worldMaps[roomY][roomX];
        spawnGuards();
        lastFrameTime = System.nanoTime();
        repaint();
    }

    private void drawAnimatedItem(Graphics2D g2d) {
        BufferedImage itemImg = sprites.getItemSprite();
        double centerX = itemRect.getCenterX();
        double centerY = itemRect.getCenterY();

        // Dynamiczna zmiana skali i orientacji (rotacji) przez AffineTransform
        double pulseScale = 1.15 + 0.15 * Math.sin(worldAnimTime * 4.5);
        double tiltAngle = 0.18 * Math.sin(worldAnimTime * 3.0);

        AffineTransform saved = g2d.getTransform();
        g2d.translate(centerX, centerY);
        g2d.rotate(tiltAngle);
        g2d.scale(pulseScale, pulseScale);
        g2d.drawImage(itemImg, -itemRect.width / 2, -itemRect.height / 2, itemRect.width, itemRect.height, null);
        g2d.setTransform(saved);
    }

    private void drawHud(Graphics2D g2d, int mapWidth) {
        g2d.setColor(new Color(0, 0, 0, 160));
        g2d.fillRect(0, 0, mapWidth, 34);

        g2d.setFont(new Font("Arial", Font.BOLD, 16));
        g2d.setColor(Color.WHITE);
        String goal = hasItem ? "Cel: Dotrzyj do wyjscia (pokoj [1,1])!" : "Cel: Zdobadz przedmiot (pokoj [1,0])";
        g2d.drawString("Pokoj: [" + roomX + "," + roomY + "]   |   " + goal, 16, 22);
    }

    private void drawEndScreen(Graphics2D g2d, int mapWidth, int mapHeight, String title, Color titleColor) {
        g2d.setColor(new Color(0, 0, 0, 190));
        g2d.fillRect(0, 0, mapWidth, mapHeight);

        g2d.setFont(new Font("Arial", Font.BOLD, 40));
        g2d.setColor(titleColor);
        FontMetrics fm = g2d.getFontMetrics();
        int titleX = (mapWidth - fm.stringWidth(title)) / 2;
        int titleY = mapHeight / 2;
        g2d.drawString(title, titleX, titleY);

        g2d.setFont(new Font("Arial", Font.PLAIN, 20));
        g2d.setColor(Color.WHITE);
        String message = "Nacisnij R, aby zagrac ponownie";
        fm = g2d.getFontMetrics();
        int messageX = (mapWidth - fm.stringWidth(message)) / 2;
        g2d.drawString(message, messageX, titleY + 40);
    }
}