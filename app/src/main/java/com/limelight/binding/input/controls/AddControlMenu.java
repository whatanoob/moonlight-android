package com.limelight.binding.input.controls;

import android.app.Activity;

import com.limelight.R;
import com.limelight.ui.SideMenu;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Adds controls to the layout. */
final class AddControlMenu {
    private AddControlMenu() {
    }

    static void show(Activity activity, LayoutEditor editor) {
        SideMenu menu = new SideMenu(activity, activity.getString(R.string.layout_editor_add), null);
        menu.addPage(R.drawable.ic_side_menu_add, R.string.layout_editor_add, page -> {
            page.addAction(R.drawable.ic_control_type_button, activity.getString(R.string.control_add_buttons),
                    activity.getString(R.string.control_add_buttons_summary), () -> menu.close(() -> chooseButtons(activity, editor)));
            page.addAction(R.drawable.ic_control_type_stick, activity.getString(R.string.layout_button_stick),
                    activity.getString(R.string.control_add_stick_summary), () -> menu.close(() -> add(editor, Layouts.create(Control.Type.STICK))));
            page.addAction(R.drawable.ic_control_type_dpad, activity.getString(R.string.layout_button_dpad),
                    activity.getString(R.string.control_add_dpad_summary), () -> menu.close(() -> add(editor, Layouts.create(Control.Type.DPAD))));
            page.addAction(R.drawable.ic_control_type_touchpad, activity.getString(R.string.layout_button_touchpad),
                    activity.getString(R.string.control_add_touchpad_summary), () -> menu.close(() -> add(editor, Layouts.create(Control.Type.TOUCHPAD))));
            page.addAction(R.drawable.ic_side_menu_zoom, activity.getString(R.string.binding_zoom),
                    activity.getString(R.string.control_add_zoom_summary), () -> menu.close(() -> add(editor, Control.button(Binding.APP_ZOOM))));
            page.addAction(R.drawable.ic_control_gamepad, activity.getString(R.string.control_add_gamepad),
                    activity.getString(R.string.control_add_gamepad_summary), () -> menu.close(editor::addGamepad));
        });
        menu.show(0);
    }

    private static void add(LayoutEditor editor, Control.Builder control) {
        editor.add(Collections.singletonList(control.build()));
        editor.showSettings();
    }

    private static void chooseButtons(Activity activity, LayoutEditor editor) {
        BindingPicker.chooseSeveral(activity, activity.getString(R.string.control_add_buttons), bindings -> {
            List<Control> controls = new ArrayList<>();
            for (Binding binding : bindings) {
                controls.add(Control.button(binding).build());
            }
            editor.add(controls);
        });
    }
}
