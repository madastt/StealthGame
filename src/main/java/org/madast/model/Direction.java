package org.madast.model;

public enum Direction {
    DOWN(0),
    UP(1),
    LEFT(2),
    RIGHT(3);

    private final int sheetRow;

    Direction(int sheetRow) {
        this.sheetRow = sheetRow;
    }

    public int getSheetRow() {
        return sheetRow;
    }
}
