package com.limelight.binding.input.virtual_controller.keyboard;

import android.graphics.PointF;
import android.graphics.RectF;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {33})
public class LayoutGridTest {
    private static final int WIDTH = 2000;
    private static final int HEIGHT = 1000;
    private static final float DELTA = 0.0001f;
    private static final List<ButtonLayout> NO_OTHERS = Collections.emptyList();

    private final LayoutGrid grid = new LayoutGrid(WIDTH, HEIGHT);

    @Test
    public void cellsAreSquareAndCentered() {
        assertEquals(20, grid.getCellSize(), DELTA);
        assertEquals(0.5f, grid.snapX(0.503f, NO_OTHERS), DELTA);
        assertEquals(0.5f, grid.snapY(0.508f, NO_OTHERS), DELTA);
        // A cell is 1% of the width, but 2% of the height
        assertEquals(0.51f, grid.snapX(0.506f, NO_OTHERS), DELTA);
        assertEquals(0.52f, grid.snapY(0.513f, NO_OTHERS), DELTA);
    }

    @Test
    public void otherButtonsComeBeforeTheGrid() {
        List<ButtonLayout> others = Arrays.asList(
                new ButtonLayout(0.254f, 0.329f, 1, 1, true),
                new ButtonLayout(0.258f, 0.8f, 1, 1, true));

        assertEquals(0.254f, grid.snapX(0.2501f, others), DELTA);
        assertEquals(0.254f, grid.snapX(0.2555f, others), DELTA);
        assertEquals(0.258f, grid.snapX(0.2565f, others), DELTA);
        assertEquals(0.25f, grid.snapX(0.2485f, others), DELTA);
        assertEquals(0.329f, grid.snapY(0.3201f, others), DELTA);
        assertEquals(0.32f, grid.snapY(0.3185f, others), DELTA);
    }

    @Test
    public void stepsMoveToTheNextLine() {
        assertEquals(0.51f, grid.stepX(0.5f, 1), DELTA);
        assertEquals(0.49f, grid.stepX(0.5f, -1), DELTA);
        // From between two lines
        assertEquals(0.51f, grid.stepX(0.503f, 1), DELTA);
        assertEquals(0.5f, grid.stepX(0.503f, -1), DELTA);
        assertEquals(0.51f, grid.stepX(0.507f, 1), DELTA);
        assertEquals(0.5f, grid.stepX(0.507f, -1), DELTA);
    }

    @Test
    public void everyStepMovesDespiteRounding() {
        // A size for which positions on the grid can't be saved exactly
        LayoutGrid uneven = new LayoutGrid(2712, 1220);
        ButtonLayout button = new ButtonLayout(0.5f, 0.5f, 1, 1, true);
        for (int i = 1; i <= 20; i++) {
            button = button.withPosition(uneven.stepX(button.x, 1), uneven.stepY(button.y, -1));
            assertEquals(1356 + i * 27.12f, button.x * 2712, 0.5f);
            assertEquals(610 - i * 27.12f, button.y * 1220, 0.5f);
        }
    }

    @Test
    public void newButtonsGoToTheClosestFreeSpot() {
        List<RectF> taken = new ArrayList<>();
        assertEquals(new PointF(0.5f, 0.5f), grid.findFreeSpot(100, 100, taken));

        for (int i = 0; i < 20; i++) {
            PointF spot = grid.findFreeSpot(100, 100, taken);
            float x = spot.x * WIDTH;
            float y = spot.y * HEIGHT;
            RectF button = new RectF(x - 50, y - 50, x + 50, y + 50);
            assertTrue(new RectF(0, 0, WIDTH, HEIGHT).contains(button));
            for (RectF other : taken) {
                assertFalse(RectF.intersects(button, other));
            }
            taken.add(button);
        }
    }

    @Test
    public void newButtonsGoToTheMiddleOfAFullScreen() {
        List<RectF> taken = Collections.singletonList(new RectF(0, 0, WIDTH, HEIGHT));

        assertEquals(new PointF(0.5f, 0.5f), grid.findFreeSpot(100, 100, taken));
    }
}
