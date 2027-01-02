package com.limelight.binding.input.controls;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.DisplayMetrics;
import android.view.KeyEvent;

import com.google.gson.JsonParseException;
import com.limelight.LimeLog;
import com.limelight.profiles.ProfilesManager;
import com.limelight.utils.KeyConfigHelper;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Converts layouts from before the special keys and the on-screen gamepad were merged. Both were a
 * fixed set of buttons, of which only the position was saved.
 */
final class OldLayouts {
    /** The layout of the gamepad, which was the same for all apps. */
    private static final String GAMEPAD_LAYOUT = "OSC";

    private static final String SHOW_KEYS = "checkbox_enable_keyboard";
    private static final String SHOW_GAMEPAD = "checkbox_show_onscreen_controls";
    private static final String SQUARE_KEYS = "checkbox_enable_keyboard_square";
    private static final String LOCK_MODIFIERS = "checkbox_enable_sticky_modifier_key_virtual_keyboard";
    private static final String FLOATING_STICKS = "checkbox_enable_analog_stick_new";
    private static final String ONLY_L3_R3 = "checkbox_only_show_L3R3";
    private static final String FLIP_FACE_BUTTONS = "checkbox_flip_face_buttons";

    private final Context context;
    private final SharedPreferences settings;
    private final DisplayMetrics screen;
    private final Map<String, KeyConfigHelper.Shortcut> customKeys = new HashMap<>();

    private OldLayouts(Context context) {
        this.context = context;
        settings = ProfilesManager.getInstance().getOverlayingSharedPreferences(context);
        screen = context.getResources().getDisplayMetrics();
    }

    /** @return the controls of a layout that an older version saved, or null if there is none */
    static List<Control> convertSaved(Context context, String layout) {
        return new OldLayouts(context).convertSaved(layout);
    }

    /** @return the controls of an exported layout */
    static List<Control> convertFile(Context context, JSONObject file) throws JSONException {
        OldLayouts old = new OldLayouts(context);
        old.addCustomKeys(OldKeys.read(context));
        JSONArray keys = file.optJSONArray("customKeys");
        for (int i = 0; keys != null && i < keys.length(); i++) {
            try {
                old.addCustomKeys(Collections.singletonList(OldKeys.readKey(keys.getString(i))));
            } catch (JsonParseException e) {
                throw new JSONException("Invalid custom key");
            }
        }
        JSONObject buttons = file.optJSONObject("buttons");
        List<Control> controls = old.convertKeys(toMap(buttons == null ? file : buttons));
        if (controls.isEmpty()) {
            throw new JSONException("No buttons found");
        }
        return controls;
    }

    private static Map<String, String> toMap(JSONObject json) {
        Map<String, String> map = new LinkedHashMap<>();
        for (Iterator<String> keys = json.keys(); keys.hasNext(); ) {
            String key = keys.next();
            map.put(key, json.optString(key));
        }
        return map;
    }

    private static Map<String, String> toMap(SharedPreferences saved) {
        Map<String, String> map = new LinkedHashMap<>();
        for (Map.Entry<String, ?> entry : saved.getAll().entrySet()) {
            map.put(entry.getKey(), String.valueOf(entry.getValue()));
        }
        return map;
    }

    // Keys without an ID are identified by their position
    private void addCustomKeys(List<KeyConfigHelper.Shortcut> keys) {
        for (int i = 0; i < keys.size(); i++) {
            KeyConfigHelper.Shortcut key = keys.get(i);
            customKeys.put(key.id == null || key.id.isEmpty() ? Integer.toString(i) : key.id, key);
        }
    }

    private List<Control> convertSaved(String layout) {
        addCustomKeys(OldKeys.read(context));
        List<Control> keys = convertKeys(toMap(context.getSharedPreferences(layout, Context.MODE_PRIVATE)));
        Map<String, String> gamepad = toMap(context.getSharedPreferences(GAMEPAD_LAYOUT, Context.MODE_PRIVATE));
        boolean keysShown = settings.getBoolean(SHOW_KEYS, false);
        boolean gamepadShown = settings.getBoolean(SHOW_GAMEPAD, false);

        List<Control> controls = new ArrayList<>();
        if (keysShown || !gamepadShown) {
            controls.addAll(keys);
        }
        if (gamepadShown || (keys.isEmpty() && !gamepad.isEmpty())) {
            controls.addAll(convertGamepad(gamepad));
        }
        return controls.isEmpty() ? null : controls;
    }

    // ---- Special keys

    private List<Control> convertKeys(Map<String, String> buttons) {
        List<Control> controls = new ArrayList<>();
        for (Map.Entry<String, String> button : buttons.entrySet()) {
            Control.Builder builder = createKey(button.getKey());
            if (builder == null) {
                continue;
            }
            Placement placement = getPlacement(button.getValue(), builder.build().type);
            if (placement != null) {
                controls.add(builder.placement(placement).build());
            }
        }
        // Sticks and touchpads are big, so buttons go on top of them
        Collections.sort(controls, (a, b) -> Float.compare(b.type.sizeFactor, a.type.sizeFactor));
        return controls;
    }

    /** @return null if the button is not on the screen */
    private Placement getPlacement(String saved, Control.Type type) {
        try {
            JSONObject json = new JSONObject(saved);
            if (json.optBoolean("HIDDEN") || !json.optBoolean("ENABLED", true)) {
                return null;
            }
            if (json.has("X") && json.has("Y")) {
                return new Placement((float) json.getDouble("X"), (float) json.getDouble("Y"),
                        (float) json.optDouble("SCALE_X", 1), (float) json.optDouble("SCALE_Y", 1));
            }
            // These were made in landscape, which the screen may still be turning to
            return Placement.fromPixels(json.getInt("LEFT"), json.getInt("TOP"), json.getInt("WIDTH"), json.getInt("HEIGHT"),
                    Math.max(screen.widthPixels, screen.heightPixels), Math.min(screen.widthPixels, screen.heightPixels),
                    Layouts.getButtonSize(screen) * type.sizeFactor);
        } catch (JSONException e) {
            return null;
        }
    }

    /** @return null if it is not a button */
    private Control.Builder createKey(String id) {
        Control.Builder builder;
        switch (id) {
            case "m_1":
                builder = Control.button(Binding.MOUSE_LEFT);
                break;
            case "m_2":
                builder = Control.button(Binding.MOUSE_MIDDLE);
                break;
            case "m_3":
                builder = Control.button(Binding.MOUSE_RIGHT);
                break;
            case "m_s_3":
                builder = Control.button(Binding.MOUSE_RIGHT).mode(Control.Mode.TOGGLE);
                break;
            case "m_9":
                return Control.create(Control.Type.TOUCHPAD).id(id)
                        .bind(Control.TOUCH, Binding.MOUSE_RIGHT).bind(Control.TAP, Binding.MOUSE_RIGHT);
            case "m_10":
                return Control.create(Control.Type.TOUCHPAD).id(id).bind(Control.TAP, Binding.MOUSE_LEFT);
            case "m_11":
                return Control.create(Control.Type.TOUCHPAD).id(id)
                        .bind(Control.TOUCH, Binding.MOUSE_LEFT).bind(Control.TAP, Binding.MOUSE_LEFT);
            case "dpad_1":
                return Layouts.Preset.WASD.applyTo(Control.create(Control.Type.DPAD), Control.Type.DPAD).id(id);
            case "rocker_1":
                return Layouts.Preset.WASD.applyTo(Control.create(Control.Type.STICK), Control.Type.STICK).id(id)
                        .floating(settings.getBoolean(FLOATING_STICKS, false));
            default:
                builder = id.startsWith("custom_") ? createCustomKey(id.substring("custom_".length()))
                        : id.startsWith("key_") ? createKeyboardKey(id.substring("key_".length())) : null;
                break;
        }
        if (builder == null) {
            return null;
        }
        return builder.id(id).shape(settings.getBoolean(SQUARE_KEYS, false) ? Control.Shape.SQUARE : Control.Shape.ROUND);
    }

    private Control.Builder createKeyboardKey(String code) {
        boolean toggles = code.startsWith("s_");
        Binding binding = null;
        try {
            binding = getKey(Integer.parseInt(toggles ? code.substring(2) : code));
        } catch (NumberFormatException e) {
            LimeLog.warning("Unknown key in an old layout: " + code);
        }
        if (binding == null) {
            return null;
        }
        boolean locks = binding.modifier != 0 && settings.getBoolean(LOCK_MODIFIERS, true);
        return Control.button(binding)
                .mode(toggles ? Control.Mode.TOGGLE : locks ? Control.Mode.LOCK : Control.Mode.HOLD);
    }

    private Control.Builder createCustomKey(String id) {
        KeyConfigHelper.Shortcut key = customKeys.get(id);
        if (key == null) {
            return null;
        }
        List<Binding> bindings = OldKeys.getBindings(key);
        return bindings.isEmpty() ? null : Control.create(Control.Type.BUTTON)
                .bind(Control.PRESS, bindings)
                .label(key.name)
                .mode(key.sticky ? Control.Mode.LOCK : Control.Mode.HOLD);
    }

    /** @param code an Android key code. Only some of them were available. */
    private static Binding getKey(int code) {
        if (code >= KeyEvent.KEYCODE_A && code <= KeyEvent.KEYCODE_Z) {
            return Binding.fromKeyCode('A' + code - KeyEvent.KEYCODE_A);
        } else if (code >= KeyEvent.KEYCODE_0 && code <= KeyEvent.KEYCODE_9) {
            return Binding.fromKeyCode('0' + code - KeyEvent.KEYCODE_0);
        } else if (code >= KeyEvent.KEYCODE_F1 && code <= KeyEvent.KEYCODE_F12) {
            return Binding.fromKeyCode(0x70 + code - KeyEvent.KEYCODE_F1);
        }
        switch (code) {
            case KeyEvent.KEYCODE_ESCAPE:
                return Binding.KEY_ESC;
            case KeyEvent.KEYCODE_FORWARD_DEL:
                return Binding.KEY_DELETE;
            case KeyEvent.KEYCODE_MOVE_HOME:
                return Binding.KEY_HOME;
            case KeyEvent.KEYCODE_MOVE_END:
                return Binding.KEY_END;
            case KeyEvent.KEYCODE_PAGE_UP:
                return Binding.KEY_PAGE_UP;
            case KeyEvent.KEYCODE_PAGE_DOWN:
                return Binding.KEY_PAGE_DOWN;
            case KeyEvent.KEYCODE_CTRL_LEFT:
                return Binding.KEY_CTRL;
            case KeyEvent.KEYCODE_META_LEFT:
                return Binding.KEY_WIN;
            case KeyEvent.KEYCODE_ALT_LEFT:
                return Binding.KEY_ALT;
            case KeyEvent.KEYCODE_SHIFT_LEFT:
                return Binding.KEY_SHIFT;
            case KeyEvent.KEYCODE_SPACE:
                return Binding.KEY_SPACE;
            case KeyEvent.KEYCODE_TAB:
                return Binding.KEY_TAB;
            case KeyEvent.KEYCODE_ENTER:
                return Binding.KEY_ENTER;
            case KeyEvent.KEYCODE_INSERT:
                return Binding.KEY_INSERT;
            case KeyEvent.KEYCODE_DEL:
                return Binding.KEY_BACKSPACE;
            case KeyEvent.KEYCODE_DPAD_UP:
                return Binding.KEY_UP;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                return Binding.KEY_DOWN;
            case KeyEvent.KEYCODE_DPAD_LEFT:
                return Binding.KEY_LEFT;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                return Binding.KEY_RIGHT;
            default:
                return null;
        }
    }

    // ---- Gamepad

    private List<Control> convertGamepad(Map<String, String> saved) {
        // Buttons that were never saved are where they are by default
        List<Control> controls = new ArrayList<>();
        boolean flipped = settings.getBoolean(FLIP_FACE_BUTTONS, false);
        boolean onlyL3R3 = settings.getBoolean(ONLY_L3_R3, false);
        boolean floating = settings.getBoolean(FLOATING_STICKS, false);
        for (Control control : Layouts.createGamepad(screen)) {
            String button = saved.get(getGamepadId(control));
            Placement placement = button == null ? control.placement : getPlacement(button, control.type);
            boolean isStickButton = control.has(Binding.PAD_L3) || control.has(Binding.PAD_R3);
            if (placement == null || (onlyL3R3 && (control.type != Control.Type.BUTTON || !isStickButton))) {
                continue;
            }
            Control.Builder builder = control.edit().placement(placement);
            if (control.type == Control.Type.STICK) {
                builder.floating(floating);
            } else if (control.type == Control.Type.BUTTON && flipped) {
                builder.bind(Control.PRESS, flip(control.getBindings(Control.PRESS).get(0)));
            }
            controls.add(builder.build());
        }
        if (!onlyL3R3) {
            addGamepadButton(controls, saved.get("65"), Binding.PAD_TOUCHPAD);
        }
        addGamepadButton(controls, saved.get("16"), Binding.PAD_GUIDE);
        return controls;
    }

    private void addGamepadButton(List<Control> controls, String saved, Binding binding) {
        Placement placement = saved == null ? null : getPlacement(saved, Control.Type.BUTTON);
        if (placement != null) {
            controls.add(Control.button(binding).shape(Control.Shape.PILL).placement(placement).build());
        }
    }

    private static String getGamepadId(Control control) {
        switch (control.getBindings(0).get(0)) {
            case PAD_UP:
                return "1";
            case PAD_LT:
                return "2";
            case PAD_RT:
                return "3";
            case PAD_LB:
                return "4";
            case PAD_RB:
                return "5";
            case PAD_A:
                return "6";
            case PAD_B:
                return "7";
            case PAD_X:
                return "8";
            case PAD_Y:
                return "9";
            case PAD_BACK:
                return "10";
            case PAD_START:
                return "11";
            case LEFT_STICK_UP:
                return "12";
            case RIGHT_STICK_UP:
                return "13";
            case PAD_L3:
                return "14";
            case PAD_R3:
                return "15";
            default:
                throw new IllegalStateException(control.toString());
        }
    }

    private static Binding flip(Binding binding) {
        switch (binding) {
            case PAD_A:
                return Binding.PAD_B;
            case PAD_B:
                return Binding.PAD_A;
            case PAD_X:
                return Binding.PAD_Y;
            case PAD_Y:
                return Binding.PAD_X;
            default:
                return binding;
        }
    }
}
