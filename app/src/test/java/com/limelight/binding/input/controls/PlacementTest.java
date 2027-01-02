package com.limelight.binding.input.controls;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {33})
public class PlacementTest {
    private static final int WIDTH = 2712;
    private static final int HEIGHT = 1220;
    private static final float DEFAULT_SIZE = 135;

    @Test
    public void pixelsSurviveTheConversion() {
        for (int left = -43; left < WIDTH; left += 7) {
            int top = left / 3;
            int width = 40 + left / 5;
            int height = 300 - left / 11;
            Placement layout = Placement.fromPixels(left, top, width, height, WIDTH, HEIGHT, DEFAULT_SIZE);

            assertEquals(width, layout.getWidth(DEFAULT_SIZE));
            assertEquals(height, layout.getHeight(DEFAULT_SIZE));
            assertEquals(left, layout.getLeft(WIDTH, DEFAULT_SIZE), 1);
            assertEquals(top, layout.getTop(HEIGHT, DEFAULT_SIZE), 1);
        }
    }

    @Test
    public void buttonInACornerStaysThereOnAnotherScreen() {
        Placement layout = Placement.fromPixels(WIDTH - 135, HEIGHT - 135, 135, 135, WIDTH, HEIGHT, DEFAULT_SIZE);

        // The same shape at a lower resolution
        int width = WIDTH / 2;
        int height = HEIGHT / 2;
        float defaultSize = DEFAULT_SIZE / 2;
        assertEquals(width, layout.getLeft(width, defaultSize) + layout.getWidth(defaultSize), 1);
        assertEquals(height, layout.getTop(height, defaultSize) + layout.getHeight(defaultSize), 1);
    }

    @Test
    public void savedLayoutIsRestored() throws Exception {
        Placement layout = new Placement(0.1234f, 0.9f, 1.05f, 0.35f);
        JSONObject json = new JSONObject();
        layout.writeTo(json);

        assertEquals(layout, Placement.fromJson(new JSONObject(json.toString())));
    }
}
