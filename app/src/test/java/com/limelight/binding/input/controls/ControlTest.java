package com.limelight.binding.input.controls;

import android.content.Context;
import android.util.DisplayMetrics;

import androidx.test.core.app.ApplicationProvider;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {33})
public class ControlTest {
    private final Context context = ApplicationProvider.getApplicationContext();

    private static Control reload(Control control) throws Exception {
        return Control.fromJson(new JSONObject(control.toJson().toString()));
    }

    @Test
    public void everythingIsSaved() throws Exception {
        Control button = Control.button(Binding.KEY_CTRL, Binding.PAD_A, Binding.MOUSE_LEFT)
                .placement(new Placement(0.25f, 0.75f, 2, 1.5f))
                .mode(Control.Mode.TOGGLE).label("Hi").icon("run").shape(Control.Shape.SOFT)
                .color(0x123456).pressedColor(0xABCDEF).fillColor(0).fillOpacity(70).opacity(0).outline(2.5f).build();
        Control stick = Layouts.create(Control.Type.STICK).floating(true).speed(250).build();
        Control touchpad = Layouts.create(Control.Type.TOUCHPAD).movesStick(true).build();
        for (Control control : Arrays.asList(button, stick, touchpad, Layouts.create(Control.Type.DPAD).build())) {
            assertEquals(control, reload(control));
        }
        assertNotEquals(button, reload(button.edit().outline(2).build()));
    }

    @Test
    public void unknownPartsOfANewerVersionAreIgnored() throws Exception {
        JSONObject json = new JSONObject("{\"id\":\"a\",\"type\":\"BUTTON\",\"x\":0.5,\"y\":0.5,\"shape\":\"STAR\",\"color\":\"green\","
                + "\"bindings\":[[\"KEY_A\",\"KEY_ANY\"]],\"sound\":1}");
        Control control = Control.fromJson(json);

        assertEquals(Collections.singletonList(Binding.KEY_A), control.getBindings(Control.PRESS));
        assertEquals(Control.Shape.ROUND, control.shape);
        assertEquals(Control.DEFAULT_COLOR, control.color);
    }

    @Test
    public void gamepadControlsAreRecognized() {
        assertTrue(Control.button(Binding.PAD_A).build().isOnlyGamepad());
        Control mixed = Control.button(Binding.PAD_A, Binding.KEY_SPACE).build();
        assertTrue(mixed.usesGamepad());
        assertFalse(mixed.isOnlyGamepad());
        assertFalse(Control.button().build().isOnlyGamepad());
        assertFalse(Layouts.create(Control.Type.TOUCHPAD).build().usesGamepad());
        assertTrue(Layouts.create(Control.Type.TOUCHPAD).movesStick(true).build().usesGamepad());
    }

    @Test
    public void buttonsShowWhatTheyDo() {
        assertEquals("Ctrl+C", Control.button(Binding.KEY_CTRL, Binding.KEY_C).build().getFace(context));
        assertEquals("Copy", Control.button(Binding.KEY_CTRL, Binding.KEY_C).label("Copy").build().getFace(context));
        assertEquals("zoom", Control.button(Binding.APP_ZOOM).build().getFaceIcon());
        for (Binding binding : Binding.values()) {
            Control button = Control.button(binding).build();
            assertTrue(binding.name(), button.getFaceIcon() != null ? ControlIcons.get(button.getFaceIcon()) != 0 : !button.getFace(context).isEmpty());
            assertFalse(binding.name(), binding.getName(context).isEmpty());
        }
    }

    @Test
    public void everyKeyHasItsOwnCode() {
        Set<Integer> codes = new HashSet<>();
        for (Binding binding : Binding.values()) {
            if (binding.isKey()) {
                assertTrue(binding.name(), codes.add(binding.code));
                assertEquals(binding, Binding.fromKeyCode(binding.code));
            }
        }
    }

    @Test
    public void gamepadFitsOnTheScreen() {
        int[][] sizes = {{2712, 1220}, {1920, 1080}, {1280, 800}, {2048, 1536}, {1220, 2712}};
        for (int[] size : sizes) {
            DisplayMetrics screen = new DisplayMetrics();
            screen.widthPixels = size[0];
            screen.heightPixels = size[1];
            List<Control> gamepad = Layouts.createGamepad(screen);
            float longSide = Math.max(size[0], size[1]);
            float shortSide = Math.min(size[0], size[1]);
            for (Control control : gamepad) {
                float defaultSize = Layouts.getButtonSize(screen) * control.type.sizeFactor;
                float halfWidth = control.placement.getWidth(defaultSize) / 2f / longSide;
                float halfHeight = control.placement.getHeight(defaultSize) / 2f / shortSide;
                String name = size[0] + "x" + size[1] + " " + control;
                assertTrue(name, control.placement.x - halfWidth > -0.01f && control.placement.x + halfWidth < 1.01f);
                assertTrue(name, control.placement.y - halfHeight > -0.01f && control.placement.y + halfHeight < 1.01f);
            }
        }
    }
}
