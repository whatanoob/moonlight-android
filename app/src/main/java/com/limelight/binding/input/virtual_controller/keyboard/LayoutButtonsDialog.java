package com.limelight.binding.input.virtual_controller.keyboard;

import android.app.AlertDialog;
import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.limelight.R;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Chooses which of the available buttons are part of the layout. */
final class LayoutButtonsDialog {
    private LayoutButtonsDialog() {
    }

    static void show(Context context, LayoutEditor editor) {
        float density = context.getResources().getDisplayMetrics().density;
        int padding = Math.round(20 * density);

        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(padding, 0, padding, padding / 2);

        Set<String> chosen = new HashSet<>();
        for (Map.Entry<Integer, List<keyBoardVirtualControllerElement>> group : getGroups(editor).entrySet()) {
            if (group.getValue().isEmpty()) {
                continue;
            }
            TextView title = new TextView(context);
            title.setText(group.getKey());
            title.setTextSize(13);
            title.setAlpha(0.7f);
            title.setPadding(0, padding / 2, 0, 0);
            content.addView(title);

            ChipGroup chips = new ChipGroup(context);
            chips.setChipSpacingHorizontal(Math.round(6 * density));
            chips.setChipSpacingVertical(0);
            for (keyBoardVirtualControllerElement button : group.getValue()) {
                if (button.isShownInLayout()) {
                    chosen.add(button.elementId);
                }
                chips.addView(createChip(context, button, chosen));
            }
            content.addView(chips);
        }

        ScrollView scrollView = new ScrollView(context);
        scrollView.addView(content);
        new AlertDialog.Builder(context)
                .setTitle(R.string.layout_editor_add)
                .setView(scrollView)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> editor.setVisibleButtons(chosen))
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private static View createChip(Context context, keyBoardVirtualControllerElement button, Set<String> chosen) {
        Chip chip = new Chip(context);
        chip.setText(button.getDisplayName());
        chip.setCheckable(true);
        chip.setCheckedIconVisible(false);
        chip.setChipBackgroundColor(ContextCompat.getColorStateList(context, R.color.layout_editor_chip));
        chip.setTextColor(0xFFFAFAFA);
        chip.setChecked(chosen.contains(button.elementId));
        chip.setOnCheckedChangeListener((view, checked) -> {
            if (checked) {
                chosen.add(button.elementId);
            } else {
                chosen.remove(button.elementId);
            }
        });
        return chip;
    }

    private static Map<Integer, List<keyBoardVirtualControllerElement>> getGroups(LayoutEditor editor) {
        Map<Integer, List<keyBoardVirtualControllerElement>> groups = new LinkedHashMap<>();
        groups.put(R.string.layout_editor_group_custom, new ArrayList<>());
        groups.put(R.string.layout_editor_group_mouse, new ArrayList<>());
        groups.put(R.string.layout_editor_group_special, new ArrayList<>());
        groups.put(R.string.layout_editor_group_letters, new ArrayList<>());
        groups.put(R.string.layout_editor_group_numbers, new ArrayList<>());
        groups.put(R.string.layout_editor_group_function, new ArrayList<>());
        for (keyBoardVirtualControllerElement button : editor.getAllButtons()) {
            groups.get(getGroup(button)).add(button);
        }
        Collections.sort(groups.get(R.string.layout_editor_group_mouse),
                (a, b) -> a.getDisplayName().compareTo(b.getDisplayName()));
        return groups;
    }

    private static int getGroup(keyBoardVirtualControllerElement button) {
        String name = button.getDisplayName();
        if (button.elementId.startsWith("custom_")) {
            return R.string.layout_editor_group_custom;
        } else if (!button.elementId.startsWith("key_")) {
            return R.string.layout_editor_group_mouse;
        } else if (name.matches("[A-Z]")) {
            return R.string.layout_editor_group_letters;
        } else if (name.matches("[0-9]")) {
            return R.string.layout_editor_group_numbers;
        } else if (name.matches("F[0-9]+")) {
            return R.string.layout_editor_group_function;
        } else {
            return R.string.layout_editor_group_special;
        }
    }
}
