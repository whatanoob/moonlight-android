package com.limelight.binding.input.controls;

import android.app.Activity;
import android.view.ViewGroup;

import com.limelight.R;
import com.limelight.ui.SideMenu;

import java.util.ArrayList;
import java.util.List;

/** Chooses what a control does, with a page each for the keyboard, mouse, gamepad and the app itself. */
public final class BindingPicker {
    public interface OnChosen {
        void onChosen(List<Binding> bindings);
    }

    private static final int MAX_COMBINATION = 5;

    private final Activity activity;
    private final SideMenu menu;
    private final List<Binding> chosen;
    private final List<SideMenu.Page> pages = new ArrayList<>();
    private final OnChosen onChosen;
    /** Whether every binding is for a button of its own, instead of for one thing together. */
    private final boolean separate;
    private boolean combining;

    private BindingPicker(Activity activity, String title, List<Binding> current, boolean separate, OnChosen onChosen) {
        this.activity = activity;
        this.onChosen = onChosen;
        this.separate = separate;
        chosen = new ArrayList<>(current);
        combining = current.size() > 1;
        menu = new SideMenu(activity, title, null);
        addPage(Binding.Section.KEYBOARD, R.drawable.ic_side_menu_keyboard, R.string.binding_section_keyboard);
        addPage(Binding.Section.MOUSE, R.drawable.ic_side_menu_mouse, R.string.side_menu_mouse);
        addPage(Binding.Section.GAMEPAD, R.drawable.ic_control_gamepad, R.string.binding_section_gamepad);
        addPage(Binding.Section.EXTRA, R.drawable.ic_side_menu_extra, R.string.binding_section_extra);
    }

    /**
     * Chooses one or more bindings that are used together.
     *
     * @param atEnd which side of the screen to use
     */
    public static void choose(Activity activity, String title, List<Binding> current, boolean atEnd, OnChosen onChosen) {
        BindingPicker picker = new BindingPicker(activity, title, current, false, onChosen);
        picker.menu.setAtEnd(atEnd);
        picker.show(current.isEmpty() ? 0 : current.get(0).group.section.ordinal());
    }

    /** Chooses any number of bindings that have nothing to do with each other. */
    static void chooseSeveral(Activity activity, String title, OnChosen onChosen) {
        new BindingPicker(activity, title, new ArrayList<>(), true, onChosen).show(0);
    }

    private void show(int page) {
        update();
        menu.show(page);
    }

    private void addPage(Binding.Section section, int icon, int name) {
        pages.add(menu.addPage(icon, name, page -> {
            if (!separate) {
                page.addSwitch(0, activity.getString(R.string.binding_combine), activity.getString(R.string.binding_combine_summary),
                        () -> combining, this::toggleCombining);
            }
            for (Binding.Group group : Binding.Group.values()) {
                if (group.section != section) {
                    continue;
                }
                page.addTitle(activity.getString(group.name));
                ViewGroup area = page.addButtonArea();
                for (Binding binding : Binding.values()) {
                    if (binding.group == group) {
                        page.addChip(area, binding.getName(activity), () -> chosen.contains(binding), () -> onTap(binding));
                    }
                }
            }
        }));
    }

    private void toggleCombining() {
        combining = !combining;
        if (!combining && chosen.size() > 1) {
            chosen.subList(1, chosen.size()).clear();
        }
        update();
    }

    private void onTap(Binding binding) {
        if (!separate && !combining) {
            chosen.clear();
            chosen.add(binding);
            finish();
            return;
        }
        if (!chosen.remove(binding) && (separate || chosen.size() < MAX_COMBINATION)) {
            chosen.add(binding);
        }
        update();
    }

    private void update() {
        if (separate) {
            menu.setButton(chosen.isEmpty() ? null : activity.getResources().getQuantityString(
                    R.plurals.control_add_count, chosen.size(), chosen.size()), this::finish);
        } else {
            menu.setSubtitle(Control.describe(activity, chosen));
            menu.setButton(combining ? activity.getString(R.string.layout_editor_done) : null, this::finish);
        }
    }

    private void finish() {
        menu.close(() -> onChosen.onChosen(new ArrayList<>(chosen)));
    }
}
