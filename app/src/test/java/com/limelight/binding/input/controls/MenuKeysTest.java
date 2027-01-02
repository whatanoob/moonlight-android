package com.limelight.binding.input.controls;

import android.content.Context;

import androidx.preference.PreferenceManager;
import androidx.test.core.app.ApplicationProvider;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {33})
public class MenuKeysTest {
    private final Context context = ApplicationProvider.getApplicationContext();

    @Test
    public void changesAreSaved() {
        List<MenuKeys.Key> keys = MenuKeys.load(context);
        int count = keys.size();
        assertTrue(count > 10);
        keys.remove(0);
        keys.add(MenuKeys.Key.create("Copy", Arrays.asList(Binding.KEY_CTRL, Binding.KEY_C)));
        MenuKeys.save(context, keys);

        keys = MenuKeys.load(context);
        assertEquals(count, keys.size());
        MenuKeys.Key last = keys.get(count - 1);
        assertEquals("Copy", last.getName(context));
        assertEquals("Ctrl + C", last.with("", last.bindings).getName(context));

        MenuKeys.reset(context);
        assertEquals("Esc", MenuKeys.load(context).get(0).getName(context));
    }

    @Test
    public void keysOfOlderVersionsAreKept() {
        context.getSharedPreferences("specialPrefs", Context.MODE_PRIVATE).edit().putString("special_key",
                "{\"data\":[{\"id\":\"s\",\"name\":\"Steam\",\"keys\":[\"0xA0\",\"0x09\"]},{\"name\":\"Zoom\",\"action\":\"toggle_zoom\"}]}").commit();
        PreferenceManager.getDefaultSharedPreferences(context).edit()
                .putBoolean("checkbox_enable_clear_default_special_button", true).commit();

        List<MenuKeys.Key> keys = MenuKeys.load(context);
        assertEquals(2, keys.size());
        assertEquals("Steam", keys.get(0).getName(context));
        assertEquals(Arrays.asList(Binding.KEY_SHIFT, Binding.KEY_TAB), keys.get(0).bindings);
        assertEquals("custom_1", keys.get(1).id);
        assertEquals(Collections.singletonList(Binding.APP_ZOOM), keys.get(1).bindings);
    }
}
