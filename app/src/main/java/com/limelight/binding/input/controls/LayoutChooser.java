package com.limelight.binding.input.controls;

import android.app.AlertDialog;
import android.content.Context;

import com.limelight.R;

import java.util.ArrayList;
import java.util.List;

/** Asks which layout an app should use. */
public final class LayoutChooser {
    private LayoutChooser() {
    }

    /** @param onChosen called once the choice was saved */
    public static void show(Context context, LayoutProfiles profiles, Runnable onChosen) {
        List<String> names = new ArrayList<>();
        List<Runnable> choices = new ArrayList<>();
        names.add(context.getString(R.string.layout_editor_choose_shared, profiles.getProfileName(profiles.getDefault())));
        choices.add(profiles::useDefault);
        names.add(context.getString(R.string.layout_editor_choose_own));
        choices.add(profiles::useOwnLayout);
        int current = profiles.usesDefault() ? 0 : 1;
        for (String profile : profiles.getProfiles()) {
            boolean active = !profiles.usesDefault() && profile.equals(profiles.getActive());
            if (active) {
                current = names.size();
            }
            // The shared layout is already in the list
            if (active || !profile.equals(profiles.getDefault())) {
                names.add(profiles.getProfileName(profile));
                choices.add(() -> profiles.useProfile(profile));
            }
        }

        new AlertDialog.Builder(context)
                .setTitle(context.getString(R.string.layout_editor_choose_layout, profiles.getAppName()))
                .setSingleChoiceItems(names.toArray(new String[0]), current, (dialog, which) -> {
                    choices.get(which).run();
                    onChosen.run();
                    dialog.dismiss();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }
}
