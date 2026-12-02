package org.madast.game;

import org.madast.media.SoundManager;
import org.madast.media.SoundManager.Sfx;
import org.madast.media.SpriteManager;
import org.madast.model.*;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.Serial;
import java.util.List;

/**
 * Główny komponent gry (JComponent): pętla Swing Timer, 6-pokojowa baza (3x2),
 * sterowanie klawiaturą i myszą (rzut kamykiem), wykrywanie przez strażników i kamery oraz HUD.
 */
public class GamePanel extends JComponent implements ActionListener {

    @Serial
    private static final long serialVersionUID = 1L;

    private static final int TILE = LevelData.TILE_SIZE, START_X = 3 * TILE + 16, START_Y = 3 * TILE + 16;
    private static final double PEBBLE_CD = 2.5, PEBBLE_RANGE = 320.0;

    private final SpriteManager sprites = new SpriteManager();
    private final SoundManager soundManager = new SoundManager();
    private final Player player = new Player(START_X, START_Y);

    private final Rectangle actionButtonRect = new Rectangle(296, 305, 240, 46);
    private final Rectangle muteButtonRect = new Rectangle(712, 6, 108, 24);
    private final Rectangle keycardRect = new Rectangle(TILE + 16, 5 * TILE + 16, 32, 32);
    private final Rectangle itemRect = new Rectangle(11 * TILE + 16, 2 * TILE + 16, 32, 32);
    private final Rectangle exitRect = new Rectangle(3 * TILE, 3 * TILE, TILE, TILE);

    private int[][][][] worldMaps;
    private int[][] currentMap;
    private List<List<Guard>> roomGuards;
    private List<List<SecurityCamera>> roomCameras;

    private int roomX, roomY, bgAnimFrame, lastOffsetX, lastOffsetY;
    private long lastFrameTime = System.nanoTime();
    private double worldAnimTime, bannerTimer, pebbleCooldown, missionTimeSec;
    private double lastScale = 1.0, mouseWorldX = -1, mouseWorldY = -1;
    private boolean upPressed, downPressed, leftPressed, rightPressed, mouseInPanel;
    private boolean gameStarted, gameOver, gameWon, hasKeycard, hasItem;
    private String bannerMessage = "";
    private Distraction activeDistraction;

    public GamePanel() {
        loadLevelState();
        setPreferredSize(new Dimension(currentMap[0].length * TILE, currentMap.length * TILE));
        setFocusable(true);
        addKeyListener(new KeyAdapter() {
            @Override public void keyPressed(KeyEvent e) { onKeyPressed(e.getKeyCode()); }
            @Override public void keyReleased(KeyEvent e) { setMoveKey(e.getKeyCode(), false); }
        });
        MouseAdapter mouse = new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) { onMousePressed(e); }
            @Override public void mouseMoved(MouseEvent e) { mouseInPanel = true; updateMousePos(e); }
            @Override public void mouseDragged(MouseEvent e) { mouseInPanel = true; updateMousePos(e); }
            @Override public void mouseEntered(MouseEvent e) { mouseInPanel = true; updateMousePos(e); }
            @Override public void mouseExited(MouseEvent e) { mouseInPanel = false; }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
        new Timer(16, this).start();
    }

    private void loadLevelState() {
        roomX = roomY = 0;
        worldMaps = LevelData.createWorldMaps();
        currentMap = worldMaps[roomY][roomX];
        roomGuards = LevelData.createRoomGuards();
        roomCameras = LevelData.createRoomCameras();
    }

    private void showBanner(String msg, double seconds) { bannerMessage = msg; bannerTimer = seconds; }
    private List<Guard> currentGuards() { return roomGuards.get(LevelData.roomIndex(roomX, roomY)); }
    private List<SecurityCamera> currentCameras() { return roomCameras.get(LevelData.roomIndex(roomX, roomY)); }

    // ==================== RYSOWANIE SCENY ====================

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2d = (Graphics2D) g;
        g2d.setColor(Color.BLACK); g2d.fillRect(0, 0, getWidth(), getHeight());
        g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);

        int mapW = currentMap[0].length * TILE, mapH = currentMap.length * TILE;
        lastScale = Math.min((double) getWidth() / mapW, (double) getHeight() / mapH);
        lastOffsetX = (int) ((getWidth() - mapW * lastScale) / 2);
        lastOffsetY = (int) ((getHeight() - mapH * lastScale) / 2);
        g2d.translate(lastOffsetX, lastOffsetY);
        g2d.scale(lastScale, lastScale);

        drawTileLayer(g2d, false);

        // Pulsujący sygnał ewakuacji na Lądowisku 'H'
        if (hasItem && roomX == 0 && roomY == 0) {
            double pulse = 0.5 + 0.5 * Math.sin(worldAnimTime * 5.0);
            int pad = (int) Math.round(4 + pulse * 6);
            Stroke old = g2d.getStroke();
            g2d.setStroke(new BasicStroke(2.5f));
            g2d.setColor(new Color(80, 245, 130, (int) (130 + pulse * 110)));
            g2d.drawOval(exitRect.x - pad, exitRect.y - pad, exitRect.width + pad * 2, exitRect.height + pad * 2);
            g2d.setStroke(old);
            drawShadowText(g2d, "EWAKUACJA [H]", exitRect.x + exitRect.width / 2, exitRect.y - 8, new Color(110, 255, 150));
        }

        for (SecurityCamera cam : currentCameras()) cam.drawVision(g2d, currentMap, TILE);
        for (Guard guard : currentGuards()) guard.drawVision(g2d, currentMap, TILE);
        drawTileLayer(g2d, true);

        if (!hasKeycard && roomX == 0 && roomY == 1) drawAnimatedPickup(g2d, sprites.getKeycardSprite(), keycardRect, "LV.1");
        if (!hasItem && roomX == 2 && roomY == 0) drawAnimatedPickup(g2d, sprites.getItemSprite(), itemRect, "DANE");

        if (activeDistraction != null) activeDistraction.draw(g2d);
        for (SecurityCamera cam : currentCameras()) cam.draw(g2d);
        if (gameStarted && !gameOver && !gameWon && mouseInPanel) drawPebbleReticle(g2d);

        g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        for (Guard guard : currentGuards()) guard.draw(g2d, sprites);
        player.draw(g2d, sprites);
        g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);

        drawHud(g2d, mapW);
        if (gameStarted && !gameOver && !gameWon && bannerTimer > 0.0) drawStatusBanner(g2d, mapW);
        if (!gameStarted) drawStartScreen(g2d, mapW, mapH);
        else if (gameOver) drawEndScreen(g2d, mapW, mapH, "PRZEGRANA", Color.RED, "Zostales wykryty! Nacisnij R lub kliknij ponizej");
        else if (gameWon) {
            int s = (int) Math.round(missionTimeSec);
            drawEndScreen(g2d, mapW, mapH, "WYGRANA!", new Color(90, 240, 140),
                    String.format("Tajne Dane dostarczone! Czas: %02d:%02d", s / 60, s % 60));
        }
        drawMuteButton(g2d);
    }

    private void drawTileLayer(Graphics2D g2d, boolean solid) {
        for (int r = 0; r < currentMap.length; r++) {
            for (int c = 0; c < currentMap[0].length; c++) {
                int tile = currentMap[r][c];
                if (LevelData.isSolidTile(tile) != solid) continue;
                BufferedImage img = solid
                        ? (tile == LevelData.TILE_CRATE ? sprites.getCrateTile()
                            : tile == LevelData.TILE_SERVER ? sprites.getServerFrame(bgAnimFrame)
                            : tile == LevelData.TILE_LOCKED_DOOR ? sprites.getLockedDoorTile() : sprites.getWallTile())
                        : (tile == LevelData.TILE_HELIPAD ? sprites.getHelipadAsphaltTile()
                            : tile == LevelData.TILE_HELIPAD_H ? sprites.getHelipadHTile()
                            : tile == LevelData.TILE_OPEN_DOOR ? sprites.getOpenDoorTile()
                            : tile == LevelData.TILE_VENT ? sprites.getFloorVentFrame(bgAnimFrame) : sprites.getFloorTile());
                g2d.drawImage(img, c * TILE, r * TILE, TILE, TILE, null);
            }
        }
    }

    // ==================== PĘTLA GRY (SWING TIMER) ====================

    @Override
    public void actionPerformed(ActionEvent e) {
        long now = System.nanoTime();
        double dt = Math.min(0.05, (now - lastFrameTime) / 1_000_000_000.0), step = dt * 60.0;
        lastFrameTime = now;
        worldAnimTime += dt;
        bgAnimFrame = (int) (worldAnimTime / 0.55) % 2;

        if (!gameStarted || gameOver || gameWon) { repaint(); return; }

        missionTimeSec += dt;
        bannerTimer = Math.max(0.0, bannerTimer - dt);
        pebbleCooldown = Math.max(0.0, pebbleCooldown - dt);

        if (activeDistraction != null) {
            activeDistraction.update(dt);
            if (activeDistraction.consumeJustLanded()) {
                soundManager.play(Sfx.PEBBLE);
                for (Guard g : currentGuards()) g.hearSound(activeDistraction.getTargetX(), activeDistraction.getTargetY());
            }
            if (activeDistraction.isFinished()) activeDistraction = null;
        }

        // Ruch gracza (z normalizacją po skosie) i kolizje
        double dx = (rightPressed ? 1 : 0) - (leftPressed ? 1 : 0), dy = (downPressed ? 1 : 0) - (upPressed ? 1 : 0);
        if (dx != 0 || dy != 0) {
            double len = Math.hypot(dx, dy);
            dx = (dx / len) * player.getSpeed() * step; dy = (dy / len) * player.getSpeed() * step;
        }
        if (LevelData.canMoveTo(player.getX(), player.getY() + dy, player.getSize(), currentMap, TILE, true)) player.setY(player.getY() + dy);
        if (LevelData.canMoveTo(player.getX() + dx, player.getY(), player.getSize(), currentMap, TILE, true)) player.setX(player.getX() + dx);
        player.updateAnimation(dx, dy, dt);
        handleRoomTransitions();

        // Przedmioty misji i wyjście 'H'
        Rectangle pRect = player.getHitbox();
        if (!hasKeycard && roomX == 0 && roomY == 1 && pRect.intersects(keycardRect)) {
            hasKeycard = true; LevelData.unlockSecurityDoors(worldMaps); soundManager.play(Sfx.PICKUP);
            showBanner("ZDOBYTO KARTE LV.1 - DRZWI DO SERWEROWNI OTWARTE!", 3.5);
        }
        if (!hasItem && roomX == 2 && roomY == 0 && pRect.intersects(itemRect)) {
            hasItem = true; soundManager.play(Sfx.PICKUP);
            showBanner("ZDOBYTO TAJNE DANE! WROC NA LADOWISKO (H)!", 4.0);
        }
        if (hasItem && roomX == 0 && roomY == 0 && pRect.intersects(exitRect)) {
            gameWon = true; soundManager.stopBackground(); soundManager.play(Sfx.PICKUP);
            repaint(); return;
        }

        // Kamery i strażnicy: wykrycie lub kolizja = koniec gry
        for (SecurityCamera cam : currentCameras()) {
            cam.update(dt);
            if (cam.canSeePlayer(player, currentMap, TILE)) { triggerGameOver(); break; }
        }
        if (!gameOver) {
            for (Guard g : currentGuards()) {
                g.update(step, currentMap, TILE);
                if (g.canSeePlayer(player, currentMap, TILE) || g.checkCollision(player)) {
                    g.setAlerted(); triggerGameOver(); break;
                }
            }
        }
        repaint();
    }

    private void triggerGameOver() {
        gameOver = true;
        soundManager.stopBackground();
        soundManager.play(Sfx.ALERT);
    }

    private void handleRoomTransitions() {
        int maxW = currentMap[0].length * TILE, maxH = currentMap.length * TILE, ps = player.getSize();
        if (player.getX() > maxW - ps) {
            if (roomX < LevelData.ROOM_COLS - 1) { roomX++; player.setX(4); switchRoom(); } else player.setX(maxW - ps);
        } else if (player.getX() < 0) {
            if (roomX > 0) { roomX--; player.setX(maxW - ps - 4); switchRoom(); } else player.setX(0);
        }
        if (player.getY() > maxH - ps) {
            if (roomY < LevelData.ROOM_ROWS - 1) { roomY++; player.setY(4); switchRoom(); } else player.setY(maxH - ps);
        } else if (player.getY() < 0) {
            if (roomY > 0) { roomY--; player.setY(maxH - ps - 4); switchRoom(); } else player.setY(0);
        }
    }

    private void switchRoom() {
        currentMap = worldMaps[roomY][roomX];
        activeDistraction = null;
        soundManager.play(Sfx.CLICK);
    }

    // ==================== STEROWANIE (KLAWIATURA I MYSZ) ====================

    private void onKeyPressed(int c) {
        if (c == KeyEvent.VK_M) { soundManager.toggleMute(); repaint(); return; }
        if (!gameStarted && (c == KeyEvent.VK_ENTER || c == KeyEvent.VK_SPACE)) { startGame(); return; }
        if ((gameOver || gameWon) && c == KeyEvent.VK_R) { resetGame(); return; }
        setMoveKey(c, true);
    }

    private void setMoveKey(int c, boolean pressed) {
        if (c == KeyEvent.VK_W || c == KeyEvent.VK_UP) upPressed = pressed;
        if (c == KeyEvent.VK_S || c == KeyEvent.VK_DOWN) downPressed = pressed;
        if (c == KeyEvent.VK_A || c == KeyEvent.VK_LEFT) leftPressed = pressed;
        if (c == KeyEvent.VK_D || c == KeyEvent.VK_RIGHT) rightPressed = pressed;
    }

    private void updateMousePos(MouseEvent e) { mouseWorldX = (e.getX() - lastOffsetX) / lastScale; mouseWorldY = (e.getY() - lastOffsetY) / lastScale; }

    private boolean canThrowTo(double wx, double wy) {
        int col = (int) Math.floor(wx / TILE), row = (int) Math.floor(wy / TILE);
        return row >= 0 && row < currentMap.length && col >= 0 && col < currentMap[0].length
                && !LevelData.isSolidTile(currentMap[row][col])
                && Math.hypot(wx - player.getCenterX(), wy - player.getCenterY()) <= PEBBLE_RANGE;
    }

    private void onMousePressed(MouseEvent e) {
        requestFocusInWindow();
        updateMousePos(e);
        if (!SwingUtilities.isLeftMouseButton(e)) return;
        if (muteButtonRect.contains(mouseWorldX, mouseWorldY)) { soundManager.toggleMute(); repaint(); return; }
        if (!gameStarted) { if (actionButtonRect.contains(mouseWorldX, mouseWorldY)) startGame(); return; }
        if (gameOver || gameWon) { if (actionButtonRect.contains(mouseWorldX, mouseWorldY)) resetGame(); return; }
        if (mouseWorldY >= 38 && pebbleCooldown <= 0.0 && canThrowTo(mouseWorldX, mouseWorldY)) {
            activeDistraction = new Distraction(player.getCenterX(), player.getCenterY(), mouseWorldX, mouseWorldY);
            pebbleCooldown = PEBBLE_CD;
        }
    }

    private void startGame() {
        gameStarted = true;
        player.resetState(START_X, START_Y);
        lastFrameTime = System.nanoTime();
        soundManager.play(Sfx.CLICK);
        soundManager.startBackground();
        showBanner("MISJA: ZDOBADZ KARTE LV.1 W KOSZARACH (NA DOL)", 3.5);
        repaint();
    }

    private void resetGame() {
        gameOver = gameWon = hasKeycard = hasItem = false;
        missionTimeSec = bannerTimer = pebbleCooldown = 0.0;
        activeDistraction = null;
        upPressed = downPressed = leftPressed = rightPressed = false;
        player.resetState(START_X, START_Y);
        loadLevelState();
        startGame();
    }

    // ==================== HUD, CELOWNIK I EKRANY ====================

    private void drawPebbleReticle(Graphics2D g2d) {
        if (mouseWorldY < 38) return;
        int mx = (int) Math.round(mouseWorldX), my = (int) Math.round(mouseWorldY);
        Color c = !canThrowTo(mouseWorldX, mouseWorldY) ? new Color(220, 70, 70, 150)
                : pebbleCooldown > 0.0 ? new Color(240, 190, 60, 160) : new Color(80, 235, 160, 190);
        Stroke old = g2d.getStroke();
        g2d.setStroke(new BasicStroke(2f));
        g2d.setColor(c); g2d.drawOval(mx - 10, my - 10, 20, 20);
        g2d.drawLine(mx - 14, my, mx - 6, my); g2d.drawLine(mx + 6, my, mx + 14, my);
        g2d.drawLine(mx, my - 14, mx, my - 6); g2d.drawLine(mx, my + 6, mx, my + 14);
        g2d.setStroke(old);
    }

    private void drawAnimatedPickup(Graphics2D g2d, BufferedImage sprite, Rectangle rect, String tag) {
        double cx = rect.getCenterX(), cy = rect.getCenterY(), scale = 1.15 + 0.14 * Math.sin(worldAnimTime * 4.5);
        AffineTransform saved = g2d.getTransform();
        g2d.translate(cx, cy); g2d.rotate(0.16 * Math.sin(worldAnimTime * 3.0)); g2d.scale(scale, scale);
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
        drawRoundBox(g2d, bx, 46, bw, 28, 10, new Color(15, 22, 32, 215), new Color(95, 235, 165));
        g2d.setColor(Color.WHITE); g2d.drawString(bannerMessage, bx + 14, 65);
        g2d.setComposite(saved);
    }

    private void drawHud(Graphics2D g2d, int mapW) {
        g2d.setColor(new Color(0, 0, 0, 195)); g2d.fillRect(0, 0, mapW, 36);
        g2d.setFont(new Font("Arial", Font.BOLD, 13));
        String room = LevelData.getRoomName(roomX, roomY);
        g2d.setColor(new Color(145, 225, 255)); g2d.drawString(room, 16, 22);
        String goal = !hasKeycard ? "| Cel: Karta LV.1 (Koszary)"
                : !hasItem ? "| Cel: Tajne Dane (Serwerownia)" : "| Cel: Ewakuacja na Ladowisku (H)!";
        g2d.setColor(hasItem ? new Color(110, 245, 145) : Color.WHITE);
        g2d.drawString(goal, 28 + g2d.getFontMetrics().stringWidth(room), 22);

        String pebble = pebbleCooldown <= 0.0 ? "LPM: KAMYK GOTOWY" : String.format("KAMYK: %.1fs", pebbleCooldown);
        g2d.setColor(pebbleCooldown <= 0.0 ? new Color(110, 240, 170) : new Color(240, 190, 70));
        g2d.drawString(pebble, 540, 22);
    }

    private void drawMuteButton(Graphics2D g2d) {
        boolean muted = soundManager.isMuted(), hov = mouseInPanel && muteButtonRect.contains(mouseWorldX, mouseWorldY);
        Color fill = muted ? (hov ? new Color(185, 65, 65) : new Color(145, 45, 45))
                : (hov ? new Color(65, 130, 195) : new Color(45, 95, 145));
        drawRoundBox(g2d, muteButtonRect.x, muteButtonRect.y, muteButtonRect.width, muteButtonRect.height, 8, fill, new Color(220, 230, 240));
        drawCenteredInRect(g2d, muteButtonRect, muted ? "AUDIO: OFF [M]" : "AUDIO: ON [M]", new Font("Arial", Font.BOLD, 12));
    }

    private void drawStartScreen(Graphics2D g2d, int mapW, int mapH) {
        g2d.setColor(new Color(0, 0, 0, 215)); g2d.fillRect(0, 0, mapW, mapH);
        g2d.setFont(new Font("Arial", Font.BOLD, 42)); g2d.setColor(new Color(90, 235, 140));
        drawCenteredText(g2d, "STEALTH GAME", mapW, 105);
        g2d.setFont(new Font("Arial", Font.PLAIN, 16));
        String[] lines = {
                "WSAD / Strzalki - ruch w 4 kierunkach   |   M - wyciszenie dzwieku",
                "LPM (mysz) - rzut kamykiem, aby odwrocic uwage straznikow",
                "Uwazaj na straznikow i kamery - wykrycie konczy gre!",
                "Cel: 1. Karta LV.1 (Koszary) -> 2. Tajne Dane (Serwerownia) -> 3. Ladowisko (H)"
        };
        Color[] colors = {Color.WHITE, Color.WHITE, new Color(255, 145, 130), new Color(255, 225, 110)};
        int[] ys = {160, 192, 224, 260};
        for (int i = 0; i < lines.length; i++) { g2d.setColor(colors[i]); drawCenteredText(g2d, lines[i], mapW, ys[i]); }
        drawButton(g2d, actionButtonRect, "GRAJ", new Color(45, 175, 95), new Color(65, 210, 120));
    }

    private void drawEndScreen(Graphics2D g2d, int mapW, int mapH, String title, Color titleColor, String subtitle) {
        g2d.setColor(new Color(0, 0, 0, 185)); g2d.fillRect(0, 0, mapW, mapH);
        g2d.setFont(new Font("Arial", Font.BOLD, 44)); g2d.setColor(titleColor); drawCenteredText(g2d, title, mapW, 190);
        g2d.setFont(new Font("Arial", Font.PLAIN, 18)); g2d.setColor(Color.WHITE); drawCenteredText(g2d, subtitle, mapW, 245);
        drawButton(g2d, actionButtonRect, "ZAGRAJ PONOWNIE", new Color(60, 120, 200), new Color(85, 150, 235));
    }

    private void drawButton(Graphics2D g2d, Rectangle r, String label, Color normal, Color hover) {
        drawRoundBox(g2d, r.x, r.y, r.width, r.height, 14, mouseInPanel && r.contains(mouseWorldX, mouseWorldY) ? hover : normal, Color.WHITE);
        drawCenteredInRect(g2d, r, label, new Font("Arial", Font.BOLD, 19));
    }

    private static void drawRoundBox(Graphics2D g2d, int x, int y, int w, int h, int arc, Color fill, Color border) {
        g2d.setColor(fill); g2d.fillRoundRect(x, y, w, h, arc, arc);
        g2d.setColor(border); g2d.drawRoundRect(x, y, w, h, arc, arc);
    }

    private static void drawCenteredInRect(Graphics2D g2d, Rectangle r, String text, Font font) {
        g2d.setFont(font); g2d.setColor(Color.WHITE);
        FontMetrics fm = g2d.getFontMetrics();
        g2d.drawString(text, r.x + (r.width - fm.stringWidth(text)) / 2, r.y + (r.height + fm.getAscent() - fm.getDescent()) / 2);
    }

    private static void drawCenteredText(Graphics2D g2d, String text, int mapW, int y) {
        g2d.drawString(text, (mapW - g2d.getFontMetrics().stringWidth(text)) / 2, y);
    }
}
