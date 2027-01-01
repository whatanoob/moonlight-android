package com.limelight.utils;

import android.content.Context;
import android.view.View;
import android.widget.FrameLayout;

import androidx.test.core.app.ApplicationProvider;

import com.limelight.preferences.PreferenceConfiguration;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {33})
public class PanZoomHandlerTest {
    private static final float DELTA = 0.01f;

    private PanZoomHandler handler;

    @Before
    public void setUp() {
        Context context = ApplicationProvider.getApplicationContext();
        View stream = new View(context);
        FrameLayout container = new FrameLayout(context);
        stream.layout(0, 0, 2000, 1000);
        container.layout(0, 0, 2000, 1000);
        handler = new PanZoomHandler(context, null, stream, container, new PreferenceConfiguration());
    }

    @Test
    public void unzoomedPositionIsUnchanged() {
        assertArrayEquals(new float[] { 400, 300 }, handler.toStreamCoordinates(400, 300), DELTA);
    }

    @Test
    public void zoomedPositionMapsToTheStreamPointShownThere() {
        handler.setInitialZoomAndPan(2.0f, -500, -200);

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
        handler.setInitialZoomAndPan(2.0f, -500, -200);

        assertTrue(handler.toggleView("a"));
        assertView(1, 0, 0);
        assertTrue(handler.toggleView("a"));
        assertView(2, -500, -200);
    }

    @Test
    public void changingTheZoomedViewKeepsTheNormalView() {
        handler.beginZoomedView("a");
        handler.setInitialZoomAndPan(2.0f, -500, -200);
        handler.beginZoomedView("a");
        handler.setInitialZoomAndPan(3.0f, -1000, -700);

        handler.toggleView("a");
        assertView(1, 0, 0);
        handler.toggleView("a");
        assertView(3, -1000, -700);
    }

    @Test
    public void eachKeyHasItsOwnZoomedView() {
        handler.beginZoomedView("a");
        handler.setInitialZoomAndPan(2.0f, -500, -200);
        handler.beginZoomedView("b");
        handler.setInitialZoomAndPan(3.0f, -1000, -700);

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
        handler.setInitialZoomAndPan(2.0f, -500, -200);

        assertFalse(handler.toggleView("b"));
        assertView(2, -500, -200);
    }

    @Test
    public void savedZoomedViewsCanBeRestored() {
        handler.beginZoomedView("a");
        handler.setInitialZoomAndPan(2.0f, -500.3f, -200.7f);
        String saved = handler.saveZoomedViews();

        // Next session, starting in the same view
        setUp();
        handler.setInitialZoomAndPan(2.0f, -500.3f, -200.7f);
        handler.restoreZoomedViews(saved);

        handler.toggleView("a");
        assertView(1, 0, 0);
        handler.toggleView("a");
        assertView(2, -500.3f, -200.7f);
    }

    private void assertView(float scale, float x, float y) {
        assertArrayEquals(new float[] { scale, x, y },
                new float[] { handler.getScaleFactor(), handler.getChildX(), handler.getChildY() }, DELTA);
    }
}
