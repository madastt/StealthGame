package org.madast;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URL;

/**
 * Wczytuje arkusze grafik (sprite sheety i tileset) z zasobów aplikacji (w pliku JAR)
 * i wycina z nich pojedyncze klatki oraz kafelki za pomocą metody getSubimage().
 */
public class SpriteManager {

    public static final int SPRITE_SIZE = 32;
    public static final int CHARACTER_SPRITE_SIZE = 64;
    public static final int WALK_FRAME_COUNT = 4;

    private final BufferedImage playerSheet;
    private final BufferedImage guardSheet;
    private final BufferedImage tileset;

    // Kafelki mapy i tła wycięte z tileset.png przez getSubimage()
    private final BufferedImage floorTile;
    private final BufferedImage wallTile;
    private final BufferedImage[] floorVentFrames;
    private final BufferedImage exitLockedTile;
    private final BufferedImage[] exitOpenFrames;
    private final BufferedImage itemSprite;

    // Nowe kafelki bazy Metal Gear (skrzynie, serwery, lądowisko, drzwi LV.1, przedmioty)
    private final BufferedImage crateTile;
    private final BufferedImage[] serverFrames;
    private final BufferedImage helipadAsphaltTile;
    private final BufferedImage helipadHTile;
    private final BufferedImage lockedDoorTile;
    private final BufferedImage openDoorTile;
    private final BufferedImage keycardSprite;
    private final BufferedImage rationSprite;

    public SpriteManager() {
        this.playerSheet = loadImage("/sprites/player_sheet.png");
        this.guardSheet = loadImage("/sprites/guard_sheet.png");
        this.tileset = loadImage("/sprites/tileset.png");

        // Wiersz 0
        this.floorTile = cutTile(0, 0);
        this.wallTile = cutTile(1, 0);
        this.floorVentFrames = new BufferedImage[]{cutTile(2, 0), cutTile(3, 0)};

        // Wiersz 1
        this.exitLockedTile = cutTile(0, 1);
        this.exitOpenFrames = new BufferedImage[]{cutTile(1, 1), cutTile(2, 1)};
        this.itemSprite = cutTile(3, 1);

        // Wiersz 2
        this.crateTile = cutTile(0, 2);
        this.serverFrames = new BufferedImage[]{cutTile(1, 2), cutTile(2, 2)};
        this.helipadAsphaltTile = cutTile(3, 2);

        // Wiersz 3
        this.helipadHTile = cutTile(0, 3);
        this.lockedDoorTile = cutTile(1, 3);
        this.openDoorTile = cutTile(2, 3);

        // Wiersz 4
        this.keycardSprite = cutTile(0, 4);
        this.rationSprite = cutTile(1, 4);
    }

    private BufferedImage loadImage(String resourcePath) {
        URL url = SpriteManager.class.getResource(resourcePath);
        if (url == null) {
            throw new IllegalStateException("Nie znaleziono zasobu graficznego: " + resourcePath);
        }
        try {
            return ImageIO.read(url);
        } catch (IOException e) {
            throw new IllegalStateException("Błąd odczytu zasobu graficznego: " + resourcePath, e);
        }
    }

    private BufferedImage cutTile(int col, int row) {
        return tileset.getSubimage(col * SPRITE_SIZE, row * SPRITE_SIZE, SPRITE_SIZE, SPRITE_SIZE);
    }

    public BufferedImage getPlayerFrame(Direction direction, int frameIndex) {
        int col = Math.floorMod(frameIndex, WALK_FRAME_COUNT);
        int row = direction.getSheetRow();
        return playerSheet.getSubimage(col * CHARACTER_SPRITE_SIZE, row * CHARACTER_SPRITE_SIZE,
                CHARACTER_SPRITE_SIZE, CHARACTER_SPRITE_SIZE);
    }

    public BufferedImage getGuardFrame(Direction direction, int frameIndex) {
        int col = Math.floorMod(frameIndex, WALK_FRAME_COUNT);
        int row = direction.getSheetRow();
        return guardSheet.getSubimage(col * CHARACTER_SPRITE_SIZE, row * CHARACTER_SPRITE_SIZE,
                CHARACTER_SPRITE_SIZE, CHARACTER_SPRITE_SIZE);
    }

    public BufferedImage getFloorTile() { return floorTile; }
    public BufferedImage getWallTile() { return wallTile; }
    public BufferedImage getFloorVentFrame(int frameIndex) {
        return floorVentFrames[Math.floorMod(frameIndex, floorVentFrames.length)];
    }
    public BufferedImage getExitLockedTile() { return exitLockedTile; }
    public BufferedImage getExitOpenFrame(int frameIndex) {
        return exitOpenFrames[Math.floorMod(frameIndex, exitOpenFrames.length)];
    }
    public BufferedImage getItemSprite() { return itemSprite; }
    public BufferedImage getCrateTile() { return crateTile; }
    public BufferedImage getServerFrame(int frameIndex) {
        return serverFrames[Math.floorMod(frameIndex, serverFrames.length)];
    }
    public BufferedImage getHelipadAsphaltTile() { return helipadAsphaltTile; }
    public BufferedImage getHelipadHTile() { return helipadHTile; }
    public BufferedImage getLockedDoorTile() { return lockedDoorTile; }
    public BufferedImage getOpenDoorTile() { return openDoorTile; }
    public BufferedImage getKeycardSprite() { return keycardSprite; }
    public BufferedImage getRationSprite() { return rationSprite; }
}
