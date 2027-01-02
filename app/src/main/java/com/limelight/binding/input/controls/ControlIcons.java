package com.limelight.binding.input.controls;

import com.limelight.R;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Icons that can be shown on a control. Layouts are saved with their names. */
final class ControlIcons {
    static final Map<String, Integer> ALL;

    static {
        Map<String, Integer> icons = new LinkedHashMap<>();
        icons.put("up", R.drawable.ic_control_up);
        icons.put("right", R.drawable.ic_control_right);
        icons.put("down", R.drawable.ic_control_down);
        icons.put("left", R.drawable.ic_control_left);
        icons.put("run", R.drawable.ic_control_run);
        icons.put("jump", R.drawable.ic_control_jump);
        icons.put("crouch", R.drawable.ic_control_crouch);
        icons.put("hand", R.drawable.ic_control_hand);
        icons.put("fist", R.drawable.ic_control_fist);
        icons.put("sword", R.drawable.ic_control_sword);
        icons.put("aim", R.drawable.ic_control_aim);
        icons.put("shield", R.drawable.ic_control_shield);
        icons.put("heart", R.drawable.ic_control_heart);
        icons.put("fire", R.drawable.ic_control_fire);
        icons.put("bag", R.drawable.ic_control_bag);
        icons.put("map", R.drawable.ic_control_map);
        icons.put("chat", R.drawable.ic_control_chat);
        icons.put("light", R.drawable.ic_control_light);
        icons.put("eye", R.drawable.ic_control_eye);
        icons.put("pause", R.drawable.ic_control_pause);
        icons.put("star", R.drawable.ic_control_star);
        icons.put("check", R.drawable.ic_control_check);
        icons.put("cancel", R.drawable.ic_side_menu_close);
        icons.put("mouse", R.drawable.ic_side_menu_mouse);
        icons.put("zoom", R.drawable.ic_side_menu_zoom);
        icons.put("pan_zoom", R.drawable.ic_control_pan_zoom);
        icons.put("menu", R.drawable.ic_control_menu);
        icons.put("keyboard", R.drawable.ic_side_menu_keyboard);
        icons.put("phone_keyboard", R.drawable.ic_side_menu_phone_keyboard);
        icons.put("performance", R.drawable.ic_side_menu_performance);
        icons.put("upload", R.drawable.ic_side_menu_upload);
        icons.put("download", R.drawable.ic_side_menu_download);
        ALL = Collections.unmodifiableMap(icons);
    }

    private ControlIcons() {
    }

    /** @return the drawable, or 0 if there is no such icon */
    static int get(String name) {
        Integer drawable = name == null ? null : ALL.get(name);
        return drawable == null ? 0 : drawable;
    }
}
