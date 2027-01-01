package com.limelight.binding.input.virtual_controller.keyboard;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.limelight.GameMenu;
import com.limelight.utils.KeyConfigHelper;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A layout as text, to share it or to import it.
 *
 * <p>Reads the files exported from the settings, which list every button with its position in
 * pixels, and the format made by {@link #write}, which only has the visible buttons, fits any
 * screen size and brings along the custom keys that the layout uses.</p>
 */
public final class LayoutFile {
    /** Set in a saved layout that only lists its visible buttons: any other button is hidden. */
    static final String HIDE_UNLISTED = "HIDE_UNLISTED";

    private static final String FORMAT = "layoutVersion";
    private static final int VERSION = 2;
    private static final String BUTTONS = "buttons";
    private static final String CUSTOM_KEYS = "customKeys";
    private static final String CUSTOM_KEY_PREFIX = "custom_";

    /** Button IDs with their saved JSON, as stored in the SharedPreferences of a layout. */
    private final Map<String, String> buttons = new LinkedHashMap<>();
    private final List<KeyConfigHelper.Shortcut> customKeys = new ArrayList<>();

    private LayoutFile() {
    }

    public static LayoutFile read(String text) throws JSONException {
        JSONObject json = new JSONObject(text);
        LayoutFile file = new LayoutFile();

        if (!json.has(FORMAT)) {
            readButtons(json, file.buttons);
        } else {
            if (json.getInt(FORMAT) > VERSION) {
                throw new JSONException("This layout needs a newer version of the app");
            }
            readButtons(json.getJSONObject(BUTTONS), file.buttons);
            file.buttons.put(HIDE_UNLISTED, "true");

            JSONArray keys = json.optJSONArray(CUSTOM_KEYS);
            for (int i = 0; keys != null && i < keys.length(); i++) {
                file.customKeys.add(readCustomKey(keys.getString(i)));
            }
        }

        if (!file.hasButtons()) {
            throw new JSONException("No buttons found");
        }
        return file;
    }

    private static KeyConfigHelper.Shortcut readCustomKey(String json) throws JSONException {
        try {
            KeyConfigHelper.Shortcut key = new Gson().fromJson(json, KeyConfigHelper.Shortcut.class);
            if (key != null && key.id != null) {
                return key;
            }
        } catch (JsonParseException e) {
            // Handled below
        }
        throw new JSONException("Invalid custom key");
    }

    private static void readButtons(JSONObject json, Map<String, String> buttons) throws JSONException {
        for (Iterator<String> ids = json.keys(); ids.hasNext(); ) {
            String id = ids.next();
            buttons.put(id, json.getString(id));
        }
    }

    private boolean hasButtons() {
        for (String button : buttons.values()) {
            try {
                JSONObject json = new JSONObject(button);
                if (json.has("LEFT") || ButtonLayout.fromJson(json, true) != null) {
                    return true;
                }
            } catch (JSONException e) {
                // Not a button
            }
        }
        return false;
    }

    /** Replaces a saved layout with this one, and adds the custom keys that it needs. */
    public void saveTo(Context context, String layout) {
        SharedPreferences.Editor editor = context.getSharedPreferences(layout, Context.MODE_PRIVATE).edit().clear();
        for (Map.Entry<String, String> button : buttons.entrySet()) {
            editor.putString(button.getKey(), button.getValue());
        }
        editor.apply();

        if (!customKeys.isEmpty()) {
            SharedPreferences preferences = context.getSharedPreferences(GameMenu.PREF_NAME, Context.MODE_PRIVATE);
            KeyConfigHelper.ShortcutFile current = readCustomKeys(preferences.getString(GameMenu.KEY_NAME, ""));
            mergeCustomKeys(current.data, customKeys);
            preferences.edit().putString(GameMenu.KEY_NAME, new Gson().toJson(current)).apply();
        }
    }

    static void mergeCustomKeys(List<KeyConfigHelper.Shortcut> into, List<KeyConfigHelper.Shortcut> added) {
        for (KeyConfigHelper.Shortcut key : added) {
            int index = 0;
            while (index < into.size() && !getCustomKeyId(into, index).equals(key.id)) {
                index++;
            }
            if (index < into.size()) {
                into.set(index, key);
            } else {
                into.add(key);
            }
        }
    }

    // Keys without an ID are identified by their position
    private static String getCustomKeyId(List<KeyConfigHelper.Shortcut> keys, int index) {
        String id = keys.get(index).id;
        return id == null || id.isEmpty() ? Integer.toString(index) : id;
    }

    private static KeyConfigHelper.ShortcutFile readCustomKeys(String json) {
        KeyConfigHelper.ShortcutFile file = null;
        try {
            file = KeyConfigHelper.parseShortcutFile(json);
        } catch (JsonParseException e) {
            // Invalid keys can't be used anyway
        }
        return file == null || file.data == null ? new KeyConfigHelper.ShortcutFile() : file;
    }

    /** @return the visible buttons of a layout, with the custom keys they use */
    public static String write(Context context, Map<String, ButtonLayout> layout) throws JSONException {
        SharedPreferences preferences = context.getSharedPreferences(GameMenu.PREF_NAME, Context.MODE_PRIVATE);
        return write(layout, readCustomKeys(preferences.getString(GameMenu.KEY_NAME, "")).data);
    }

    static String write(Map<String, ButtonLayout> layout, List<KeyConfigHelper.Shortcut> allCustomKeys)
            throws JSONException {
        JSONObject buttons = new JSONObject();
        for (Map.Entry<String, ButtonLayout> button : layout.entrySet()) {
            if (button.getValue().visible) {
                JSONObject json = new JSONObject();
                button.getValue().writeTo(json);
                json.put("ENABLED", true);
                buttons.put(button.getKey(), json);
            }
        }

        JSONArray customKeys = new JSONArray();
        for (int i = 0; i < allCustomKeys.size(); i++) {
            String id = getCustomKeyId(allCustomKeys, i);
            if (buttons.has(CUSTOM_KEY_PREFIX + id)) {
                JSONObject json = new JSONObject(new Gson().toJson(allCustomKeys.get(i)));
                json.put("id", id);
                customKeys.put(json);
            }
        }

        JSONObject file = new JSONObject();
        file.put(FORMAT, VERSION);
        file.put(BUTTONS, buttons);
        if (customKeys.length() > 0) {
            file.put(CUSTOM_KEYS, customKeys);
        }
        return file.toString();
    }
}
