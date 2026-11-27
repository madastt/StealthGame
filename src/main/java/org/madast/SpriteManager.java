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
    public static final int WALK_FRAME_COUNT = 4;

    private final BufferedImage playerSheet;
    private final BufferedImage guardSheet;
    private final BufferedImage tileset;

    // Kafelki i elementy gry wycięte z tileset.png przez getSubimage()
    private final BufferedImage floorTile;
    private final BufferedImage wallTile;
    private final BufferedImage[] floorVentFrames;
    private final BufferedImage exitLockedTile;
    private final BufferedImage[] exitOpenFrames;
    private final BufferedImage itemSprite;

    public SpriteManager() {
        this.playerSheet = loadImage("/sprites/player_sheet.png");
        this.guardSheet = loadImage("/sprites/guard_sheet.png");
        this.tileset = loadImage("/sprites/tileset.png");

        this.floorTile = cutTile(0, 0);
        this.wallTile = cutTile(1, 0);
        this.floorVentFrames = new BufferedImage[]{
                cutTile(2, 0),
                cutTile(3, 0)
        };

        this.exitLockedTile = cutTile(0, 1);
        this.exitOpenFrames = new BufferedImage[]{
                cutTile(1, 1),
                cutTile(2, 1)
        };
        this.itemSprite = cutTile(3, 1);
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
        return playerSheet.getSubimage(col * SPRITE_SIZE, row * SPRITE_SIZE, SPRITE_SIZE, SPRITE_SIZE);
    }

    public BufferedImage getGuardFrame(Direction direction, int frameIndex) {
        int col = Math.floorMod(frameIndex, WALK_FRAME_COUNT);
        int row = direction.getSheetRow();
        return guardSheet.getSubimage(col * SPRITE_SIZE, row * SPRITE_SIZE, SPRITE_SIZE, SPRITE_SIZE);
    }

    public BufferedImage getFloorTile() {
        return floorTile;
    }

    public BufferedImage getWallTile() {
        return wallTile;
    }

    public BufferedImage getFloorVentFrame(int frameIndex) {
        return floorVentFrames[Math.floorMod(frameIndex, floorVentFrames.length)];
    }

    public BufferedImage getExitLockedTile() {
        return exitLockedTile;
    }

    public BufferedImage getExitOpenFrame(int frameIndex) {
        return exitOpenFrames[Math.floorMod(frameIndex, exitOpenFrames.length)];
    }

    public BufferedImage getItemSprite() {
        return itemSprite;
    }
}
