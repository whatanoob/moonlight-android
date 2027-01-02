package com.limelight.utils;

import android.content.Context;
import android.view.View;
import android.widget.FrameLayout;

import androidx.test.core.app.ApplicationProvider;

import com.limelight.binding.input.controls.ZoomView;
import com.limelight.preferences.PreferenceConfiguration;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {33})
public class PanZoomHandlerTest {
    private static final float DELTA = 0.01f;

    private final Map<String, ZoomView> saved = new HashMap<>();
    private PanZoomHandler handler;
    private View stream;
    private int width;
    private int height;

    @Before
    public void setUp() {
        setUpHandler(2000, 1000);
    }

    private void setUpHandler(int width, int height) {
        this.width = width;
        this.height = height;
        Context context = ApplicationProvider.getApplicationContext();
        stream = new View(context);
        FrameLayout container = new FrameLayout(context);
        stream.layout(0, 0, width, height);
        container.layout(0, 0, width, height);
        handler = new PanZoomHandler(context, null, stream, container, new PreferenceConfiguration(), new PanZoomHandler.ZoomedViews() {
            @Override
            public ZoomView get(String key) {
                return saved.get(key);
            }

            @Override
            public void set(String key, ZoomView view) {
                saved.put(key, view);
            }
        });
    }

    @Test
    public void unzoomedPositionIsUnchanged() {
        assertArrayEquals(new float[] { 400, 300 }, handler.toStreamCoordinates(400, 300), DELTA);
    }

    @Test
    public void zoomedPositionMapsToTheStreamPointShownThere() {
        show(2, -500, -200);

        // The stream point (450, 250) is displayed at 450 * 2 - 500, 250 * 2 - 200
        assertArrayEquals(new float[] { 450, 250 }, handler.toStreamCoordinates(400, 300), DELTA);
    }

    @Test
    public void toggleDoesNothingUntilAZoomedViewIsChosen() {
        assertFalse(handler.toggleView("a"));
        assertView(1, 0, 0);
    }

    @Test
    public void toggleSwitchesBetweenNormalAndZoomedView() {
        handler.beginZoomedView("a");
        show(2, -500, -200);

        assertTrue(handler.toggleView("a"));
        assertView(1, 0, 0);
        assertTrue(handler.toggleView("a"));
        assertView(2, -500, -200);
    }

    @Test
    public void changingTheZoomedViewKeepsTheNormalView() {
        handler.beginZoomedView("a");
        show(2, -500, -200);
        handler.beginZoomedView("a");
        show(3, -1000, -700);

        handler.toggleView("a");
        assertView(1, 0, 0);
        handler.toggleView("a");
        assertView(3, -1000, -700);
    }

    @Test
    public void eachKeyHasItsOwnZoomedView() {
        handler.beginZoomedView("a");
        show(2, -500, -200);
        handler.beginZoomedView("b");
        show(3, -1000, -700);

        handler.toggleView("a");
        assertView(2, -500, -200);
        handler.toggleView("b");
        assertView(3, -1000, -700);
        handler.toggleView("b");
        assertView(1, 0, 0);
    }

    @Test
    public void unsetKeyDoesNotTakeOverAnotherKeysView() {
        handler.beginZoomedView("a");
        show(2, -500, -200);

        assertFalse(handler.toggleView("b"));
        assertView(2, -500, -200);
    }

    @Test
    public void zoomedViewsAreSavedWhenTheyAreChosen() {
        handler.beginZoomedView("a");
        show(2, -500, -200);
        handler.toggleView("a");

        assertTrue(new ZoomView(2, 0.375f, 0.35f).isCloseTo(saved.get("a")));
        // Showing it again doesn't change it
        ZoomView view = saved.get("a");
        handler.toggleView("a");
        handler.toggleView("a");
        assertSame(view, saved.get("a"));
    }

    @Test
    public void choosingStartsWithTheSavedView() {
        saved.put("a", new ZoomView(2, 0.375f, 0.35f));
        handler.startChoosingView("a");
        assertView(2, -500, -200);
        assertTrue(handler.finishChoosingView());

        // Zoomed in before the key was held
        handler.toggleView("a");
        show(3, -1000, -700);
        handler.startChoosingView("a");
        assertTrue(handler.finishChoosingView());
        assertView(3, -1000, -700);
        assertTrue(new ZoomView(3, 2000 / 6000f, 1200 / 3000f).isCloseTo(saved.get("a")));
    }

    @Test
    public void nothingIsSavedWithoutZoomingIn() {
        handler.startChoosingView("a");
        assertFalse(handler.finishChoosingView());
        assertNull(handler.getActiveZoomKey());
        assertNull(saved.get("a"));
    }

    @Test
    public void viewIsRestoredInTheNextSession() {
        handler.beginZoomedView("a");
        show(2, -500, -200);
        handler.saveZoomedView();
        ZoomView last = handler.getCurrentView();

        setUpHandler(2000, 1000);
        handler.showView(last);
        handler.findActiveZoomKey(Arrays.asList("b", "a"));
        assertEquals("a", handler.getActiveZoomKey());
        handler.toggleView("a");
        assertView(1, 0, 0);
        handler.toggleView("a");
        assertView(2, -500, -200);
    }

    @Test
    public void viewShowsTheSameOnAnotherScreen() {
        handler.beginZoomedView("a");
        show(2, -500, -200);
        handler.toggleView("a");

        setUpHandler(1000, 500);
        handler.toggleView("a");
        assertView(2, -250, -100);
    }

    /** Zooms in, so that the stream's corner is at a position in pixels. */
    private void show(float scale, float x, float y) {
        handler.showView(new ZoomView(scale, (width / 2f - x) / (width * scale), (height / 2f - y) / (height * scale)));
    }

    private void assertView(float scale, float x, float y) {
        assertArrayEquals(new float[] { scale, x, y },
                new float[] { stream.getScaleX(), stream.getX(), stream.getY() }, DELTA);
    }
}
