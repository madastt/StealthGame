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

    // Typy kafelków na mapie
    public static final int TILE_FLOOR = 0;
    public static final int TILE_WALL = 1;
    public static final int TILE_CRATE = 2;
    public static final int TILE_SERVER = 3;
    public static final int TILE_LOCKED_DOOR = 4;
    public static final int TILE_HELIPAD = 5;
    public static final int TILE_HELIPAD_H = 6;
    public static final int TILE_OPEN_DOOR = 7;
    public static final int TILE_VENT = 8;

    private static final int ROOM_ROWS = 2;
    private static final int ROOM_COLS = 3;

    private static final int START_X = 3 * 64 + 16;
    private static final int START_Y = 3 * 64 + 16;

    private final SpriteManager sprites = new SpriteManager();
    private final SoundManager soundManager = new SoundManager();
    private final IntroCutscene introCutscene = new IntroCutscene();
    private final Player player = new Player(START_X, START_Y);

    // Zapamiętywany stan strażników i kamer w każdym z 6 pokojów (3x2)
    @SuppressWarnings("unchecked")
    private final List<Guard>[][] roomGuards = new List[ROOM_ROWS][ROOM_COLS];
    @SuppressWarnings("unchecked")
    private final List<SecurityCamera>[][] roomCameras = new List[ROOM_ROWS][ROOM_COLS];

    private final List<Bullet> bullets = new ArrayList<>();
    private final List<SlashEffect> slashEffects = new ArrayList<>();

    private long lastFrameTime = System.nanoTime();
    private double worldAnimTime = 0.0;
    private int bgAnimFrame = 0;

    private boolean upPressed, downPressed, leftPressed, rightPressed;
    private boolean gameStarted = false;
    private boolean gameOver = false;
    private boolean gameWon = false;

    // Postęp misji w stylu Metal Gear
    private boolean hasKeycard = false;
    private boolean hasItem = false;
    private boolean rationTaken = false;
    private boolean ration2Taken = false;
    private String bannerMessage = "";
    private double bannerTimer = 0.0;

    // Statystyki misji dla ekranu/cutscenki końcowej MGS
    private double missionTimeSec = 0.0;
    private int alertCount = 0;
    private int guardsNeutralized = 0;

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
    private final Rectangle actionButtonRect = new Rectangle(296, 315, 240, 46);
    private final Rectangle muteButtonRect = new Rectangle(712, 6, 108, 24);
    private final Rectangle slot1Rect = new Rectangle(14, 412, 148, 28);
    private final Rectangle slot2Rect = new Rectangle(170, 412, 128, 28);
    private final Rectangle slot3Rect = new Rectangle(306, 412, 148, 28);

    private final int TILE_SIZE = 64;

    // Lokalizacje obiektów misji w bazie 3x2
    // Karta dostępu LV.1 -> Koszary [0, 1]
    private static final int KEYCARD_ROOM_X = 0;
    private static final int KEYCARD_ROOM_Y = 1;
    private final Rectangle keycardRect = new Rectangle(1 * TILE_SIZE + 16, 5 * TILE_SIZE + 16, 32, 32);

    // Racja żywnościowa (+40 HP) -> Magazyn [1, 0]
    private static final int RATION_ROOM_X = 1;
    private static final int RATION_ROOM_Y = 0;
    private final Rectangle rationRect = new Rectangle(5 * TILE_SIZE + 16, 1 * TILE_SIZE + 16, 32, 32);

    // Dodatkowa Racja żywnościowa (+40 HP) -> Punkt Medyczny [2, 1]
    private static final int RATION2_ROOM_X = 2;
    private static final int RATION2_ROOM_Y = 1;
    private final Rectangle ration2Rect = new Rectangle(11 * TILE_SIZE + 16, 3 * TILE_SIZE + 16, 32, 32);

    // Tajne dane Metal Gear -> Serwerownia [2, 0]
    private static final int ITEM_ROOM_X = 2;
    private static final int ITEM_ROOM_Y = 0;
    private final Rectangle itemRect = new Rectangle(11 * TILE_SIZE + 16, 2 * TILE_SIZE + 16, 32, 32);

    // Strefa ewakuacji helikopterem IO-1 -> Lądowisko 'H' [0, 0]
    private static final int EXIT_ROOM_X = 0;
    private static final int EXIT_ROOM_Y = 0;
    private final Rectangle exitRect = new Rectangle(3 * TILE_SIZE, 3 * TILE_SIZE, TILE_SIZE, TILE_SIZE);

    private static final String[][] ROOM_NAMES = {
            {"LADOWISKO", "MAGAZYN", "SERWEROWNIA"},
            {"KOSZARY", "KORYTARZ OCHRONY", "PUNKT MEDYCZNY"}
    };

    private int[][][][] worldMaps;
    private int roomX = 0;
    private int roomY = 0;
    private int[][] currentMap;

    public GamePanel() {
        initWorldMaps();
        this.currentMap = worldMaps[roomY][roomX];
        this.setPreferredSize(new Dimension(currentMap[0].length * TILE_SIZE, currentMap.length * TILE_SIZE));
        this.setFocusable(true);
        this.addKeyListener(this);
        this.addMouseListener(this);
        this.addMouseMotionListener(this);

        initAllRoomEntities();

        Timer timer = new Timer(16, this);
        timer.start();
    }

    /**
     * Zwraca true dla kafelków nieprzechodnich (blokują ruch, linię wzroku i pociski):
     * ściana (1), skrzynia (2), serwer (3), zamknięte drzwi LV.1 (4).
     */
    public static boolean isSolidTile(int tile) {
        return tile == TILE_WALL
                || tile == TILE_CRATE
                || tile == TILE_SERVER
                || tile == TILE_LOCKED_DOOR;
    }

    private void initWorldMaps() {
        worldMaps = new int[][][][]{
                // Wiersz 0: [0,0] Lądowisko | [1,0] Magazyn | [2,0] Serwerownia
                {
                        // [0,0] LĄDOWISKO (Start)
                        {
                                {1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1},
                                {1, 5, 5, 5, 5, 5, 5, 5, 5, 2, 5, 5, 1},
                                {1, 5, 5, 5, 5, 5, 5, 5, 5, 2, 5, 5, 0},
                                {1, 5, 5, 6, 5, 5, 2, 5, 5, 5, 5, 5, 0},
                                {1, 5, 5, 5, 5, 5, 2, 5, 5, 5, 5, 5, 1},
                                {1, 5, 2, 2, 5, 5, 5, 5, 5, 2, 5, 5, 1},
                                {1, 1, 1, 1, 1, 1, 0, 0, 1, 1, 1, 1, 1}
                        },
                        // [1,0] MAGAZYN (skrzynie + RATION)
                        {
                                {1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1},
                                {1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1},
                                {0, 0, 2, 2, 0, 0, 2, 0, 0, 2, 2, 0, 4},
                                {0, 0, 0, 8, 0, 0, 0, 0, 0, 0, 0, 0, 4},
                                {1, 0, 2, 0, 0, 2, 2, 0, 0, 0, 2, 0, 1},
                                {1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1},
                                {1, 1, 1, 1, 1, 1, 0, 0, 1, 1, 1, 1, 1}
                        },
                        // [2,0] SERWEROWNIA (drzwi LV.1 + serwery + kamera + Tajne Dane)
                        {
                                {1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1},
                                {1, 0, 0, 3, 3, 0, 0, 0, 3, 3, 0, 0, 1},
                                {4, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1},
                                {4, 0, 3, 0, 0, 3, 0, 0, 3, 8, 0, 0, 1},
                                {1, 0, 3, 0, 0, 0, 0, 0, 0, 0, 3, 0, 1},
                                {1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1},
                                {1, 1, 1, 1, 1, 1, 4, 4, 1, 1, 1, 1, 1}
                        }
                },
                // Wiersz 1: [0,1] Koszary | [1,1] Korytarz Ochrony | [2,1] Winda Ewakuacyjna
                {
                        // [0,1] KOSZARY / ZBROJOWNIA (Karta Dostępu LV.1)
                        {
                                {1, 1, 1, 1, 1, 1, 0, 0, 1, 1, 1, 1, 1},
                                {1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1},
                                {1, 0, 2, 2, 0, 1, 1, 0, 0, 2, 0, 0, 0},
                                {1, 0, 0, 0, 0, 1, 0, 0, 0, 2, 0, 0, 0},
                                {1, 0, 2, 8, 0, 1, 0, 0, 0, 0, 0, 0, 1},
                                {1, 0, 0, 0, 0, 0, 0, 0, 2, 2, 0, 0, 1},
                                {1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1}
                        },
                        // [1,1] KORYTARZ OCHRONY (Kamera monitoringu + osłony)
                        {
                                {1, 1, 1, 1, 1, 1, 0, 0, 1, 1, 1, 1, 1},
                                {1, 0, 0, 0, 2, 0, 0, 0, 2, 0, 0, 0, 1},
                                {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
                                {0, 0, 1, 1, 0, 0, 2, 0, 0, 1, 1, 0, 0},
                                {1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1},
                                {1, 0, 0, 3, 0, 0, 0, 0, 0, 3, 8, 0, 1},
                                {1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1}
                        },
                        // [2,1] WINDA EWAKUACYJNA (Wyjście z bazy)
                        {
                                {1, 1, 1, 1, 1, 1, 4, 4, 1, 1, 1, 1, 1},
                                {1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1},
                                {0, 0, 2, 0, 0, 1, 1, 0, 0, 2, 0, 0, 1},
                                {0, 0, 2, 0, 0, 0, 0, 8, 0, 0, 0, 0, 1},
                                {1, 0, 0, 0, 0, 1, 1, 0, 0, 2, 0, 0, 1},
                                {1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1},
                                {1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1}
                        }
                }
        };
    }

    private void initAllRoomEntities() {
        for (int ry = 0; ry < ROOM_ROWS; ry++) {
            for (int rx = 0; rx < ROOM_COLS; rx++) {
                roomGuards[ry][rx] = new ArrayList<>();
                roomCameras[ry][rx] = new ArrayList<>();
            }
        }


        // [1,0] Magazyn - 2 strażników (poziomy i pionowy między skrzyniami)
        roomGuards[0][1].add(new Guard(128, 192, 640, 192));
        roomGuards[0][1].add(new Guard(512, 64, 512, 320));

        // [2,0] Serwerownia - 1 strażnik + 1 kamera nad środkowym korytarzem serwerów
        roomGuards[0][2].add(new Guard(192, 128, 640, 128));
        roomCameras[0][2].add(new SecurityCamera(6 * TILE_SIZE + 32, TILE_SIZE + 10, 40.0, 140.0));

        // [0,1] Koszary - 2 strażników (jeden pilnuje sekcji z Kartą LV.1)
        roomGuards[1][0].add(new Guard(256, 64, 256, 320));
        roomGuards[1][0].add(new Guard(448, 256, 704, 256));

        // [1,1] Korytarz Ochrony - 1 strażnik + 1 kamera na dolnej ścianie (ze skrzynią dającą martwy punkt!)
        roomGuards[1][1].add(new Guard(128, 256, 640, 256));
        roomCameras[1][1].add(new SecurityCamera(6 * TILE_SIZE + 32, 5 * TILE_SIZE + 54, -145.0, -35.0));

        // [2,1] Winda Ewakuacyjna - 2 strażników pilnujących dostępu do windy
        roomGuards[1][2].add(new Guard(256, 64, 256, 320));
        roomGuards[1][2].add(new Guard(512, 64, 512, 320));
    }

    private void unlockSecurityDoors() {
        for (int ry = 0; ry < ROOM_ROWS; ry++) {
            for (int rx = 0; rx < ROOM_COLS; rx++) {
                int[][] map = worldMaps[ry][rx];
                for (int r = 0; r < map.length; r++) {
                    for (int c = 0; c < map[0].length; c++) {
                        if (map[r][c] == TILE_LOCKED_DOOR) {
                            map[r][c] = TILE_OPEN_DOOR;
                        }
                    }
                }
            }
        }
    }

    private void showBanner(String message, double seconds) {
        this.bannerMessage = message;
        this.bannerTimer = seconds;
    }

    private List<Guard> currentGuards() {
        return roomGuards[roomY][roomX];
    }

    private List<SecurityCamera> currentCameras() {
        return roomCameras[roomY][roomX];
    }

    private void onRoomChanged() {
        clearAlertAndReinforcementsInAllRooms();
        bullets.clear();
        slashEffects.clear();
        activeDistraction = null;
        soundManager.playClick();

        // Po powrocie z Tajnymi Danymi na Lądowisko [0,0]: płynny crossfade background -> win.wav!
        if (hasItem && roomX == EXIT_ROOM_X && roomY == EXIT_ROOM_Y) {
            soundManager.startCrossfadeToWin();
        }
    }

    private void clearAlertAndReinforcementsInAllRooms() {
        alertMode = false;
        alertTimer = 0.0;
        soundManager.setAlertMusic(false);
        for (int ry = 0; ry < ROOM_ROWS; ry++) {
            for (int rx = 0; rx < ROOM_COLS; rx++) {
                List<Guard> list = roomGuards[ry][rx];
                list.removeIf(Guard::isReinforcement);
                for (Guard g : list) {
                    g.exitCombatAlert();
                }
            }
        }
    }

    private void triggerAlert(double targetX, double targetY) {
        boolean newlyTriggered = !alertMode;
        alertMode = true;
        alertTimer = ALERT_DURATION;

        if (newlyTriggered) {
            alertCount++;
            soundManager.playAlert();
            soundManager.setAlertMusic(true);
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

        // Otwarte przejścia dla każdego z 6 pokojów (zawsze przechodnie kafelki)
        int[][] doorways;
        if (roomY == 0 && roomX == 0) {
            doorways = new int[][]{{12 * TILE_SIZE, 2 * TILE_SIZE}, {6 * TILE_SIZE, 6 * TILE_SIZE}};
        } else if (roomY == 0 && roomX == 1) {
            doorways = new int[][]{{0, 2 * TILE_SIZE}, {6 * TILE_SIZE, 6 * TILE_SIZE}};
        } else if (roomY == 0 && roomX == 2) {
            doorways = new int[][]{{0, 2 * TILE_SIZE}, {6 * TILE_SIZE, 6 * TILE_SIZE}};
        } else if (roomY == 1 && roomX == 0) {
            doorways = new int[][]{{6 * TILE_SIZE, 0}, {12 * TILE_SIZE, 2 * TILE_SIZE}};
        } else if (roomY == 1 && roomX == 1) {
            doorways = new int[][]{{0, 2 * TILE_SIZE}, {12 * TILE_SIZE, 2 * TILE_SIZE}};
        } else {
            doorways = new int[][]{{0, 2 * TILE_SIZE}, {0, 3 * TILE_SIZE}};
        }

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
        soundManager.setAlertMusic(false);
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
        return !isSolidTile(currentMap[topRow][leftCol]) &&
                !isSolidTile(currentMap[topRow][rightCol]) &&
                !isSolidTile(currentMap[bottomRow][leftCol]) &&
                !isSolidTile(currentMap[bottomRow][rightCol]);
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

        // Cutscenka końcowa (lot powrotny o świcie z rangą MGS) lub Akt I intra (nocny lot)
        if (introCutscene.isVictoryFlightPhase()) {
            introCutscene.drawVictoryFlightScene(g2d, mapWidth, mapHeight, sprites,
                    mouseWorldX, mouseWorldY, mouseInPanel);
            drawMuteButton(g2d);
            return;
        }
        if (introCutscene.isSideViewPhase()) {
            introCutscene.drawSideViewScene(g2d, mapWidth, mapHeight, sprites);
            drawMuteButton(g2d);
            return;
        }

        // 1. Warstwa przechodniej podłogi (posadzka, kratki wentylacyjne, lądowisko H, otwarte progi)
        for (int row = 0; row < currentMap.length; row++) {
            for (int col = 0; col < currentMap[0].length; col++) {
                int tile = currentMap[row][col];
                if (!isSolidTile(tile)) {
                    BufferedImage tileImg;
                    if (tile == TILE_HELIPAD) {
                        tileImg = sprites.getHelipadAsphaltTile();
                    } else if (tile == TILE_HELIPAD_H) {
                        tileImg = sprites.getHelipadHTile();
                    } else if (tile == TILE_OPEN_DOOR) {
                        tileImg = sprites.getOpenDoorTile();
                    } else if (tile == TILE_VENT) {
                        tileImg = sprites.getFloorVentFrame(bgAnimFrame);
                    } else {
                        tileImg = sprites.getFloorTile();
                    }
                    g2d.drawImage(tileImg, col * TILE_SIZE, row * TILE_SIZE, TILE_SIZE, TILE_SIZE, null);
                }
            }
        }

        // 2. Pulsujący sygnał ewakuacji na Lądowisku 'H' [0, 0], gdy gracz ma już Tajne Dane
        if (hasItem && roomX == EXIT_ROOM_X && roomY == EXIT_ROOM_Y && !introCutscene.isActive()) {
            double pulse = 0.5 + 0.5 * Math.sin(worldAnimTime * 5.0);
            int pad = (int) Math.round(4 + pulse * 6);
            Stroke oldStroke = g2d.getStroke();
            g2d.setStroke(new BasicStroke(2.5f));
            g2d.setColor(new Color(80, 245, 130, (int) (130 + pulse * 110)));
            g2d.drawOval(exitRect.x - pad, exitRect.y - pad, exitRect.width + pad * 2, exitRect.height + pad * 2);
            g2d.setStroke(oldStroke);

            g2d.setFont(new Font("Arial", Font.BOLD, 11));
            String tag = "EWAKUACJA [H]";
            FontMetrics fm = g2d.getFontMetrics();
            int tx = exitRect.x + (exitRect.width - fm.stringWidth(tag)) / 2;
            int ty = exitRect.y - 8;
            g2d.setColor(Color.BLACK);
            g2d.drawString(tag, tx + 1, ty + 1);
            g2d.setColor(new Color(110, 255, 150));
            g2d.drawString(tag, tx, ty);
        }

        // 3. Stożki widzenia kamer monitoringu i strażników
        for (SecurityCamera cam : currentCameras()) {
            cam.drawVision(g2d, currentMap, TILE_SIZE);
        }
        for (Guard guard : currentGuards()) {
            guard.drawVision(g2d, currentMap, TILE_SIZE);
        }

        // 4. Przeszkody z tilesetu na wierzchu stożków widzenia (ściany, skrzynie, serwery, drzwi LV.1)
        for (int row = 0; row < currentMap.length; row++) {
            for (int col = 0; col < currentMap[0].length; col++) {
                int tile = currentMap[row][col];
                if (isSolidTile(tile)) {
                    BufferedImage obsImg;
                    if (tile == TILE_CRATE) {
                        obsImg = sprites.getCrateTile();
                    } else if (tile == TILE_SERVER) {
                        obsImg = sprites.getServerFrame(bgAnimFrame);
                    } else if (tile == TILE_LOCKED_DOOR) {
                        obsImg = sprites.getLockedDoorTile();
                    } else {
                        obsImg = sprites.getWallTile();
                    }
                    g2d.drawImage(obsImg, col * TILE_SIZE, row * TILE_SIZE, TILE_SIZE, TILE_SIZE, null);
                }
            }
        }

        // 5. Przedmioty do zebrania (animacja skali i rotacji przez AffineTransform)
        if (!hasKeycard && roomX == KEYCARD_ROOM_X && roomY == KEYCARD_ROOM_Y) {
            drawAnimatedPickup(g2d, sprites.getKeycardSprite(), keycardRect, "LV.1");
        }
        if (!rationTaken && roomX == RATION_ROOM_X && roomY == RATION_ROOM_Y) {
            drawAnimatedPickup(g2d, sprites.getRationSprite(), rationRect, "RATION");
        }
        if (!ration2Taken && roomX == RATION2_ROOM_X && roomY == RATION2_ROOM_Y) {
            drawAnimatedPickup(g2d, sprites.getRationSprite(), ration2Rect, "RATION");
        }
        if (!hasItem && roomX == ITEM_ROOM_X && roomY == ITEM_ROOM_Y) {
            drawAnimatedPickup(g2d, sprites.getItemSprite(), itemRect, "DANE");
        }

        // 6. Kamyk / fala dźwiękowa, cięcia nożem, pociski, kamery
        if (activeDistraction != null) {
            activeDistraction.draw(g2d);
        }
        for (SlashEffect slash : slashEffects) {
            slash.draw(g2d);
        }
        for (Bullet bullet : bullets) {
            bullet.draw(g2d);
        }
        for (SecurityCamera cam : currentCameras()) {
            cam.draw(g2d);
        }

        // 7. Celownik broni
        if (gameStarted && !introCutscene.isActive() && !gameOver && !gameWon && mouseInPanel) {
            drawWeaponReticle(g2d);
        }

        // 8. Strażnicy i gracz (klatki 64x64 rysowane z gładkim skalowaniem do 40x40)
        g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        for (Guard guard : currentGuards()) {
            guard.draw(g2d, sprites);
        }
        if (introCutscene.shouldShowPlayerOnHelipad()) {
            player.draw(g2d, sprites);
        }
        g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);

        // Cutscenka otwierająca MGSV - Akt II (zrzut helikopterem nad Lądowiskiem 'H')
        if (introCutscene.isActive()) {
            introCutscene.drawTopDownDropOverlay(g2d, mapWidth, mapHeight);
            drawMuteButton(g2d);
            return;
        }

        // Czerwona pulsująca ramka w trybie ALERT
        if (alertMode && gameStarted && !gameOver && !gameWon) {
            int pulseAlpha = (int) (45 + 35 * Math.sin(worldAnimTime * 7.0));
            Stroke oldStroke = g2d.getStroke();
            g2d.setStroke(new BasicStroke(6f));
            g2d.setColor(new Color(255, 35, 35, pulseAlpha));
            g2d.drawRect(3, 39, mapWidth - 6, mapHeight - 42);
            g2d.setStroke(oldStroke);
        }

        // 9. HUD u góry, komunikaty i pasek broni u dołu
        drawHud(g2d, mapWidth);
        if (gameStarted && !gameOver && !gameWon) {
            drawWeaponBar(g2d);
            if (bannerTimer > 0.0) {
                drawStatusBanner(g2d, mapWidth);
            }
        }

        // 10. Ekran startowy, przegranej lub wygranej
        if (!gameStarted) {
            drawStartScreen(g2d, mapWidth, mapHeight);
        } else if (gameOver) {
            drawEndScreen(g2d, mapWidth, mapHeight, "PRZEGRANA", Color.RED);
        } else if (gameWon) {
            drawEndScreen(g2d, mapWidth, mapHeight, "WYGRANA!", Color.GREEN);
        }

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

        // Płynne przenikanie muzyki (crossfade background.wav -> win.wav) działa zarówno w grze, jak i w ewakuacji
        soundManager.updateAudioFades(dt);

        if (introCutscene.isActive()) {
            if (introCutscene.update(dt)) {
                finishIntroCutscene();
            } else {
                introCutscene.consumeJustEnteredVictoryFlight();
                soundManager.setIntroAudioMix(
                        introCutscene.getIntroMusicLevel(),
                        introCutscene.getHelicopterLevel()
                );
            }
            repaint();
            return;
        }

        missionTimeSec += dt;

        if (bannerTimer > 0.0) bannerTimer = Math.max(0.0, bannerTimer - dt);
        if (shootCooldown > 0.0) shootCooldown = Math.max(0.0, shootCooldown - dt);
        if (knifeCooldown > 0.0) knifeCooldown = Math.max(0.0, knifeCooldown - dt);
        if (pebbleCooldown > 0.0) pebbleCooldown = Math.max(0.0, pebbleCooldown - dt);

        Iterator<SlashEffect> slashIt = slashEffects.iterator();
        while (slashIt.hasNext()) {
            SlashEffect s = slashIt.next();
            s.update(dt);
            if (s.isFinished()) slashIt.remove();
        }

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

        // Ruch gracza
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
            if (roomX < ROOM_COLS - 1) {
                roomX++;
                currentMap = worldMaps[roomY][roomX];
                player.setX(4);
                onRoomChanged();
            } else {
                player.setX(mapPixelWidth - player.getSize());
            }
        } else if (player.getX() < 0) {
            if (roomX > 0) {
                roomX--;
                currentMap = worldMaps[roomY][roomX];
                player.setX(mapPixelWidth - player.getSize() - 4);
                onRoomChanged();
            } else {
                player.setX(0);
            }
        }

        // Zmiana pokojów (Dół / Góra)
        if (player.getY() > mapPixelHeight - player.getSize()) {
            if (roomY < ROOM_ROWS - 1) {
                roomY++;
                currentMap = worldMaps[roomY][roomX];
                player.setY(4);
                onRoomChanged();
            } else {
                player.setY(mapPixelHeight - player.getSize());
            }
        } else if (player.getY() < 0) {
            if (roomY > 0) {
                roomY--;
                currentMap = worldMaps[roomY][roomX];
                player.setY(mapPixelHeight - player.getSize() - 4);
                onRoomChanged();
            } else {
                player.setY(0);
            }
        }

        // Przedmioty misji i wyjście
        Rectangle playerRect = player.getHitbox();

        if (!hasKeycard && roomX == KEYCARD_ROOM_X && roomY == KEYCARD_ROOM_Y && playerRect.intersects(keycardRect)) {
            hasKeycard = true;
            unlockSecurityDoors();
            soundManager.playPickup();
            showBanner("ZDOBYTO KARTE LV.1 - DRZWI DO SERWEROWNI OTWARTE!", 3.5);
        }

        if (!rationTaken && roomX == RATION_ROOM_X && roomY == RATION_ROOM_Y && playerRect.intersects(rationRect)) {
            if (player.heal(40)) {
                rationTaken = true;
                soundManager.playPickup();
                showBanner("UZYTO RACJI ZYWNOSCIOWEJ (+40 HP)!", 2.5);
            }
        }

        if (!ration2Taken && roomX == RATION2_ROOM_X && roomY == RATION2_ROOM_Y && playerRect.intersects(ration2Rect)) {
            if (player.heal(40)) {
                ration2Taken = true;
                soundManager.playPickup();
                showBanner("UZYTO DODATKOWEJ RACJI (+40 HP)!", 2.5);
            }
        }

        if (!hasItem && roomX == ITEM_ROOM_X && roomY == ITEM_ROOM_Y && playerRect.intersects(itemRect)) {
            hasItem = true;
            soundManager.playPickup();
            showBanner("ZDOBYTO TAJNE DANE! WROC NA LADOWISKO (H) PO HELIKOPTER IO-1!", 4.0);
        }

        if (hasItem && roomX == EXIT_ROOM_X && roomY == EXIT_ROOM_Y && playerRect.intersects(exitRect)) {
            startExtractionSequence();
            return;
        }

        // Aktualizacja pocisków i trafień (w strażników, kamery lub gracza)
        List<Guard> guards = currentGuards();
        List<SecurityCamera> cameras = currentCameras();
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
                if (b.isActive()) {
                    for (SecurityCamera cam : cameras) {
                        if (cam.isAlive() && b.getHitbox().intersects(cam.getHitbox())) {
                            cam.destroy();
                            b.deactivate();
                            soundManager.playHurt();
                            showBanner("ZNISZCZONO KAMERE MONITORINGU!", 2.0);
                            break;
                        }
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

        for (Guard g : guards) {
            if (!g.isAlive()) {
                guardsNeutralized++;
            }
        }
        guards.removeIf(g -> !g.isAlive());

        // Aktualizacja kamer monitoringu
        boolean spottedThisFrame = false;
        for (SecurityCamera cam : cameras) {
            cam.update(dt);
            if (cam.canSeePlayer(player, currentMap, TILE_SIZE)) {
                spottedThisFrame = true;
                triggerAlert(player.getCenterX(), player.getCenterY());
            }
        }

        // Aktualizacja strażników i wykrywanie gracza
        List<Guard> snapshot = new ArrayList<>(guards);
        for (Guard guard : snapshot) {
            guard.update(step, player, currentMap, TILE_SIZE, bullets, soundManager);

            boolean sees = guard.canSeePlayer(player, currentMap, TILE_SIZE);
            boolean touches = guard.checkCollision(player);

            if (sees) {
                spottedThisFrame = true;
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

        // Licznik MGS ALERT
        if (alertMode) {
            if (spottedThisFrame) {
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

        if (!player.isAlive()) {
            gameOver = true;
            soundManager.stopBackground();
            soundManager.stopWinMusic();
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
                triggerAlert(px, py);
            } else {
                soundManager.playClick();
            }

        } else if (selectedWeapon == WeaponType.KNIFE) {
            if (knifeCooldown > 0.0) return;

            double attackAngle = Math.toDegrees(Math.atan2(mouseWorldY - py, mouseWorldX - px));
            slashEffects.add(new SlashEffect(px, py, attackAngle, 46));
            soundManager.playKnife();
            knifeCooldown = KNIFE_COOLDOWN_TIME;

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
            for (Guard g : currentGuards()) {
                if (!g.isAlive()) {
                    guardsNeutralized++;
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
        if (introCutscene.isVictoryFlightPhase()) {
            if (code == KeyEvent.VK_R
                    || (introCutscene.isReplayButtonReady() && (code == KeyEvent.VK_ENTER || code == KeyEvent.VK_SPACE))) {
                resetGame();
            }
            return;
        }
        if (introCutscene.isActive()) {
            if (code == KeyEvent.VK_SPACE || code == KeyEvent.VK_ENTER || code == KeyEvent.VK_ESCAPE) {
                finishActiveCutscene();
            }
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

    // --- Obsługa zdarzeń myszy ---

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
        if (isSolidTile(currentMap[row][col])) {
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

        if (introCutscene.isVictoryFlightPhase()) {
            if (introCutscene.isReplayButtonReady()
                    && introCutscene.getReplayButtonRect().contains(mouseWorldX, mouseWorldY)) {
                resetGame();
            }
            return;
        }

        if (introCutscene.isActive()) {
            finishActiveCutscene();
            return;
        }

        if (gameOver || gameWon) {
            if (actionButtonRect.contains(mouseWorldX, mouseWorldY)) {
                resetGame();
            }
            return;
        }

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
            return;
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
            introCutscene.consumeJustEnteredVictoryFlight();
            soundManager.setIntroAudioMix(
                    introCutscene.getIntroMusicLevel(),
                    introCutscene.getHelicopterLevel()
            );
            repaint();
        } else {
            finishIntroCutscene();
        }
    }

    private void finishIntroCutscene() {
        introCutscene.skip();
        soundManager.stopIntroAudio();
        soundManager.startBackground();
        upPressed = false;
        downPressed = false;
        leftPressed = false;
        rightPressed = false;
        lastFrameTime = System.nanoTime();
        showBanner("INFILTRACJA: ZDOBADZ KARTE LV.1 W KOSZARACH (NA DOL)", 3.5);
        repaint();
    }

    private void startExtractionSequence() {
        clearAlertAndReinforcementsInAllRooms();
        bullets.clear();
        slashEffects.clear();
        activeDistraction = null;
        upPressed = false;
        downPressed = false;
        leftPressed = false;
        rightPressed = false;
        player.setX(START_X);
        player.setY(START_Y);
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
        gameOver = false;
        gameWon = false;
        hasKeycard = false;
        hasItem = false;
        rationTaken = false;
        ration2Taken = false;
        missionTimeSec = 0.0;
        alertCount = 0;
        guardsNeutralized = 0;
        bannerTimer = 0.0;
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

        player.resetState(START_X, START_Y);
        roomX = 0;
        roomY = 0;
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

    private void drawAnimatedPickup(Graphics2D g2d, BufferedImage sprite, Rectangle rect, String tag) {
        double centerX = rect.getCenterX();
        double centerY = rect.getCenterY();

        double pulseScale = 1.15 + 0.14 * Math.sin(worldAnimTime * 4.5);
        double tiltAngle = 0.16 * Math.sin(worldAnimTime * 3.0);

        AffineTransform saved = g2d.getTransform();
        g2d.translate(centerX, centerY);
        g2d.rotate(tiltAngle);
        g2d.scale(pulseScale, pulseScale);
        g2d.drawImage(sprite, -rect.width / 2, -rect.height / 2, rect.width, rect.height, null);
        g2d.setTransform(saved);

        g2d.setFont(new Font("Arial", Font.BOLD, 11));
        FontMetrics fm = g2d.getFontMetrics();
        int tx = (int) (centerX - fm.stringWidth(tag) / 2.0);
        int ty = rect.y - 6;
        g2d.setColor(Color.BLACK);
        g2d.drawString(tag, tx + 1, ty + 1);
        g2d.setColor(Color.WHITE);
        g2d.drawString(tag, tx, ty);
    }

    private void drawStatusBanner(Graphics2D g2d, int mapWidth) {
        float alpha = (float) Math.min(1.0, bannerTimer);
        Composite saved = g2d.getComposite();
        g2d.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));

        g2d.setFont(new Font("Arial", Font.BOLD, 14));
        FontMetrics fm = g2d.getFontMetrics();
        int bw = fm.stringWidth(bannerMessage) + 28;
        int bx = (mapWidth - bw) / 2;
        int by = 46;

        g2d.setColor(new Color(15, 22, 32, 215));
        g2d.fillRoundRect(bx, by, bw, 28, 10, 10);
        g2d.setColor(new Color(95, 235, 165));
        g2d.drawRoundRect(bx, by, bw, 28, 10, 10);
        g2d.setColor(Color.WHITE);
        g2d.drawString(bannerMessage, bx + 14, by + 19);

        g2d.setComposite(saved);
    }

    private void drawHud(Graphics2D g2d, int mapWidth) {
        g2d.setColor(new Color(0, 0, 0, 195));
        g2d.fillRect(0, 0, mapWidth, 36);

        // Pasek HP gracza
        int hpBarX = 12;
        int hpBarY = 9;
        int hpBarW = 104;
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

        g2d.setFont(new Font("Arial", Font.BOLD, 11));
        g2d.drawString("HP " + player.getHp() + "/" + Player.MAX_HP, hpBarX + 18, hpBarY + 13);

        // Nazwa aktualnej strefy + bieżący cel misji
        g2d.setFont(new Font("Arial", Font.BOLD, 13));
        g2d.setColor(new Color(145, 225, 255));
        String roomLabel = ROOM_NAMES[roomY][roomX];
        g2d.drawString(roomLabel, 128, 22);

        FontMetrics fmRoom = g2d.getFontMetrics();
        int goalX = 128 + fmRoom.stringWidth(roomLabel) + 12;

        String goal;
        if (!hasKeycard) {
            goal = "| Cel: Karta LV.1 (Koszary)";
        } else if (!hasItem) {
            goal = "| Cel: Tajne Dane (Serwerownia)";
        } else {
            goal = "| Cel: Ewakuacja na Ladowisku (H)!";
        }
        g2d.setColor(hasItem ? new Color(110, 245, 145) : Color.WHITE);
        g2d.drawString(goal, goalX, 22);

        // Baner MGS ALERT (gdy aktywny)
        if (alertMode) {
            boolean flash = ((int) (worldAnimTime * 5.0) % 2 == 0);
            int alertX = 538;
            int alertY = 6;
            int alertW = 160;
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

        // Ikona zdobytej Karty LV.1 na pasku dolnym
        if (hasKeycard) {
            int kx = 466;
            int ky = 412;
            g2d.setColor(new Color(20, 48, 70, 215));
            g2d.fillRoundRect(kx, ky, 96, 28, 8, 8);
            g2d.setColor(new Color(75, 210, 255));
            g2d.drawRoundRect(kx, ky, 96, 28, 8, 8);
            g2d.setFont(new Font("Arial", Font.BOLD, 12));
            g2d.setColor(Color.WHITE);
            g2d.drawString("KARTA LV.1", kx + 14, ky + 18);
        }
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
        g2d.setColor(new Color(0, 0, 0, 215));
        g2d.fillRect(0, 0, mapWidth, mapHeight);

        g2d.setFont(new Font("Arial", Font.BOLD, 42));
        g2d.setColor(new Color(90, 235, 140));
        drawCenteredText(g2d, "STEALTH GAME", mapWidth, 95);

        g2d.setFont(new Font("Arial", Font.PLAIN, 16));
        g2d.setColor(Color.WHITE);
        drawCenteredText(g2d, "WSAD / Strzalki - ruch   |   M - wyciszenie dzwieku", mapWidth, 140);
        drawCenteredText(g2d, "[1] Pistolet (6 nabojow, glosny - wlacza ALERT!)   |   [2] Noz (cichy z bliska)", mapWidth, 168);
        drawCenteredText(g2d, "[3] Kamyk (odwraca uwage straznikow)   |   LPM - uzycie wybranego przedmiotu", mapWidth, 196);
        drawCenteredText(g2d, "Uwazaj na kamery! W Magazynie i Punkcie Medycznym znajdziesz Racje (+40 HP).", mapWidth, 226);
        g2d.setColor(new Color(255, 225, 110));
        drawCenteredText(g2d, "Misja: 1. Karta LV.1 (Koszary) -> 2. Tajne Dane (Serwerownia) -> 3. Ewakuacja (Ladowisko H)", mapWidth, 260);
        g2d.setColor(new Color(165, 215, 255));
        drawCenteredText(g2d, "Wykrycie uruchamia ALERT (15s) i wzywa posilki - ukryj sie za skrzyniami lub zmien pokoj!", mapWidth, 288);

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
        String subtitle = gameOver
                ? "Straciles cale HP! Nacisnij R lub kliknij ponizej"
                : "Misja zakonczona sukcesem! Nacisnij R lub kliknij ponizej";
        drawCenteredText(g2d, subtitle, mapWidth, 248);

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
