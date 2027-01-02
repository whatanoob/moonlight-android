package com.limelight.binding.input.controls;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.DisplayMetrics;

import androidx.preference.PreferenceManager;
import androidx.test.core.app.ApplicationProvider;

import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {33})
public class LayoutFileTest {
    private static final String LAYOUT = "OSC_Keyboard";

    private final Context context = ApplicationProvider.getApplicationContext();

    private void setSetting(String key, boolean value) {
        PreferenceManager.getDefaultSharedPreferences(context).edit().putBoolean(key, value).commit();
    }

    // Layouts were made in landscape
    private float getLongSide() {
        DisplayMetrics screen = Layouts.getScreen(context);
        return Math.max(screen.widthPixels, screen.heightPixels);
    }

    private void saveOld(String file, String key, String value) {
        context.getSharedPreferences(file, Context.MODE_PRIVATE).edit().putString(key, value).commit();
    }

    private static Control find(List<Control> controls, Binding binding) {
        for (Control control : controls) {
            if (control.has(binding)) {
                return control;
            }
        }
        return null;
    }

    @Test
    public void sharedLayoutIsTheSame() throws Exception {
        List<Control> controls = Arrays.asList(Control.button(Binding.KEY_A).build(), Layouts.create(Control.Type.DPAD).build());
        assertEquals(controls, LayoutFile.read(context, LayoutFile.write(controls)));
    }

    @Test
    public void oldFilesAreConverted() throws Exception {
        List<Control> controls = LayoutFile.read(context, "{\"layoutVersion\":2,\"buttons\":{"
                + "\"key_66\":{\"X\":0.5,\"Y\":0.25,\"SCALE_X\":2,\"SCALE_Y\":1},\"key_s_59\":{\"X\":0.1,\"Y\":0.2},"
                + "\"m_9\":{\"X\":0.7,\"Y\":0.6},\"custom_steam\":{\"X\":0.9,\"Y\":0.9},\"custom_zoom\":{\"X\":0.8,\"Y\":0.9}},"
                + "\"customKeys\":[{\"id\":\"steam\",\"name\":\"Steam\",\"keys\":[\"0xA0\",\"VK_TAB\"],\"sticky\":true},"
                + "{\"id\":\"zoom\",\"name\":\"Zoom\",\"keys\":[],\"action\":\"toggle_zoom\"}]}");

        assertEquals(5, controls.size());
        // Big ones are below the others
        assertEquals(Control.Type.TOUCHPAD, controls.get(0).type);
        assertEquals(Collections.singletonList(Binding.MOUSE_RIGHT), controls.get(0).getBindings(Control.TOUCH));
        assertEquals(new Placement(0.5f, 0.25f, 2, 1), find(controls, Binding.KEY_ENTER).placement);
        assertEquals(Control.Mode.TOGGLE, find(controls, Binding.KEY_SHIFT).mode);
        Control steam = find(controls, Binding.KEY_TAB);
        assertEquals(Arrays.asList(Binding.KEY_SHIFT, Binding.KEY_TAB), steam.getBindings(Control.PRESS));
        assertEquals("Steam", steam.label);
        assertEquals(Control.Mode.LOCK, steam.mode);
        Control zoom = find(controls, Binding.APP_ZOOM);
        assertTrue(zoom.isZoomKey());
        assertEquals("custom_zoom", zoom.id);
    }

    @Test
    public void oldSavedLayoutIsConvertedOnce() throws Exception {
        setSetting("checkbox_enable_keyboard", true);
        saveOld("specialPrefs", "special_key", "{\"data\":[{\"id\":\"1\",\"name\":\"One\",\"keys\":[\"0x31\"]}]}");
        saveOld(LAYOUT, "key_29", "{\"LEFT\":10,\"TOP\":20,\"WIDTH\":40,\"HEIGHT\":40,\"ENABLED\":true}");
        saveOld(LAYOUT, "key_30", "{\"X\":0.5,\"Y\":0.5,\"ENABLED\":true,\"HIDDEN\":true}");
        saveOld(LAYOUT, "key_57", "{\"X\":0.5,\"Y\":0.5}");
        saveOld(LAYOUT, "custom_1", "{\"X\":0.3,\"Y\":0.5}");

        List<Control> controls = LayoutStore.load(context, LAYOUT);
        assertEquals(3, controls.size());
        assertNull(find(controls, Binding.KEY_B));
        assertEquals("One", find(controls, Binding.KEY_1).label);
        // Modifiers could be locked with a long press
        assertEquals(Control.Mode.LOCK, find(controls, Binding.KEY_ALT).mode);
        float width = getLongSide();
        assertEquals(30f / width, find(controls, Binding.KEY_A).placement.x, 0.001f);

        setSetting("checkbox_show_onscreen_controls", true);
        assertEquals(controls, LayoutStore.load(context, LAYOUT));
    }

    @Test
    public void bothOldControllersAreMerged() {
        setSetting("checkbox_enable_keyboard", true);
        setSetting("checkbox_show_onscreen_controls", true);
        setSetting("checkbox_flip_face_buttons", true);
        saveOld(LAYOUT, "key_29", "{\"X\":0.5,\"Y\":0.5}");
        saveOld("OSC", "6", "{\"LEFT\":10,\"TOP\":20,\"WIDTH\":40,\"HEIGHT\":40,\"ENABLED\":true}");
        saveOld("OSC", "10", "{\"LEFT\":10,\"TOP\":20,\"WIDTH\":40,\"HEIGHT\":40,\"ENABLED\":false}");

        List<Control> controls = LayoutStore.load(context, LAYOUT);
        assertNotNull(find(controls, Binding.KEY_A));
        assertNotNull(find(controls, Binding.LEFT_STICK_UP));
        assertNull(find(controls, Binding.PAD_BACK));
        // The button at the bottom is B, like on Nintendo's controllers
        float width = getLongSide();
        assertEquals(30f / width, find(controls, Binding.PAD_B).placement.x, 0.001f);
    }

    @Test
    public void onlyTheControllerThatWasShownIsKept() {
        setSetting("checkbox_show_onscreen_controls", true);
        saveOld(LAYOUT, "key_29", "{\"X\":0.5,\"Y\":0.5}");

        List<Control> controls = LayoutStore.load(context, LAYOUT);
        assertNull(find(controls, Binding.KEY_A));
        assertNotNull(find(controls, Binding.PAD_A));
    }

    @Test
    public void importReplacesTheLayout() throws Exception {
        LayoutFile.importTo(context, LAYOUT, new JSONObject().put("key_30", "{\"X\":0.5,\"Y\":0.5}").toString());
        List<Control> controls = LayoutStore.load(context, LAYOUT);
        assertEquals(1, controls.size());
        assertEquals(controls, LayoutFile.read(context, LayoutFile.export(context, LAYOUT)));
    }

    @Test
    public void otherTextIsRejected() {
        LayoutStore.save(context, LAYOUT, Collections.emptyList());
        String[] texts = {
                "", "hello", "[]", "{}", "{\"data\":[]}", "{\"key_29\":\"no button\"}", "{\"layoutVersion\":3}",
                "{\"layoutVersion\":3,\"controls\":[]}", "{\"layoutVersion\":3,\"controls\":[{\"type\":\"NEW\"}]}",
                "{\"layoutVersion\":4,\"controls\":[{\"type\":\"BUTTON\",\"x\":0.5,\"y\":0.5}]}",
                "{\"layoutVersion\":2,\"buttons\":{\"key_29\":{\"X\":0.5,\"Y\":0.5}},\"customKeys\":[5]}",
        };
        for (String text : texts) {
            assertThrows(text, JSONException.class, () -> LayoutFile.importTo(context, LAYOUT, text));
        }
        SharedPreferences saved = context.getSharedPreferences(LAYOUT, Context.MODE_PRIVATE);
        assertEquals("[]", saved.getString(LayoutStore.CONTROLS, null));
    }
}
