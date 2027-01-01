package com.limelight.binding.input.virtual_controller.keyboard;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.test.core.app.ApplicationProvider;

import com.limelight.GameMenu;
import com.limelight.utils.KeyConfigHelper;

import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {33})
public class LayoutFileTest {
    private static final String LAYOUT = "OSC_Keyboard";

    private Context context;
    private SharedPreferences saved;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        saved = context.getSharedPreferences(LAYOUT, Context.MODE_PRIVATE);
        saved.edit().putString("key_29", "{}").commit();
    }

    private void setCustomKeys(String keys) {
        context.getSharedPreferences(GameMenu.PREF_NAME, Context.MODE_PRIVATE).edit()
                .putString(GameMenu.KEY_NAME, "{\"data\":[" + keys + "]}").commit();
    }

    private List<KeyConfigHelper.Shortcut> getCustomKeys() {
        return KeyConfigHelper.parseShortcutFile(
                context.getSharedPreferences(GameMenu.PREF_NAME, Context.MODE_PRIVATE)
                        .getString(GameMenu.KEY_NAME, "")).data;
    }

    private static ButtonLayout button(boolean visible) {
        return new ButtonLayout(0.25f, 0.75f, 1.5f, 1, visible);
    }

    @Test
    public void importsFilesFromTheSettings() throws Exception {
        String button = "{\"LEFT\":1,\"TOP\":2,\"WIDTH\":3,\"HEIGHT\":4,\"ENABLED\":true}";
        LayoutFile.read(new JSONObject().put("key_30", button).toString()).saveTo(context, LAYOUT);

        assertEquals(1, saved.getAll().size());
        assertEquals(button, saved.getString("key_30", null));
    }

    @Test
    public void sharedLayoutOnlyHasTheVisibleButtons() throws Exception {
        Map<String, ButtonLayout> layout = new LinkedHashMap<>();
        layout.put("key_30", button(true));
        layout.put("key_31", button(false));
        LayoutFile.read(LayoutFile.write(context, layout)).saveTo(context, LAYOUT);

        JSONObject json = new JSONObject(saved.getString("key_30", null));
        assertEquals(button(true), ButtonLayout.fromJson(json, true));
        assertTrue(json.getBoolean("ENABLED"));
        assertFalse(saved.contains("key_31"));
        assertTrue(saved.contains(LayoutFile.HIDE_UNLISTED));
    }

    @Test
    public void sharedLayoutBringsItsCustomKeysAlong() throws Exception {
        setCustomKeys("{\"id\":\"steam\",\"name\":\"Steam\",\"keys\":[\"0x09\"]},"
                + "{\"id\":\"unused\",\"name\":\"Unused\",\"keys\":[\"0x0A\"]},"
                + "{\"name\":\"Zoom\",\"keys\":[],\"action\":\"toggle_zoom\"}");
        Map<String, ButtonLayout> layout = new LinkedHashMap<>();
        layout.put("custom_steam", button(true));
        // Keys without an ID are identified by their position
        layout.put("custom_2", button(true));
        String text = LayoutFile.write(context, layout);

        setCustomKeys("{\"id\":\"own\",\"name\":\"Own\",\"keys\":[\"0x0B\"]},"
                + "{\"id\":\"steam\",\"name\":\"Old\",\"keys\":[\"0x0C\"]}");
        LayoutFile.read(text).saveTo(context, LAYOUT);

        List<KeyConfigHelper.Shortcut> keys = getCustomKeys();
        assertEquals(3, keys.size());
        assertEquals("Own", keys.get(0).name);
        assertEquals("Steam", keys.get(1).name);
        assertEquals("0x09", keys.get(1).keys.get(0));
        assertEquals("2", keys.get(2).id);
        assertEquals("toggle_zoom", keys.get(2).action);
    }

    @Test
    public void otherTextIsRejected() {
        String[] texts = {
                "", "hello", "[]", "{}", "{\"data\":[]}", "{\"key_29\":\"no button\"}",
                "{\"layoutVersion\":3,\"buttons\":{\"key_29\":{\"X\":0.5,\"Y\":0.5}}}",
                "{\"layoutVersion\":2,\"buttons\":{\"key_29\":{\"X\":0.5,\"Y\":0.5}},\"customKeys\":[5]}",
        };
        for (String text : texts) {
            assertThrows(text, JSONException.class, () -> LayoutFile.read(text));
        }
        assertEquals("{}", saved.getString("key_29", null));
    }
}
