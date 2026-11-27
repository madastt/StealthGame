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
import java.util.Iterator;
import java.util.List;

public class GamePanel extends JComponent implements ActionListener, KeyListener, MouseListener, MouseMotionListener {
    private final SpriteManager sprites = new SpriteManager();
    private final SoundManager soundManager = new SoundManager();
    private final Player player = new Player(64, 64);

    // Zapamiętywany stan strażników w każdym z 4 pokojów (zabici nie odradzają się po powrocie)
    @SuppressWarnings("unchecked")
    private final List<Guard>[][] roomGuards = new List[2][2];

    private final List<Bullet> bullets = new ArrayList<>();
    private final List<SlashEffect> slashEffects = new ArrayList<>();

    private long lastFrameTime = System.nanoTime();
    private double worldAnimTime = 0.0;
    private int bgAnimFrame = 0;

    private boolean upPressed, downPressed, leftPressed, rightPressed;
    private boolean gameStarted = false;
    private boolean gameOver = false;
    private boolean gameWon = false;
    private boolean hasItem = false;

    // System alarmu MGS (ALERT + posiłki)
    private boolean alertMode = false;
    private double alertTimer = 0.0;
    private static final double ALERT_DURATION = 15.0;
    private static final int MAX_REINFORCEMENTS_PER_ROOM = 2;

    // Wyposażenie gracza: 1 = Pistolet, 2 = Nóż, 3 = Kamyk
    private WeaponType selectedWeapon = WeaponType.PISTOL;
    private double shootCooldown = 0.0;
    private double knifeCooldown = 0.0;
    private double pebbleCooldown = 0.0;
    private static final double PISTOL_COOLDOWN_TIME = 0.40;
    private static final double KNIFE_COOLDOWN_TIME = 0.35;
    private static final double PEBBLE_COOLDOWN_TIME = 2.5;
    private static final double PEBBLE_THROW_RANGE = 320.0;
    private static final double KNIFE_RANGE = 66.0;

    // Obsługa myszy
    private double lastScale = 1.0;
    private int lastOffsetX = 0;
    private int lastOffsetY = 0;
    private double mouseWorldX = -1;
    private double mouseWorldY = -1;
    private boolean mouseInPanel = false;
    private Distraction activeDistraction = null;

    // Klikalne przyciski rysowane na scenie (współrzędne mapy 832x448)
    private final Rectangle actionButtonRect = new Rectangle(296, 305, 240, 46);
    private final Rectangle muteButtonRect = new Rectangle(712, 6, 108, 24);
    private final Rectangle slot1Rect = new Rectangle(14, 412, 148, 28);
    private final Rectangle slot2Rect = new Rectangle(170, 412, 128, 28);
    private final Rectangle slot3Rect = new Rectangle(306, 412, 148, 28);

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

        initAllRoomGuards();

        Timer timer = new Timer(16, this);
        timer.start();
    }

    private void initAllRoomGuards() {
        for (int ry = 0; ry < 2; ry++) {
            for (int rx = 0; rx < 2; rx++) {
                roomGuards[ry][rx] = new ArrayList<>();
            }
        }
        roomGuards[0][0].add(new Guard(256, 192, 448, 192)); // [0,0] patrol poziomy
        roomGuards[0][1].add(new Guard(384, 64, 384, 320));  // [1,0] patrol pionowy przy skarbcu
        roomGuards[1][0].add(new Guard(128, 192, 640, 192)); // [0,1] patrol poziomy w korytarzu
        roomGuards[1][1].add(new Guard(192, 64, 640, 64));   // [1,1] górny korytarz
        roomGuards[1][1].add(new Guard(640, 192, 192, 192)); // [1,1] środkowy korytarz
    }

    private List<Guard> currentGuards() {
        return roomGuards[roomY][roomX];
    }

    private void onRoomChanged() {
        // Wyjście do innego pokoju wycisza lokalny alarm i usuwa tymczasowe posiłki z opuszczonego pokoju
        clearAlertAndReinforcementsInAllRooms();
        bullets.clear();
        slashEffects.clear();
        activeDistraction = null;
        soundManager.playClick();
    }

    private void clearAlertAndReinforcementsInAllRooms() {
        alertMode = false;
        alertTimer = 0.0;
        for (int ry = 0; ry < 2; ry++) {
            for (int rx = 0; rx < 2; rx++) {
                List<Guard> list = roomGuards[ry][rx];
                list.removeIf(Guard::isReinforcement);
                for (Guard g : list) {
                    g.exitCombatAlert();
                }
            }
        }
    }

    /**
     * Uruchamia tryb MGS ALERT w bieżącym pokoju, gra dźwięk alarmu i przywołuje posiłki.
     */
    private void triggerAlert(double targetX, double targetY) {
        boolean newlyTriggered = !alertMode;
        alertMode = true;
        alertTimer = ALERT_DURATION;

        if (newlyTriggered) {
            soundManager.playAlert();
            spawnReinforcements(targetX, targetY);
        }

        for (Guard g : currentGuards()) {
            g.enterCombatAlert(targetX, targetY);
        }
    }

    private void spawnReinforcements(double targetX, double targetY) {
        List<Guard> guards = currentGuards();
        long currentReinforcements = guards.stream().filter(Guard::isReinforcement).count();
        if (currentReinforcements >= MAX_REINFORCEMENTS_PER_ROOM) {
            return;
        }

        // Otwarte przejścia (kafelki '0' na krawędziach) dla każdego pokoju
        int[][] doorways;
        if (roomX == 0 && roomY == 0) {
            doorways = new int[][]{{12 * TILE_SIZE, 3 * TILE_SIZE}, {6 * TILE_SIZE, 6 * TILE_SIZE}};
        } else if (roomX == 1 && roomY == 0) {
            doorways = new int[][]{{0, 3 * TILE_SIZE}, {6 * TILE_SIZE, 6 * TILE_SIZE}};
        } else if (roomX == 0 && roomY == 1) {
            doorways = new int[][]{{6 * TILE_SIZE, 0}, {12 * TILE_SIZE, TILE_SIZE}};
        } else {
            doorways = new int[][]{{6 * TILE_SIZE, 0}, {0, TILE_SIZE}};
        }

        // Wybierz przejście dalej od gracza na pierwszego posiłkowego strażnika
        double d0 = Math.hypot(doorways[0][0] - player.getX(), doorways[0][1] - player.getY());
        double d1 = Math.hypot(doorways[1][0] - player.getX(), doorways[1][1] - player.getY());
        int firstIdx = (d0 >= d1) ? 0 : 1;
        int secondIdx = 1 - firstIdx;

        int toSpawn = (int) (MAX_REINFORCEMENTS_PER_ROOM - currentReinforcements);
        int[] spawnOrder = {firstIdx, secondIdx};

        for (int i = 0; i < toSpawn; i++) {
            int sx = doorways[spawnOrder[i]][0] + 16;
            int sy = doorways[spawnOrder[i]][1] + 16;
            Guard reinforcement = new Guard(sx, sy, sx, sy, true);
            reinforcement.enterCombatAlert(targetX, targetY);
            guards.add(reinforcement);
        }
    }

    private void endAlertMode() {
        alertMode = false;
        alertTimer = 0.0;
        List<Guard> guards = currentGuards();
        guards.removeIf(Guard::isReinforcement);
        for (Guard g : guards) {
            g.exitCombatAlert();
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
        for (Guard guard : currentGuards()) {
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

        // Kamyk / fala dźwiękowa
        if (activeDistraction != null) {
            activeDistraction.draw(g2d);
        }

        // Efekty cięcia nożem i pociski
        for (SlashEffect slash : slashEffects) {
            slash.draw(g2d);
        }
        for (Bullet bullet : bullets) {
            bullet.draw(g2d);
        }

        // Celownik zależny od wybranej broni
        if (gameStarted && !gameOver && !gameWon && mouseInPanel) {
            drawWeaponReticle(g2d);
        }

        // Strażnicy i gracz (sprite sheety 4 kierunki + klatki chodu)
        for (Guard guard : currentGuards()) {
            guard.draw(g2d, sprites);
        }
        player.draw(g2d, sprites);

        // Delikatny czerwony puls obramowania w trybie ALERT
        if (alertMode && gameStarted && !gameOver && !gameWon) {
            int pulseAlpha = (int) (45 + 35 * Math.sin(worldAnimTime * 7.0));
            Stroke oldStroke = g2d.getStroke();
            g2d.setStroke(new BasicStroke(6f));
            g2d.setColor(new Color(255, 35, 35, pulseAlpha));
            g2d.drawRect(3, 39, mapWidth - 6, mapHeight - 42);
            g2d.setStroke(oldStroke);
        }

        // HUD u góry i pasek ekwipunku u dołu
        drawHud(g2d, mapWidth);
        if (gameStarted && !gameOver && !gameWon) {
            drawWeaponBar(g2d);
        }

        // Ekran startowy, przegranej lub wygranej
        if (!gameStarted) {
            drawStartScreen(g2d, mapWidth, mapHeight);
        } else if (gameOver) {
            drawEndScreen(g2d, mapWidth, mapHeight, "PRZEGRANA", Color.RED);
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
        if (dt > 0.05) dt = 0.05;
        double step = dt * 60.0;

        worldAnimTime += dt;
        bgAnimFrame = (int) (worldAnimTime / 0.55) % 2;

        if (!gameStarted || gameOver || gameWon) {
            repaint();
            return;
        }

        // Odliczanie cooldownów broni
        if (shootCooldown > 0.0) shootCooldown = Math.max(0.0, shootCooldown - dt);
        if (knifeCooldown > 0.0) knifeCooldown = Math.max(0.0, knifeCooldown - dt);
        if (pebbleCooldown > 0.0) pebbleCooldown = Math.max(0.0, pebbleCooldown - dt);

        // Aktualizacja efektów cięcia nożem
        Iterator<SlashEffect> slashIt = slashEffects.iterator();
        while (slashIt.hasNext()) {
            SlashEffect s = slashIt.next();
            s.update(dt);
            if (s.isFinished()) slashIt.remove();
        }

        // Aktualizacja rzuconego kamyka
        if (activeDistraction != null) {
            activeDistraction.update(dt);
            if (activeDistraction.consumeJustLanded()) {
                soundManager.playPebble();
                for (Guard guard : currentGuards()) {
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
                onRoomChanged();
            } else {
                player.setX(mapPixelWidth - player.getSize());
            }
        } else if (player.getX() < 0) {
            if (roomX > 0) {
                roomX--;
                currentMap = worldMaps[roomY][roomX];
                player.setX(mapPixelWidth - player.getSize());
                onRoomChanged();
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
                onRoomChanged();
            } else {
                player.setY(mapPixelHeight - player.getSize());
            }
        } else if (player.getY() < 0) {
            if (roomY > 0) {
                roomY--;
                currentMap = worldMaps[roomY][roomX];
                player.setY(mapPixelHeight - player.getSize());
                onRoomChanged();
            } else {
                player.setY(0);
            }
        }

        // Sprawdzenie zdobycia przedmiotu i dotarcia do wyjścia
        Rectangle playerRect = player.getHitbox();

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

        // Aktualizacja pocisków i sprawdzanie trafień
        List<Guard> guards = currentGuards();
        Iterator<Bullet> bulletIt = bullets.iterator();
        while (bulletIt.hasNext()) {
            Bullet b = bulletIt.next();
            b.update(dt, currentMap, TILE_SIZE);
            if (!b.isActive()) {
                bulletIt.remove();
                continue;
            }

            if (b.isFromPlayer()) {
                for (Guard g : guards) {
                    if (g.isAlive() && b.getHitbox().intersects(g.getHitbox())) {
                        g.takeDamage(b.getDamage());
                        b.deactivate();
                        soundManager.playHurt();
                        break;
                    }
                }
            } else {
                if (b.getHitbox().intersects(playerRect)) {
                    player.takeDamage(b.getDamage());
                    b.deactivate();
                    soundManager.playHurt();
                }
            }

            if (!b.isActive()) {
                bulletIt.remove();
            }
        }

        // Usunięcie pokonanych strażników
        guards.removeIf(g -> !g.isAlive());

        // Aktualizacja strażników, wykrywanie gracza i obsługa trybu MGS ALERT
        boolean anyGuardSeesPlayer = false;
        // Iterujemy po kopii listy, bo triggerAlert może dodać posiłki
        List<Guard> snapshot = new ArrayList<>(guards);
        for (Guard guard : snapshot) {
            guard.update(step, player, currentMap, TILE_SIZE, bullets, soundManager);

            boolean sees = guard.canSeePlayer(player, currentMap, TILE_SIZE);
            boolean touches = guard.checkCollision(player);

            if (sees) {
                anyGuardSeesPlayer = true;
            }
            if (sees || touches) {
                triggerAlert(player.getCenterX(), player.getCenterY());
            }
            if (touches && player.canTakeContactDamage()) {
                player.takeDamage(20);
                player.triggerContactDamageCooldown();
                soundManager.playHurt();
            }
        }

        // Odliczanie licznika MGS ALERT (spada, gdy żaden strażnik nie widzi gracza)
        if (alertMode) {
            if (anyGuardSeesPlayer) {
                alertTimer = ALERT_DURATION;
                for (Guard g : guards) {
                    g.updateLastKnownPosition(player.getCenterX(), player.getCenterY());
                }
            } else {
                alertTimer -= dt;
                if (alertTimer <= 0.0) {
                    endAlertMode();
                }
            }
        }

        // Sprawdzenie śmierci gracza (HP == 0)
        if (!player.isAlive()) {
            gameOver = true;
            soundManager.stopBackground();
        }

        repaint();
    }

    private void useSelectedWeapon() {
        double px = player.getCenterX();
        double py = player.getCenterY();

        if (selectedWeapon == WeaponType.PISTOL) {
            if (shootCooldown > 0.0) return;

            if (player.consumeAmmo()) {
                bullets.add(new Bullet(px, py, mouseWorldX, mouseWorldY, true, 100));
                soundManager.playGunshot();
                shootCooldown = PISTOL_COOLDOWN_TIME;
                // Głośny wystrzał uruchamia ALERT i wzywa posiłki!
                triggerAlert(px, py);
            } else {
                soundManager.playClick(); // pusty magazynek
            }

        } else if (selectedWeapon == WeaponType.KNIFE) {
            if (knifeCooldown > 0.0) return;

            double attackAngle = Math.toDegrees(Math.atan2(mouseWorldY - py, mouseWorldX - px));
            slashEffects.add(new SlashEffect(px, py, attackAngle, 46));
            soundManager.playKnife();
            knifeCooldown = KNIFE_COOLDOWN_TIME;

            // Cichy atak: poza trybem ALERT zabija 1 ciosem (100 dmg), w walce wymaga 2 ciosów (50 dmg)
            int knifeDamage = alertMode ? 50 : 100;

            for (Guard g : currentGuards()) {
                if (!g.isAlive()) continue;
                double dx = g.getCenterX() - px;
                double dy = g.getCenterY() - py;
                double dist = Math.hypot(dx, dy);

                if (dist <= KNIFE_RANGE) {
                    double angleToGuard = Math.toDegrees(Math.atan2(dy, dx));
                    double diff = angleToGuard - attackAngle;
                    while (diff > 180.0) diff -= 360.0;
                    while (diff <= -180.0) diff += 360.0;

                    if (Math.abs(diff) <= 75.0 || dist <= 34.0) {
                        g.takeDamage(knifeDamage);
                        soundManager.playHurt();
                    }
                }
            }
            currentGuards().removeIf(g -> !g.isAlive());

        } else if (selectedWeapon == WeaponType.PEBBLE) {
            if (pebbleCooldown <= 0.0 && canThrowTo(mouseWorldX, mouseWorldY)) {
                activeDistraction = new Distraction(px, py, mouseWorldX, mouseWorldY);
                pebbleCooldown = PEBBLE_COOLDOWN_TIME;
            }
        }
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
        if (code == KeyEvent.VK_1) {
            selectedWeapon = WeaponType.PISTOL;
            soundManager.playClick();
        } else if (code == KeyEvent.VK_2) {
            selectedWeapon = WeaponType.KNIFE;
            soundManager.playClick();
        } else if (code == KeyEvent.VK_3) {
            selectedWeapon = WeaponType.PEBBLE;
            soundManager.playClick();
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
            return false;
        }
        return Math.hypot(worldX - player.getCenterX(), worldY - player.getCenterY()) <= PEBBLE_THROW_RANGE;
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

        if (!gameStarted) {
            if (actionButtonRect.contains(mouseWorldX, mouseWorldY)) {
                startGame();
            }
            return;
        }

        if (gameOver || gameWon) {
            if (actionButtonRect.contains(mouseWorldX, mouseWorldY)) {
                resetGame();
            }
            return;
        }

        // Kliknięcie slotu broni na dolnym pasku
        if (slot1Rect.contains(mouseWorldX, mouseWorldY)) {
            selectedWeapon = WeaponType.PISTOL;
            soundManager.playClick();
            return;
        }
        if (slot2Rect.contains(mouseWorldX, mouseWorldY)) {
            selectedWeapon = WeaponType.KNIFE;
            soundManager.playClick();
            return;
        }
        if (slot3Rect.contains(mouseWorldX, mouseWorldY)) {
            selectedWeapon = WeaponType.PEBBLE;
            soundManager.playClick();
            return;
        }

        if (mouseWorldY < 38) {
            return; // nie używaj broni klikając w górny HUD
        }

        useSelectedWeapon();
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
        alertMode = false;
        alertTimer = 0.0;
        shootCooldown = 0.0;
        knifeCooldown = 0.0;
        pebbleCooldown = 0.0;
        selectedWeapon = WeaponType.PISTOL;
        activeDistraction = null;
        bullets.clear();
        slashEffects.clear();

        upPressed = false;
        downPressed = false;
        leftPressed = false;
        rightPressed = false;

        player.resetState(64, 64);
        roomX = 0;
        roomY = 0;
        currentMap = worldMaps[roomY][roomX];
        initAllRoomGuards();
        lastFrameTime = System.nanoTime();
        soundManager.playClick();
        soundManager.startBackground();
        repaint();
    }

    private void drawWeaponReticle(Graphics2D g2d) {
        if (mouseWorldY < 38 || slot1Rect.contains(mouseWorldX, mouseWorldY)
                || slot2Rect.contains(mouseWorldX, mouseWorldY)
                || slot3Rect.contains(mouseWorldX, mouseWorldY)) {
            return;
        }

        int mx = (int) Math.round(mouseWorldX);
        int my = (int) Math.round(mouseWorldY);
        Stroke oldStroke = g2d.getStroke();
        g2d.setStroke(new BasicStroke(2f));

        if (selectedWeapon == WeaponType.PISTOL) {
            Color c = (player.getAmmo() > 0) ? new Color(255, 225, 90, 210) : new Color(220, 65, 65, 180);
            g2d.setColor(c);
            g2d.drawOval(mx - 9, my - 9, 18, 18);
            g2d.drawLine(mx - 14, my, mx - 5, my);
            g2d.drawLine(mx + 5, my, mx + 14, my);
            g2d.drawLine(mx, my - 14, mx, my - 5);
            g2d.drawLine(mx, my + 5, mx, my + 14);
        } else if (selectedWeapon == WeaponType.KNIFE) {
            // Zasięg cichego cięcia nożem wokół gracza
            int px = (int) Math.round(player.getCenterX());
            int py = (int) Math.round(player.getCenterY());
            g2d.setColor(new Color(140, 235, 255, 70));
            int r = (int) KNIFE_RANGE;
            g2d.drawOval(px - r, py - r, r * 2, r * 2);

            double angle = Math.atan2(mouseWorldY - py, mouseWorldX - px);
            int tipX = (int) Math.round(px + Math.cos(angle) * 44);
            int tipY = (int) Math.round(py + Math.sin(angle) * 44);
            g2d.setColor(new Color(190, 245, 255, 200));
            g2d.drawLine(px, py, tipX, tipY);
        } else {
            boolean inRangeAndFloor = canThrowTo(mouseWorldX, mouseWorldY);
            Color c = !inRangeAndFloor
                    ? new Color(220, 70, 70, 150)
                    : (pebbleCooldown > 0.0 ? new Color(240, 190, 60, 160) : new Color(80, 235, 160, 190));
            g2d.setColor(c);
            g2d.drawOval(mx - 10, my - 10, 20, 20);
            g2d.drawLine(mx - 14, my, mx - 6, my);
            g2d.drawLine(mx + 6, my, mx + 14, my);
            g2d.drawLine(mx, my - 14, mx, my - 6);
            g2d.drawLine(mx, my + 6, mx, my + 14);
        }

        g2d.setStroke(oldStroke);
    }

    private void drawAnimatedItem(Graphics2D g2d) {
        BufferedImage itemImg = sprites.getItemSprite();
        double centerX = itemRect.getCenterX();
        double centerY = itemRect.getCenterY();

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
        g2d.setColor(new Color(0, 0, 0, 190));
        g2d.fillRect(0, 0, mapWidth, 36);

        // Pasek HP gracza po lewej
        int hpBarX = 14;
        int hpBarY = 9;
        int hpBarW = 110;
        int hpBarH = 18;
        double hpRatio = player.getHp() / (double) Player.MAX_HP;

        g2d.setColor(new Color(45, 45, 52));
        g2d.fillRect(hpBarX, hpBarY, hpBarW, hpBarH);
        Color hpColor = (hpRatio > 0.5)
                ? new Color(55, 205, 95)
                : (hpRatio > 0.25 ? new Color(235, 180, 40) : new Color(225, 55, 55));
        g2d.setColor(hpColor);
        g2d.fillRect(hpBarX, hpBarY, (int) (hpBarW * hpRatio), hpBarH);
        g2d.setColor(Color.WHITE);
        g2d.drawRect(hpBarX, hpBarY, hpBarW, hpBarH);

        g2d.setFont(new Font("Arial", Font.BOLD, 12));
        g2d.drawString("HP " + player.getHp() + "/" + Player.MAX_HP, hpBarX + 20, hpBarY + 13);

        // Pokój i cel misji
        g2d.setFont(new Font("Arial", Font.BOLD, 14));
        g2d.setColor(Color.WHITE);
        String goal = hasItem ? "Cel: Wyjscie [1,1]!" : "Cel: Dane [1,0]";
        g2d.drawString("Pokoj [" + roomX + "," + roomY + "]  |  " + goal, 140, 23);

        // Baner MGS ALERT (gdy aktywny)
        if (alertMode) {
            boolean flash = ((int) (worldAnimTime * 5.0) % 2 == 0);
            int alertX = 530;
            int alertY = 6;
            int alertW = 166;
            int alertH = 24;
            g2d.setColor(flash ? new Color(215, 35, 35) : new Color(150, 20, 20));
            g2d.fillRoundRect(alertX, alertY, alertW, alertH, 8, 8);
            g2d.setColor(new Color(255, 220, 120));
            g2d.drawRoundRect(alertX, alertY, alertW, alertH, 8, 8);

            g2d.setFont(new Font("Arial", Font.BOLD, 13));
            g2d.setColor(Color.WHITE);
            String alertText = String.format("! ALERT  %.1fs !", Math.max(0.0, alertTimer));
            FontMetrics fm = g2d.getFontMetrics();
            g2d.drawString(alertText, alertX + (alertW - fm.stringWidth(alertText)) / 2, alertY + 17);
        }
    }

    private void drawWeaponBar(Graphics2D g2d) {
        drawWeaponSlot(g2d, slot1Rect, WeaponType.PISTOL,
                "[1] PISTOLET " + player.getAmmo() + "/" + Player.MAX_AMMO,
                player.getAmmo() > 0 ? new Color(245, 200, 75) : new Color(180, 80, 80));

        String knifeLabel = alertMode ? "[2] NOZ (2 ciosy)" : "[2] NOZ (cichy)";
        drawWeaponSlot(g2d, slot2Rect, WeaponType.KNIFE, knifeLabel, new Color(130, 230, 255));

        String pebbleLabel = (pebbleCooldown <= 0.0)
                ? "[3] KAMYK"
                : String.format("[3] KAMYK %.1fs", pebbleCooldown);
        drawWeaponSlot(g2d, slot3Rect, WeaponType.PEBBLE, pebbleLabel, new Color(110, 240, 170));
    }

    private void drawWeaponSlot(Graphics2D g2d, Rectangle rect, WeaponType type, String label, Color accent) {
        boolean active = (selectedWeapon == type);
        boolean hovered = mouseInPanel && rect.contains(mouseWorldX, mouseWorldY);

        g2d.setColor(active ? new Color(35, 50, 68, 225) : (hovered ? new Color(35, 40, 50, 210) : new Color(15, 18, 24, 185)));
        g2d.fillRoundRect(rect.x, rect.y, rect.width, rect.height, 8, 8);

        Stroke oldStroke = g2d.getStroke();
        g2d.setStroke(new BasicStroke(active ? 2.2f : 1.0f));
        g2d.setColor(active ? accent : new Color(110, 120, 135));
        g2d.drawRoundRect(rect.x, rect.y, rect.width, rect.height, 8, 8);
        g2d.setStroke(oldStroke);

        g2d.setFont(new Font("Arial", Font.BOLD, 12));
        g2d.setColor(active ? Color.WHITE : new Color(195, 205, 215));
        FontMetrics fm = g2d.getFontMetrics();
        int tx = rect.x + (rect.width - fm.stringWidth(label)) / 2;
        int ty = rect.y + (rect.height + fm.getAscent() - fm.getDescent()) / 2;
        g2d.drawString(label, tx, ty);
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
        g2d.setColor(new Color(0, 0, 0, 210));
        g2d.fillRect(0, 0, mapWidth, mapHeight);

        g2d.setFont(new Font("Arial", Font.BOLD, 44));
        g2d.setColor(new Color(90, 235, 140));
        drawCenteredText(g2d, "STEALTH GAME", mapWidth, 108);

        g2d.setFont(new Font("Arial", Font.PLAIN, 16));
        g2d.setColor(Color.WHITE);
        drawCenteredText(g2d, "WSAD / Strzalki - ruch   |   M - wyciszenie dzwieku", mapWidth, 155);
        drawCenteredText(g2d, "[1] Pistolet (6 nabojow, glosny - wlacza ALERT!)   |   [2] Noz (cichy atak z bliska)", mapWidth, 185);
        drawCenteredText(g2d, "[3] Kamyk (odwraca uwage straznikow)   |   LPM - uzycie wybranego przedmiotu", mapWidth, 215);
        drawCenteredText(g2d, "Wykrycie wlacza ALERT (15s) i wzywa posilki - ukryj sie lub zmien pokoj!", mapWidth, 248);
        g2d.setColor(new Color(255, 225, 110));
        drawCenteredText(g2d, "Cel: zdobadz tajne dane w [1,0] i ucieknij przez wyjscie w [1,1]", mapWidth, 278);

        drawButton(g2d, actionButtonRect, "GRAJ", new Color(45, 175, 95), new Color(65, 210, 120));
    }

    private void drawEndScreen(Graphics2D g2d, int mapWidth, int mapHeight, String title, Color titleColor) {
        g2d.setColor(new Color(0, 0, 0, 175));
        g2d.fillRect(0, 0, mapWidth, mapHeight);

        g2d.setFont(new Font("Arial", Font.BOLD, 44));
        g2d.setColor(titleColor);
        drawCenteredText(g2d, title, mapWidth, 195);

        g2d.setFont(new Font("Arial", Font.PLAIN, 18));
        g2d.setColor(Color.WHITE);
        String subtitle = gameOver ? "Straciles cale HP! Nacisnij R lub kliknij ponizej" : "Misja zakonczona sukcesem! Nacisnij R lub kliknij ponizej";
        drawCenteredText(g2d, subtitle, mapWidth, 245);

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
