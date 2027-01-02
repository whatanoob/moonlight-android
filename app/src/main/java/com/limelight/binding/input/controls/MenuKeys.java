package com.limelight.binding.input.controls;

import android.content.Context;
import android.content.SharedPreferences;

import com.limelight.LimeLog;
import com.limelight.R;
import com.limelight.profiles.ProfilesManager;
import com.limelight.utils.KeyConfigHelper;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** The keys in the menu of the stream. */
public final class MenuKeys {
    /** The SharedPreferences file with the keys, for backups. */
    public static final String PREFERENCES = "MenuKeys";
    private static final String KEYS = "keys";
    /** A setting of older versions. */
    private static final String HIDE_DEFAULTS = "checkbox_enable_clear_default_special_button";

    public static final class Key {
        /** Also identifies the view of a zoom key. */
        public final String id;
        /** Empty to show what the key does. */
        public final String label;
        /** What the key is for, or empty. */
        public final String note;
        public final List<Binding> bindings;

        public Key(String id, String label, String note, List<Binding> bindings) {
            this.id = id;
            this.label = label == null ? "" : label;
            this.note = note;
            this.bindings = bindings;
        }

        public static Key create(String label, List<Binding> bindings) {
            return new Key(Control.createId(), label, "", bindings);
        }

        public String getName(Context context) {
            return label.isEmpty() ? Control.describe(context, bindings) : label;
        }

        /** @return the same key with another name or other bindings */
        public Key with(String label, List<Binding> bindings) {
            boolean same = label.equals(this.label) && bindings.equals(this.bindings);
            return same ? this : new Key(id, label, "", bindings);
        }
    }

    private MenuKeys() {
    }

    public static List<Key> load(Context context) {
        String saved = open(context).getString(KEYS, null);
        if (saved != null) {
            try {
                return read(new JSONArray(saved));
            } catch (JSONException e) {
                LimeLog.warning("Invalid menu keys: " + e);
            }
        }
        // The keys of older versions
        List<Key> keys = new ArrayList<>();
        List<KeyConfigHelper.Shortcut> custom = OldKeys.read(context);
        for (int i = 0; i < custom.size(); i++) {
            KeyConfigHelper.Shortcut key = custom.get(i);
            List<Binding> bindings = OldKeys.getBindings(key);
            if (!bindings.isEmpty()) {
                // The same ID as the button of that key in a layout, so that both use the same zoomed view
                String id = key.id == null || key.id.isEmpty() ? Integer.toString(i) : key.id;
                keys.add(new Key("custom_" + id, key.name, "", bindings));
            }
        }
        if (!ProfilesManager.getInstance().getOverlayingSharedPreferences(context).getBoolean(HIDE_DEFAULTS, false)) {
            keys.addAll(getDefaults(context));
        }
        return keys;
    }

    public static void save(Context context, List<Key> keys) {
        JSONArray json = new JSONArray();
        try {
            for (Key key : keys) {
                JSONArray bindings = new JSONArray();
                for (Binding binding : key.bindings) {
                    bindings.put(binding.name());
                }
                json.put(new JSONObject()
                        .put("id", key.id)
                        .put("label", key.label)
                        .put("note", key.note)
                        .put("bindings", bindings));
            }
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        open(context).edit().putString(KEYS, json.toString()).apply();
    }

    /** Goes back to the keys that the app comes with. */
    public static void reset(Context context) {
        save(context, getDefaults(context));
    }

    private static SharedPreferences open(Context context) {
        return context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE);
    }

    private static List<Key> read(JSONArray json) throws JSONException {
        List<Key> keys = new ArrayList<>();
        for (int i = 0; i < json.length(); i++) {
            JSONObject key = json.getJSONObject(i);
            JSONArray names = key.getJSONArray("bindings");
            List<Binding> bindings = new ArrayList<>();
            for (int j = 0; j < names.length(); j++) {
                Binding binding = Binding.fromName(names.getString(j));
                if (binding != null) {
                    bindings.add(binding);
                }
            }
            if (!bindings.isEmpty()) {
                keys.add(new Key(key.optString("id", Control.createId()), key.optString("label"), key.optString("note"), bindings));
            }
        }
        return keys;
    }

    private static List<Key> getDefaults(Context context) {
        List<Key> keys = new ArrayList<>();
        add(keys, "", Binding.KEY_ESC);
        add(keys, "", Binding.KEY_F11);
        add(keys, "", Binding.KEY_ALT, Binding.KEY_F4);
        add(keys, "", Binding.KEY_ALT, Binding.KEY_ENTER);
        add(keys, "", Binding.KEY_CTRL, Binding.KEY_V);
        add(keys, "", Binding.KEY_WIN);
        add(keys, "", Binding.KEY_WIN, Binding.KEY_D);
        add(keys, context.getString(R.string.menu_key_game_bar), Binding.KEY_WIN, Binding.KEY_G);
        add(keys, "", Binding.KEY_CTRL, Binding.KEY_ALT, Binding.KEY_TAB);
        add(keys, context.getString(R.string.menu_key_steam), Binding.KEY_SHIFT, Binding.KEY_TAB);
        add(keys, context.getString(R.string.menu_key_move_window), Binding.KEY_WIN, Binding.KEY_SHIFT, Binding.KEY_LEFT);
        add(keys, context.getString(R.string.menu_key_switch_monitor, 1),
                Binding.KEY_CTRL, Binding.KEY_ALT, Binding.KEY_SHIFT, Binding.KEY_F1);
        add(keys, context.getString(R.string.menu_key_switch_monitor, 12),
                Binding.KEY_CTRL, Binding.KEY_ALT, Binding.KEY_SHIFT, Binding.KEY_F12);
        add(keys, context.getString(R.string.menu_key_hdr), Binding.KEY_WIN, Binding.KEY_ALT, Binding.KEY_B);
        return keys;
    }

    private static void add(List<Key> keys, String note, Binding... bindings) {
        keys.add(new Key("default_" + keys.size(), "", note, Arrays.asList(bindings)));
    }
}
