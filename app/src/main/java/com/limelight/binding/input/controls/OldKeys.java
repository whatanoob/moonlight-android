package com.limelight.binding.input.controls;

import android.content.Context;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.limelight.utils.KeyConfigHelper;
import com.limelight.utils.KeyMapper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Reads the custom keys of older versions, which were imported from a file in the settings. */
final class OldKeys {
    private static final String PREFERENCES = "specialPrefs";
    private static final String KEYS = "special_key";

    private OldKeys() {
    }

    static List<KeyConfigHelper.Shortcut> read(Context context) {
        String json = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).getString(KEYS, "");
        try {
            KeyConfigHelper.ShortcutFile file = KeyConfigHelper.parseShortcutFile(json);
            if (file != null && file.data != null) {
                return file.data;
            }
        } catch (JsonParseException e) {
            // Invalid keys couldn't be used in older versions either
        }
        return Collections.emptyList();
    }

    static KeyConfigHelper.Shortcut readKey(String json) {
        KeyConfigHelper.Shortcut key = new Gson().fromJson(json, KeyConfigHelper.Shortcut.class);
        if (key == null) {
            throw new JsonParseException("No key");
        }
        return key;
    }

    /** @return what a key does, which is empty if this version doesn't know one of its key codes */
    static List<Binding> getBindings(KeyConfigHelper.Shortcut key) {
        if (KeyConfigHelper.ACTION_TOGGLE_ZOOM.equals(key.action)) {
            return Collections.singletonList(Binding.APP_ZOOM);
        }
        List<Binding> bindings = new ArrayList<>();
        for (String code : key.keys == null ? Collections.<String>emptyList() : key.keys) {
            Binding binding = Binding.fromKeyCode(getKeyCode(code));
            if (binding == null) {
                return Collections.emptyList();
            }
            bindings.add(binding);
        }
        return bindings;
    }

    private static int getKeyCode(String code) {
        try {
            return code.startsWith("0x") ? Integer.parseInt(code.substring(2), 16)
                    : KeyMapper.class.getDeclaredField(code).getInt(null);
        } catch (NumberFormatException | ReflectiveOperationException e) {
            return -1;
        }
    }
}
