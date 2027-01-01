package com.limelight.binding.input.virtual_controller.keyboard;

import android.graphics.PointF;
import android.graphics.RectF;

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

    /** @return the center of another button that is less than half a cell away, or the closest grid line */
    float snapX(float x, List<ButtonLayout> others) {
        float snapped = Float.NaN;
        for (ButtonLayout other : others) {
            snapped = getCloser(x, snapped, other.x, screenWidth);
        }
        return Float.isNaN(snapped) ? snap(x, screenWidth, 0) : snapped;
    }

    float snapY(float y, List<ButtonLayout> others) {
        float snapped = Float.NaN;
        for (ButtonLayout other : others) {
            snapped = getCloser(y, snapped, other.y, screenHeight);
        }
        return Float.isNaN(snapped) ? snap(y, screenHeight, 0) : snapped;
    }

    private float getCloser(float position, float closest, float candidate, int length) {
        float limit = Float.isNaN(closest) ? cellSize / length / 2 : Math.abs(closest - position);
        return Math.abs(candidate - position) < limit ? candidate : closest;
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
     * @param taken areas that are used already, in pixels
     * @return its center as a fraction of the screen's size, which is the middle if there is no room
     */
    PointF findFreeSpot(float width, float height, List<RectF> taken) {
        PointF best = new PointF(0.5f, 0.5f);
        float bestDistance = Float.MAX_VALUE;
        int columns = (int) (screenWidth / 2f / cellSize);
        int rows = (int) (screenHeight / 2f / cellSize);

        for (int column = -columns; column <= columns; column++) {
            for (int row = -rows; row <= rows; row++) {
                float x = screenWidth / 2f + column * cellSize;
                float y = screenHeight / 2f + row * cellSize;
                float distance = (float) Math.hypot(column, row);
                RectF area = new RectF(x - width / 2, y - height / 2, x + width / 2, y + height / 2);
                if (distance < bestDistance && isFree(area, taken)) {
                    bestDistance = distance;
                    best.set(x / screenWidth, y / screenHeight);
                }
            }
        }
        return best;
    }

    private boolean isFree(RectF area, List<RectF> taken) {
        if (area.left < 0 || area.top < 0 || area.right > screenWidth || area.bottom > screenHeight) {
            return false;
        }
        for (RectF other : taken) {
            if (RectF.intersects(area, other)) {
                return false;
            }
        }
        return true;
    }
}
