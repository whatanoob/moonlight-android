package com.limelight.binding.input.controls;

import android.content.Context;

import com.limelight.R;
import com.limelight.nvstream.input.ControllerPacket;
import com.limelight.nvstream.input.KeyboardPacket;
import com.limelight.nvstream.input.MouseButtonPacket;

/**
 * Something that an on-screen control or a key of the menu can do. Layouts are saved with the names
 * of these, so they can't be renamed.
 */
public enum Binding {
    // Letters and numbers
    KEY_A('A'), KEY_B('B'), KEY_C('C'), KEY_D('D'), KEY_E('E'), KEY_F('F'), KEY_G('G'), KEY_H('H'),
    KEY_I('I'), KEY_J('J'), KEY_K('K'), KEY_L('L'), KEY_M('M'), KEY_N('N'), KEY_O('O'), KEY_P('P'),
    KEY_Q('Q'), KEY_R('R'), KEY_S('S'), KEY_T('T'), KEY_U('U'), KEY_V('V'), KEY_W('W'), KEY_X('X'),
    KEY_Y('Y'), KEY_Z('Z'),
    KEY_1('1'), KEY_2('2'), KEY_3('3'), KEY_4('4'), KEY_5('5'), KEY_6('6'), KEY_7('7'), KEY_8('8'),
    KEY_9('9'), KEY_0('0'),

    // Everyday keys
    KEY_ESC(Group.COMMON, 0x1B, "Esc"), KEY_TAB(Group.COMMON, 0x09, "Tab"),
    KEY_CAPS_LOCK(Group.COMMON, 0x14, "Caps"), KEY_SPACE(Group.COMMON, 0x20, "Space"),
    KEY_ENTER(Group.COMMON, 0x0D, "Enter"), KEY_BACKSPACE(Group.COMMON, 0x08, "⌫"),
    KEY_SHIFT(0xA0, "Shift", KeyboardPacket.MODIFIER_SHIFT),
    KEY_CTRL(0xA2, "Ctrl", KeyboardPacket.MODIFIER_CTRL),
    KEY_ALT(0xA4, "Alt", KeyboardPacket.MODIFIER_ALT),
    KEY_WIN(0x5B, "Win", KeyboardPacket.MODIFIER_META),
    KEY_RIGHT_SHIFT(0xA1, "R Shift", KeyboardPacket.MODIFIER_SHIFT),
    KEY_RIGHT_CTRL(0xA3, "R Ctrl", KeyboardPacket.MODIFIER_CTRL),
    KEY_RIGHT_ALT(0xA5, "R Alt", KeyboardPacket.MODIFIER_ALT),

    // Arrows and the keys above them
    KEY_UP(Group.NAVIGATION, 0x26, "↑"), KEY_DOWN(Group.NAVIGATION, 0x28, "↓"),
    KEY_LEFT(Group.NAVIGATION, 0x25, "←"), KEY_RIGHT(Group.NAVIGATION, 0x27, "→"),
    KEY_INSERT(Group.NAVIGATION, 0x2D, "Ins"), KEY_DELETE(Group.NAVIGATION, 0x2E, "Del"),
    KEY_HOME(Group.NAVIGATION, 0x24, "Home"), KEY_END(Group.NAVIGATION, 0x23, "End"),
    KEY_PAGE_UP(Group.NAVIGATION, 0x21, "PgUp"), KEY_PAGE_DOWN(Group.NAVIGATION, 0x22, "PgDn"),
    KEY_PRINT_SCREEN(Group.NAVIGATION, 0x2C, "PrtSc"), KEY_SCROLL_LOCK(Group.NAVIGATION, 0x91, "ScrLk"),
    KEY_PAUSE(Group.NAVIGATION, 0x13, "Pause"), KEY_MENU(Group.NAVIGATION, 0x5D, "Menu"),

    KEY_F1(1), KEY_F2(2), KEY_F3(3), KEY_F4(4), KEY_F5(5), KEY_F6(6), KEY_F7(7), KEY_F8(8),
    KEY_F9(9), KEY_F10(10), KEY_F11(11), KEY_F12(12), KEY_F13(13), KEY_F14(14), KEY_F15(15),
    KEY_F16(16), KEY_F17(17), KEY_F18(18), KEY_F19(19), KEY_F20(20), KEY_F21(21), KEY_F22(22),
    KEY_F23(23), KEY_F24(24),

    KEY_BACKQUOTE(Group.SYMBOLS, 0xC0, "`"), KEY_MINUS(Group.SYMBOLS, 0xBD, "-"),
    KEY_EQUALS(Group.SYMBOLS, 0xBB, "="), KEY_LEFT_BRACKET(Group.SYMBOLS, 0xDB, "["),
    KEY_RIGHT_BRACKET(Group.SYMBOLS, 0xDD, "]"), KEY_BACKSLASH(Group.SYMBOLS, 0xDC, "\\"),
    KEY_SEMICOLON(Group.SYMBOLS, 0xBA, ";"), KEY_QUOTE(Group.SYMBOLS, 0xDE, "'"),
    KEY_COMMA(Group.SYMBOLS, 0xBC, ","), KEY_PERIOD(Group.SYMBOLS, 0xBE, "."),
    KEY_SLASH(Group.SYMBOLS, 0xBF, "/"),

    NUMPAD_7(Group.NUMPAD, 0x67, "Num 7"), NUMPAD_8(Group.NUMPAD, 0x68, "Num 8"),
    NUMPAD_9(Group.NUMPAD, 0x69, "Num 9"), NUMPAD_4(Group.NUMPAD, 0x64, "Num 4"),
    NUMPAD_5(Group.NUMPAD, 0x65, "Num 5"), NUMPAD_6(Group.NUMPAD, 0x66, "Num 6"),
    NUMPAD_1(Group.NUMPAD, 0x61, "Num 1"), NUMPAD_2(Group.NUMPAD, 0x62, "Num 2"),
    NUMPAD_3(Group.NUMPAD, 0x63, "Num 3"), NUMPAD_0(Group.NUMPAD, 0x60, "Num 0"),
    NUMPAD_DECIMAL(Group.NUMPAD, 0x6E, "Num ."), NUMPAD_ADD(Group.NUMPAD, 0x6B, "Num +"),
    NUMPAD_SUBTRACT(Group.NUMPAD, 0x6D, "Num -"), NUMPAD_MULTIPLY(Group.NUMPAD, 0x6A, "Num *"),
    NUMPAD_DIVIDE(Group.NUMPAD, 0x6F, "Num /"), NUM_LOCK(Group.NUMPAD, 0x90, "NumLk"),

    MEDIA_PLAY(Group.MEDIA, 0xB3, R.string.binding_media_play, "⏯"),
    MEDIA_PREVIOUS(Group.MEDIA, 0xB1, R.string.binding_media_previous, "⏮"),
    MEDIA_NEXT(Group.MEDIA, 0xB0, R.string.binding_media_next, "⏭"),
    VOLUME_DOWN(Group.MEDIA, 0xAE, R.string.binding_volume_down, "Vol -"),
    VOLUME_UP(Group.MEDIA, 0xAF, R.string.binding_volume_up, "Vol +"),
    VOLUME_MUTE(Group.MEDIA, 0xAD, R.string.binding_volume_mute, "Mute"),

    MOUSE_LEFT(Group.MOUSE_BUTTONS, MouseButtonPacket.BUTTON_LEFT, R.string.layout_button_left_click, "LMB"),
    MOUSE_RIGHT(Group.MOUSE_BUTTONS, MouseButtonPacket.BUTTON_RIGHT, R.string.layout_button_right_click, "RMB"),
    MOUSE_MIDDLE(Group.MOUSE_BUTTONS, MouseButtonPacket.BUTTON_MIDDLE, R.string.layout_button_middle_click, "MMB"),
    MOUSE_BACK(Group.MOUSE_BUTTONS, MouseButtonPacket.BUTTON_X1, R.string.binding_mouse_back, "MB4"),
    MOUSE_FORWARD(Group.MOUSE_BUTTONS, MouseButtonPacket.BUTTON_X2, R.string.binding_mouse_forward, "MB5"),
    WHEEL_UP(Group.MOUSE_WHEEL, 1, R.string.binding_wheel_up, "Whl ↑"),
    WHEEL_DOWN(Group.MOUSE_WHEEL, -1, R.string.binding_wheel_down, "Whl ↓"),
    WHEEL_LEFT(Group.MOUSE_WHEEL, -2, R.string.binding_wheel_left, "Whl ←"),
    WHEEL_RIGHT(Group.MOUSE_WHEEL, 2, R.string.binding_wheel_right, "Whl →"),
    MOUSE_MOVE_UP(Group.MOUSE_MOVE, 0, R.string.binding_move_up, "M ↑"),
    MOUSE_MOVE_DOWN(Group.MOUSE_MOVE, 0, R.string.binding_move_down, "M ↓"),
    MOUSE_MOVE_LEFT(Group.MOUSE_MOVE, 0, R.string.binding_move_left, "M ←"),
    MOUSE_MOVE_RIGHT(Group.MOUSE_MOVE, 0, R.string.binding_move_right, "M →"),

    PAD_A(Group.PAD_BUTTONS, ControllerPacket.A_FLAG, "A"), PAD_B(Group.PAD_BUTTONS, ControllerPacket.B_FLAG, "B"),
    PAD_X(Group.PAD_BUTTONS, ControllerPacket.X_FLAG, "X"), PAD_Y(Group.PAD_BUTTONS, ControllerPacket.Y_FLAG, "Y"),
    PAD_LB(Group.PAD_BUTTONS, ControllerPacket.LB_FLAG, "LB"), PAD_RB(Group.PAD_BUTTONS, ControllerPacket.RB_FLAG, "RB"),
    PAD_LT(Group.PAD_BUTTONS, 0, "LT"), PAD_RT(Group.PAD_BUTTONS, 0, "RT"),
    PAD_L3(Group.PAD_BUTTONS, ControllerPacket.LS_CLK_FLAG, "L3"), PAD_R3(Group.PAD_BUTTONS, ControllerPacket.RS_CLK_FLAG, "R3"),
    PAD_BACK(Group.PAD_BUTTONS, ControllerPacket.BACK_FLAG, "Back"), PAD_START(Group.PAD_BUTTONS, ControllerPacket.PLAY_FLAG, "Start"),
    PAD_GUIDE(Group.PAD_BUTTONS, ControllerPacket.SPECIAL_BUTTON_FLAG, "Guide"),
    PAD_SHARE(Group.PAD_BUTTONS, ControllerPacket.MISC_FLAG, "Share"),
    PAD_TOUCHPAD(Group.PAD_BUTTONS, ControllerPacket.TOUCHPAD_FLAG, R.string.binding_pad_touchpad, "Pad"),
    PAD_P1(Group.PAD_BUTTONS, ControllerPacket.PADDLE1_FLAG, "P1"), PAD_P2(Group.PAD_BUTTONS, ControllerPacket.PADDLE2_FLAG, "P2"),
    PAD_P3(Group.PAD_BUTTONS, ControllerPacket.PADDLE3_FLAG, "P3"), PAD_P4(Group.PAD_BUTTONS, ControllerPacket.PADDLE4_FLAG, "P4"),
    PAD_UP(Group.PAD_DPAD, ControllerPacket.UP_FLAG, "D ↑"), PAD_DOWN(Group.PAD_DPAD, ControllerPacket.DOWN_FLAG, "D ↓"),
    PAD_LEFT(Group.PAD_DPAD, ControllerPacket.LEFT_FLAG, "D ←"), PAD_RIGHT(Group.PAD_DPAD, ControllerPacket.RIGHT_FLAG, "D →"),
    LEFT_STICK_UP(Group.PAD_LEFT_STICK, 0, "LS ↑"), LEFT_STICK_DOWN(Group.PAD_LEFT_STICK, 0, "LS ↓"),
    LEFT_STICK_LEFT(Group.PAD_LEFT_STICK, 0, "LS ←"), LEFT_STICK_RIGHT(Group.PAD_LEFT_STICK, 0, "LS →"),
    RIGHT_STICK_UP(Group.PAD_RIGHT_STICK, 0, "RS ↑"), RIGHT_STICK_DOWN(Group.PAD_RIGHT_STICK, 0, "RS ↓"),
    RIGHT_STICK_LEFT(Group.PAD_RIGHT_STICK, 0, "RS ←"), RIGHT_STICK_RIGHT(Group.PAD_RIGHT_STICK, 0, "RS →"),

    APP_ZOOM(R.string.binding_zoom, "zoom"),
    APP_PAN_ZOOM(R.string.binding_pan_zoom, "pan_zoom"),
    APP_MENU(R.string.binding_menu, "menu"),
    APP_PHONE_KEYBOARD(R.string.binding_phone_keyboard, "phone_keyboard"),
    APP_FULL_KEYBOARD(R.string.side_menu_full_keyboard, "keyboard"),
    APP_PERFORMANCE(R.string.side_menu_performance_overlay, "performance"),
    APP_SEND_CLIPBOARD(R.string.game_menu_upload_clipboard, "upload"),
    APP_GET_CLIPBOARD(R.string.game_menu_fetch_clipboard, "download");

    /** The sections that bindings are chosen from. */
    public enum Section {KEYBOARD, MOUSE, GAMEPAD, EXTRA}

    public enum Group {
        COMMON(Section.KEYBOARD, R.string.binding_group_common),
        LETTERS(Section.KEYBOARD, R.string.layout_editor_group_letters),
        NUMBERS(Section.KEYBOARD, R.string.layout_editor_group_numbers),
        NAVIGATION(Section.KEYBOARD, R.string.binding_group_navigation),
        FUNCTION(Section.KEYBOARD, R.string.layout_editor_group_function),
        SYMBOLS(Section.KEYBOARD, R.string.binding_group_symbols),
        NUMPAD(Section.KEYBOARD, R.string.binding_group_numpad),
        MEDIA(Section.KEYBOARD, R.string.binding_group_media),
        MOUSE_BUTTONS(Section.MOUSE, R.string.binding_group_mouse_buttons),
        MOUSE_WHEEL(Section.MOUSE, R.string.binding_group_wheel),
        MOUSE_MOVE(Section.MOUSE, R.string.binding_group_move),
        PAD_BUTTONS(Section.GAMEPAD, R.string.binding_group_pad_buttons),
        PAD_DPAD(Section.GAMEPAD, R.string.layout_button_dpad),
        PAD_LEFT_STICK(Section.GAMEPAD, R.string.control_preset_left_stick),
        PAD_RIGHT_STICK(Section.GAMEPAD, R.string.control_preset_right_stick),
        APP(Section.EXTRA, R.string.binding_group_app);

        public final Section section;
        public final int name;

        Group(Section section, int name) {
            this.section = section;
            this.name = name;
        }
    }

    public final Group group;
    /** Windows virtual key code, mouse button, gamepad flag or wheel direction. */
    final int code;
    final byte modifier;
    /** Shown on a control without a label of its own. */
    public final String label;
    /** Explains the binding, or 0 if the label is clear enough. */
    private final int name;
    /** See {@link ControlIcons}. */
    final String icon;

    Binding(Group group, int code, int modifier, int name, String label, String icon) {
        this.group = group;
        this.code = code;
        this.modifier = (byte) modifier;
        this.name = name;
        this.label = label;
        this.icon = icon;
    }

    Binding(char key) {
        this(key <= '9' ? Group.NUMBERS : Group.LETTERS, key, 0, 0, String.valueOf(key), null);
    }

    Binding(int functionKey) {
        this(Group.FUNCTION, 0x6F + functionKey, 0, 0, "F" + functionKey, null);
    }

    Binding(Group group, int code, String label) {
        this(group, code, 0, 0, label, null);
    }

    Binding(int key, String label, int modifier) {
        this(Group.COMMON, key, modifier, 0, label, null);
    }

    Binding(Group group, int code, int name, String label) {
        this(group, code, 0, name, label, null);
    }

    Binding(int name, String icon) {
        this(Group.APP, 0, 0, name, null, icon);
    }

    public String getName(Context context) {
        return name == 0 ? label : context.getString(name);
    }

    boolean isKey() {
        return group.section == Section.KEYBOARD;
    }

    public boolean isGamepad() {
        return group.section == Section.GAMEPAD;
    }

    /** @return whether it can be pressed by more or less, like a stick */
    boolean isAnalog() {
        return group == Group.PAD_LEFT_STICK || group == Group.PAD_RIGHT_STICK || group == Group.MOUSE_MOVE;
    }

    /** @return null if there is no binding with that name, as in layouts of a newer version */
    static Binding fromName(String name) {
        for (Binding binding : values()) {
            if (binding.name().equals(name)) {
                return binding;
            }
        }
        return null;
    }

    /** @return null if no key has that Windows virtual key code */
    static Binding fromKeyCode(int code) {
        switch (code) {
            // Without a side, the left ones are meant
            case 0x10:
                return KEY_SHIFT;
            case 0x11:
                return KEY_CTRL;
            case 0x12:
                return KEY_ALT;
            case 0x5C:
                return KEY_WIN;
        }
        for (Binding binding : values()) {
            if (binding.isKey() && binding.code == code) {
                return binding;
            }
        }
        return null;
    }
}
