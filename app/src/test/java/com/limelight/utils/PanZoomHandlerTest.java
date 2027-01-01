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

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {33})
public class PanZoomHandlerTest {
    private static final float DELTA = 0.01f;

    private PanZoomHandler handler;

    @Before
    public void setUp() {
        Context context = ApplicationProvider.getApplicationContext();
        handler = new PanZoomHandler(context, null, new View(context), new FrameLayout(context),
                new PreferenceConfiguration());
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
}
