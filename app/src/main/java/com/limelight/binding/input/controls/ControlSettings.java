package com.limelight.binding.input.controls;

import android.app.Activity;
import android.text.TextUtils;
import android.view.ViewGroup;

import com.limelight.R;
import com.limelight.ui.SideMenu;
import com.limelight.ui.TextInput;

import java.util.List;
import java.util.Map;

/** The settings of the selected controls: what they do, and how they look. Changes show up right away. */
final class ControlSettings {
    /** Colors that can be told apart on top of most games. */
    private static final int[] COLORS = {
            Control.DEFAULT_COLOR, 0xFFFFFF, 0x1E1E24, 0xF87171, 0xFB923C, 0xFACC15, 0x4ADE80, 0x2DD4BF, 0x60A5FA, 0xA78BFA, 0xF472B6
    };
    private static final int[] COLOR_NAMES = {
            R.string.color_gray, R.string.color_white, R.string.color_black, R.string.color_red, R.string.color_orange,
            R.string.color_yellow, R.string.color_green, R.string.color_teal, R.string.color_blue, R.string.color_purple, R.string.color_pink
    };

    // Opens again on the page that was used last
    private static int lastPage;

    private interface ColorChange {
        Control.Builder apply(Control.Builder builder, int rgb);
    }

    private interface ColorValue {
        int get(Control control);
    }

    private final Activity activity;
    private final LayoutEditor editor;
    private final boolean selectionAtEnd;
    private final SideMenu menu;
    private final SideMenu.Page actionPage;
    private final SideMenu.Page lookPage;

    /** @param selectionAtEnd which side of the screen must stay visible */
    ControlSettings(Activity activity, LayoutEditor editor, boolean selectionAtEnd) {
        this.activity = activity;
        this.editor = editor;
        this.selectionAtEnd = selectionAtEnd;
        menu = new SideMenu(activity, null, null);
        menu.setAtEnd(!selectionAtEnd);
        menu.setSeeThrough();
        actionPage = menu.addPage(R.drawable.ic_side_menu_action, R.string.control_tab_action, this::addActions);
        lookPage = menu.addPage(R.drawable.ic_side_menu_look, R.string.control_tab_look, this::addLook);
        menu.setOnDismissListener(dialog -> lastPage = menu.getCurrentPage());
        updateTitle();
    }

    void show() {
        menu.show(lastPage);
    }

    private String getString(int id) {
        return activity.getString(id);
    }

    /** @return the control that is selected, or the first one of them */
    private Control getControl() {
        return editor.getSelectedControls().get(0);
    }

    private boolean isSingle() {
        return editor.getSelectedControls().size() == 1;
    }

    private void updateTitle() {
        Control control = getControl();
        menu.setTitle(isSingle() ? control.getName(activity)
                : activity.getString(R.string.layout_editor_several, editor.getSelectedControls().size()));
        menu.setSubtitle(isSingle() && !control.getName(activity).equals(getString(control.type.name)) ? getString(control.type.name) : null);
    }

    private void change(LayoutEditor.Change change) {
        editor.change(change);
        updateTitle();
    }

    // ---- What it does

    private void addActions(SideMenu.Page page) {
        if (isSingle()) {
            Control control = getControl();
            page.addTitle(getString(R.string.control_type));
            ViewGroup types = page.addButtonArea();
            for (Control.Type type : Control.Type.values()) {
                page.addChip(types, getString(type.name), () -> getControl().type == type, () -> setType(type));
            }
            switch (control.type) {
                case BUTTON:
                    addButtonActions(page, control);
                    break;
                case DPAD:
                case STICK:
                    addDirections(page, control);
                    break;
                case TOUCHPAD:
                    addTouchpadActions(page);
                    break;
            }
        } else {
            page.addText(getString(R.string.control_several_actions));
        }
        page.addTitle(getString(R.string.control_more));
        page.addAction(R.drawable.ic_side_menu_copy, getString(R.string.control_duplicate), null, () -> menu.close(editor::duplicateSelected));
        page.addAction(R.drawable.ic_side_menu_delete, getString(R.string.layout_editor_remove), null, () -> menu.close(editor::removeSelected));
    }

    private void setType(Control.Type type) {
        Control control = getControl();
        if (control.type != type) {
            // Keeps its size in pixels
            float factor = control.type.sizeFactor / type.sizeFactor;
            Control created = Layouts.create(type).build();
            change(old -> {
                Control.Builder builder = old.edit().type(type).label("").icon("")
                        .placement(old.placement.withScale(old.placement.scaleX * factor, old.placement.scaleY * factor));
                for (int slot = 0; slot < Control.getSlotCount(type); slot++) {
                    builder.bind(slot, created.getBindings(slot));
                }
                return builder.build();
            });
            actionPage.refresh();
        }
    }

    private void addSlot(SideMenu.Page page, int icon, int name, int slot) {
        List<Binding> bindings = getControl().getBindings(slot);
        page.addAction(icon, getString(name), bindings.isEmpty() ? getString(R.string.control_nothing) : Control.describe(activity, bindings),
                () -> BindingPicker.choose(activity, getString(name), bindings, !selectionAtEnd, chosen -> {
                    if (editor.isOpen()) {
                        change(control -> control.edit().bind(slot, chosen).build());
                        actionPage.refresh();
                    }
                }));
    }

    private void addButtonActions(SideMenu.Page page, Control control) {
        addSlot(page, R.drawable.ic_side_menu_action, R.string.control_when_pressed, Control.PRESS);
        if (control.isZoomKey()) {
            page.addText(getString(R.string.control_zoom_help));
            return;
        }
        page.addTitle(getString(R.string.control_mode));
        addMode(page, Control.Mode.HOLD, R.string.control_mode_hold, R.string.control_mode_hold_summary);
        addMode(page, Control.Mode.TOGGLE, R.string.control_mode_toggle, R.string.control_mode_toggle_summary);
        addMode(page, Control.Mode.LOCK, R.string.control_mode_lock, R.string.control_mode_lock_summary);
    }

    private void addMode(SideMenu.Page page, Control.Mode mode, int name, int summary) {
        page.addOption(0, getString(name), getString(summary), () -> getControl().mode == mode,
                () -> change(control -> control.edit().mode(mode).build()));
    }

    private void addDirections(SideMenu.Page page, Control control) {
        page.addTitle(getString(R.string.control_used_as));
        ViewGroup presets = page.addButtonArea();
        for (Layouts.Preset preset : Layouts.Preset.values()) {
            page.addChip(presets, getString(preset.name), () -> preset.matches(getControl()), () -> {
                change(old -> preset.applyTo(old.edit(), old.type).build());
                actionPage.refresh();
            });
        }
        addSlot(page, R.drawable.ic_control_up, R.string.control_up, Control.UP);
        addSlot(page, R.drawable.ic_control_right, R.string.control_right, Control.RIGHT);
        addSlot(page, R.drawable.ic_control_down, R.string.control_down, Control.DOWN);
        addSlot(page, R.drawable.ic_control_left, R.string.control_left, Control.LEFT);
        if (control.type == Control.Type.STICK) {
            addSlot(page, R.drawable.ic_side_menu_action, R.string.control_double_tap, Control.DOUBLE_TAP);
            page.addSwitch(0, getString(R.string.control_floating), getString(R.string.control_floating_summary),
                    () -> getControl().floating, () -> change(old -> old.edit().floating(!old.floating).build()));
        }
        if (control.has(Binding.MOUSE_MOVE_UP) || control.has(Binding.MOUSE_MOVE_RIGHT)
                || control.has(Binding.MOUSE_MOVE_DOWN) || control.has(Binding.MOUSE_MOVE_LEFT)) {
            addSpeed(page);
        }
    }

    private void addTouchpadActions(SideMenu.Page page) {
        page.addTitle(getString(R.string.control_moves));
        ViewGroup targets = page.addButtonArea();
        page.addChip(targets, getString(R.string.side_menu_mouse), () -> !getControl().movesStick,
                () -> change(control -> control.edit().movesStick(false).build()));
        page.addChip(targets, getString(R.string.control_preset_right_stick), () -> getControl().movesStick,
                () -> change(control -> control.edit().movesStick(true).build()));
        addSlot(page, R.drawable.ic_side_menu_action, R.string.control_tap, Control.TAP);
        addSlot(page, R.drawable.ic_side_menu_mouse, R.string.control_while_moving, Control.TOUCH);
        addSpeed(page);
    }

    private void addSpeed(SideMenu.Page page) {
        page.addSlider(getString(R.string.control_speed), null, 10, 400, 10, () -> getControl().speed, ControlSettings::toPercent,
                speed -> editor.preview(control -> control.edit().speed(speed).build()), editor::endChange);
    }

    private static String toPercent(int value) {
        return value + "%";
    }

    // ---- How it looks

    private void addLook(SideMenu.Page page) {
        boolean onlyButtons = true;
        boolean anyShape = false;
        for (Control control : editor.getSelectedControls()) {
            onlyButtons &= control.type == Control.Type.BUTTON;
            anyShape |= control.type == Control.Type.BUTTON || control.type == Control.Type.TOUCHPAD;
        }
        if (isSingle()) {
            Control control = getControl();
            String automatic = onlyButtons ? control.edit().label("").build().getFace(activity) : "";
            page.addAction(R.drawable.ic_side_menu_edit, getString(R.string.control_label),
                    !control.label.isEmpty() ? control.label : automatic.isEmpty() ? getString(R.string.control_no_label) : automatic,
                    () -> TextInput.show(activity, getString(R.string.control_label), control.label, automatic, text -> {
                        if (editor.isOpen()) {
                            change(old -> old.edit().label(text).build());
                            lookPage.refresh();
                        }
                    }));
            page.addTitle(getString(R.string.control_icon));
            ViewGroup icons = page.addButtonArea();
            page.addIcon(icons, R.drawable.ic_side_menu_touch_off, getString(R.string.control_no_icon), () -> getControl().icon.isEmpty(),
                    () -> change(old -> old.edit().icon("").build()));
            for (Map.Entry<String, Integer> icon : ControlIcons.ALL.entrySet()) {
                page.addIcon(icons, icon.getValue(), icon.getKey().replace('_', ' '), () -> getControl().icon.equals(icon.getKey()),
                        () -> change(old -> old.edit().icon(icon.getKey()).build()));
            }
        }
        if (anyShape) {
            page.addTitle(getString(R.string.control_shape));
            ViewGroup shapes = page.addButtonArea();
            addShape(page, shapes, Control.Shape.ROUND, R.string.control_shape_round);
            addShape(page, shapes, Control.Shape.PILL, R.string.control_shape_pill);
            addShape(page, shapes, Control.Shape.SOFT, R.string.control_shape_soft);
            addShape(page, shapes, Control.Shape.SQUARE, R.string.control_shape_square);
        }

        addColors(page, R.string.control_color, false, control -> control.color, Control.Builder::color);
        addColors(page, R.string.control_fill, true, control -> control.fillColor, Control.Builder::fillColor);
        if (getControl().fillColor != Control.NO_FILL) {
            page.addSlider(getString(R.string.control_fill_opacity), null, 5, 100, 5, () -> getControl().fillOpacity, ControlSettings::toPercent,
                    opacity -> editor.preview(control -> control.edit().fillOpacity(opacity).build()), editor::endChange);
        }
        addColors(page, R.string.control_pressed_color, false, control -> control.pressedColor, Control.Builder::pressedColor);

        page.addSlider(getString(R.string.control_outline), null, 0, 400, 25, () -> Math.round(getControl().outline * 100), ControlSettings::toPercent,
                width -> editor.preview(control -> control.edit().outline(width / 100f).build()), editor::endChange);
        page.addSwitch(0, getString(R.string.control_default_opacity), getString(R.string.control_default_opacity_summary),
                () -> getControl().opacity == Control.DEFAULT_OPACITY, () -> {
                    int opacity = getControl().opacity == Control.DEFAULT_OPACITY ? editor.getDefaultOpacity() : Control.DEFAULT_OPACITY;
                    change(control -> control.edit().opacity(opacity).build());
                    lookPage.refresh();
                });
        if (getControl().opacity != Control.DEFAULT_OPACITY) {
            page.addSlider(getString(R.string.control_opacity), null, 0, 100, 5, () -> getControl().opacity, ControlSettings::toPercent,
                    opacity -> editor.preview(control -> control.edit().opacity(opacity).build()), editor::endChange);
        }
        page.addAction(R.drawable.ic_side_menu_look, getString(R.string.control_look_for_all), getString(R.string.control_look_for_all_summary), () -> {
            editor.useLookForAll();
            lookPage.updateStates();
        });
    }

    private void addShape(SideMenu.Page page, ViewGroup area, Control.Shape shape, int name) {
        page.addChip(area, getString(name), () -> getControl().shape == shape, () -> change(control -> control.edit().shape(shape).build()));
    }

    private void addColors(SideMenu.Page page, int title, boolean optional, ColorValue value, ColorChange change) {
        page.addTitle(getString(title));
        ViewGroup area = page.addButtonArea();
        if (optional) {
            page.addColor(area, -1, R.drawable.ic_side_menu_touch_off, describeColor(title, R.string.color_none),
                    () -> value.get(getControl()) == Control.NO_FILL, () -> setColor(change, Control.NO_FILL, true));
        }
        boolean known = value.get(getControl()) == Control.NO_FILL;
        for (int i = 0; i < COLORS.length; i++) {
            int rgb = COLORS[i];
            known |= rgb == value.get(getControl());
            page.addColor(area, rgb, 0, describeColor(title, COLOR_NAMES[i]), () -> value.get(getControl()) == rgb, () -> setColor(change, rgb, optional));
        }
        int current = value.get(getControl());
        boolean custom = !known;
        page.addColor(area, custom ? current : -1, R.drawable.ic_side_menu_add, describeColor(title, R.string.color_custom),
                () -> custom && value.get(getControl()) == current,
                () -> ColorDialog.show(activity, title, current == Control.NO_FILL ? Control.DEFAULT_COLOR : current, rgb -> {
                    if (editor.isOpen()) {
                        setColor(change, rgb, true);
                    }
                }));
    }

    private String describeColor(int title, int color) {
        return TextUtils.join(": ", new String[]{getString(title), getString(color)});
    }

    private void setColor(ColorChange change, int rgb, boolean changesPage) {
        change(control -> change.apply(control.edit(), rgb).build());
        if (changesPage) {
            lookPage.refresh();
        }
    }
}
