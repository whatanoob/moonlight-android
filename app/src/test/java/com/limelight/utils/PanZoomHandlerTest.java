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
        assertFalse(handler.toggleView());
        assertView(1, 0, 0);
    }

    @Test
    public void toggleSwitchesBetweenNormalAndZoomedView() {
        handler.beginZoomedView();
        handler.setInitialZoomAndPan(2.0f, -500, -200);

        assertTrue(handler.toggleView());
        assertView(1, 0, 0);
        assertTrue(handler.toggleView());
        assertView(2, -500, -200);
    }

    @Test
    public void changingTheZoomedViewKeepsTheNormalView() {
        handler.beginZoomedView();
        handler.setInitialZoomAndPan(2.0f, -500, -200);
        handler.beginZoomedView();
        handler.setInitialZoomAndPan(3.0f, -1000, -700);

        handler.toggleView();
        assertView(1, 0, 0);
        handler.toggleView();
        assertView(3, -1000, -700);
    }

    @Test
    public void restoredZoomedViewCanBeLeftAndReentered() {
        handler.setInitialZoomAndPan(2.0f, -500, -200);
        handler.restoreZoomedView(2.0f, -500, -200);

        handler.toggleView();
        assertView(1, 0, 0);
        handler.toggleView();
        assertView(2, -500, -200);
    }

    private void assertView(float scale, float x, float y) {
        assertArrayEquals(new float[] { scale, x, y },
                new float[] { handler.getScaleFactor(), handler.getChildX(), handler.getChildY() }, DELTA);
    }
}
