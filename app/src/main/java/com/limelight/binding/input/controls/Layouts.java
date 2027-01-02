package com.limelight.binding.input.controls;

import android.content.Context;
import android.hardware.display.DisplayManager;
import android.util.DisplayMetrics;
import android.view.Display;

import com.limelight.R;

import java.util.ArrayList;
import java.util.List;

/** The controls that the app comes with. */
final class Layouts {
    /** What the directions of a stick or D-pad are often used for. */
    enum Preset {
        WASD(R.string.control_preset_wasd, Binding.KEY_W, Binding.KEY_D, Binding.KEY_S, Binding.KEY_A, Binding.KEY_SHIFT),
        ARROWS(R.string.control_preset_arrows, Binding.KEY_UP, Binding.KEY_RIGHT, Binding.KEY_DOWN, Binding.KEY_LEFT, null),
        DPAD(R.string.layout_button_dpad, Binding.PAD_UP, Binding.PAD_RIGHT, Binding.PAD_DOWN, Binding.PAD_LEFT, null),
        LEFT_STICK(R.string.control_preset_left_stick, Binding.LEFT_STICK_UP, Binding.LEFT_STICK_RIGHT,
                Binding.LEFT_STICK_DOWN, Binding.LEFT_STICK_LEFT, Binding.PAD_L3),
        RIGHT_STICK(R.string.control_preset_right_stick, Binding.RIGHT_STICK_UP, Binding.RIGHT_STICK_RIGHT,
                Binding.RIGHT_STICK_DOWN, Binding.RIGHT_STICK_LEFT, Binding.PAD_R3),
        MOUSE(R.string.side_menu_mouse, Binding.MOUSE_MOVE_UP, Binding.MOUSE_MOVE_RIGHT,
                Binding.MOUSE_MOVE_DOWN, Binding.MOUSE_MOVE_LEFT, Binding.MOUSE_LEFT);

        final int name;
        private final Binding[] directions;
        private final Binding doubleTap;

        Preset(int name, Binding up, Binding right, Binding down, Binding left, Binding doubleTap) {
            this.name = name;
            directions = new Binding[]{up, right, down, left};
            this.doubleTap = doubleTap;
        }

        Control.Builder applyTo(Control.Builder builder, Control.Type type) {
            builder.directions(directions[0], directions[1], directions[2], directions[3]);
            if (type == Control.Type.STICK) {
                if (doubleTap == null) {
                    builder.bind(Control.DOUBLE_TAP);
                } else {
                    builder.bind(Control.DOUBLE_TAP, doubleTap);
                }
            }
            return builder;
        }

        boolean matches(Control control) {
            for (int i = 0; i < directions.length; i++) {
                if (control.getBindings(i).size() != 1 || control.getBindings(i).get(0) != directions[i]) {
                    return false;
                }
            }
            return true;
        }
    }

    // The gamepad is laid out on a grid of 128x72 cells at 16:9
    private static final int GRID_HEIGHT = 72;
    private static final float GRID_RATIO = 16 / 9f;
    private static final int BUTTON_CELLS = 10;

    private Layouts() {
    }

    /** @return the whole screen, without leaving out any bars like the metrics of an app do */
    static DisplayMetrics getScreen(Context context) {
        DisplayMetrics screen = new DisplayMetrics();
        ((DisplayManager) context.getSystemService(Context.DISPLAY_SERVICE)).getDisplay(Display.DEFAULT_DISPLAY).getRealMetrics(screen);
        return screen;
    }

    /** @return the size of a button that was not resized, which doesn't depend on how the screen is rotated */
    static int getButtonSize(DisplayMetrics screen) {
        int longSide = Math.max(screen.widthPixels, screen.heightPixels);
        int shortSide = Math.min(screen.widthPixels, screen.heightPixels);
        int cells = Math.min(BUTTON_CELLS, longSide / 18 * GRID_HEIGHT / shortSide);
        return shortSide * cells / GRID_HEIGHT;
    }

    /** @return a control of a type that is ready to be used */
    static Control.Builder create(Control.Type type) {
        Control.Builder builder = Control.create(type);
        switch (type) {
            case DPAD:
                return Preset.DPAD.applyTo(builder, type);
            case STICK:
                return Preset.LEFT_STICK.applyTo(builder, type);
            case TOUCHPAD:
                return builder.bind(Control.TAP, Binding.MOUSE_LEFT);
            default:
                return builder;
        }
    }

    /** A gamepad, which every layout starts with. */
    static List<Control> createGamepad(DisplayMetrics screen) {
        List<Control> controls = new ArrayList<>();
        Cells cells = new Cells(screen);
        controls.add(cells.place(create(Control.Type.STICK), 6, 4, 26, 26, false));
        controls.add(cells.place(create(Control.Type.DPAD), 4, 41, 30, 30, false));
        controls.add(cells.place(Preset.RIGHT_STICK.applyTo(Control.create(Control.Type.STICK), Control.Type.STICK), 98, 42, 26, 26, true));
        controls.add(cells.place(Control.button(Binding.PAD_Y), 106, 1, 10, 10, true));
        controls.add(cells.place(Control.button(Binding.PAD_X), 96, 11, 10, 10, true));
        controls.add(cells.place(Control.button(Binding.PAD_B), 116, 11, 10, 10, true));
        controls.add(cells.place(Control.button(Binding.PAD_A), 106, 21, 10, 10, true));
        controls.add(cells.place(pill(Binding.PAD_LT), 1, 31, 12, 9, false));
        controls.add(cells.place(pill(Binding.PAD_LB), 24, 31, 12, 9, false));
        controls.add(cells.place(pill(Binding.PAD_RB), 92, 31, 12, 9, true));
        controls.add(cells.place(pill(Binding.PAD_RT), 115, 31, 12, 9, true));
        controls.add(cells.place(pill(Binding.PAD_BACK), 36, 64, 12, 7, false));
        controls.add(cells.place(pill(Binding.PAD_START), 80, 64, 12, 7, true));
        controls.add(cells.place(pill(Binding.PAD_L3), 36, 41, 12, 9, false));
        controls.add(cells.place(pill(Binding.PAD_R3), 80, 41, 12, 9, true));
        return controls;
    }

    private static Control.Builder pill(Binding binding) {
        return Control.button(binding).shape(Control.Shape.PILL);
    }

    private static final class Cells {
        private final float buttonSize;
        private final float cellSize;
        private final float width;
        private final float height;

        Cells(DisplayMetrics screen) {
            buttonSize = getButtonSize(screen);
            width = Math.max(screen.widthPixels, screen.heightPixels);
            height = Math.min(screen.widthPixels, screen.heightPixels);
            cellSize = height / GRID_HEIGHT;
        }

        /** @param right whether the cells are counted from the right side, on screens that are wider than 16:9 */
        Control place(Control.Builder builder, float x, float y, float columns, float rows, boolean right) {
            float factor = buttonSize * builder.build().type.sizeFactor;
            float offset = right ? width - height * GRID_RATIO : 0;
            return builder.placement(new Placement(
                    (offset + (x + columns / 2) * cellSize) / width,
                    (y + rows / 2) / GRID_HEIGHT,
                    columns * cellSize / factor,
                    rows * cellSize / factor)).build();
        }
    }
}
