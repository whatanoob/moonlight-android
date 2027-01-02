package com.limelight.binding.input.controls;

import android.content.Context;
import android.text.TextUtils;

import com.limelight.R;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * One of the on-screen controls: what it does, where it is and how it looks. Changing one makes a
 * new object, so that a list of them can be kept as a step to go back to.
 */
public final class Control {
    public enum Type {
        BUTTON(1, R.string.control_button),
        DPAD(2.5f, R.string.layout_button_dpad),
        STICK(2.5f, R.string.layout_button_stick),
        TOUCHPAD(4, R.string.layout_button_touchpad);

        /** The default size, compared to the one of a button. */
        final float sizeFactor;
        final int name;

        Type(float sizeFactor, int name) {
            this.sizeFactor = sizeFactor;
            this.name = name;
        }
    }

    /** How a button reacts to a tap. */
    public enum Mode {
        /** Pressed for as long as it is touched. */
        HOLD,
        /** Stays pressed until it is tapped again. */
        TOGGLE,
        /** Like HOLD, but stays pressed after a long press. */
        LOCK
    }

    public enum Shape {ROUND, PILL, SOFT, SQUARE}

    // What the slots of each type are for
    static final int PRESS = 0;
    static final int UP = 0, RIGHT = 1, DOWN = 2, LEFT = 3, DOUBLE_TAP = 4;
    static final int TOUCH = 0, TAP = 1;

    static final int DEFAULT_COLOR = 0xFFFFFF;
    static final int DEFAULT_PRESSED_COLOR = 0xDCDCDE;
    static final int DEFAULT_FILL_OPACITY = 40;
    static final int NO_FILL = -1;
    /** The opacity from the settings. */
    static final int DEFAULT_OPACITY = -1;

    public final String id;
    public final Type type;
    public final Placement placement;
    /** What each slot does. Everything in a slot is pressed together, in this order. */
    private final List<List<Binding>> slots;
    public final Mode mode;
    /** Empty to show what the control does. */
    public final String label;
    /** Shown instead of the label, or empty. See {@link ControlIcons}. */
    public final String icon;
    public final Shape shape;
    /** Of the outline and the label, as RGB. */
    public final int color;
    public final int pressedColor;
    public final int fillColor;
    public final int fillOpacity;
    public final int opacity;
    /** Width of the outline, where 1 is the default. */
    public final float outline;
    /** Whether the center of a stick is where it is touched. */
    public final boolean floating;
    /** Whether a touchpad moves the right stick instead of the mouse. */
    public final boolean movesStick;
    /** How fast the mouse is moved, in percent. */
    public final int speed;

    private Control(Builder builder) {
        id = builder.id;
        type = builder.type;
        placement = builder.placement;
        List<List<Binding>> slots = new ArrayList<>();
        for (int i = 0; i < getSlotCount(type); i++) {
            slots.add(i < builder.slots.size()
                    ? Collections.unmodifiableList(new ArrayList<>(builder.slots.get(i)))
                    : Collections.emptyList());
        }
        this.slots = slots;
        mode = builder.mode;
        label = builder.label;
        icon = builder.icon;
        shape = builder.shape;
        color = builder.color;
        pressedColor = builder.pressedColor;
        fillColor = builder.fillColor;
        fillOpacity = builder.fillOpacity;
        opacity = builder.opacity;
        outline = builder.outline;
        floating = builder.floating;
        movesStick = builder.movesStick;
        speed = builder.speed;
    }

    static int getSlotCount(Type type) {
        switch (type) {
            case DPAD:
                return 4;
            case STICK:
                return 5;
            case TOUCHPAD:
                return 2;
            default:
                return 1;
        }
    }

    public List<Binding> getBindings(int slot) {
        return slots.get(slot);
    }

    boolean has(Binding binding) {
        for (List<Binding> slot : slots) {
            if (slot.contains(binding)) {
                return true;
            }
        }
        return false;
    }

    /** @return whether it holds a zoomed view of its own */
    public boolean isZoomKey() {
        return type == Type.BUTTON && has(Binding.APP_ZOOM);
    }

    /** @return whether it does something on the gamepad */
    boolean usesGamepad() {
        if (type == Type.TOUCHPAD && movesStick) {
            return true;
        }
        for (List<Binding> slot : slots) {
            for (Binding binding : slot) {
                if (binding.isGamepad()) {
                    return true;
                }
            }
        }
        return false;
    }

    /** @return whether a real gamepad can do everything that it does */
    boolean isOnlyGamepad() {
        if (type == Type.TOUCHPAD && !movesStick) {
            return false;
        }
        for (List<Binding> slot : slots) {
            for (Binding binding : slot) {
                if (!binding.isGamepad()) {
                    return false;
                }
            }
        }
        return usesGamepad();
    }

    /** @return the text on the control, if it has no icon */
    String getFace(Context context) {
        if (!label.isEmpty() || type != Type.BUTTON) {
            return label;
        }
        return getText(context, getBindings(PRESS), "+");
    }

    /** @return the name of the icon on the control, or null if it has none */
    String getFaceIcon() {
        if (!icon.isEmpty()) {
            return icon;
        }
        List<Binding> bindings = slots.get(PRESS);
        return label.isEmpty() && type == Type.BUTTON && bindings.size() == 1 ? bindings.get(0).icon : null;
    }

    /** @return the name of the control in the layout editor */
    String getName(Context context) {
        if (!label.isEmpty()) {
            return label;
        }
        List<Binding> bindings = getBindings(PRESS);
        return type != Type.BUTTON || bindings.isEmpty()
                ? context.getString(type.name) : describe(context, bindings);
    }

    /** @return the full names of bindings that are used together */
    public static String describe(Context context, List<Binding> bindings) {
        List<String> names = new ArrayList<>();
        for (Binding binding : bindings) {
            names.add(binding.getName(context));
        }
        return TextUtils.join(" + ", names);
    }

    private static String getText(Context context, List<Binding> bindings, String separator) {
        List<String> names = new ArrayList<>();
        for (Binding binding : bindings) {
            names.add(binding.label == null ? binding.getName(context) : binding.label);
        }
        return TextUtils.join(separator, names);
    }

    // ---- Changing

    public Builder edit() {
        return new Builder(this);
    }

    public Control withPlacement(Placement placement) {
        return placement.equals(this.placement) ? this : edit().placement(placement).build();
    }

    /** @return the same control with another ID, to have it twice */
    Control copy() {
        return edit().id(createId()).build();
    }

    static String createId() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    public static Builder create(Type type) {
        return new Builder(type);
    }

    static Builder button(Binding... bindings) {
        return create(Type.BUTTON).bind(PRESS, bindings);
    }

    public static final class Builder {
        private String id = createId();
        private Type type;
        private Placement placement = new Placement(0.5f, 0.5f, 1, 1);
        private List<List<Binding>> slots = new ArrayList<>();
        private Mode mode = Mode.HOLD;
        private String label = "";
        private String icon = "";
        private Shape shape = Shape.ROUND;
        private int color = DEFAULT_COLOR;
        private int pressedColor = DEFAULT_PRESSED_COLOR;
        private int fillColor = NO_FILL;
        private int fillOpacity = DEFAULT_FILL_OPACITY;
        private int opacity = DEFAULT_OPACITY;
        private float outline = 1;
        private boolean floating;
        private boolean movesStick;
        private int speed = 100;

        private Builder(Type type) {
            this.type = type;
        }

        private Builder(Control control) {
            id = control.id;
            type = control.type;
            placement = control.placement;
            slots.addAll(control.slots);
            mode = control.mode;
            label = control.label;
            icon = control.icon;
            floating = control.floating;
            movesStick = control.movesStick;
            speed = control.speed;
            look(control);
        }

        /** Uses the colors, shape and outline of another control. */
        Builder look(Control other) {
            shape = other.shape;
            color = other.color;
            pressedColor = other.pressedColor;
            fillColor = other.fillColor;
            fillOpacity = other.fillOpacity;
            opacity = other.opacity;
            outline = other.outline;
            return this;
        }

        Builder id(String id) {
            this.id = id;
            return this;
        }

        /** Changes the type. What it does doesn't carry over, because every type has other slots. */
        Builder type(Type type) {
            this.type = type;
            slots = new ArrayList<>();
            return this;
        }

        public Builder placement(Placement placement) {
            this.placement = placement;
            return this;
        }

        public Builder bind(int slot, List<Binding> bindings) {
            while (slots.size() <= slot) {
                slots.add(Collections.emptyList());
            }
            slots.set(slot, bindings);
            return this;
        }

        Builder bind(int slot, Binding... bindings) {
            return bind(slot, Arrays.asList(bindings));
        }

        /** Sets the directions of a stick or D-pad. */
        Builder directions(Binding up, Binding right, Binding down, Binding left) {
            return bind(UP, up).bind(RIGHT, right).bind(DOWN, down).bind(LEFT, left);
        }

        Builder mode(Mode mode) {
            this.mode = mode;
            return this;
        }

        Builder label(String label) {
            this.label = label == null ? "" : label;
            return this;
        }

        Builder icon(String icon) {
            this.icon = icon == null ? "" : icon;
            return this;
        }

        Builder shape(Shape shape) {
            this.shape = shape;
            return this;
        }

        Builder color(int color) {
            this.color = color & 0xFFFFFF;
            return this;
        }

        Builder pressedColor(int color) {
            pressedColor = color & 0xFFFFFF;
            return this;
        }

        Builder fillColor(int color) {
            fillColor = color == NO_FILL ? NO_FILL : color & 0xFFFFFF;
            return this;
        }

        Builder fillOpacity(int percent) {
            fillOpacity = limit(percent, 0, 100);
            return this;
        }

        Builder opacity(int percent) {
            opacity = percent < 0 ? DEFAULT_OPACITY : limit(percent, 0, 100);
            return this;
        }

        Builder outline(float width) {
            outline = Math.round(Math.max(0, Math.min(4, width)) * 100) / 100f;
            return this;
        }

        Builder floating(boolean floating) {
            this.floating = floating;
            return this;
        }

        Builder movesStick(boolean movesStick) {
            this.movesStick = movesStick;
            return this;
        }

        Builder speed(int percent) {
            speed = limit(percent, 10, 500);
            return this;
        }

        private static int limit(int value, int min, int max) {
            return Math.max(min, Math.min(max, value));
        }

        public Control build() {
            return new Control(this);
        }
    }

    // ---- Saving

    /** Only what differs from the default is written. */
    JSONObject toJson() throws JSONException {
        JSONObject json = new JSONObject();
        json.put("id", id);
        json.put("type", type.name());
        placement.writeTo(json);
        JSONArray bindings = new JSONArray();
        for (List<Binding> slot : slots) {
            JSONArray names = new JSONArray();
            for (Binding binding : slot) {
                names.put(binding.name());
            }
            bindings.put(names);
        }
        json.put("bindings", bindings);
        if (mode != Mode.HOLD) json.put("mode", mode.name());
        if (!label.isEmpty()) json.put("label", label);
        if (!icon.isEmpty()) json.put("icon", icon);
        if (shape != Shape.ROUND) json.put("shape", shape.name());
        if (color != DEFAULT_COLOR) json.put("color", formatColor(color));
        if (pressedColor != DEFAULT_PRESSED_COLOR) json.put("pressedColor", formatColor(pressedColor));
        if (fillColor != NO_FILL) json.put("fillColor", formatColor(fillColor));
        if (fillOpacity != DEFAULT_FILL_OPACITY) json.put("fillOpacity", fillOpacity);
        if (opacity != DEFAULT_OPACITY) json.put("opacity", opacity);
        if (outline != 1) json.put("outline", Math.round(outline * 100) / 100.0);
        if (floating) json.put("floating", true);
        if (movesStick) json.put("movesStick", true);
        if (speed != 100) json.put("speed", speed);
        return json;
    }

    /** Ignores what this version doesn't know, except for the type of the control. */
    static Control fromJson(JSONObject json) throws JSONException {
        Type type = find(Type.values(), json.getString("type"), null);
        if (type == null) {
            throw new JSONException("Unknown control: " + json.getString("type"));
        }
        Builder builder = create(type).placement(Placement.fromJson(json));
        builder.id = json.optString("id", builder.id);

        JSONArray bindings = json.optJSONArray("bindings");
        for (int slot = 0; bindings != null && slot < bindings.length(); slot++) {
            JSONArray names = bindings.getJSONArray(slot);
            List<Binding> known = new ArrayList<>();
            for (int i = 0; i < names.length(); i++) {
                Binding binding = Binding.fromName(names.getString(i));
                if (binding != null) {
                    known.add(binding);
                }
            }
            builder.bind(slot, known);
        }

        builder.mode = find(Mode.values(), json.optString("mode"), Mode.HOLD);
        builder.shape = find(Shape.values(), json.optString("shape"), Shape.ROUND);
        return builder
                .label(json.optString("label"))
                .icon(json.optString("icon"))
                .color(parseColor(json.optString("color"), DEFAULT_COLOR))
                .pressedColor(parseColor(json.optString("pressedColor"), DEFAULT_PRESSED_COLOR))
                .fillColor(parseColor(json.optString("fillColor"), NO_FILL))
                .fillOpacity(json.optInt("fillOpacity", DEFAULT_FILL_OPACITY))
                .opacity(json.optInt("opacity", DEFAULT_OPACITY))
                .outline((float) json.optDouble("outline", 1))
                .floating(json.optBoolean("floating"))
                .movesStick(json.optBoolean("movesStick"))
                .speed(json.optInt("speed", 100))
                .build();
    }

    private static <T extends Enum<T>> T find(T[] values, String name, T other) {
        for (T value : values) {
            if (value.name().equals(name)) {
                return value;
            }
        }
        return other;
    }

    static String formatColor(int color) {
        return String.format("#%06X", color & 0xFFFFFF);
    }

    /** @param other the result if the text is not a color like #A1B2C3 */
    static int parseColor(String text, int other) {
        String digits = text.trim().replace("#", "");
        return digits.matches("[0-9A-Fa-f]{6}") ? Integer.parseInt(digits, 16) : other;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Control)) {
            return false;
        }
        Control other = (Control) o;
        return id.equals(other.id) && type == other.type && placement.equals(other.placement)
                && slots.equals(other.slots) && mode == other.mode
                && label.equals(other.label) && icon.equals(other.icon) && shape == other.shape
                && color == other.color && pressedColor == other.pressedColor
                && fillColor == other.fillColor && fillOpacity == other.fillOpacity
                && opacity == other.opacity && outline == other.outline
                && floating == other.floating && movesStick == other.movesStick && speed == other.speed;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, type, placement);
    }

    @Override
    public String toString() {
        return id + " " + type + " " + slots + " " + placement;
    }
}
