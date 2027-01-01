package com.limelight.binding.input.virtual_controller.keyboard;

import java.util.List;

/**
 * The grid that the layout editor snaps buttons to. Its cells are square, and it is centered on
 * the screen so that both halves of a layout can mirror each other.
 */
final class LayoutGrid {
    /** Cells along the longer side of the screen. */
    private static final int CELLS = 100;

    private final int screenWidth;
    private final int screenHeight;
    private final float cellSize;

    LayoutGrid(int screenWidth, int screenHeight) {
        this.screenWidth = screenWidth;
        this.screenHeight = screenHeight;
        this.cellSize = Math.max(1, Math.max(screenWidth, screenHeight) / (float) CELLS);
    }

    float getCellSize() {
        return cellSize;
    }

    /** @return the closest grid line, or the center of one of the other buttons if that is closer */
    float snapX(float x, List<ButtonLayout> others) {
        float snapped = snap(x, screenWidth, 0);
        for (ButtonLayout other : others) {
            if (Math.abs(other.x - x) < Math.abs(snapped - x)) {
                snapped = other.x;
            }
        }
        return snapped;
    }

    float snapY(float y, List<ButtonLayout> others) {
        float snapped = snap(y, screenHeight, 0);
        for (ButtonLayout other : others) {
            if (Math.abs(other.y - y) < Math.abs(snapped - y)) {
                snapped = other.y;
            }
        }
        return snapped;
    }

    /** @return the next grid line in a direction, which is less than a cell away from a button that is off the grid */
    float stepX(float x, int direction) {
        return step(x, screenWidth, direction);
    }

    float stepY(float y, int direction) {
        return step(y, screenHeight, direction);
    }

    private float step(float position, int length, int direction) {
        float snapped = snap(position, length, 0);
        // Positions are rounded, so a button on a grid line can be a fraction of a pixel away from it
        boolean isNext = (snapped - position) * direction * length > 1;
        return isNext ? snapped : snap(position, length, direction);
    }

    private float snap(float position, int length, int cells) {
        int line = Math.round((position - 0.5f) * length / cellSize) + cells;
        return 0.5f + line * cellSize / length;
    }

    /**
     * Finds room for a new button, as close to the middle of the screen as possible.
     *
     * @param taken {left, top, right, bottom} of the other buttons in pixels
     * @return its center as a fraction of the screen's size, which is the middle if there is no room
     */
    float[] findFreeSpot(float width, float height, List<float[]> taken) {
        float[] best = {0.5f, 0.5f};
        float bestDistance = Float.MAX_VALUE;
        int columns = (int) (screenWidth / 2f / cellSize);
        int rows = (int) (screenHeight / 2f / cellSize);

        for (int column = -columns; column <= columns; column++) {
            for (int row = -rows; row <= rows; row++) {
                float x = screenWidth / 2f + column * cellSize;
                float y = screenHeight / 2f + row * cellSize;
                float distance = (float) Math.hypot(column, row);
                if (distance < bestDistance && isFree(x - width / 2, y - height / 2, x + width / 2, y + height / 2, taken)) {
                    bestDistance = distance;
                    best[0] = x / screenWidth;
                    best[1] = y / screenHeight;
                }
            }
        }
        return best;
    }

    private boolean isFree(float left, float top, float right, float bottom, List<float[]> taken) {
        if (left < 0 || top < 0 || right > screenWidth || bottom > screenHeight) {
            return false;
        }
        for (float[] other : taken) {
            if (left < other[2] && right > other[0] && top < other[3] && bottom > other[1]) {
                return false;
            }
        }
        return true;
    }
}
