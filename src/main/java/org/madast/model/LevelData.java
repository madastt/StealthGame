package org.madast.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Definicje 6-pokojowej bazy (3x2), stałe kafelków, kolizja z mapą oraz rozstawienie strażników i kamer.
 */
public final class LevelData {

    public static final int TILE_WALL = 1, TILE_CRATE = 2, TILE_SERVER = 3,
            TILE_LOCKED_DOOR = 4, TILE_HELIPAD = 5, TILE_HELIPAD_H = 6, TILE_OPEN_DOOR = 7, TILE_VENT = 8;
    public static final int TILE_SIZE = 64, ROOM_ROWS = 2, ROOM_COLS = 3;

    private static final String[][] ROOM_NAMES = {
            {"LADOWISKO", "MAGAZYN", "SERWEROWNIA"},
            {"KOSZARY", "KORYTARZ OCHRONY", "PUNKT MEDYCZNY"}
    };

    private LevelData() {}

    public static boolean isSolidTile(int tile) {
        return tile == TILE_WALL || tile == TILE_CRATE || tile == TILE_SERVER || tile == TILE_LOCKED_DOOR;
    }

    public static boolean canMoveTo(double x, double y, int size, int[][] map, int tileSize, boolean allowOutside) {
        int ix = (int) Math.floor(x), iy = (int) Math.floor(y);
        int l = ix / tileSize, r = (ix + size - 1) / tileSize, t = iy / tileSize, b = (iy + size - 1) / tileSize;
        if (t < 0 || b >= map.length || l < 0 || r >= map[0].length) return allowOutside;
        return !isSolidTile(map[t][l]) && !isSolidTile(map[t][r]) && !isSolidTile(map[b][l]) && !isSolidTile(map[b][r]);
    }

    public static int roomIndex(int rx, int ry) { return ry * ROOM_COLS + rx; }
    public static String getRoomName(int rx, int ry) { return ROOM_NAMES[ry][rx]; }

    public static int[][][][] createWorldMaps() {
        return new int[][][][]{
                {
                        {   // [0,0] Lądowisko
                                {1,1,1,1,1,1,1,1,1,1,1,1,1},
                                {1,5,5,5,5,5,5,5,5,2,5,5,1},
                                {1,5,5,5,5,5,5,5,5,2,5,5,0},
                                {1,5,5,6,5,5,2,5,5,5,5,5,0},
                                {1,5,5,5,5,5,2,5,5,5,5,5,1},
                                {1,5,2,2,5,5,5,5,5,2,5,5,1},
                                {1,1,1,1,1,1,0,0,1,1,1,1,1}
                        },
                        {   // [1,0] Magazyn
                                {1,1,1,1,1,1,1,1,1,1,1,1,1},
                                {1,0,0,0,0,0,0,0,0,0,0,0,1},
                                {0,0,2,2,0,0,2,0,0,2,2,0,4},
                                {0,0,0,8,0,0,0,0,0,0,0,0,4},
                                {1,0,2,0,0,2,2,0,0,0,2,0,1},
                                {1,0,0,0,0,0,0,0,0,0,0,0,1},
                                {1,1,1,1,1,1,0,0,1,1,1,1,1}
                        },
                        {   // [2,0] Serwerownia
                                {1,1,1,1,1,1,1,1,1,1,1,1,1},
                                {1,0,0,3,3,0,0,0,3,3,0,0,1},
                                {4,0,0,0,0,0,0,0,0,0,0,0,1},
                                {4,0,3,0,0,3,0,0,3,8,0,0,1},
                                {1,0,3,0,0,0,0,0,0,0,3,0,1},
                                {1,0,0,0,0,0,0,0,0,0,0,0,1},
                                {1,1,1,1,1,1,4,4,1,1,1,1,1}
                        }
                },
                {
                        {   // [0,1] Koszary
                                {1,1,1,1,1,1,0,0,1,1,1,1,1},
                                {1,0,0,0,0,0,0,0,0,0,0,0,1},
                                {1,0,2,2,0,1,1,0,0,2,0,0,0},
                                {1,0,0,0,0,1,0,0,0,2,0,0,0},
                                {1,0,2,8,0,1,0,0,0,0,0,0,1},
                                {1,0,0,0,0,0,0,0,2,2,0,0,1},
                                {1,1,1,1,1,1,1,1,1,1,1,1,1}
                        },
                        {   // [1,1] Korytarz Ochrony
                                {1,1,1,1,1,1,0,0,1,1,1,1,1},
                                {1,0,0,0,2,0,0,0,2,0,0,0,1},
                                {0,0,0,0,0,0,0,0,0,0,0,0,0},
                                {0,0,1,1,0,0,2,0,0,1,1,0,0},
                                {1,0,0,0,0,0,0,0,0,0,0,0,1},
                                {1,0,0,3,0,0,0,0,0,3,8,0,1},
                                {1,1,1,1,1,1,1,1,1,1,1,1,1}
                        },
                        {   // [2,1] Punkt Medyczny
                                {1,1,1,1,1,1,4,4,1,1,1,1,1},
                                {1,0,0,0,0,0,0,0,0,0,0,0,1},
                                {0,0,2,0,0,1,1,0,0,2,0,0,1},
                                {0,0,2,0,0,0,0,8,0,0,0,0,1},
                                {1,0,0,0,0,1,1,0,0,2,0,0,1},
                                {1,0,0,0,0,0,0,0,0,0,0,0,1},
                                {1,1,1,1,1,1,1,1,1,1,1,1,1}
                        }
                }
        };
    }

    public static void unlockSecurityDoors(int[][][][] worldMaps) {
        for (int[][][] row : worldMaps)
            for (int[][] map : row)
                for (int[] tiles : map)
                    for (int c = 0; c < tiles.length; c++)
                        if (tiles[c] == TILE_LOCKED_DOOR) tiles[c] = TILE_OPEN_DOOR;
    }

    public static List<List<Guard>> createRoomGuards() {
        List<List<Guard>> guards = new ArrayList<>();
        for (int i = 0; i < ROOM_ROWS * ROOM_COLS; i++) guards.add(new ArrayList<>());
        guards.get(roomIndex(1, 0)).add(new Guard(128, 192, 640, 192));
        guards.get(roomIndex(1, 0)).add(new Guard(512, 64, 512, 320));
        guards.get(roomIndex(2, 0)).add(new Guard(192, 128, 640, 128));
        guards.get(roomIndex(0, 1)).add(new Guard(256, 64, 256, 320));
        guards.get(roomIndex(0, 1)).add(new Guard(448, 256, 704, 256));
        guards.get(roomIndex(1, 1)).add(new Guard(128, 256, 640, 256));
        guards.get(roomIndex(2, 1)).add(new Guard(256, 64, 256, 320));
        guards.get(roomIndex(2, 1)).add(new Guard(512, 64, 512, 320));
        return guards;
    }

    public static List<List<SecurityCamera>> createRoomCameras() {
        List<List<SecurityCamera>> cameras = new ArrayList<>();
        for (int i = 0; i < ROOM_ROWS * ROOM_COLS; i++) cameras.add(new ArrayList<>());
        cameras.get(roomIndex(2, 0)).add(new SecurityCamera(6 * TILE_SIZE + 32, TILE_SIZE + 10, 40.0, 140.0));
        cameras.get(roomIndex(1, 1)).add(new SecurityCamera(6 * TILE_SIZE + 32, 5 * TILE_SIZE + 54, -145.0, -35.0));
        return cameras;
    }
}
