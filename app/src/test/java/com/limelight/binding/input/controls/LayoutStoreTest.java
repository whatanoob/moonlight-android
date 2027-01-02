package com.limelight.binding.input.controls;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {33})
public class LayoutStoreTest {
    private static final String LAYOUT = "OSC_Keyboard";

    private final Context context = ApplicationProvider.getApplicationContext();

    @Test
    public void newLayoutsStartWithAGamepad() {
        List<Control> controls = LayoutStore.load(context, LAYOUT);
        assertFalse(controls.isEmpty());
        for (Control control : controls) {
            assertTrue(control.toString(), control.isOnlyGamepad());
        }
    }

    @Test
    public void layoutsAreSaved() {
        List<Control> controls = Arrays.asList(Control.button(Binding.KEY_A).build(), Layouts.create(Control.Type.STICK).build());
        LayoutStore.save(context, LAYOUT, controls);
        assertEquals(controls, LayoutStore.load(context, LAYOUT));

        LayoutStore.save(context, LAYOUT, Collections.emptyList());
        assertEquals(Collections.emptyList(), LayoutStore.load(context, LAYOUT));
    }

    private ZoomView getView(String layout, String app) {
        return LayoutStore.getZoomView(context, layout, app, "zoom");
    }

    @Test
    public void everyAppHasItsOwnZoomedViews() {
        assertNull(getView(LAYOUT, "game"));

        ZoomView first = new ZoomView(2, 0.25f, 0.5f);
        LayoutStore.setZoomView(context, LAYOUT, "game", "zoom", first);
        assertTrue(first.isCloseTo(getView(LAYOUT, "game")));
        // Used by other apps until they have their own
        assertTrue(first.isCloseTo(getView(LAYOUT, "other")));

        ZoomView second = new ZoomView(3, 0.75f, 0.5f);
        LayoutStore.setZoomView(context, LAYOUT, "other", "zoom", second);
        assertTrue(second.isCloseTo(getView(LAYOUT, "other")));
        assertTrue(first.isCloseTo(getView(LAYOUT, "game")));
        assertTrue(first.isCloseTo(getView(LAYOUT, "third")));
        // Other layouts are separate
        assertNull(getView("OSC_Keyboard_2", "game"));
    }

    @Test
    public void ownLayoutStartsWithTheZoomedViewsOfTheSharedOne() {
        ZoomView view = new ZoomView(2, 0.25f, 0.5f);
        LayoutStore.save(context, LAYOUT, Collections.singletonList(Control.button(Binding.APP_ZOOM).id("zoom").build()));
        LayoutStore.setZoomView(context, LAYOUT, "game", "zoom", view);

        LayoutProfiles profiles = new LayoutProfiles(context, "game", "Game");
        profiles.useOwnLayout();
        assertEquals("zoom", LayoutStore.load(context, profiles.getActive()).get(0).id);
        assertTrue(view.isCloseTo(getView(profiles.getActive(), profiles.getAppKey())));
    }

    @Test
    public void lastViewIsRememberedPerApp() {
        LayoutStore.setLastView(context, "game", new ZoomView(2, 0.5f, 0.4f));
        assertTrue(new ZoomView(2, 0.5f, 0.4f).isCloseTo(LayoutStore.getLastView(context, "game")));
        assertNull(LayoutStore.getLastView(context, "other"));
    }
}
