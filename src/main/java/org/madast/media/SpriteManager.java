package org.madast.media;

import org.madast.model.Direction;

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
    public static final int HELI_CELL_W = 280;
    public static final int HELI_CELL_H = 120;
    public static final int WALK_FRAME_COUNT = 4;

    private final BufferedImage playerSheet;
    private final BufferedImage guardSheet;
    private final BufferedImage tileset;

    // Klatki śmigłowca IO-1 i tła cutscenek
    private final BufferedImage[] heliSideFrames;
    private final BufferedImage heliTopSprite;
    private final BufferedImage nightBg;
    private final BufferedImage dawnBg;

    // Kafelki mapy i tła wycięte z tileset.png przez getSubimage()
    private final BufferedImage floorTile;
    private final BufferedImage wallTile;
    private final BufferedImage[] floorVentFrames;
    private final BufferedImage itemSprite;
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

        // Arkusz śmigłowca IO-1 (2x2 klatki 280x120 wycinane przez getSubimage)
        BufferedImage heliSheet = loadImage("/sprites/helicopter_sheet.png");
        this.heliSideFrames = new BufferedImage[]{
                heliSheet.getSubimage(0, 0, HELI_CELL_W, HELI_CELL_H),
                heliSheet.getSubimage(HELI_CELL_W, 0, HELI_CELL_W, HELI_CELL_H)
        };
        this.heliTopSprite = heliSheet.getSubimage(0, HELI_CELL_H, HELI_CELL_W, HELI_CELL_H);
        this.nightBg = loadImage("/sprites/night_bg.png");
        this.dawnBg = loadImage("/sprites/dawn_bg.png");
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
    public BufferedImage getHeliSideFrame(int frameIndex) {
        return heliSideFrames[Math.floorMod(frameIndex, heliSideFrames.length)];
    }
    public BufferedImage getHeliTopSprite() { return heliTopSprite; }
    public BufferedImage getNightBg() { return nightBg; }
    public BufferedImage getDawnBg() { return dawnBg; }
}
