package org.madast;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.event.MouseMotionListener;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

public class GamePanel extends JComponent implements ActionListener, KeyListener, MouseListener, MouseMotionListener {
    private final SpriteManager sprites = new SpriteManager();
    private final SoundManager soundManager = new SoundManager();
    private final Player player = new Player(64, 64);
    private final List<Guard> guards = new ArrayList<>();

    private long lastFrameTime = System.nanoTime();
    private double worldAnimTime = 0.0;
    private int bgAnimFrame = 0;

    private boolean upPressed, downPressed, leftPressed, rightPressed;
    private boolean gameStarted = false;
    private boolean gameOver = false;
    private boolean gameWon = false;
    private boolean hasItem = false;

    // Obsługa myszy i mechanika rzucania kamykiem (przynęta dla strażników)
    private double lastScale = 1.0;
    private int lastOffsetX = 0;
    private int lastOffsetY = 0;
    private double mouseWorldX = -1;
    private double mouseWorldY = -1;
    private boolean mouseInPanel = false;

    private Distraction activeDistraction = null;
    private double pebbleCooldown = 0.0;
    private static final double PEBBLE_COOLDOWN_TIME = 2.5;
    private static final double PEBBLE_THROW_RANGE = 320.0;

    // Klikalne przyciski rysowane na scenie (współrzędne mapy)
    private final Rectangle actionButtonRect = new Rectangle(296, 290, 240, 46);
    private final Rectangle muteButtonRect = new Rectangle(712, 5, 108, 24);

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
        this.addMouseListener(this);
        this.addMouseMotionListener(this);

        spawnGuards();

        Timer timer = new Timer(16, this);
        timer.start();
    }

    private void spawnGuards() {
        guards.clear();
        activeDistraction = null;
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
        this.lastScale = scale;
        this.lastOffsetX = offsetX;
        this.lastOffsetY = offsetY;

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

        // Kamyk / fala dźwiękowa (przynęta rzucona myszką)
        if (activeDistraction != null) {
            activeDistraction.draw(g2d);
        }

        // Celownik rzutu kamykiem w pozycji kursora myszy podczas gry
        if (gameStarted && !gameOver && !gameWon && mouseInPanel) {
            drawThrowReticle(g2d);
        }

        // Strażnicy i gracz (sprite sheety 4 kierunki + klatki chodu)
        for (Guard guard : guards) {
            guard.draw(g2d, sprites);
        }
        player.draw(g2d, sprites);

        // HUD u góry planszy
        drawHud(g2d, mapWidth);

        // Ekran startowy, przegranej lub wygranej
        if (!gameStarted) {
            drawStartScreen(g2d, mapWidth, mapHeight);
        } else if (gameOver) {
            drawEndScreen(g2d, mapWidth, mapHeight, "PRZEGRANA", Color.RED);
            // Czerwony wykrzyknik '!' w stylu MGS widoczny wyraźnie nad strażnikiem
            for (Guard guard : guards) {
                guard.drawSpottedMark(g2d);
            }
        } else if (gameWon) {
            drawEndScreen(g2d, mapWidth, mapHeight, "WYGRANA!", Color.GREEN);
        }

        // Przycisk wyciszenia zawsze dostępny w prawym górnym rogu
        drawMuteButton(g2d);
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        long now = System.nanoTime();
        double dt = (now - lastFrameTime) / 1_000_000_000.0;
        lastFrameTime = now;
        if (dt > 0.05) dt = 0.05; // zabezpieczenie przed skokiem po przeciąganiu okna
        double step = dt * 60.0;

        // Animacje tła działają również na ekranie startowym
        worldAnimTime += dt;
        bgAnimFrame = (int) (worldAnimTime / 0.55) % 2;

        if (!gameStarted || gameOver || gameWon) {
            repaint();
            return;
        }

        if (pebbleCooldown > 0.0) {
            pebbleCooldown = Math.max(0.0, pebbleCooldown - dt);
        }

        // Aktualizacja rzuconego kamyka i powiadomienie strażników po upadku
        if (activeDistraction != null) {
            activeDistraction.update(dt);
            if (activeDistraction.consumeJustLanded()) {
                soundManager.playPebble();
                for (Guard guard : guards) {
                    guard.hearSound(activeDistraction.getTargetX(), activeDistraction.getTargetY());
                }
            }
            if (activeDistraction.isFinished()) {
                activeDistraction = null;
            }
        }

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
                soundManager.playClick();
            } else {
                player.setX(mapPixelWidth - player.getSize());
            }
        } else if (player.getX() < 0) {
            if (roomX > 0) {
                roomX--;
                currentMap = worldMaps[roomY][roomX];
                player.setX(mapPixelWidth - player.getSize());
                spawnGuards();
                soundManager.playClick();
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
                soundManager.playClick();
            } else {
                player.setY(mapPixelHeight - player.getSize());
            }
        } else if (player.getY() < 0) {
            if (roomY > 0) {
                roomY--;
                currentMap = worldMaps[roomY][roomX];
                player.setY(mapPixelHeight - player.getSize());
                spawnGuards();
                soundManager.playClick();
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
            soundManager.playPickup();
        }

        if (hasItem && roomX == EXIT_ROOM_X && roomY == EXIT_ROOM_Y && playerRect.intersects(exitRect)) {
            gameWon = true;
            soundManager.stopBackground();
            soundManager.playWin();
            repaint();
            return;
        }

        // Aktualizacja strażników i wykrywanie gracza
        for (Guard guard : guards) {
            guard.update(step);
            if (guard.checkCollision(player) || guard.canSeePlayer(player, currentMap, TILE_SIZE)) {
                gameOver = true;
                guard.markSpottedPlayer();
                soundManager.stopBackground();
                soundManager.playAlert();
                break;
            }
        }

        repaint();
    }

    @Override
    public void keyPressed(KeyEvent e) {
        int code = e.getKeyCode();
        if (code == KeyEvent.VK_M) {
            soundManager.toggleMute();
            repaint();
            return;
        }
        if (!gameStarted && (code == KeyEvent.VK_ENTER || code == KeyEvent.VK_SPACE)) {
            startGame();
            return;
        }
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

    // --- Obsługa zdarzeń myszy (MouseListener + MouseMotionListener) ---

    private void updateMouseWorldPos(MouseEvent e) {
        mouseWorldX = (e.getX() - lastOffsetX) / lastScale;
        mouseWorldY = (e.getY() - lastOffsetY) / lastScale;
    }

    private boolean canThrowTo(double worldX, double worldY) {
        int col = (int) Math.floor(worldX / TILE_SIZE);
        int row = (int) Math.floor(worldY / TILE_SIZE);
        if (row < 0 || row >= currentMap.length || col < 0 || col >= currentMap[0].length) {
            return false;
        }
        if (currentMap[row][col] == 1) {
            return false; // nie można rzucić w ścianę
        }
        double px = player.getX() + player.getSize() / 2.0;
        double py = player.getY() + player.getSize() / 2.0;
        return Math.hypot(worldX - px, worldY - py) <= PEBBLE_THROW_RANGE;
    }

    @Override
    public void mousePressed(MouseEvent e) {
        requestFocusInWindow();
        updateMouseWorldPos(e);

        if (!SwingUtilities.isLeftMouseButton(e)) {
            return;
        }

        // Kliknięcie przycisku wyciszenia AUDIO w prawym górnym rogu
        if (muteButtonRect.contains(mouseWorldX, mouseWorldY)) {
            soundManager.toggleMute();
            repaint();
            return;
        }

        // Kliknięcie przycisku "GRAJ" na ekranie startowym
        if (!gameStarted) {
            if (actionButtonRect.contains(mouseWorldX, mouseWorldY)) {
                startGame();
            }
            return;
        }

        // Kliknięcie przycisku "ZAGRAJ PONOWNIE" na ekranie końca gry
        if (gameOver || gameWon) {
            if (actionButtonRect.contains(mouseWorldX, mouseWorldY)) {
                resetGame();
            }
            return;
        }

        // Rzut kamykiem podczas rozgrywki (odwraca uwagę pobliskich strażników)
        if (pebbleCooldown <= 0.0 && canThrowTo(mouseWorldX, mouseWorldY)) {
            double startX = player.getX() + player.getSize() / 2.0;
            double startY = player.getY() + player.getSize() / 2.0;
            activeDistraction = new Distraction(startX, startY, mouseWorldX, mouseWorldY);
            pebbleCooldown = PEBBLE_COOLDOWN_TIME;
        }
    }

    @Override
    public void mouseMoved(MouseEvent e) {
        mouseInPanel = true;
        updateMouseWorldPos(e);
    }

    @Override
    public void mouseDragged(MouseEvent e) {
        mouseInPanel = true;
        updateMouseWorldPos(e);
    }

    @Override
    public void mouseEntered(MouseEvent e) {
        mouseInPanel = true;
        updateMouseWorldPos(e);
    }

    @Override
    public void mouseExited(MouseEvent e) {
        mouseInPanel = false;
    }

    @Override
    public void mouseClicked(MouseEvent e) {}

    @Override
    public void mouseReleased(MouseEvent e) {}

    private void startGame() {
        gameStarted = true;
        lastFrameTime = System.nanoTime();
        soundManager.playClick();
        soundManager.startBackground();
        repaint();
    }

    private void resetGame() {
        gameOver = false;
        gameWon = false;
        hasItem = false;
        pebbleCooldown = 0.0;
        activeDistraction = null;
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
        soundManager.playClick();
        soundManager.startBackground();
        repaint();
    }

    private void drawThrowReticle(Graphics2D g2d) {
        if (mouseWorldY < 34) {
            return; // nie rysuj celownika na pasku HUD
        }
        int mx = (int) Math.round(mouseWorldX);
        int my = (int) Math.round(mouseWorldY);

        boolean inRangeAndFloor = canThrowTo(mouseWorldX, mouseWorldY);
        Color reticleColor;
        if (!inRangeAndFloor) {
            reticleColor = new Color(220, 70, 70, 150);
        } else if (pebbleCooldown > 0.0) {
            reticleColor = new Color(240, 190, 60, 160);
        } else {
            reticleColor = new Color(80, 235, 160, 190);
        }

        Stroke oldStroke = g2d.getStroke();
        g2d.setStroke(new BasicStroke(2f));
        g2d.setColor(reticleColor);
        g2d.drawOval(mx - 10, my - 10, 20, 20);
        g2d.drawLine(mx - 14, my, mx - 6, my);
        g2d.drawLine(mx + 6, my, mx + 14, my);
        g2d.drawLine(mx, my - 14, mx, my - 6);
        g2d.drawLine(mx, my + 6, mx, my + 14);
        g2d.setStroke(oldStroke);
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
        g2d.setColor(new Color(0, 0, 0, 175));
        g2d.fillRect(0, 0, mapWidth, 34);

        g2d.setFont(new Font("Arial", Font.BOLD, 15));
        g2d.setColor(Color.WHITE);
        String goal = hasItem ? "Cel: Dotrzyj do wyjscia [1,1]!" : "Cel: Zdobadz przedmiot [1,0]";
        g2d.drawString("Pokoj: [" + roomX + "," + roomY + "]  |  " + goal, 14, 22);

        String pebbleStatus = (pebbleCooldown <= 0.0)
                ? "Kamyk (LPM): GOTOWY"
                : String.format("Kamyk (LPM): %.1fs", pebbleCooldown);
        g2d.setColor(pebbleCooldown <= 0.0 ? new Color(110, 240, 170) : new Color(240, 195, 80));
        FontMetrics fm = g2d.getFontMetrics();
        g2d.drawString(pebbleStatus, muteButtonRect.x - fm.stringWidth(pebbleStatus) - 16, 22);
    }

    private void drawMuteButton(Graphics2D g2d) {
        boolean muted = soundManager.isMuted();
        boolean hovered = mouseInPanel && muteButtonRect.contains(mouseWorldX, mouseWorldY);

        Color fill = muted
                ? (hovered ? new Color(185, 65, 65) : new Color(145, 45, 45))
                : (hovered ? new Color(65, 130, 195) : new Color(45, 95, 145));

        g2d.setColor(fill);
        g2d.fillRoundRect(muteButtonRect.x, muteButtonRect.y, muteButtonRect.width, muteButtonRect.height, 8, 8);
        g2d.setColor(new Color(220, 230, 240));
        g2d.drawRoundRect(muteButtonRect.x, muteButtonRect.y, muteButtonRect.width, muteButtonRect.height, 8, 8);

        g2d.setFont(new Font("Arial", Font.BOLD, 12));
        String label = muted ? "AUDIO: OFF [M]" : "AUDIO: ON [M]";
        FontMetrics fm = g2d.getFontMetrics();
        int tx = muteButtonRect.x + (muteButtonRect.width - fm.stringWidth(label)) / 2;
        int ty = muteButtonRect.y + (muteButtonRect.height + fm.getAscent() - fm.getDescent()) / 2;
        g2d.setColor(Color.WHITE);
        g2d.drawString(label, tx, ty);
    }

    private void drawStartScreen(Graphics2D g2d, int mapWidth, int mapHeight) {
        g2d.setColor(new Color(0, 0, 0, 200));
        g2d.fillRect(0, 0, mapWidth, mapHeight);

        g2d.setFont(new Font("Arial", Font.BOLD, 44));
        g2d.setColor(new Color(90, 235, 140));
        drawCenteredText(g2d, "STEALTH GAME", mapWidth, 125);

        g2d.setFont(new Font("Arial", Font.PLAIN, 18));
        g2d.setColor(Color.WHITE);
        drawCenteredText(g2d, "WSAD / Strzalki - poruszanie sie   |   M - wyciszenie dzwieku", mapWidth, 180);
        drawCenteredText(g2d, "Lewy przycisk myszy (LPM) - rzut kamykiem (odwraca uwage straznikow)", mapWidth, 210);
        drawCenteredText(g2d, "Zdobadz tajne dane w pokoju [1,0] i ucieknij przez wyjscie w [1,1]", mapWidth, 240);

        drawButton(g2d, actionButtonRect, "GRAJ", new Color(45, 175, 95), new Color(65, 210, 120));
    }

    private void drawEndScreen(Graphics2D g2d, int mapWidth, int mapHeight, String title, Color titleColor) {
        g2d.setColor(new Color(0, 0, 0, 165));
        g2d.fillRect(0, 0, mapWidth, mapHeight);

        g2d.setFont(new Font("Arial", Font.BOLD, 44));
        g2d.setColor(titleColor);
        drawCenteredText(g2d, title, mapWidth, 195);

        g2d.setFont(new Font("Arial", Font.PLAIN, 18));
        g2d.setColor(Color.WHITE);
        drawCenteredText(g2d, "Nacisnij R lub kliknij przycisk ponizej", mapWidth, 245);

        drawButton(g2d, actionButtonRect, "ZAGRAJ PONOWNIE", new Color(60, 120, 200), new Color(85, 150, 235));
    }

    private void drawButton(Graphics2D g2d, Rectangle rect, String label, Color normalColor, Color hoverColor) {
        boolean hovered = mouseInPanel && rect.contains(mouseWorldX, mouseWorldY);
        g2d.setColor(hovered ? hoverColor : normalColor);
        g2d.fillRoundRect(rect.x, rect.y, rect.width, rect.height, 14, 14);

        g2d.setColor(Color.WHITE);
        g2d.drawRoundRect(rect.x, rect.y, rect.width, rect.height, 14, 14);

        g2d.setFont(new Font("Arial", Font.BOLD, 19));
        FontMetrics fm = g2d.getFontMetrics();
        int tx = rect.x + (rect.width - fm.stringWidth(label)) / 2;
        int ty = rect.y + (rect.height + fm.getAscent() - fm.getDescent()) / 2;
        g2d.drawString(label, tx, ty);
    }

    private void drawCenteredText(Graphics2D g2d, String text, int mapWidth, int y) {
        FontMetrics fm = g2d.getFontMetrics();
        int x = (mapWidth - fm.stringWidth(text)) / 2;
        g2d.drawString(text, x, y);
    }
}