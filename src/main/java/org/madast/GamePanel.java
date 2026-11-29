package org.madast;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.Serial;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Główny komponent gry (JComponent): pętla Swing Timer, 6-pokojowa baza Metal Gear (3x2),
 * sterowanie klawiaturą i myszą, walka, alarm MGS ALERT, kamery monitoringu, HUD oraz cutscenki.
 */
public class GamePanel extends JComponent implements ActionListener, KeyListener, MouseListener, MouseMotionListener {

    @Serial
    private static final long serialVersionUID = 1L;

    public static final int TILE_WALL = 1, TILE_CRATE = 2, TILE_SERVER = 3,
            TILE_LOCKED_DOOR = 4, TILE_HELIPAD = 5, TILE_HELIPAD_H = 6, TILE_OPEN_DOOR = 7, TILE_VENT = 8;

    private static final int TILE_SIZE = 64, ROOM_ROWS = 2, ROOM_COLS = 3;
    private static final int START_X = 3 * TILE_SIZE + 16, START_Y = 3 * TILE_SIZE + 16;
    private static final double ALERT_DURATION = 15.0, PISTOL_CD = 0.40, KNIFE_CD = 0.35, PEBBLE_CD = 2.5;
    private static final double PEBBLE_RANGE = 320.0, KNIFE_RANGE = 66.0;
    private static final int MAX_REINFORCEMENTS = 2;

    private static final String[][] ROOM_NAMES = {
            {"LADOWISKO", "MAGAZYN", "SERWEROWNIA"},
            {"KOSZARY", "KORYTARZ OCHRONY", "PUNKT MEDYCZNY"}
    };

    private final SpriteManager sprites = new SpriteManager();
    private final SoundManager soundManager = new SoundManager();
    private final IntroCutscene introCutscene = new IntroCutscene();
    private final Player player = new Player(START_X, START_Y);

    private final List<List<Guard>> roomGuards = new ArrayList<>();
    private final List<List<SecurityCamera>> roomCameras = new ArrayList<>();
    private final List<Bullet> bullets = new ArrayList<>();
    private final List<SlashEffect> slashEffects = new ArrayList<>();

    // Klikalne obszary UI (układ współrzędnych 832x448)
    private final Rectangle actionButtonRect = new Rectangle(296, 315, 240, 46);
    private final Rectangle muteButtonRect = new Rectangle(712, 6, 108, 24);
    private final Rectangle[] slotRects = {
            new Rectangle(14, 412, 148, 28), new Rectangle(170, 412, 128, 28), new Rectangle(306, 412, 148, 28)
    };

    // Przedmioty misji i strefa ewakuacji 'H'
    private final Rectangle keycardRect = new Rectangle(TILE_SIZE + 16, 5 * TILE_SIZE + 16, 32, 32);
    private final Rectangle rationRect = new Rectangle(5 * TILE_SIZE + 16, TILE_SIZE + 16, 32, 32);
    private final Rectangle ration2Rect = new Rectangle(11 * TILE_SIZE + 16, 3 * TILE_SIZE + 16, 32, 32);
    private final Rectangle itemRect = new Rectangle(11 * TILE_SIZE + 16, 2 * TILE_SIZE + 16, 32, 32);
    private final Rectangle exitRect = new Rectangle(3 * TILE_SIZE, 3 * TILE_SIZE, TILE_SIZE, TILE_SIZE);

    private int[][][][] worldMaps;
    private int roomX, roomY, bgAnimFrame, alertCount, guardsNeutralized;
    private int[][] currentMap;

    private long lastFrameTime = System.nanoTime();
    private double worldAnimTime, bannerTimer, alertTimer, shootCooldown, knifeCooldown, pebbleCooldown, missionTimeSec;
    private double lastScale = 1.0, mouseWorldX = -1, mouseWorldY = -1;
    private int lastOffsetX, lastOffsetY;

    private boolean upPressed, downPressed, leftPressed, rightPressed, mouseInPanel;
    private boolean gameStarted, gameOver, gameWon, hasKeycard, hasItem, rationTaken, ration2Taken, alertMode;
    private String bannerMessage = "";
    private WeaponType selectedWeapon = WeaponType.PISTOL;
    private Distraction activeDistraction;

    public GamePanel() {
        initWorldMaps();
        currentMap = worldMaps[roomY][roomX];
        setPreferredSize(new Dimension(currentMap[0].length * TILE_SIZE, currentMap.length * TILE_SIZE));
        setFocusable(true);
        addKeyListener(this);
        addMouseListener(this);
        addMouseMotionListener(this);
        initAllRoomEntities();
        new Timer(16, this).start();
    }

    public static boolean isSolidTile(int tile) {
        return tile == TILE_WALL || tile == TILE_CRATE || tile == TILE_SERVER || tile == TILE_LOCKED_DOOR;
    }

    private void initWorldMaps() {
        worldMaps = new int[][][][]{
                {   // [0,0] Lądowisko | [1,0] Magazyn | [2,0] Serwerownia
                        {{1,1,1,1,1,1,1,1,1,1,1,1,1},{1,5,5,5,5,5,5,5,5,2,5,5,1},{1,5,5,5,5,5,5,5,5,2,5,5,0},
                         {1,5,5,6,5,5,2,5,5,5,5,5,0},{1,5,5,5,5,5,2,5,5,5,5,5,1},{1,5,2,2,5,5,5,5,5,2,5,5,1},{1,1,1,1,1,1,0,0,1,1,1,1,1}},
                        {{1,1,1,1,1,1,1,1,1,1,1,1,1},{1,0,0,0,0,0,0,0,0,0,0,0,1},{0,0,2,2,0,0,2,0,0,2,2,0,4},
                         {0,0,0,8,0,0,0,0,0,0,0,0,4},{1,0,2,0,0,2,2,0,0,0,2,0,1},{1,0,0,0,0,0,0,0,0,0,0,0,1},{1,1,1,1,1,1,0,0,1,1,1,1,1}},
                        {{1,1,1,1,1,1,1,1,1,1,1,1,1},{1,0,0,3,3,0,0,0,3,3,0,0,1},{4,0,0,0,0,0,0,0,0,0,0,0,1},
                         {4,0,3,0,0,3,0,0,3,8,0,0,1},{1,0,3,0,0,0,0,0,0,0,3,0,1},{1,0,0,0,0,0,0,0,0,0,0,0,1},{1,1,1,1,1,1,4,4,1,1,1,1,1}}
                },
                {   // [0,1] Koszary | [1,1] Korytarz Ochrony | [2,1] Punkt Medyczny
                        {{1,1,1,1,1,1,0,0,1,1,1,1,1},{1,0,0,0,0,0,0,0,0,0,0,0,1},{1,0,2,2,0,1,1,0,0,2,0,0,0},
                         {1,0,0,0,0,1,0,0,0,2,0,0,0},{1,0,2,8,0,1,0,0,0,0,0,0,1},{1,0,0,0,0,0,0,0,2,2,0,0,1},{1,1,1,1,1,1,1,1,1,1,1,1,1}},
                        {{1,1,1,1,1,1,0,0,1,1,1,1,1},{1,0,0,0,2,0,0,0,2,0,0,0,1},{0,0,0,0,0,0,0,0,0,0,0,0,0},
                         {0,0,1,1,0,0,2,0,0,1,1,0,0},{1,0,0,0,0,0,0,0,0,0,0,0,1},{1,0,0,3,0,0,0,0,0,3,8,0,1},{1,1,1,1,1,1,1,1,1,1,1,1,1}},
                        {{1,1,1,1,1,1,4,4,1,1,1,1,1},{1,0,0,0,0,0,0,0,0,0,0,0,1},{0,0,2,0,0,1,1,0,0,2,0,0,1},
                         {0,0,2,0,0,0,0,8,0,0,0,0,1},{1,0,0,0,0,1,1,0,0,2,0,0,1},{1,0,0,0,0,0,0,0,0,0,0,0,1},{1,1,1,1,1,1,1,1,1,1,1,1,1}}
                }
        };
    }

    private int roomIndex(int rx, int ry) { return ry * ROOM_COLS + rx; }

    private void initAllRoomEntities() {
        roomGuards.clear();
        roomCameras.clear();
        for (int i = 0; i < ROOM_ROWS * ROOM_COLS; i++) {
            roomGuards.add(new ArrayList<>());
            roomCameras.add(new ArrayList<>());
        }
        roomGuards.get(roomIndex(1, 0)).add(new Guard(128, 192, 640, 192));
        roomGuards.get(roomIndex(1, 0)).add(new Guard(512, 64, 512, 320));
        roomGuards.get(roomIndex(2, 0)).add(new Guard(192, 128, 640, 128));
        roomCameras.get(roomIndex(2, 0)).add(new SecurityCamera(6 * TILE_SIZE + 32, TILE_SIZE + 10, 40.0, 140.0));
        roomGuards.get(roomIndex(0, 1)).add(new Guard(256, 64, 256, 320));
        roomGuards.get(roomIndex(0, 1)).add(new Guard(448, 256, 704, 256));
        roomGuards.get(roomIndex(1, 1)).add(new Guard(128, 256, 640, 256));
        roomCameras.get(roomIndex(1, 1)).add(new SecurityCamera(6 * TILE_SIZE + 32, 5 * TILE_SIZE + 54, -145.0, -35.0));
        roomGuards.get(roomIndex(2, 1)).add(new Guard(256, 64, 256, 320));
        roomGuards.get(roomIndex(2, 1)).add(new Guard(512, 64, 512, 320));
    }

    private void unlockSecurityDoors() {
        for (int[][][] row : worldMaps) {
            for (int[][] map : row) {
                for (int[] tiles : map) {
                    for (int c = 0; c < tiles.length; c++) {
                        if (tiles[c] == TILE_LOCKED_DOOR) tiles[c] = TILE_OPEN_DOOR;
                    }
                }
            }
        }
    }

    private void showBanner(String msg, double seconds) { bannerMessage = msg; bannerTimer = seconds; }
    private List<Guard> currentGuards() { return roomGuards.get(roomIndex(roomX, roomY)); }
    private List<SecurityCamera> currentCameras() { return roomCameras.get(roomIndex(roomX, roomY)); }

    private void onRoomChanged() {
        clearAlertAndReinforcements();
        bullets.clear();
        slashEffects.clear();
        activeDistraction = null;
        soundManager.playClick();
        if (hasItem && roomX == 0 && roomY == 0) soundManager.startCrossfadeToWin();
    }

    private void clearAlertAndReinforcements() {
        alertMode = false;
        alertTimer = 0.0;
        soundManager.setAlertMusic(false);
        for (List<Guard> list : roomGuards) {
            list.removeIf(Guard::isReinforcement);
            for (Guard g : list) g.exitCombatAlert();
        }
    }

    private void triggerAlert(double tx, double ty) {
        if (!alertMode) {
            alertCount++;
            soundManager.playAlert();
            soundManager.setAlertMusic(true);
            spawnReinforcements(tx, ty);
        }
        alertMode = true;
        alertTimer = ALERT_DURATION;
        for (Guard g : currentGuards()) g.enterCombatAlert(tx, ty);
    }

    private void spawnReinforcements(double tx, double ty) {
        List<Guard> guards = currentGuards();
        int existing = (int) guards.stream().filter(Guard::isReinforcement).count();
        if (existing >= MAX_REINFORCEMENTS) return;

        int[][] doors = (roomY == 0 && roomX == 0) ? new int[][]{{12 * TILE_SIZE, 2 * TILE_SIZE}, {6 * TILE_SIZE, 6 * TILE_SIZE}}
                : (roomY == 0) ? new int[][]{{0, 2 * TILE_SIZE}, {6 * TILE_SIZE, 6 * TILE_SIZE}}
                : (roomX == 0) ? new int[][]{{6 * TILE_SIZE, 0}, {12 * TILE_SIZE, 2 * TILE_SIZE}}
                : (roomX == 1) ? new int[][]{{0, 2 * TILE_SIZE}, {12 * TILE_SIZE, 2 * TILE_SIZE}}
                : new int[][]{{0, 2 * TILE_SIZE}, {0, 3 * TILE_SIZE}};

        int first = Math.hypot(doors[0][0] - player.getX(), doors[0][1] - player.getY())
                >= Math.hypot(doors[1][0] - player.getX(), doors[1][1] - player.getY()) ? 0 : 1;
        int[] order = {first, 1 - first};

        for (int i = 0; i < MAX_REINFORCEMENTS - existing; i++) {
            int sx = doors[order[i]][0] + 16, sy = doors[order[i]][1] + 16;
            Guard r = new Guard(sx, sy, sx, sy, true);
            r.enterCombatAlert(tx, ty);
            guards.add(r);
        }
    }

    private void endAlertMode() {
        alertMode = false;
        alertTimer = 0.0;
        soundManager.setAlertMusic(false);
        currentGuards().removeIf(Guard::isReinforcement);
        for (Guard g : currentGuards()) g.exitCombatAlert();
    }

    private boolean canMoveTo(double x, double y) {
        int ix = (int) Math.floor(x), iy = (int) Math.floor(y);
        int l = ix / TILE_SIZE, r = (ix + player.getSize() - 1) / TILE_SIZE;
        int t = iy / TILE_SIZE, b = (iy + player.getSize() - 1) / TILE_SIZE;
        if (t < 0 || b >= currentMap.length || l < 0 || r >= currentMap[0].length) return true;
        return !isSolidTile(currentMap[t][l]) && !isSolidTile(currentMap[t][r])
                && !isSolidTile(currentMap[b][l]) && !isSolidTile(currentMap[b][r]);
    }

    // ==================== RYSOWANIE SCENY ====================

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2d = (Graphics2D) g;
        g2d.setColor(Color.BLACK);
        g2d.fillRect(0, 0, getWidth(), getHeight());
        g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);

        int mapW = currentMap[0].length * TILE_SIZE, mapH = currentMap.length * TILE_SIZE;
        lastScale = Math.min((double) getWidth() / mapW, (double) getHeight() / mapH);
        lastOffsetX = (int) ((getWidth() - mapW * lastScale) / 2);
        lastOffsetY = (int) ((getHeight() - mapH * lastScale) / 2);
        g2d.translate(lastOffsetX, lastOffsetY);
        g2d.scale(lastScale, lastScale);

        if (introCutscene.isVictoryFlightPhase()) {
            introCutscene.drawVictoryFlightScene(g2d, mapW, mapH, sprites, mouseWorldX, mouseWorldY, mouseInPanel);
            drawMuteButton(g2d);
            return;
        }
        if (introCutscene.isSideViewPhase()) {
            introCutscene.drawSideViewScene(g2d, mapW, mapH, sprites);
            drawMuteButton(g2d);
            return;
        }

        // 1. Podłoga
        for (int r = 0; r < currentMap.length; r++) {
            for (int c = 0; c < currentMap[0].length; c++) {
                int tile = currentMap[r][c];
                if (!isSolidTile(tile)) {
                    BufferedImage img = (tile == TILE_HELIPAD) ? sprites.getHelipadAsphaltTile()
                            : (tile == TILE_HELIPAD_H) ? sprites.getHelipadHTile()
                            : (tile == TILE_OPEN_DOOR) ? sprites.getOpenDoorTile()
                            : (tile == TILE_VENT) ? sprites.getFloorVentFrame(bgAnimFrame) : sprites.getFloorTile();
                    g2d.drawImage(img, c * TILE_SIZE, r * TILE_SIZE, TILE_SIZE, TILE_SIZE, null);
                }
            }
        }

        // 2. Pulsujący sygnał ewakuacji na Lądowisku 'H'
        if (hasItem && roomX == 0 && roomY == 0 && !introCutscene.isActive()) {
            double pulse = 0.5 + 0.5 * Math.sin(worldAnimTime * 5.0);
            int pad = (int) Math.round(4 + pulse * 6);
            Stroke old = g2d.getStroke();
            g2d.setStroke(new BasicStroke(2.5f));
            g2d.setColor(new Color(80, 245, 130, (int) (130 + pulse * 110)));
            g2d.drawOval(exitRect.x - pad, exitRect.y - pad, exitRect.width + pad * 2, exitRect.height + pad * 2);
            g2d.setStroke(old);
            drawShadowText(g2d, "EWAKUACJA [H]", exitRect.x + exitRect.width / 2, exitRect.y - 8, new Color(110, 255, 150));
        }

        // 3. Stożki widzenia kamer i strażników
        for (SecurityCamera cam : currentCameras()) cam.drawVision(g2d, currentMap, TILE_SIZE);
        for (Guard guard : currentGuards()) guard.drawVision(g2d, currentMap, TILE_SIZE);

        // 4. Przeszkody z tilesetu
        for (int r = 0; r < currentMap.length; r++) {
            for (int c = 0; c < currentMap[0].length; c++) {
                int tile = currentMap[r][c];
                if (isSolidTile(tile)) {
                    BufferedImage img = (tile == TILE_CRATE) ? sprites.getCrateTile()
                            : (tile == TILE_SERVER) ? sprites.getServerFrame(bgAnimFrame)
                            : (tile == TILE_LOCKED_DOOR) ? sprites.getLockedDoorTile() : sprites.getWallTile();
                    g2d.drawImage(img, c * TILE_SIZE, r * TILE_SIZE, TILE_SIZE, TILE_SIZE, null);
                }
            }
        }

        // 5. Animowane przedmioty (AffineTransform)
        if (!hasKeycard && roomX == 0 && roomY == 1) drawAnimatedPickup(g2d, sprites.getKeycardSprite(), keycardRect, "LV.1");
        if (!rationTaken && roomX == 1 && roomY == 0) drawAnimatedPickup(g2d, sprites.getRationSprite(), rationRect, "RATION");
        if (!ration2Taken && roomX == 2 && roomY == 1) drawAnimatedPickup(g2d, sprites.getRationSprite(), ration2Rect, "RATION");
        if (!hasItem && roomX == 2 && roomY == 0) drawAnimatedPickup(g2d, sprites.getItemSprite(), itemRect, "DANE");

        // 6. Efekty, pociski, kamery i celownik
        if (activeDistraction != null) activeDistraction.draw(g2d);
        for (SlashEffect s : slashEffects) s.draw(g2d);
        for (Bullet b : bullets) b.draw(g2d);
        for (SecurityCamera cam : currentCameras()) cam.draw(g2d);
        if (gameStarted && !introCutscene.isActive() && !gameOver && !gameWon && mouseInPanel) drawWeaponReticle(g2d);

        // 7. Strażnicy i gracz (klatki 64x64 ze skalowaniem biliniowym)
        g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        for (Guard guard : currentGuards()) guard.draw(g2d, sprites);
        if (introCutscene.shouldShowPlayerOnHelipad()) player.draw(g2d, sprites);
        g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);

        if (introCutscene.isActive()) {
            introCutscene.drawTopDownDropOverlay(g2d, mapW, mapH);
            drawMuteButton(g2d);
            return;
        }

        if (alertMode && gameStarted && !gameOver && !gameWon) {
            Stroke old = g2d.getStroke();
            g2d.setStroke(new BasicStroke(6f));
            g2d.setColor(new Color(255, 35, 35, (int) (45 + 35 * Math.sin(worldAnimTime * 7.0))));
            g2d.drawRect(3, 39, mapW - 6, mapH - 42);
            g2d.setStroke(old);
        }

        drawHud(g2d, mapW);
        if (gameStarted && !gameOver && !gameWon) {
            drawWeaponBar(g2d);
            if (bannerTimer > 0.0) drawStatusBanner(g2d, mapW);
        }
        if (!gameStarted) drawStartScreen(g2d, mapW, mapH);
        else if (gameOver) drawEndScreen(g2d, mapW, mapH, "PRZEGRANA", Color.RED);
        else if (gameWon) drawEndScreen(g2d, mapW, mapH, "WYGRANA!", Color.GREEN);
        drawMuteButton(g2d);
    }

    // ==================== PĘTLA GRY (SWING TIMER) ====================

    @Override
    public void actionPerformed(ActionEvent e) {
        long now = System.nanoTime();
        double dt = Math.min(0.05, (now - lastFrameTime) / 1_000_000_000.0);
        lastFrameTime = now;
        double step = dt * 60.0;

        worldAnimTime += dt;
        bgAnimFrame = (int) (worldAnimTime / 0.55) % 2;

        if (!gameStarted || gameOver || gameWon) { repaint(); return; }
        soundManager.updateAudioFades(dt);

        if (introCutscene.isActive()) {
            if (introCutscene.update(dt)) finishIntroCutscene();
            else soundManager.setIntroAudioMix(introCutscene.getIntroMusicLevel(), introCutscene.getHelicopterLevel());
            repaint();
            return;
        }

        missionTimeSec += dt;
        bannerTimer = Math.max(0.0, bannerTimer - dt);
        shootCooldown = Math.max(0.0, shootCooldown - dt);
        knifeCooldown = Math.max(0.0, knifeCooldown - dt);
        pebbleCooldown = Math.max(0.0, pebbleCooldown - dt);

        slashEffects.removeIf(s -> { s.update(dt); return s.isFinished(); });
        if (activeDistraction != null) {
            activeDistraction.update(dt);
            if (activeDistraction.consumeJustLanded()) {
                soundManager.playPebble();
                for (Guard g : currentGuards()) g.hearSound(activeDistraction.getTargetX(), activeDistraction.getTargetY());
            }
            if (activeDistraction.isFinished()) activeDistraction = null;
        }

        // Ruch gracza i przejścia między pokojami
        double dx = (rightPressed ? 1 : 0) - (leftPressed ? 1 : 0);
        double dy = (downPressed ? 1 : 0) - (upPressed ? 1 : 0);
        if (dx != 0 || dy != 0) {
            double len = Math.hypot(dx, dy);
            dx = (dx / len) * player.getSpeed() * step;
            dy = (dy / len) * player.getSpeed() * step;
        }
        if (canMoveTo(player.getX(), player.getY() + dy)) player.setY(player.getY() + dy);
        if (canMoveTo(player.getX() + dx, player.getY())) player.setX(player.getX() + dx);
        player.updateAnimation(dx, dy, dt);
        handleRoomTransitions();

        // Przedmioty misji i ewakuacja na 'H'
        Rectangle pRect = player.getHitbox();
        if (!hasKeycard && roomX == 0 && roomY == 1 && pRect.intersects(keycardRect)) {
            hasKeycard = true;
            unlockSecurityDoors();
            soundManager.playPickup();
            showBanner("ZDOBYTO KARTE LV.1 - DRZWI DO SERWEROWNI OTWARTE!", 3.5);
        }
        if (!rationTaken && roomX == 1 && roomY == 0 && pRect.intersects(rationRect) && player.heal(40)) {
            rationTaken = true;
            soundManager.playPickup();
            showBanner("UZYTO RACJI ZYWNOSCIOWEJ (+40 HP)!", 2.5);
        }
        if (!ration2Taken && roomX == 2 && roomY == 1 && pRect.intersects(ration2Rect) && player.heal(40)) {
            ration2Taken = true;
            soundManager.playPickup();
            showBanner("UZYTO DODATKOWEJ RACJI (+40 HP)!", 2.5);
        }
        if (!hasItem && roomX == 2 && roomY == 0 && pRect.intersects(itemRect)) {
            hasItem = true;
            soundManager.playPickup();
            showBanner("ZDOBYTO TAJNE DANE! WROC NA LADOWISKO (H) PO HELIKOPTER IO-1!", 4.0);
        }
        if (hasItem && roomX == 0 && roomY == 0 && pRect.intersects(exitRect)) {
            startExtractionSequence();
            return;
        }

        updateBulletsAndEntities(dt, step, pRect);

        if (!player.isAlive()) {
            gameOver = true;
            soundManager.stopBackground();
            soundManager.stopWinMusic();
        }
        repaint();
    }

    private void handleRoomTransitions() {
        int maxW = currentMap[0].length * TILE_SIZE, maxH = currentMap.length * TILE_SIZE, ps = player.getSize();
        if (player.getX() > maxW - ps) {
            if (roomX < ROOM_COLS - 1) { roomX++; player.setX(4); switchRoom(); }
            else player.setX(maxW - ps);
        } else if (player.getX() < 0) {
            if (roomX > 0) { roomX--; player.setX(maxW - ps - 4); switchRoom(); }
            else player.setX(0);
        }
        if (player.getY() > maxH - ps) {
            if (roomY < ROOM_ROWS - 1) { roomY++; player.setY(4); switchRoom(); }
            else player.setY(maxH - ps);
        } else if (player.getY() < 0) {
            if (roomY > 0) { roomY--; player.setY(maxH - ps - 4); switchRoom(); }
            else player.setY(0);
        }
    }

    private void switchRoom() {
        currentMap = worldMaps[roomY][roomX];
        onRoomChanged();
    }

    private void updateBulletsAndEntities(double dt, double step, Rectangle pRect) {
        List<Guard> guards = currentGuards();
        List<SecurityCamera> cameras = currentCameras();

        Iterator<Bullet> it = bullets.iterator();
        while (it.hasNext()) {
            Bullet b = it.next();
            b.update(dt, currentMap, TILE_SIZE);
            if (!b.isActive()) { it.remove(); continue; }
            if (b.isFromPlayer()) {
                for (Guard g : guards) {
                    if (g.isAlive() && b.getHitbox().intersects(g.getHitbox())) {
                        g.takeDamage(b.getDamage()); b.deactivate(); soundManager.playHurt(); break;
                    }
                }
                if (b.isActive()) {
                    for (SecurityCamera cam : cameras) {
                        if (cam.isAlive() && b.getHitbox().intersects(cam.getHitbox())) {
                            cam.destroy(); b.deactivate(); soundManager.playHurt();
                            showBanner("ZNISZCZONO KAMERE MONITORINGU!", 2.0); break;
                        }
                    }
                }
            } else if (b.getHitbox().intersects(pRect)) {
                player.takeDamage(b.getDamage()); b.deactivate(); soundManager.playHurt();
            }
            if (!b.isActive()) it.remove();
        }
        removeDeadGuards(guards);

        boolean spotted = false;
        for (SecurityCamera cam : cameras) {
            cam.update(dt);
            if (cam.canSeePlayer(player, currentMap, TILE_SIZE)) {
                spotted = true;
                triggerAlert(player.getCenterX(), player.getCenterY());
            }
        }
        for (Guard g : new ArrayList<>(guards)) {
            g.update(step, player, currentMap, TILE_SIZE, bullets, soundManager);
            boolean sees = g.canSeePlayer(player, currentMap, TILE_SIZE), touches = g.checkCollision(player);
            if (sees) spotted = true;
            if (sees || touches) triggerAlert(player.getCenterX(), player.getCenterY());
            if (touches && player.canTakeContactDamage()) {
                player.takeDamage(20);
                player.triggerContactDamageCooldown();
                soundManager.playHurt();
            }
        }
        if (alertMode) {
            if (spotted) {
                alertTimer = ALERT_DURATION;
                for (Guard g : guards) g.updateLastKnownPosition(player.getCenterX(), player.getCenterY());
            } else if ((alertTimer -= dt) <= 0.0) {
                endAlertMode();
            }
        }
    }

    private void removeDeadGuards(List<Guard> guards) {
        for (Guard g : guards) if (!g.isAlive()) guardsNeutralized++;
        guards.removeIf(g -> !g.isAlive());
    }

    // ==================== WALKA I STEROWANIE ====================

    private void useSelectedWeapon() {
        double px = player.getCenterX(), py = player.getCenterY();
        if (selectedWeapon == WeaponType.PISTOL) {
            if (shootCooldown > 0.0) return;
            if (player.consumeAmmo()) {
                bullets.add(new Bullet(px, py, mouseWorldX, mouseWorldY, true, 100));
                soundManager.playGunshot();
                shootCooldown = PISTOL_CD;
                triggerAlert(px, py);
            } else {
                soundManager.playClick();
            }
        } else if (selectedWeapon == WeaponType.KNIFE) {
            if (knifeCooldown > 0.0) return;
            double angle = Math.toDegrees(Math.atan2(mouseWorldY - py, mouseWorldX - px));
            slashEffects.add(new SlashEffect(px, py, angle, 46));
            soundManager.playKnife();
            knifeCooldown = KNIFE_CD;
            int dmg = alertMode ? 50 : 100;
            for (Guard g : currentGuards()) {
                if (!g.isAlive()) continue;
                double dx = g.getCenterX() - px, dy = g.getCenterY() - py, dist = Math.hypot(dx, dy);
                if (dist <= KNIFE_RANGE) {
                    double diff = Math.toDegrees(Math.atan2(dy, dx)) - angle;
                    while (diff > 180.0) diff -= 360.0;
                    while (diff <= -180.0) diff += 360.0;
                    if (Math.abs(diff) <= 75.0 || dist <= 34.0) { g.takeDamage(dmg); soundManager.playHurt(); }
                }
            }
            removeDeadGuards(currentGuards());
        } else if (pebbleCooldown <= 0.0 && canThrowTo(mouseWorldX, mouseWorldY)) {
            activeDistraction = new Distraction(px, py, mouseWorldX, mouseWorldY);
            pebbleCooldown = PEBBLE_CD;
        }
    }

    @Override
    public void keyPressed(KeyEvent e) {
        int c = e.getKeyCode();
        if (c == KeyEvent.VK_M) { soundManager.toggleMute(); repaint(); return; }
        if (!gameStarted && (c == KeyEvent.VK_ENTER || c == KeyEvent.VK_SPACE)) { startGame(); return; }
        if (introCutscene.isVictoryFlightPhase()) {
            if (c == KeyEvent.VK_R || (introCutscene.isReplayButtonReady() && (c == KeyEvent.VK_ENTER || c == KeyEvent.VK_SPACE))) resetGame();
            return;
        }
        if (introCutscene.isActive()) {
            if (c == KeyEvent.VK_SPACE || c == KeyEvent.VK_ENTER || c == KeyEvent.VK_ESCAPE) finishActiveCutscene();
            return;
        }
        if (c == KeyEvent.VK_1) selectWeapon(WeaponType.PISTOL);
        else if (c == KeyEvent.VK_2) selectWeapon(WeaponType.KNIFE);
        else if (c == KeyEvent.VK_3) selectWeapon(WeaponType.PEBBLE);
        if (c == KeyEvent.VK_W || c == KeyEvent.VK_UP) upPressed = true;
        if (c == KeyEvent.VK_S || c == KeyEvent.VK_DOWN) downPressed = true;
        if (c == KeyEvent.VK_A || c == KeyEvent.VK_LEFT) leftPressed = true;
        if (c == KeyEvent.VK_D || c == KeyEvent.VK_RIGHT) rightPressed = true;
        if (c == KeyEvent.VK_R && (gameOver || gameWon)) resetGame();
    }

    @Override
    public void keyReleased(KeyEvent e) {
        int c = e.getKeyCode();
        if (c == KeyEvent.VK_W || c == KeyEvent.VK_UP) upPressed = false;
        if (c == KeyEvent.VK_S || c == KeyEvent.VK_DOWN) downPressed = false;
        if (c == KeyEvent.VK_A || c == KeyEvent.VK_LEFT) leftPressed = false;
        if (c == KeyEvent.VK_D || c == KeyEvent.VK_RIGHT) rightPressed = false;
    }

    private void selectWeapon(WeaponType type) { selectedWeapon = type; soundManager.playClick(); }
    private void updateMousePos(MouseEvent e) { mouseWorldX = (e.getX() - lastOffsetX) / lastScale; mouseWorldY = (e.getY() - lastOffsetY) / lastScale; }

    private boolean canThrowTo(double wx, double wy) {
        int col = (int) Math.floor(wx / TILE_SIZE), row = (int) Math.floor(wy / TILE_SIZE);
        return row >= 0 && row < currentMap.length && col >= 0 && col < currentMap[0].length
                && !isSolidTile(currentMap[row][col])
                && Math.hypot(wx - player.getCenterX(), wy - player.getCenterY()) <= PEBBLE_RANGE;
    }

    @Override
    public void mousePressed(MouseEvent e) {
        requestFocusInWindow();
        updateMousePos(e);
        if (!SwingUtilities.isLeftMouseButton(e)) return;
        if (muteButtonRect.contains(mouseWorldX, mouseWorldY)) { soundManager.toggleMute(); repaint(); return; }
        if (!gameStarted) { if (actionButtonRect.contains(mouseWorldX, mouseWorldY)) startGame(); return; }
        if (introCutscene.isVictoryFlightPhase()) {
            if (introCutscene.isReplayButtonReady() && introCutscene.getReplayButtonRect().contains(mouseWorldX, mouseWorldY)) resetGame();
            return;
        }
        if (introCutscene.isActive()) { finishActiveCutscene(); return; }
        if (gameOver || gameWon) { if (actionButtonRect.contains(mouseWorldX, mouseWorldY)) resetGame(); return; }

        WeaponType[] types = WeaponType.values();
        for (int i = 0; i < slotRects.length; i++) {
            if (slotRects[i].contains(mouseWorldX, mouseWorldY)) { selectWeapon(types[i]); return; }
        }
        if (mouseWorldY >= 38) useSelectedWeapon();
    }

    @Override public void mouseMoved(MouseEvent e) { mouseInPanel = true; updateMousePos(e); }
    @Override public void mouseDragged(MouseEvent e) { mouseInPanel = true; updateMousePos(e); }
    @Override public void mouseEntered(MouseEvent e) { mouseInPanel = true; updateMousePos(e); }
    @Override public void mouseExited(MouseEvent e) { mouseInPanel = false; }
    @Override public void mouseClicked(MouseEvent e) {}
    @Override public void mouseReleased(MouseEvent e) {}
    @Override public void keyTyped(KeyEvent e) {}

    // ==================== PRZEPŁYW MISJI I CUTSCENEK ====================

    private void startGame() {
        gameStarted = true;
        player.resetState(START_X, START_Y);
        lastFrameTime = System.nanoTime();
        soundManager.playClick();
        introCutscene.start();
        soundManager.startIntroAudio();
        soundManager.setIntroAudioMix(introCutscene.getIntroMusicLevel(), introCutscene.getHelicopterLevel());
        repaint();
    }

    private void finishActiveCutscene() {
        if (introCutscene.isExtractionMode()) {
            introCutscene.skipToVictoryFlight();
            soundManager.setIntroAudioMix(introCutscene.getIntroMusicLevel(), introCutscene.getHelicopterLevel());
            repaint();
        } else {
            finishIntroCutscene();
        }
    }

    private void finishIntroCutscene() {
        introCutscene.skip();
        soundManager.stopIntroAudio();
        soundManager.startBackground();
        clearInputs();
        lastFrameTime = System.nanoTime();
        showBanner("INFILTRACJA: ZDOBADZ KARTE LV.1 W KOSZARACH (NA DOL)", 3.5);
        repaint();
    }

    private void startExtractionSequence() {
        clearAlertAndReinforcements();
        bullets.clear(); slashEffects.clear(); activeDistraction = null;
        clearInputs();
        player.setX(START_X); player.setY(START_Y);
        lastFrameTime = System.nanoTime();
        introCutscene.startExtraction(missionTimeSec, alertCount, guardsNeutralized, player.getHp());
        soundManager.startExtractionAudio();
        soundManager.setIntroAudioMix(introCutscene.getIntroMusicLevel(), introCutscene.getHelicopterLevel());
        repaint();
    }

    private void resetGame() {
        introCutscene.skip();
        soundManager.stopBackground();
        soundManager.stopIntroAudio();
        gameOver = gameWon = hasKeycard = hasItem = rationTaken = ration2Taken = alertMode = false;
        missionTimeSec = bannerTimer = alertTimer = shootCooldown = knifeCooldown = pebbleCooldown = 0.0;
        alertCount = guardsNeutralized = 0;
        selectedWeapon = WeaponType.PISTOL;
        activeDistraction = null;
        bullets.clear(); slashEffects.clear();
        clearInputs();
        player.resetState(START_X, START_Y);
        roomX = roomY = 0;
        initWorldMaps();
        currentMap = worldMaps[roomY][roomX];
        initAllRoomEntities();
        lastFrameTime = System.nanoTime();
        soundManager.playClick();
        introCutscene.start();
        soundManager.startIntroAudio();
        soundManager.setIntroAudioMix(introCutscene.getIntroMusicLevel(), introCutscene.getHelicopterLevel());
        repaint();
    }

    private void clearInputs() { upPressed = downPressed = leftPressed = rightPressed = false; }

    // ==================== HUD, EKRANY I CELOWNIK ====================

    private void drawWeaponReticle(Graphics2D g2d) {
        if (mouseWorldY < 38) return;
        for (Rectangle r : slotRects) if (r.contains(mouseWorldX, mouseWorldY)) return;
        int mx = (int) Math.round(mouseWorldX), my = (int) Math.round(mouseWorldY);
        Stroke old = g2d.getStroke();
        g2d.setStroke(new BasicStroke(2f));

        if (selectedWeapon == WeaponType.KNIFE) {
            int px = (int) Math.round(player.getCenterX()), py = (int) Math.round(player.getCenterY()), r = (int) KNIFE_RANGE;
            g2d.setColor(new Color(140, 235, 255, 70)); g2d.drawOval(px - r, py - r, r * 2, r * 2);
            double a = Math.atan2(mouseWorldY - py, mouseWorldX - px);
            g2d.setColor(new Color(190, 245, 255, 200));
            g2d.drawLine(px, py, (int) Math.round(px + Math.cos(a) * 44), (int) Math.round(py + Math.sin(a) * 44));
        } else {
            boolean pistol = (selectedWeapon == WeaponType.PISTOL);
            Color c = pistol
                    ? (player.getAmmo() > 0 ? new Color(255, 225, 90, 210) : new Color(220, 65, 65, 180))
                    : (!canThrowTo(mouseWorldX, mouseWorldY) ? new Color(220, 70, 70, 150)
                        : (pebbleCooldown > 0.0 ? new Color(240, 190, 60, 160) : new Color(80, 235, 160, 190)));
            int rad = pistol ? 9 : 10, gap = pistol ? 5 : 6;
            g2d.setColor(c);
            g2d.drawOval(mx - rad, my - rad, rad * 2, rad * 2);
            g2d.drawLine(mx - 14, my, mx - gap, my); g2d.drawLine(mx + gap, my, mx + 14, my);
            g2d.drawLine(mx, my - 14, mx, my - gap); g2d.drawLine(mx, my + gap, mx, my + 14);
        }
        g2d.setStroke(old);
    }

    private void drawAnimatedPickup(Graphics2D g2d, BufferedImage sprite, Rectangle rect, String tag) {
        double cx = rect.getCenterX(), cy = rect.getCenterY();
        double scale = 1.15 + 0.14 * Math.sin(worldAnimTime * 4.5);
        AffineTransform saved = g2d.getTransform();
        g2d.translate(cx, cy);
        g2d.rotate(0.16 * Math.sin(worldAnimTime * 3.0));
        g2d.scale(scale, scale);
        g2d.drawImage(sprite, -rect.width / 2, -rect.height / 2, rect.width, rect.height, null);
        g2d.setTransform(saved);
        drawShadowText(g2d, tag, (int) cx, rect.y - 6, Color.WHITE);
    }

    private void drawShadowText(Graphics2D g2d, String text, int centerX, int y, Color color) {
        g2d.setFont(new Font("Arial", Font.BOLD, 11));
        int tx = centerX - g2d.getFontMetrics().stringWidth(text) / 2;
        g2d.setColor(Color.BLACK); g2d.drawString(text, tx + 1, y + 1);
        g2d.setColor(color); g2d.drawString(text, tx, y);
    }

    private void drawStatusBanner(Graphics2D g2d, int mapW) {
        Composite saved = g2d.getComposite();
        g2d.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Math.min(1.0, bannerTimer)));
        g2d.setFont(new Font("Arial", Font.BOLD, 14));
        int bw = g2d.getFontMetrics().stringWidth(bannerMessage) + 28, bx = (mapW - bw) / 2;
        g2d.setColor(new Color(15, 22, 32, 215)); g2d.fillRoundRect(bx, 46, bw, 28, 10, 10);
        g2d.setColor(new Color(95, 235, 165)); g2d.drawRoundRect(bx, 46, bw, 28, 10, 10);
        g2d.setColor(Color.WHITE); g2d.drawString(bannerMessage, bx + 14, 65);
        g2d.setComposite(saved);
    }

    private void drawHud(Graphics2D g2d, int mapW) {
        g2d.setColor(new Color(0, 0, 0, 195)); g2d.fillRect(0, 0, mapW, 36);

        // Pasek HP gracza
        double hpRatio = player.getHp() / (double) Player.MAX_HP;
        g2d.setColor(new Color(45, 45, 52)); g2d.fillRect(12, 9, 104, 18);
        g2d.setColor(hpRatio > 0.5 ? new Color(55, 205, 95) : (hpRatio > 0.25 ? new Color(235, 180, 40) : new Color(225, 55, 55)));
        g2d.fillRect(12, 9, (int) (104 * hpRatio), 18);
        g2d.setColor(Color.WHITE); g2d.drawRect(12, 9, 104, 18);
        g2d.setFont(new Font("Arial", Font.BOLD, 11));
        g2d.drawString("HP " + player.getHp() + "/" + Player.MAX_HP, 30, 22);

        // Strefa i cel misji
        g2d.setFont(new Font("Arial", Font.BOLD, 13));
        String room = ROOM_NAMES[roomY][roomX];
        g2d.setColor(new Color(145, 225, 255)); g2d.drawString(room, 128, 22);
        String goal = !hasKeycard ? "| Cel: Karta LV.1 (Koszary)"
                : (!hasItem ? "| Cel: Tajne Dane (Serwerownia)" : "| Cel: Ewakuacja na Ladowisku (H)!");
        g2d.setColor(hasItem ? new Color(110, 245, 145) : Color.WHITE);
        g2d.drawString(goal, 140 + g2d.getFontMetrics().stringWidth(room), 22);

        if (alertMode) {
            boolean flash = ((int) (worldAnimTime * 5.0) % 2 == 0);
            g2d.setColor(flash ? new Color(215, 35, 35) : new Color(150, 20, 20)); g2d.fillRoundRect(538, 6, 160, 24, 8, 8);
            g2d.setColor(new Color(255, 220, 120)); g2d.drawRoundRect(538, 6, 160, 24, 8, 8);
            g2d.setColor(Color.WHITE);
            String txt = String.format("! ALERT  %.1fs !", Math.max(0.0, alertTimer));
            g2d.drawString(txt, 538 + (160 - g2d.getFontMetrics().stringWidth(txt)) / 2, 23);
        }
    }

    private void drawWeaponBar(Graphics2D g2d) {
        String[] labels = {
                "[1] PISTOLET " + player.getAmmo() + "/" + Player.MAX_AMMO,
                alertMode ? "[2] NOZ (2 ciosy)" : "[2] NOZ (cichy)",
                pebbleCooldown <= 0.0 ? "[3] KAMYK" : String.format("[3] KAMYK %.1fs", pebbleCooldown)
        };
        Color[] accents = {
                player.getAmmo() > 0 ? new Color(245, 200, 75) : new Color(180, 80, 80),
                new Color(130, 230, 255), new Color(110, 240, 170)
        };
        WeaponType[] types = WeaponType.values();
        for (int i = 0; i < 3; i++) {
            Rectangle r = slotRects[i];
            boolean act = (selectedWeapon == types[i]), hov = mouseInPanel && r.contains(mouseWorldX, mouseWorldY);
            g2d.setColor(act ? new Color(35, 50, 68, 225) : (hov ? new Color(35, 40, 50, 210) : new Color(15, 18, 24, 185)));
            g2d.fillRoundRect(r.x, r.y, r.width, r.height, 8, 8);
            Stroke old = g2d.getStroke();
            g2d.setStroke(new BasicStroke(act ? 2.2f : 1.0f));
            g2d.setColor(act ? accents[i] : new Color(110, 120, 135)); g2d.drawRoundRect(r.x, r.y, r.width, r.height, 8, 8);
            g2d.setStroke(old);
            drawCenteredInRect(g2d, r, labels[i], new Font("Arial", Font.BOLD, 12), act ? Color.WHITE : new Color(195, 205, 215));
        }
        if (hasKeycard) {
            Rectangle kr = new Rectangle(466, 412, 96, 28);
            g2d.setColor(new Color(20, 48, 70, 215)); g2d.fillRoundRect(kr.x, kr.y, kr.width, kr.height, 8, 8);
            g2d.setColor(new Color(75, 210, 255)); g2d.drawRoundRect(kr.x, kr.y, kr.width, kr.height, 8, 8);
            drawCenteredInRect(g2d, kr, "KARTA LV.1", new Font("Arial", Font.BOLD, 12), Color.WHITE);
        }
    }

    private void drawMuteButton(Graphics2D g2d) {
        boolean muted = soundManager.isMuted(), hov = mouseInPanel && muteButtonRect.contains(mouseWorldX, mouseWorldY);
        Color fill = muted ? (hov ? new Color(185, 65, 65) : new Color(145, 45, 45))
                : (hov ? new Color(65, 130, 195) : new Color(45, 95, 145));
        g2d.setColor(fill); g2d.fillRoundRect(muteButtonRect.x, muteButtonRect.y, muteButtonRect.width, muteButtonRect.height, 8, 8);
        g2d.setColor(new Color(220, 230, 240)); g2d.drawRoundRect(muteButtonRect.x, muteButtonRect.y, muteButtonRect.width, muteButtonRect.height, 8, 8);
        drawCenteredInRect(g2d, muteButtonRect, muted ? "AUDIO: OFF [M]" : "AUDIO: ON [M]", new Font("Arial", Font.BOLD, 12), Color.WHITE);
    }

    private void drawStartScreen(Graphics2D g2d, int mapW, int mapH) {
        g2d.setColor(new Color(0, 0, 0, 215)); g2d.fillRect(0, 0, mapW, mapH);
        g2d.setFont(new Font("Arial", Font.BOLD, 42)); g2d.setColor(new Color(90, 235, 140));
        drawCenteredText(g2d, "STEALTH GAME", mapW, 95);
        g2d.setFont(new Font("Arial", Font.PLAIN, 16)); g2d.setColor(Color.WHITE);
        drawCenteredText(g2d, "WSAD / Strzalki - ruch   |   M - wyciszenie dzwieku", mapW, 140);
        drawCenteredText(g2d, "[1] Pistolet (6 nabojow, glosny - wlacza ALERT!)   |   [2] Noz (cichy z bliska)", mapW, 168);
        drawCenteredText(g2d, "[3] Kamyk (odwraca uwage straznikow)   |   LPM - uzycie wybranego przedmiotu", mapW, 196);
        drawCenteredText(g2d, "Uwazaj na kamery! W Magazynie i Punkcie Medycznym znajdziesz Racje (+40 HP).", mapW, 226);
        g2d.setColor(new Color(255, 225, 110));
        drawCenteredText(g2d, "Misja: 1. Karta LV.1 (Koszary) -> 2. Tajne Dane (Serwerownia) -> 3. Ewakuacja (Ladowisko H)", mapW, 260);
        g2d.setColor(new Color(165, 215, 255));
        drawCenteredText(g2d, "Wykrycie uruchamia ALERT (15s) i wzywa posilki - ukryj sie za skrzyniami lub zmien pokoj!", mapW, 288);
        drawButton(g2d, actionButtonRect, "GRAJ", new Color(45, 175, 95), new Color(65, 210, 120));
    }

    private void drawEndScreen(Graphics2D g2d, int mapW, int mapH, String title, Color color) {
        g2d.setColor(new Color(0, 0, 0, 175)); g2d.fillRect(0, 0, mapW, mapH);
        g2d.setFont(new Font("Arial", Font.BOLD, 44)); g2d.setColor(color); drawCenteredText(g2d, title, mapW, 195);
        g2d.setFont(new Font("Arial", Font.PLAIN, 18)); g2d.setColor(Color.WHITE);
        drawCenteredText(g2d, gameOver ? "Straciles cale HP! Nacisnij R lub kliknij ponizej"
                : "Misja zakonczona sukcesem! Nacisnij R lub kliknij ponizej", mapW, 248);
        drawButton(g2d, actionButtonRect, "ZAGRAJ PONOWNIE", new Color(60, 120, 200), new Color(85, 150, 235));
    }

    private void drawButton(Graphics2D g2d, Rectangle r, String label, Color normal, Color hover) {
        g2d.setColor(mouseInPanel && r.contains(mouseWorldX, mouseWorldY) ? hover : normal);
        g2d.fillRoundRect(r.x, r.y, r.width, r.height, 14, 14);
        g2d.setColor(Color.WHITE); g2d.drawRoundRect(r.x, r.y, r.width, r.height, 14, 14);
        drawCenteredInRect(g2d, r, label, new Font("Arial", Font.BOLD, 19), Color.WHITE);
    }

    private void drawCenteredInRect(Graphics2D g2d, Rectangle r, String text, Font font, Color color) {
        g2d.setFont(font); g2d.setColor(color);
        FontMetrics fm = g2d.getFontMetrics();
        g2d.drawString(text, r.x + (r.width - fm.stringWidth(text)) / 2, r.y + (r.height + fm.getAscent() - fm.getDescent()) / 2);
    }

    private void drawCenteredText(Graphics2D g2d, String text, int mapW, int y) {
        g2d.drawString(text, (mapW - g2d.getFontMetrics().stringWidth(text)) / 2, y);
    }
}
