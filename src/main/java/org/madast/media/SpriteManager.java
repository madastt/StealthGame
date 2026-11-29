package org.madast.media;

import org.madast.model.Direction;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URL;

/**
 * Wczytuje arkusze grafik z zasobów JAR i wycina pojedyncze klatki metodą getSubimage().
 */
public class SpriteManager {

    public static final int SPRITE_SIZE = 32, CHARACTER_SPRITE_SIZE = 64, WALK_FRAME_COUNT = 4;
    private static final int HELI_W = 280, HELI_H = 120;

    private final BufferedImage playerSheet, guardSheet, tileset, heliTopSprite, nightBg, dawnBg;
    private final BufferedImage floorTile, wallTile, itemSprite, crateTile, helipadAsphaltTile,
            helipadHTile, lockedDoorTile, openDoorTile, keycardSprite, rationSprite;
    private final BufferedImage[] floorVentFrames, serverFrames, heliSideFrames;

    public SpriteManager() {
        playerSheet = loadImage("/sprites/player_sheet.png");
        guardSheet = loadImage("/sprites/guard_sheet.png");
        tileset = loadImage("/sprites/tileset.png");

        floorTile = cutTile(0, 0);
        wallTile = cutTile(1, 0);
        floorVentFrames = new BufferedImage[]{cutTile(2, 0), cutTile(3, 0)};
        itemSprite = cutTile(3, 1);
        crateTile = cutTile(0, 2);
        serverFrames = new BufferedImage[]{cutTile(1, 2), cutTile(2, 2)};
        helipadAsphaltTile = cutTile(3, 2);
        helipadHTile = cutTile(0, 3);
        lockedDoorTile = cutTile(1, 3);
        openDoorTile = cutTile(2, 3);
        keycardSprite = cutTile(0, 4);
        rationSprite = cutTile(1, 4);

        BufferedImage heliSheet = loadImage("/sprites/helicopter_sheet.png");
        heliSideFrames = new BufferedImage[]{
                heliSheet.getSubimage(0, 0, HELI_W, HELI_H),
                heliSheet.getSubimage(HELI_W, 0, HELI_W, HELI_H)
        };
        heliTopSprite = heliSheet.getSubimage(0, HELI_H, HELI_W, HELI_H);
        nightBg = loadImage("/sprites/night_bg.png");
        dawnBg = loadImage("/sprites/dawn_bg.png");
    }

    private static BufferedImage loadImage(String path) {
        URL url = SpriteManager.class.getResource(path);
        if (url == null) throw new IllegalStateException("Nie znaleziono zasobu: " + path);
        try {
            return ImageIO.read(url);
        } catch (IOException e) {
            throw new IllegalStateException("Błąd odczytu zasobu: " + path, e);
        }
    }

    private BufferedImage cutTile(int col, int row) {
        return tileset.getSubimage(col * SPRITE_SIZE, row * SPRITE_SIZE, SPRITE_SIZE, SPRITE_SIZE);
    }

    private static BufferedImage cutCharFrame(BufferedImage sheet, Direction dir, int frame) {
        int col = Math.floorMod(frame, WALK_FRAME_COUNT);
        return sheet.getSubimage(col * CHARACTER_SPRITE_SIZE, dir.getSheetRow() * CHARACTER_SPRITE_SIZE,
                CHARACTER_SPRITE_SIZE, CHARACTER_SPRITE_SIZE);
    }

    public BufferedImage getPlayerFrame(Direction dir, int frame) { return cutCharFrame(playerSheet, dir, frame); }
    public BufferedImage getGuardFrame(Direction dir, int frame) { return cutCharFrame(guardSheet, dir, frame); }
    public BufferedImage getFloorTile() { return floorTile; }
    public BufferedImage getWallTile() { return wallTile; }
    public BufferedImage getFloorVentFrame(int frame) { return floorVentFrames[Math.floorMod(frame, floorVentFrames.length)]; }
    public BufferedImage getItemSprite() { return itemSprite; }
    public BufferedImage getCrateTile() { return crateTile; }
    public BufferedImage getServerFrame(int frame) { return serverFrames[Math.floorMod(frame, serverFrames.length)]; }
    public BufferedImage getHelipadAsphaltTile() { return helipadAsphaltTile; }
    public BufferedImage getHelipadHTile() { return helipadHTile; }
    public BufferedImage getLockedDoorTile() { return lockedDoorTile; }
    public BufferedImage getOpenDoorTile() { return openDoorTile; }
    public BufferedImage getKeycardSprite() { return keycardSprite; }
    public BufferedImage getRationSprite() { return rationSprite; }
    public BufferedImage getHeliSideFrame(int frame) { return heliSideFrames[Math.floorMod(frame, heliSideFrames.length)]; }
    public BufferedImage getHeliTopSprite() { return heliTopSprite; }
    public BufferedImage getNightBg() { return nightBg; }
    public BufferedImage getDawnBg() { return dawnBg; }
}
